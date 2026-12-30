package uk.heatherherbert.outofshot.media

import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import uk.heatherherbert.outofshot.domain.model.MediaKind
import uk.heatherherbert.outofshot.domain.model.ProjectState
import uk.heatherherbert.outofshot.util.AppLogger

/** Single timed caption segment produced locally on device. */
data class CaptionSegment(val text: String, val startMs: Long, val durationMs: Long)

/** Result of an on-device auto-captioning pass. */
sealed interface AutoCaptionResult {
    data class Success(val segments: List<CaptionSegment>) : AutoCaptionResult

    data class Unavailable(val reason: String) : AutoCaptionResult
}

/** Pure helper that splits recognized transcript text into natural timed caption chunks. */
object CaptionSegmenter {
    private const val MAX_WORDS_PER_CAPTION = 7
    private const val MIN_CAPTION_DURATION_MS = 1_200L

    /** Splits [transcript] evenly across [windowStartMs]..`windowStartMs + windowDurationMs`. */
    fun splitIntoSegments(
        transcript: String,
        windowStartMs: Long,
        windowDurationMs: Long,
    ): List<CaptionSegment> {
        val words = transcript.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty() || windowDurationMs <= 0L) {
            return emptyList()
        }
        val chunks = words.chunked(MAX_WORDS_PER_CAPTION).map { it.joinToString(" ") }
        val perChunkMs = (windowDurationMs / chunks.size).coerceAtLeast(MIN_CAPTION_DURATION_MS)
        var cursor = windowStartMs
        return chunks.mapIndexed { index, text ->
            val remaining = (windowStartMs + windowDurationMs - cursor)
                .coerceAtLeast(MIN_CAPTION_DURATION_MS)
            val duration = if (index ==
                chunks.lastIndex
            ) {
                remaining
            } else {
                minOf(perChunkMs, remaining)
            }
            val segment = CaptionSegment(
                text = text,
                startMs = cursor,
                durationMs = duration,
            )
            cursor += duration
            segment
        }
    }
}

/**
 * Strictly on-device speech-to-text caption generator.
 *
 * Uses Android 13+'s [SpeechRecognizer.createOnDeviceSpeechRecognizer] fed directly from a local
 * PCM audio pipe extracted from the project's clips. Never transmits audio over the network.
 */
@Singleton
class OnDeviceCaptionGenerator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ioDispatcher: CoroutineDispatcher,
) {
    /** Transcribes audio from the project's video clips locally into timed [CaptionSegment]s. */
    suspend fun generateForProject(
        project: ProjectState,
        languageTag: String? = null,
    ): AutoCaptionResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return AutoCaptionResult.Unavailable(
                "On-device audio-file transcription requires Android 13 or newer. " +
                    "You can still add captions manually below.",
            )
        }
        if (!SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
            return AutoCaptionResult.Unavailable(
                "On-device speech recognition is not installed on this phone yet. " +
                    "Enable an offline speech language pack in Android Settings, or add captions manually.",
            )
        }
        val firstVideo = project.videoClips.firstOrNull {
            it.kind == MediaKind.VIDEO && !it.isMissing
        } ?: return AutoCaptionResult.Unavailable(
            "Add a video clip with audio before running Auto Captions.",
        )

        val clipDurationMs = firstVideo.effectiveDurationMs
        val decodedPcm = withContext(ioDispatcher) {
            decodeAudioToPcm(
                firstVideo.uriString.toUri(),
                firstVideo.trimStartMs,
                firstVideo.trimEndMs,
            )
        } ?: return AutoCaptionResult.Unavailable(
            "No audio track could be decoded from this video clip.",
        )

        val recognizedChunks = recognizePcmOnDevice(
            pcmBytes = decodedPcm.pcmBytes,
            sampleRateHz = decodedPcm.sampleRateHz,
            channelCount = decodedPcm.channelCount,
            languageTag = languageTag,
        )

        return if (recognizedChunks.isEmpty()) {
            AutoCaptionResult.Unavailable(
                "No speech was detected in the clip audio on-device. " +
                    "Check that an offline speech pack is downloaded in Android Settings, or add captions manually.",
            )
        } else {
            val fullTranscript = recognizedChunks.joinToString(" ")
            val segments = CaptionSegmenter.splitIntoSegments(
                transcript = fullTranscript,
                windowStartMs = 0L,
                windowDurationMs = clipDurationMs,
            )
            AutoCaptionResult.Success(segments)
        }
    }

    private data class DecodedPcm(
        val pcmBytes: ByteArray,
        val sampleRateHz: Int,
        val channelCount: Int,
    )

    private fun decodeAudioToPcm(uri: Uri, trimStartMs: Long, trimEndMs: Long): DecodedPcm? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        val output = java.io.ByteArrayOutputStream()
        return try {
            extractor.setDataSource(context, uri, null)
            var audioTrack = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val trackFormat = extractor.getTrackFormat(i)
                val mime = trackFormat.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrack = i
                    format = trackFormat
                    break
                }
            }
            if (audioTrack == -1 || format == null) {
                return null
            }

            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            val sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else {
                16_000
            }
            val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 2)
            } else {
                1
            }

            extractor.selectTrack(audioTrack)
            if (trimStartMs > 0L) {
                extractor.seekTo(trimStartMs * 1_000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            }

            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(format, null, null, 0)
                start()
            }

            val bufferInfo = MediaCodec.BufferInfo()
            val endUs = trimEndMs * 1_000L
            var inputDone = false
            var outputDone = false

            while (!outputDone && output.size() < MAX_PCM_BYTES) {
                if (!inputDone) {
                    val inputIndex = codec.dequeueInputBuffer(CODEC_TIMEOUT_US)
                    if (inputIndex >= 0) {
                        val inputBuffer = codec.getInputBuffer(inputIndex)
                        if (inputBuffer != null) {
                            val sampleSize = extractor.readSampleData(inputBuffer, 0)
                            val sampleTimeUs = extractor.sampleTime
                            if (sampleSize < 0 || (endUs > 0L && sampleTimeUs > endUs)) {
                                codec.queueInputBuffer(
                                    inputIndex,
                                    0,
                                    0,
                                    0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                                )
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(inputIndex, 0, sampleSize, sampleTimeUs, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outputIndex = codec.dequeueOutputBuffer(bufferInfo, CODEC_TIMEOUT_US)
                if (outputIndex >= 0) {
                    val outBuffer = codec.getOutputBuffer(outputIndex)
                    if (outBuffer != null && bufferInfo.size > 0) {
                        val chunk = ByteArray(bufferInfo.size)
                        outBuffer.position(bufferInfo.offset)
                        outBuffer.get(chunk)
                        output.write(chunk)
                    }
                    codec.releaseOutputBuffer(outputIndex, false)
                    if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                        outputDone = true
                    }
                }
            }

            if (output.size() == 0) {
                null
            } else {
                DecodedPcm(
                    pcmBytes = output.toByteArray(),
                    sampleRateHz = sampleRate,
                    channelCount = channels,
                )
            }
        } catch (e: IOException) {
            AppLogger.e("Failed to decode clip audio for captions.", e)
            null
        } catch (e: IllegalStateException) {
            AppLogger.e("Codec error decoding clip audio for captions.", e)
            null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            extractor.release()
        }
    }

    @Suppress("NewApi")
    private suspend fun recognizePcmOnDevice(
        pcmBytes: ByteArray,
        sampleRateHz: Int,
        channelCount: Int,
        languageTag: String? = null,
    ): List<String> = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { cont ->
            val pipe = try {
                ParcelFileDescriptor.createPipe()
            } catch (e: IOException) {
                AppLogger.e("Unable to create audio pipe for on-device captions.", e)
                cont.resume(emptyList()) {}
                return@suspendCancellableCoroutine
            }

            val readFd = pipe[0]
            val writeFd = pipe[1]
            val collected = mutableListOf<String>()
            val recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            var finished = false

            fun finishOnce() {
                if (!finished) {
                    finished = true
                    runCatching { recognizer.destroy() }
                    runCatching { readFd.close() }
                    runCatching { writeFd.close() }
                    if (cont.isActive) {
                        cont.resume(collected.toList()) {}
                    }
                }
            }

            recognizer.setRecognitionListener(
                object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) = Unit
                    override fun onBeginningOfSpeech() = Unit
                    override fun onRmsChanged(rmsdB: Float) = Unit
                    override fun onBufferReceived(buffer: ByteArray?) = Unit
                    override fun onEndOfSpeech() = Unit
                    override fun onPartialResults(partialResults: Bundle?) = Unit
                    override fun onEvent(eventType: Int, params: Bundle?) = Unit

                    override fun onSegmentResults(segmentResults: Bundle) {
                        val matches = segmentResults.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION,
                        )
                        matches?.firstOrNull()?.takeIf { it.isNotBlank() }?.let {
                            collected.add(it)
                        }
                    }

                    override fun onEndOfSegmentedSession() {
                        finishOnce()
                    }

                    override fun onResults(results: Bundle?) {
                        val matches = results?.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION,
                        )
                        matches?.firstOrNull()?.takeIf { it.isNotBlank() }?.let {
                            collected.add(it)
                        }
                        finishOnce()
                    }

                    override fun onError(error: Int) {
                        AppLogger.w("On-device speech recognizer finished with code $error.")
                        finishOnce()
                    }
                },
            )

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                )
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE,
                    languageTag?.takeIf { it.isNotBlank() } ?: Locale.getDefault().toLanguageTag(),
                )
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, readFd)
                putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, channelCount)
                putExtra(
                    RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING,
                    AudioFormat.ENCODING_PCM_16BIT,
                )
                putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, sampleRateHz)
                putExtra(
                    RecognizerIntent.EXTRA_SEGMENTED_SESSION,
                    RecognizerIntent.EXTRA_AUDIO_SOURCE,
                )
            }

            recognizer.startListening(intent)

            // Stream local PCM audio into the write end of the pipe off the main thread.
            kotlinx.coroutines.CoroutineScope(ioDispatcher).launch {
                try {
                    ParcelFileDescriptor.AutoCloseOutputStream(writeFd).use { out ->
                        var offset = 0
                        while (offset < pcmBytes.size && !finished) {
                            val len = minOf(PIPE_CHUNK_BYTES, pcmBytes.size - offset)
                            out.write(pcmBytes, offset, len)
                            offset += len
                        }
                        out.flush()
                    }
                } catch (e: IOException) {
                    AppLogger.w("Audio pipe closed while streaming PCM.", e)
                }
            }

            cont.invokeOnCancellation {
                finishOnce()
            }
        }
    }

    private companion object {
        const val CODEC_TIMEOUT_US = 10_000L
        const val PIPE_CHUNK_BYTES = 4_096
        const val MAX_PCM_BYTES = 16 * 1024 * 1024
    }
}
