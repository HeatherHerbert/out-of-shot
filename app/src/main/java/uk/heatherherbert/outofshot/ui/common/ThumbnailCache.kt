package uk.heatherherbert.outofshot.ui.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uk.heatherherbert.outofshot.domain.model.MediaKind
import uk.heatherherbert.outofshot.util.AppLogger

private const val MAX_CACHE_ENTRIES = 120
private const val THUMB_SIZE_PX = 280

/** In-memory LRU cache for locally decoded video and photo thumbnails. */
object ThumbnailCache {
    private val cache = LruCache<String, ImageBitmap>(MAX_CACHE_ENTRIES)

    /** Returns a cached thumbnail for [uriString], or decodes one off the main thread. */
    suspend fun load(context: Context, uriString: String, kind: MediaKind): ImageBitmap? {
        if (uriString.isBlank() || kind == MediaKind.BLANK) {
            return null
        }
        cache.get(uriString)?.let { return it }

        val decoded = withContext(Dispatchers.IO) {
            decodeThumbnail(context, uriString, kind)
        }?.asImageBitmap()

        if (decoded != null) {
            cache.put(uriString, decoded)
        }
        return decoded
    }

    private fun decodeThumbnail(context: Context, uriString: String, kind: MediaKind): Bitmap? {
        val uri = uriString.toUri()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val modern = runCatching {
                context.contentResolver.loadThumbnail(
                    uri,
                    Size(THUMB_SIZE_PX, THUMB_SIZE_PX),
                    null,
                )
            }.getOrNull()
            if (modern != null) {
                return modern
            }
        }
        return when (kind) {
            MediaKind.VIDEO -> decodeVideoFrame(context, uri)
            MediaKind.IMAGE -> decodeImageSampled(context, uri)
            MediaKind.BLANK -> null
        }
    }

    private fun decodeVideoFrame(context: Context, uri: android.net.Uri): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } catch (e: RuntimeException) {
            AppLogger.w("Could not decode video thumbnail frame.", e)
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun decodeImageSampled(context: Context, uri: android.net.Uri): Bitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        val sample = (maxDim / THUMB_SIZE_PX).coerceAtLeast(1)
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        }
    } catch (e: Exception) {
        AppLogger.w("Could not decode image thumbnail.", e)
        null
    }
}

/** Remembers and asynchronously loads a local thumbnail [ImageBitmap] for [uriString]. */
@Composable
fun rememberMediaThumbnail(uriString: String?, kind: MediaKind): ImageBitmap? {
    val context = LocalContext.current
    var bitmap by remember(uriString) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(uriString, kind) {
        if (!uriString.isNullOrBlank()) {
            bitmap = ThumbnailCache.load(context, uriString, kind)
        } else {
            bitmap = null
        }
    }
    return bitmap
}
