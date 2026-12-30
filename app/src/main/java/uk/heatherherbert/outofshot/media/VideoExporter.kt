package uk.heatherherbert.outofshot.media

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileInputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import uk.heatherherbert.outofshot.domain.editor.TimelineOperations
import uk.heatherherbert.outofshot.domain.model.ProjectState
import uk.heatherherbert.outofshot.util.AppLogger
import uk.heatherherbert.outofshot.util.StorageEstimator

/** Observable state of the active or most recent MP4 export. */
sealed interface ExportUiState {
    data object Idle : ExportUiState

    data class Running(val progressPercent: Int) : ExportUiState

    data class Completed(val outputUriString: String) : ExportUiState

    data class Failed(val message: String) : ExportUiState
}

/**
 * Hardware-accelerated MP4 exporter backed by AndroidX Media3 Transformer.
 *
 * Guarantees zero watermarks and cleans up partial files on cancellation or failure.
 */
@Singleton
@UnstableApi
class VideoExporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ioDispatcher: CoroutineDispatcher,
) {
    private val _state = MutableStateFlow<ExportUiState>(ExportUiState.Idle)

    /** Stream of current export progress and completion status. */
    val state: StateFlow<ExportUiState> = _state.asStateFlow()

    private var activeTransformer: Transformer? = null
    private var activeTempFile: File? = null

    /** Resets state back to [ExportUiState.Idle] after leaving the export screen. */
    fun resetState() {
        _state.value = ExportUiState.Idle
    }

    /** Cancels an in-flight export and deletes its partial temp file. */
    fun cancel() {
        activeTransformer?.cancel()
        activeTransformer = null
        activeTempFile?.let { file ->
            if (file.exists()) {
                file.delete()
            }
        }
        activeTempFile = null
        _state.value = ExportUiState.Idle
    }

    /** Validates storage and starts exporting [project] to a clean MP4 in Movies/OutOfShot. */
    suspend fun export(project: ProjectState) {
        val durationMs = TimelineOperations.totalDurationMs(project)
        val estimatedBytes = StorageEstimator.estimateBytes(durationMs, project.exportConfig)
        val availableBytes = DeviceEncoderCapabilities.availableStorageBytes(context)
        if (estimatedBytes > 0L && availableBytes < estimatedBytes + STORAGE_SAFETY_MARGIN_BYTES) {
            _state.value = ExportUiState.Failed(
                "Not enough free storage for this export. Free up space or lower the resolution.",
            )
            return
        }

        val composition = CompositionBuilder.build(project)
        if (composition == null) {
            _state.value = ExportUiState.Failed(
                "Add at least one available video or photo clip before exporting.",
            )
            return
        }

        val tempFile = File(context.cacheDir, "export_${System.currentTimeMillis()}.mp4")
        activeTempFile = tempFile
        _state.value = ExportUiState.Running(progressPercent = 0)

        ExportForegroundService.start(context, 0)

        withContext(Dispatchers.Main) {
            val transformer = Transformer.Builder(context)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .addListener(
                    object : Transformer.Listener {
                        override fun onCompleted(
                            composition: Composition,
                            exportResult: ExportResult,
                        ) {
                            AppLogger.i("Export completed.")
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException,
                        ) {
                            AppLogger.e("Export failed.", exportException)
                            if (tempFile.exists()) {
                                tempFile.delete()
                            }
                            ExportForegroundService.stop(context)
                            _state.value = ExportUiState.Failed(
                                exportException.localizedMessage
                                    ?: "Export failed while encoding the video.",
                            )
                        }
                    },
                )
                .build()

            activeTransformer = transformer
            transformer.start(composition, tempFile.absolutePath)

            val holder = ProgressHolder()
            while (activeTransformer === transformer) {
                val stateCode = transformer.getProgress(holder)
                if (stateCode == Transformer.PROGRESS_STATE_AVAILABLE) {
                    val percent = holder.progress.coerceIn(0, 99)
                    _state.value = ExportUiState.Running(percent)
                    ExportForegroundService.update(context, percent)
                }
                if (stateCode == Transformer.PROGRESS_STATE_NOT_STARTED) {
                    break
                }
                delay(PROGRESS_POLL_INTERVAL_MS)
            }
        }

        if (_state.value is ExportUiState.Running && tempFile.exists() && tempFile.length() > 0L) {
            val savedUri = saveToGallery(tempFile, project.title)
            tempFile.delete()
            activeTempFile = null
            activeTransformer = null
            ExportForegroundService.stop(context)
            _state.value = if (savedUri != null) {
                ExportUiState.Completed(savedUri.toString())
            } else {
                ExportUiState.Failed("Could not save the exported MP4 to your Gallery.")
            }
        }
    }

    private suspend fun saveToGallery(tempFile: File, projectTitle: String): Uri? =
        withContext(ioDispatcher) {
            val safeTitle = projectTitle
                .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                .ifBlank { "OutOfShot" }
            val fileName = "${safeTitle}_${System.currentTimeMillis()}.mp4"
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Video.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_MOVIES}/OutOfShot",
                    )
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val targetUri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext null

            try {
                resolver.openOutputStream(targetUri)?.use { output ->
                    FileInputStream(tempFile).use { input ->
                        input.copyTo(output)
                    }
                } ?: return@withContext null

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Video.Media.IS_PENDING, 0)
                    resolver.update(targetUri, values, null, null)
                }
                targetUri
            } catch (e: java.io.IOException) {
                AppLogger.e("Failed to copy export into Gallery.", e)
                resolver.delete(targetUri, null, null)
                null
            }
        }

    private companion object {
        const val PROGRESS_POLL_INTERVAL_MS = 200L
        const val STORAGE_SAFETY_MARGIN_BYTES = 25L * 1024L * 1024L
    }
}
