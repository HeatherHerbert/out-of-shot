package uk.heatherherbert.outofshot.data.media

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import uk.heatherherbert.outofshot.domain.model.DEFAULT_STILL_DURATION_MS
import uk.heatherherbert.outofshot.domain.model.MediaKind
import uk.heatherherbert.outofshot.util.AppLogger

/** Filter tab options in the in-app Media Picker. */
enum class MediaPickerFilter {
    VIDEO,
    PHOTO,
    ALL,
}

/** Represents a local video or image item discovered via MediaStore. */
data class DeviceMediaItem(
    val id: Long,
    val uriString: String,
    val displayName: String,
    val kind: MediaKind,
    val durationMs: Long,
    val bucketName: String,
    val dateModifiedSeconds: Long,
)

/** Represents a local audio track discovered via MediaStore. */
data class DeviceAudioItem(
    val id: Long,
    val uriString: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
)

/** Queries device videos, images, and audio locally via MediaStore. */
@Singleton
class LocalMediaScanner @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ioDispatcher: CoroutineDispatcher,
) {
    /** Loads local video and/or image items matching [filter]. */
    suspend fun loadVisualMedia(filter: MediaPickerFilter): List<DeviceMediaItem> =
        withContext(ioDispatcher) {
            val items = mutableListOf<DeviceMediaItem>()
            if (filter == MediaPickerFilter.VIDEO || filter == MediaPickerFilter.ALL) {
                items.addAll(queryVideos())
            }
            if (filter == MediaPickerFilter.PHOTO || filter == MediaPickerFilter.ALL) {
                items.addAll(queryImages())
            }
            items.sortedByDescending { it.dateModifiedSeconds }
        }

    /** Loads local audio files available on the device. */
    suspend fun loadAudioMedia(): List<DeviceAudioItem> = withContext(ioDispatcher) {
        val result = mutableListOf<DeviceAudioItem>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.DURATION,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR " +
            "${MediaStore.Audio.Media.DURATION} > 500"
        val sortOrder = "${MediaStore.Audio.Media.DATE_MODIFIED} DESC"
        try {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id,
                    )
                    val title = cursor.getString(titleCol) ?: "Audio"
                    val artist = cursor.getString(artistCol) ?: ""
                    val duration = cursor.getLong(durationCol).coerceAtLeast(1_000L)
                    result.add(
                        DeviceAudioItem(
                            id = id,
                            uriString = uri.toString(),
                            title = title,
                            artist = artist,
                            durationMs = duration,
                        ),
                    )
                }
            }
        } catch (e: SecurityException) {
            AppLogger.w("Audio permission missing during MediaStore scan.", e)
        }
        result
    }

    private fun queryVideos(): List<DeviceMediaItem> {
        val result = mutableListOf<DeviceMediaItem>()
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Video.Media.DATE_MODIFIED,
        )
        val sortOrder = "${MediaStore.Video.Media.DATE_MODIFIED} DESC"
        try {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val bucketCol = cursor.getColumnIndexOrThrow(
                    MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
                )
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        id,
                    )
                    result.add(
                        DeviceMediaItem(
                            id = id,
                            uriString = uri.toString(),
                            displayName = cursor.getString(nameCol) ?: "Video",
                            kind = MediaKind.VIDEO,
                            durationMs = cursor.getLong(durationCol).coerceAtLeast(1_000L),
                            bucketName = cursor.getString(bucketCol) ?: "Recent",
                            dateModifiedSeconds = cursor.getLong(dateCol),
                        ),
                    )
                }
            }
        } catch (e: SecurityException) {
            AppLogger.w("Video permission missing during MediaStore scan.", e)
        }
        return result
    }

    private fun queryImages(): List<DeviceMediaItem> {
        val result = mutableListOf<DeviceMediaItem>()
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Images.Media.DATE_MODIFIED,
        )
        val sortOrder = "${MediaStore.Images.Media.DATE_MODIFIED} DESC"
        try {
            context.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val bucketCol = cursor.getColumnIndexOrThrow(
                    MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
                )
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        id,
                    )
                    result.add(
                        DeviceMediaItem(
                            id = id,
                            uriString = uri.toString(),
                            displayName = cursor.getString(nameCol) ?: "Image",
                            kind = MediaKind.IMAGE,
                            durationMs = DEFAULT_STILL_DURATION_MS,
                            bucketName = cursor.getString(bucketCol) ?: "Recent",
                            dateModifiedSeconds = cursor.getLong(dateCol),
                        ),
                    )
                }
            }
        } catch (e: SecurityException) {
            AppLogger.w("Image permission missing during MediaStore scan.", e)
        }
        return result
    }
}
