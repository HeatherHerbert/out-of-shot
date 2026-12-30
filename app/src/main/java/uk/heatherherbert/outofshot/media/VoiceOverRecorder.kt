package uk.heatherherbert.outofshot.media

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import uk.heatherherbert.outofshot.util.AppLogger

/** Result of a completed voice-over recording. */
data class RecordedVoiceOver(
    val filePath: String,
    val durationMs: Long,
)

/** Records local AAC voice-over audio straight into app-private storage. */
@Singleton
class VoiceOverRecorder @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMs: Long = 0L

    /** Starts recording microphone audio to an `.m4a` file. Returns `true` on success. */
    fun startRecording(): Boolean {
        val dir = File(context.filesDir, "voiceovers").apply { mkdirs() }
        val file = File(dir, "vo_${System.currentTimeMillis()}.m4a")
        val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        return try {
            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128_000)
                setAudioSamplingRate(44_100)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = mediaRecorder
            outputFile = file
            startedAtMs = System.currentTimeMillis()
            true
        } catch (e: IOException) {
            AppLogger.e("Unable to start voice-over recording.", e)
            mediaRecorder.release()
            false
        } catch (e: IllegalStateException) {
            AppLogger.e("Invalid state starting voice-over recording.", e)
            mediaRecorder.release()
            false
        }
    }

    /** Stops recording and returns the saved file path and duration, or `null` if unavailable. */
    fun stopRecording(): RecordedVoiceOver? {
        val activeRecorder = recorder ?: return null
        val file = outputFile ?: return null
        val durationMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(500L)
        recorder = null
        outputFile = null
        return try {
            activeRecorder.stop()
            activeRecorder.release()
            RecordedVoiceOver(filePath = file.absolutePath, durationMs = durationMs)
        } catch (e: RuntimeException) {
            AppLogger.w("Voice-over stop failed; removing partial file.", e)
            activeRecorder.release()
            file.delete()
            null
        }
    }
}
