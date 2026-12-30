package uk.heatherherbert.outofshot.domain.serialization

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uk.heatherherbert.outofshot.domain.model.CURRENT_SCHEMA_VERSION
import uk.heatherherbert.outofshot.domain.model.CaptionTemplate
import uk.heatherherbert.outofshot.domain.model.ExportConfig
import uk.heatherherbert.outofshot.domain.model.ExportFrameRate
import uk.heatherherbert.outofshot.domain.model.ExportResolution
import uk.heatherherbert.outofshot.domain.model.MediaKind
import uk.heatherherbert.outofshot.domain.model.OverlayItem
import uk.heatherherbert.outofshot.domain.model.ProjectState
import uk.heatherherbert.outofshot.domain.model.VideoClip
import uk.heatherherbert.outofshot.util.StorageEstimator
import uk.heatherherbert.outofshot.util.TimecodeFormatter

class ProjectSerializerAndUtilsTest {
    @Test
    fun encodeDecode_roundTripsProjectWithOverlays() {
        val original = ProjectState(
            id = "draft-42",
            title = "Friday Reel",
            createdAtMs = 100L,
            updatedAtMs = 200L,
            videoClips = listOf(
                VideoClip(
                    id = "v1",
                    uriString = "content://media/1",
                    displayName = "intro.mp4",
                    kind = MediaKind.VIDEO,
                    sourceDurationMs = 8_000L,
                ),
            ),
            overlays = listOf(
                OverlayItem.Caption(
                    id = "cap1",
                    text = "No watermarks here!",
                    template = CaptionTemplate.TRANS_BLUE_PILL,
                    startMs = 0L,
                    durationMs = 2_000L,
                ),
            ),
        )
        val encoded = ProjectSerializer.encode(original)
        val decoded = ProjectSerializer.decode(encoded)
        assertTrue(decoded is ProjectDecodeResult.Success)
        val state = (decoded as ProjectDecodeResult.Success).state
        assertEquals(CURRENT_SCHEMA_VERSION, state.schemaVersion)
        assertEquals(original, state)
    }

    @Test
    fun decode_rejectsNewerSchemaVersion() {
        val futureJson = """{"schemaVersion":99,"id":"x","title":"Future"}"""
        val decoded = ProjectSerializer.decode(futureJson)
        assertTrue(decoded is ProjectDecodeResult.Failure)
    }

    @Test
    fun timecodeFormatter_formatsTenthsAndShort() {
        assertEquals("0:06.0", TimecodeFormatter.formatWithTenths(6_000L))
        assertEquals("1:05.3", TimecodeFormatter.formatWithTenths(65_340L))
        assertEquals("01:05", TimecodeFormatter.formatShort(65_340L))
        assertEquals("0:00.0", TimecodeFormatter.formatWithTenths(-100L))
    }

    @Test
    fun storageEstimator_scalesWithResolutionAndDuration() {
        val hd = StorageEstimator.estimateBytes(
            durationMs = 10_000L,
            config = ExportConfig(ExportResolution.HD_720P, ExportFrameRate.FPS_30),
        )
        val uhd = StorageEstimator.estimateBytes(
            durationMs = 10_000L,
            config = ExportConfig(ExportResolution.UHD_4K, ExportFrameRate.FPS_60),
        )
        assertTrue(uhd > hd)
        assertEquals("0 KB", StorageEstimator.formatSize(0L))
    }
}
