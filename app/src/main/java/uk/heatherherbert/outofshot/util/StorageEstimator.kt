package uk.heatherherbert.outofshot.util

import java.util.Locale
import uk.heatherherbert.outofshot.domain.model.ExportConfig
import uk.heatherherbert.outofshot.domain.model.ExportResolution

private const val BYTES_PER_MEGABYTE = 1_048_576.0
private const val BYTES_PER_KILOBYTE = 1_024.0
private const val BITS_PER_BYTE = 8.0
private const val MILLIS_PER_SECOND = 1_000.0
private const val BASE_FPS = 30.0
private const val AUDIO_BITRATE_BPS = 192_000.0

/** Estimates MP4 export file sizes for the export settings sheet and free-space checks. */
object StorageEstimator {
    /**
     * Estimates the output file size in bytes for [durationMs] encoded with [config].
     *
     * Returns `0` when [durationMs] is non-positive.
     */
    fun estimateBytes(
        durationMs: Long,
        config: ExportConfig,
    ): Long {
        if (durationMs <= 0L) {
            return 0L
        }
        val baseVideoBitrateBps = when (config.resolution) {
            ExportResolution.HD_720P -> 5_000_000.0
            ExportResolution.FHD_1080P -> 12_000_000.0
            ExportResolution.QHD_2K -> 22_000_000.0
            ExportResolution.UHD_4K -> 40_000_000.0
        }
        val fpsMultiplier = (config.frameRate.fps / BASE_FPS).coerceIn(0.8, 1.8)
        val totalBps = (baseVideoBitrateBps * fpsMultiplier) + AUDIO_BITRATE_BPS
        val seconds = durationMs / MILLIS_PER_SECOND
        return ((totalBps * seconds) / BITS_PER_BYTE).toLong()
    }

    /** Formats a byte count into a compact label such as `39.2 MB`. */
    fun formatSize(bytes: Long): String {
        val safeBytes = bytes.coerceAtLeast(0L).toDouble()
        return if (safeBytes >= BYTES_PER_MEGABYTE) {
            String.format(Locale.UK, "%.1f MB", safeBytes / BYTES_PER_MEGABYTE)
        } else {
            String.format(Locale.UK, "%.0f KB", safeBytes / BYTES_PER_KILOBYTE)
        }
    }
}
