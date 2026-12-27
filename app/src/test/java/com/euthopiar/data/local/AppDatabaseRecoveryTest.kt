package com.euthopiar.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabaseCorruptException
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.lang.reflect.Proxy
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppDatabaseRecoveryTest {

    @Test
    fun deleteDatabaseFiles_renamesCorruptDbToBakAndCleansSidecars() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_corrupt_backup_db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        val walFile = File("${dbFile.path}-wal")
        val shmFile = File("${dbFile.path}-shm")
        val journalFile = File("${dbFile.path}-journal")
        val backupFile = File("${dbFile.path}.corrupt.bak")

        val corruptBytes = "NOT_A_REAL_SQLITE_DB_HEADER".toByteArray()
        try {
            dbFile.writeBytes(corruptBytes)
            walFile.writeBytes(byteArrayOf(1, 2, 3))
            shmFile.writeBytes(byteArrayOf(4, 5, 6))
            journalFile.writeBytes(byteArrayOf(7, 8, 9))

            AppDatabase.deleteDatabaseFiles(context, dbFile, useNoBackupDirectory = false)

            assertFalse("Original corrupt DB should be removed/renamed", dbFile.exists())
            assertFalse("WAL sidecar should be removed", walFile.exists())
            assertFalse("SHM sidecar should be removed", shmFile.exists())
            assertFalse("Journal sidecar should be removed", journalFile.exists())
            assertTrue("Backup .corrupt.bak should be preserved", backupFile.exists())
            assertArrayEquals(corruptBytes, backupFile.readBytes())
        } finally {
            dbFile.delete()
            walFile.delete()
            shmFile.delete()
            journalFile.delete()
            backupFile.delete()
        }
    }

    @Test
    fun recoveringOpenHelper_backsUpCorruptDbAndSurvivesConcurrentClosedDbRace() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbDir = File(context.noBackupFilesDir, "test_recovery_race").apply { mkdirs() }
        val dbFile = File(dbDir, "race.db")
        val backupFile = File("${dbFile.path}.corrupt.bak")
        val corruptBytes = "CORRUPT_PAYLOAD_12345".toByteArray()
        dbFile.writeBytes(corruptBytes)

        val healthyDb = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, _ ->
            when (method.name) {
                "isOpen" -> true
                "toString" -> "HealthyDb"
                else -> null
            }
        } as SupportSQLiteDatabase

        val threadBEnteredOpen = CountDownLatch(1)
        val delegateClosed = CountDownLatch(1)
        val closeCount = AtomicInteger(0)
        val openCalls = AtomicInteger(0)
        val threadBName = "db-thread-b"

        val fakeDelegate = object : SupportSQLiteOpenHelper {
            override val databaseName: String = dbFile.name
            override fun setWriteAheadLoggingEnabled(enabled: Boolean) {}
            override val writableDatabase: SupportSQLiteDatabase
                get() {
                    val callIdx = openCalls.incrementAndGet()
                    if (Thread.currentThread().name == threadBName && callIdx <= 2) {
                        threadBEnteredOpen.countDown()
                        assertTrue("Timed out waiting for Thread A to close delegate", delegateClosed.await(5, TimeUnit.SECONDS))
                        throw IllegalStateException("SQLiteDatabase is closed")
                    }
                    if (closeCount.get() == 0) {
                        // Thread A waits until Thread B is inside open(), then triggers corruption recovery
                        assertTrue("Timed out waiting for Thread B to enter open()", threadBEnteredOpen.await(5, TimeUnit.SECONDS))
                        throw SQLiteDatabaseCorruptException("database disk image is malformed")
                    }
                    return healthyDb
                }
            override val readableDatabase: SupportSQLiteDatabase
                get() = writableDatabase
            override fun close() {
                closeCount.incrementAndGet()
                delegateClosed.countDown()
            }
        }

        val helper = AppDatabase.Companion.RecoveringSupportSQLiteOpenHelper(
            context = context,
            dbFile = dbFile,
            useNoBackupDirectory = true,
            delegate = fakeDelegate
        )

        val resultA = AtomicReference<SupportSQLiteDatabase?>()
        val resultB = AtomicReference<SupportSQLiteDatabase?>()
        val errorA = AtomicReference<Throwable?>()
        val errorB = AtomicReference<Throwable?>()

        try {
            val tB = thread(name = threadBName) {
                try {
                    resultB.set(helper.writableDatabase)
                } catch (t: Throwable) {
                    errorB.set(t)
                }
            }
            val tA = thread(name = "db-thread-a") {
                try {
                    resultA.set(helper.writableDatabase)
                } catch (t: Throwable) {
                    errorA.set(t)
                }
            }
            tA.join(5_000)
            tB.join(5_000)

            assertEquals(null, errorA.get())
            assertEquals(null, errorB.get())
            assertSame(healthyDb, resultA.get())
            assertSame(healthyDb, resultB.get())
            assertEquals(1, closeCount.get())
            assertTrue("Corrupt DB must be renamed to .corrupt.bak", backupFile.exists())
            assertArrayEquals(corruptBytes, backupFile.readBytes())
            assertFalse(dbFile.exists())
        } finally {
            dbDir.deleteRecursively()
        }
    }
}
