package uk.heatherherbert.outofshot.media

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import uk.heatherherbert.outofshot.util.AppLogger

/** Extracts an audio track locally from any video URI into an `.m4a` file. */
@Singleton
class AudioExtractor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ioDispatcher: CoroutineDispatcher,
) {
    /** Extracts audio from [videoUri] and returns the local `.m4a` file and duration, or `null`. */
    suspend fun extractFromVideo(videoUri: Uri): RecordedVoiceOver? = withContext(ioDispatcher) {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        val dir = File(context.filesDir, "extracted_audio").apply { mkdirs() }
        val outFile = File(dir, "audio_${System.currentTimeMillis()}.m4a")
        try {
            extractor.setDataSource(context, videoUri, null)
            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = format
                    break
                }
            }
            if (audioTrackIndex == -1 || audioFormat == null) {
                return@withContext null
            }

            extractor.selectTrack(audioTrackIndex)
            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxerTrack = muxer.addTrack(audioFormat)
            muxer.start()

            val buffer = ByteBuffer.allocate(BUFFER_SIZE_BYTES)
            val info = MediaCodec.BufferInfo()
            var maxPtsUs = 0L

            while (true) {
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) {
                    break
                }
                info.offset = 0
                info.size = sampleSize
                info.presentationTimeUs = extractor.sampleTime
                info.flags = if (extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) {
                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else {
                    0
                }
                maxPtsUs = maxOf(maxPtsUs, info.presentationTimeUs)
                muxer.writeSampleData(muxerTrack, buffer, info)
                extractor.advance()
            }

            muxer.stop()
            val durationMs = (maxPtsUs / 1_000L).coerceAtLeast(1_000L)
            RecordedVoiceOver(filePath = outFile.absolutePath, durationMs = durationMs)
        } catch (e: IOException) {
            AppLogger.e("Failed to extract audio from video.", e)
            outFile.delete()
            null
        } catch (e: IllegalArgumentException) {
            AppLogger.e("Unsupported audio format during extraction.", e)
            outFile.delete()
            null
        } finally {
            runCatching { muxer?.release() }
            extractor.release()
        }
    }

    private companion object {
        const val BUFFER_SIZE_BYTES = 256 * 1024
    }
}
