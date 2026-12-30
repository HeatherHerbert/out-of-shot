package uk.heatherherbert.outofshot.media

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/** Bundled offline sound effect definition synthesized locally with zero network calls. */
data class BundledSfx(
    val id: String,
    val title: String,
    val durationMs: Long,
    val startFreqHz: Double,
    val endFreqHz: Double,
)

/** Synthesizes and caches clean local `.wav` sound effects for the Audio → Effects tab. */
@Singleton
class OfflineSfxLibrary @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ioDispatcher: CoroutineDispatcher,
) {
    /** Catalogue of offline sound effects bundled directly in Out of Shot. */
    val presets: List<BundledSfx> = listOf(
        BundledSfx("pop", "Pop", 240L, 620.0, 220.0),
        BundledSfx("ding", "Ding", 550L, 1_180.0, 1_180.0),
        BundledSfx("chime", "Sparkle Chime", 700L, 880.0, 1_560.0),
        BundledSfx("whoosh", "Whoosh", 480L, 180.0, 740.0),
        BundledSfx("drop", "Drop", 420L, 520.0, 110.0),
        BundledSfx("ping", "Ping", 350L, 1_420.0, 1_200.0),
    )

    /** Ensures the local WAV file for [sfx] exists in app storage and returns its file URI. */
    suspend fun ensureUri(sfx: BundledSfx): Uri = withContext(ioDispatcher) {
        val dir = File(context.filesDir, "sfx").apply { mkdirs() }
        val wavFile = File(dir, "${sfx.id}.wav")
        if (!wavFile.exists() || wavFile.length() == 0L) {
            writeSineSweepWav(wavFile, sfx)
        }
        Uri.fromFile(wavFile)
    }

    private fun writeSineSweepWav(
        target: File,
        sfx: BundledSfx,
    ) {
        val sampleRate = 44_100
        val sampleCount = ((sampleRate * sfx.durationMs) / 1_000L).toInt().coerceAtLeast(1_000)
        val dataBytes = sampleCount * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + dataBytes)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1)
            putShort(1)
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray())
            putInt(dataBytes)
        }.array()

        val pcm = ByteBuffer.allocate(dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        var phase = 0.0
        for (i in 0 until sampleCount) {
            val t = i.toDouble() / sampleCount.toDouble()
            val freq = sfx.startFreqHz + (sfx.endFreqHz - sfx.startFreqHz) * t
            val envelope = sin(PI * t)
            phase += 2.0 * PI * freq / sampleRate
            val sample = (sin(phase) * envelope * 0.65 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
            pcm.putShort(sample)
        }

        FileOutputStream(target).use { out ->
            out.write(header)
            out.write(pcm.array())
        }
    }
}
