package uk.heatherherbert.outofshot.ui.editor

import org.junit.Assert.assertTrue
import org.junit.Test
import uk.heatherherbert.outofshot.domain.model.EffectCategory
import uk.heatherherbert.outofshot.domain.model.EffectRange
import uk.heatherherbert.outofshot.domain.model.VideoEffectType

class LiveEffectTransformTest {
    @Test
    fun computeLiveEffectTransform_appliesVhsJitterAndTrembleAndZoom() {
        val vhs = EffectRange(
            id = "e1",
            effect = VideoEffectType.VHS,
            category = EffectCategory.GLITCH,
            startMs = 0L,
            durationMs = 2_000L,
            intensity = 0.8f,
        )
        val vhsTransform = computeLiveEffectTransform(listOf(vhs), playheadMs = 30L)
        assertTrue(vhsTransform.translateX != 0f)

        val zoom = EffectRange(
            id = "e2",
            effect = VideoEffectType.ZOOM_IN,
            category = EffectCategory.BASIC,
            startMs = 0L,
            durationMs = 2_000L,
            intensity = 1.0f,
        )
        val zoomTransform = computeLiveEffectTransform(listOf(zoom), playheadMs = 1_000L)
        assertTrue(zoomTransform.scale > 1.1f)
    }
}
