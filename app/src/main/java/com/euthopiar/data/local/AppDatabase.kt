package com.euthopiar.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabaseCorruptException
import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import java.io.File
import java.io.FileInputStream
import java.util.Collections
import java.util.IdentityHashMap

@Database(
    entities = [WatchlistEntity::class, PlaybackHistoryEntity::class, TopTenEntity::class, DownloadAuthContextEntity::class],
    version = 8,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun watchlistDao(): WatchlistDao
    abstract fun playbackHistoryDao(): PlaybackHistoryDao
    abstract fun topTenDao(): TopTenDao
    abstract fun downloadAuthContextDao(): DownloadAuthContextDao

    companion object {
        private const val TAG = "AppDatabase"
        private const val DATABASE_NAME = "euthopiar_database"
        private const val SQLITE_HEADER_MIN_SIZE_BYTES = 100L
        private val SQLITE_MAGIC_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)
        private val SIDECAR_SUFFIXES = arrayOf("-wal", "-shm", "-journal")

        @Volatile
        private var instance: AppDatabase? = null

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE playback_history ADD COLUMN isDirty INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE playback_history ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE playback_history ADD COLUMN clientUpdatedAtMs INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE watchlist ADD COLUMN isDirty INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE watchlist ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE watchlist ADD COLUMN clientUpdatedAtMs INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: buildDatabase(context.applicationContext).also { instance = it }
            }
        }

        private fun buildDatabase(appContext: Context): AppDatabase {
            validateAndDeleteIfCorrupt(
                context = appContext,
                dbFile = appContext.getDatabasePath(DATABASE_NAME),
                useNoBackupDirectory = false
            )
            return Room.databaseBuilder(
                appContext,
                AppDatabase::class.java,
                DATABASE_NAME
            )
                .openHelperFactory(CorruptRecoveryOpenHelperFactory(FrameworkSQLiteOpenHelperFactory()))
                .addMigrations(MIGRATION_7_8)
                .fallbackToDestructiveMigrationFrom(1, 2, 3, 4, 5, 6)
                .build()
        }

        /**
         * Validates the SQLite file header before Room opens it.
         *
         * Healthy databases (>= 100 bytes starting with "SQLite format 3\0") and empty/missing
         * files (0 bytes or not yet created) are left completely untouched. Truncated (1..99 bytes)
         * or non-SQLite files are removed along with WAL/SHM/journal sidecars so Room recreates
         * a clean schema v8 database instead of boot-looping on SQLITE_NOTADB.
         */
        private fun validateAndDeleteIfCorrupt(
            context: Context,
            dbFile: File,
            useNoBackupDirectory: Boolean
        ): Boolean {
            return try {
                if (!dbFile.exists() || !dbFile.isFile) {
                    return false
                }
                val fileLength = dbFile.length()
                if (fileLength == 0L) {
                    return false
                }
                if (fileLength in 1L until SQLITE_HEADER_MIN_SIZE_BYTES) {
                    Log.w(
                        TAG,
                        "Corrupt SQLite file detected (truncated: $fileLength bytes) for ${dbFile.name}; removing DB and sidecars"
                    )
                    deleteDatabaseFiles(context, dbFile, useNoBackupDirectory)
                    return true
                }

                val header = ByteArray(SQLITE_MAGIC_HEADER.size)
                var totalRead = 0
                FileInputStream(dbFile).use { input ->
                    while (totalRead < header.size) {
                        val read = input.read(header, totalRead, header.size - totalRead)
                        if (read == -1) break
                        totalRead += read
                    }
                }
                if (totalRead != SQLITE_MAGIC_HEADER.size || !header.contentEquals(SQLITE_MAGIC_HEADER)) {
                    Log.w(
                        TAG,
                        "Corrupt SQLite file detected (invalid magic header, read=$totalRead bytes) for ${dbFile.name}; removing DB and sidecars"
                    )
                    deleteDatabaseFiles(context, dbFile, useNoBackupDirectory)
                    return true
                }
                false
            } catch (e: Exception) {
                Log.w(TAG, "Unable to validate SQLite header for ${dbFile.name}", e)
                false
            }
        }

        private fun resolveDatabaseFile(
            context: Context,
            name: String?,
            useNoBackupDirectory: Boolean
        ): File? {
            if (name.isNullOrBlank()) return null
            return if (useNoBackupDirectory) {
                File(context.noBackupFilesDir, name)
            } else {
                context.getDatabasePath(name)
            }
        }

        private fun hasAnyDatabaseArtifact(dbFile: File): Boolean {
            return try {
                dbFile.exists() || SIDECAR_SUFFIXES.any { suffix -> File("${dbFile.path}$suffix").exists() }
            } catch (e: Exception) {
                Log.w(TAG, "Error checking SQLite artifacts for ${dbFile.name}", e)
                false
            }
        }

        internal fun backupCorruptDatabaseFile(dbFile: File): File? {
            return try {
                if (!dbFile.exists() || !dbFile.isFile || dbFile.length() == 0L) {
                    return null
                }
                val backupFile = File("${dbFile.path}.corrupt.bak")
                if (backupFile.exists()) {
                    backupFile.delete()
                }
                if (dbFile.renameTo(backupFile)) {
                    Log.w(TAG, "Backed up corrupt SQLite DB to ${backupFile.name}")
                    backupFile
                } else {
                    Log.w(TAG, "Failed to rename corrupt SQLite DB ${dbFile.name} to ${backupFile.name}")
                    null
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error backing up corrupt SQLite DB ${dbFile.name}", e)
                null
            }
        }

        internal fun deleteDatabaseFiles(
            context: Context,
            dbFile: File,
            useNoBackupDirectory: Boolean
        ) {
            backupCorruptDatabaseFile(dbFile)
            if (!useNoBackupDirectory) {
                try {
                    context.deleteDatabase(dbFile.name)
                } catch (e: Exception) {
                    Log.w(TAG, "context.deleteDatabase failed for ${dbFile.name}", e)
                }
            }
            val targets = ArrayList<File>(1 + SIDECAR_SUFFIXES.size).apply {
                add(dbFile)
                for (suffix in SIDECAR_SUFFIXES) {
                    add(File("${dbFile.path}$suffix"))
                }
            }
            for (target in targets) {
                try {
                    if (target.exists() && !target.delete()) {
                        Log.w(TAG, "Failed to delete corrupt SQLite artifact: ${target.name}")
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Error deleting corrupt SQLite artifact: ${target.name}", e)
                }
            }
        }

        private fun isCorruptionException(throwable: Throwable): Boolean {
            val visited = Collections.newSetFromMap(IdentityHashMap<Throwable, Boolean>())
            var current: Throwable? = throwable
            while (current != null && visited.add(current)) {
                if (current is SQLiteDatabaseCorruptException) {
                    return true
                }
                if (current is SQLiteException) {
                    val message = current.message
                    if (message != null && (
                            message.contains("SQLITE_NOTADB", ignoreCase = true) ||
                                message.contains("file is not a database", ignoreCase = true)
                            )
                    ) {
                        return true
                    }
                }
                current = current.cause
            }
            return false
        }

        internal fun isClosedDatabaseException(throwable: Throwable): Boolean {
            val visited = Collections.newSetFromMap(IdentityHashMap<Throwable, Boolean>())
            var current: Throwable? = throwable
            while (current != null && visited.add(current)) {
                if (current is IllegalStateException) {
                    val message = current.message
                    if (message != null && (
                            message.contains("closed", ignoreCase = true) ||
                                message.contains("not open", ignoreCase = true)
                            )
                    ) {
                        return true
                    }
                }
                current = current.cause
            }
            return false
        }

        private class CorruptRecoveryOpenHelperFactory(
            private val delegate: SupportSQLiteOpenHelper.Factory
        ) : SupportSQLiteOpenHelper.Factory {
            override fun create(
                configuration: SupportSQLiteOpenHelper.Configuration
            ): SupportSQLiteOpenHelper {
                val dbFile = resolveDatabaseFile(
                    context = configuration.context,
                    name = configuration.name,
                    useNoBackupDirectory = configuration.useNoBackupDirectory
                )
                val wrappedCallback = object : SupportSQLiteOpenHelper.Callback(configuration.callback.version) {
                    override fun onConfigure(db: SupportSQLiteDatabase) {
                        configuration.callback.onConfigure(db)
                    }

                    override fun onCreate(db: SupportSQLiteDatabase) {
                        configuration.callback.onCreate(db)
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                        configuration.callback.onUpgrade(db, oldVersion, newVersion)
                    }

                    override fun onDowngrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                        configuration.callback.onDowngrade(db, oldVersion, newVersion)
                    }

                    override fun onOpen(db: SupportSQLiteDatabase) {
                        configuration.callback.onOpen(db)
                    }

                    override fun onCorruption(db: SupportSQLiteDatabase) {
                        Log.w(TAG, "SQLite corruption callback invoked for ${configuration.name ?: "<memory>"}")
                        if (dbFile != null && dbFile.exists()) {
                            backupCorruptDatabaseFile(dbFile)
                        }
                        try {
                            configuration.callback.onCorruption(db)
                        } catch (e: Exception) {
                            Log.w(TAG, "Delegate onCorruption failed for ${configuration.name ?: "<memory>"}", e)
                        }
                        if (dbFile != null && hasAnyDatabaseArtifact(dbFile)) {
                            deleteDatabaseFiles(configuration.context, dbFile, configuration.useNoBackupDirectory)
                        }
                    }
                }

                val wrappedConfig = SupportSQLiteOpenHelper.Configuration.builder(configuration.context)
                    .name(configuration.name)
                    .callback(wrappedCallback)
                    .noBackupDirectory(configuration.useNoBackupDirectory)
                    .allowDataLossOnRecovery(configuration.allowDataLossOnRecovery)
                    .build()

                return RecoveringSupportSQLiteOpenHelper(
                    context = configuration.context,
                    dbFile = dbFile,
                    useNoBackupDirectory = configuration.useNoBackupDirectory,
                    delegate = delegate.create(wrappedConfig)
                )
            }
        }

        internal class RecoveringSupportSQLiteOpenHelper(
            private val context: Context,
            private val dbFile: File?,
            private val useNoBackupDirectory: Boolean,
            private val delegate: SupportSQLiteOpenHelper
        ) : SupportSQLiteOpenHelper by delegate {

            private val recoveryLock = Any()

            @Volatile
            private var recoveryGeneration = 0

            override val writableDatabase: SupportSQLiteDatabase
                get() = openWithRecovery { delegate.writableDatabase }

            override val readableDatabase: SupportSQLiteDatabase
                get() = openWithRecovery { delegate.readableDatabase }

            private fun openWithRecovery(open: () -> SupportSQLiteDatabase): SupportSQLiteDatabase {
                val generationBefore = recoveryGeneration
                return try {
                    open()
                } catch (t: Throwable) {
                    val isCorrupt = dbFile != null && isCorruptionException(t)
                    val isClosedRace = dbFile != null &&
                        isClosedDatabaseException(t) &&
                        recoveryGeneration != generationBefore
                    if (!isCorrupt && !isClosedRace) {
                        throw t
                    }
                    synchronized(recoveryLock) {
                        if (isCorrupt && recoveryGeneration == generationBefore) {
                            recoveryGeneration++
                            Log.w(
                                TAG,
                                "SQLite corruption detected while opening ${dbFile!!.name}; backing up DB and retrying once",
                                t
                            )
                            try {
                                delegate.close()
                            } catch (closeError: Exception) {
                                Log.w(TAG, "Error closing corrupt SQLite helper for ${dbFile.name}", closeError)
                            }
                            deleteDatabaseFiles(context, dbFile, useNoBackupDirectory)
                        }
                        try {
                            open()
                        } catch (retryError: IllegalStateException) {
                            if (!isClosedDatabaseException(retryError)) {
                                throw retryError
                            }
                            Log.w(
                                TAG,
                                "Closed-DB race detected during recovery retry for ${dbFile!!.name}; retrying once more",
                                retryError
                            )
                            open()
                        }
                    }
                }
            }
        }
    }
}
