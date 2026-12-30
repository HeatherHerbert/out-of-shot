package uk.heatherherbert.outofshot.media

import android.content.Context
import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.Environment
import android.os.StatFs
import uk.heatherherbert.outofshot.domain.model.ExportFrameRate
import uk.heatherherbert.outofshot.domain.model.ExportResolution

/** Queries hardware/software encoder support and free disk space before export. */
object DeviceEncoderCapabilities {
    /** Returns the [ExportResolution] options supported by an AVC encoder on this device. */
    fun supportedResolutions(): List<ExportResolution> {
        val codecList = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        val supported = ExportResolution.entries.filter { res ->
            val width = res.shortSidePx
            val height = (width * 16) / 9
            codecList.codecInfos.any { info ->
                if (!info.isEncoder) {
                    return@any false
                }
                if (info.supportedTypes.none { it.equals(MediaFormat.MIMETYPE_VIDEO_AVC, true) }) {
                    return@any false
                }
                val caps = runCatching {
                    info.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC)
                }.getOrNull() ?: return@any false
                val videoCaps = caps.videoCapabilities ?: return@any false
                videoCaps.isSizeSupported(width, height) || videoCaps.isSizeSupported(height, width)
            }
        }
        return supported.ifEmpty {
            listOf(ExportResolution.HD_720P, ExportResolution.FHD_1080P)
        }
    }

    /** Returns available frame rate options (all supported via Media3 frame sampling). */
    fun supportedFrameRates(): List<ExportFrameRate> = ExportFrameRate.entries

    /** Returns available bytes on the device's primary shared/movie storage volume. */
    fun availableStorageBytes(context: Context): Long {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
        val statFs = StatFs(dir.absolutePath)
        return statFs.availableBytes
    }
}
