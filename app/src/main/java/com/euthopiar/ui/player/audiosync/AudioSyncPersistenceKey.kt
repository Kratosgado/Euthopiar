package com.euthopiar.ui.player.audiosync

private val VIDEO_EXTENSIONS = setOf("mkv", "mp4", "m4v", "avi", "mov", "webm", "ts")

/** Shorter names ("video.mp4", "index.mkv") do not tell one release from another. */
private const val MIN_RELEASE_NAME_LENGTH = 16

/**
 * The key a finished audio sync is remembered under. Stream links often carry expiring tokens, so
 * the release is identified by its file name, or else by its server and size. Without either, the
 * link itself is the only safe choice: a wrong match would apply another release's timing.
 */
internal fun audioSyncPersistenceKey(
    mediaId: String?,
    season: Int?,
    episode: Int?,
    streamUrl: String,
    serverName: String?,
    size: String?,
): String {
    val id = mediaId?.trim().orEmpty()
    if (id.isEmpty()) return streamUrl
    val fileName = streamUrl.substringBefore('?').substringBefore('#').substringAfterLast('/')
    val release = when {
        fileName.length >= MIN_RELEASE_NAME_LENGTH &&
            fileName.substringAfterLast('.', "").lowercase() in VIDEO_EXTENSIONS -> fileName
        !size.isNullOrBlank() && !serverName.isNullOrBlank() -> "$serverName|$size"
        else -> return streamUrl
    }
    return "$id|${season ?: ""}|${episode ?: ""}|$release"
}
