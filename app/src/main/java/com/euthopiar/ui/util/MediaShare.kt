package com.euthopiar.ui.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

private const val TAG = "MediaShare"
private const val SHARE_DIR = "shared"
private const val POSTER_LOAD_TIMEOUT_MS = 5_000L

/**
 * Builds the share text for a title: name, synopsis and trailer link, whichever are available.
 */
fun buildMediaShareText(title: String, year: Int?, synopsis: String?, trailerUrl: String?): String {
    val yearSuffix = if (year != null && year != 0) " ($year)" else ""
    return buildString {
        append(title).append(yearSuffix)
        if (!synopsis.isNullOrBlank()) {
            append("\n\n").append(synopsis.trim())
        }
        if (!trailerUrl.isNullOrBlank()) {
            append("\n\nTrailer: ").append(trailerUrl)
        }
    }
}

/**
 * Opens the system share sheet for a title: poster attached, synopsis and trailer link in the text.
 */
suspend fun shareMedia(
    context: Context,
    title: String,
    year: Int?,
    synopsis: String?,
    posterUrl: String?,
    trailerUrl: String?,
) = shareWithImage(
    context = context,
    title = title,
    text = buildMediaShareText(title, year, synopsis, trailerUrl),
    imageUrl = posterUrl,
)

/**
 * Shares [text] with the image at [imageUrl] attached when it can be loaded (Coil cache first,
 * then network, bounded by [POSTER_LOAD_TIMEOUT_MS]). Falls back to text only.
 */
private suspend fun shareWithImage(
    context: Context,
    title: String,
    text: String,
    imageUrl: String?,
) {
    val imageUri = imageUrl?.takeIf { it.isNotBlank() }?.let { url ->
        withTimeoutOrNull(POSTER_LOAD_TIMEOUT_MS) { cacheImageForSharing(context, url) }
    }

    val intent = Intent(Intent.ACTION_SEND).apply {
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, text)
        if (imageUri != null) {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, imageUri)
            // ClipData lets the chooser show a preview and carries the read grant.
            clipData = ClipData.newUri(context.contentResolver, title, imageUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } else {
            type = "text/plain"
        }
    }
    context.startActivity(Intent.createChooser(intent, "Share $title"))
}

private suspend fun cacheImageForSharing(context: Context, url: String): Uri? {
    return try {
        val request = ImageRequest.Builder(context)
            .data(url)
            .allowHardware(false)
            .build()
        val result = context.imageLoader.execute(request) as? SuccessResult ?: return null
        val bitmap = result.image.toBitmap()

        withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, SHARE_DIR).apply { mkdirs() }
            // Keep only the latest shared image so the folder doesn't grow.
            dir.listFiles()?.forEach { it.delete() }
            val file = File(dir, "share_${url.hashCode().toUInt()}.jpg")
            file.outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        Log.w(TAG, "Could not attach image, sharing text only", e)
        null
    }
}
