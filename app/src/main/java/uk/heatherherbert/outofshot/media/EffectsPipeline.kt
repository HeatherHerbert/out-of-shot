package uk.heatherherbert.outofshot.media

import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.ScaleAndRotateTransformation
import uk.heatherherbert.outofshot.domain.model.ColorAdjustments
import uk.heatherherbert.outofshot.domain.model.FilterConfig
import uk.heatherherbert.outofshot.domain.model.FilterPreset
import uk.heatherherbert.outofshot.domain.model.VideoClip

/**
 * Shared colour, transform, and preset effects builder used by both preview and Media3 export.
 */
@UnstableApi
object EffectsPipeline {
    /** Builds the ordered list of Media3 [Effect]s for [clip], combined with global grading. */
    fun buildClipEffects(
        clip: VideoClip,
        globalFilter: FilterConfig,
        globalAdjustments: ColorAdjustments,
    ): List<Effect> {
        val effects = mutableListOf<Effect>()

        val hasTransform = clip.rotationDegrees != 0 ||
            clip.flipHorizontal ||
            clip.flipVertical ||
            clip.cropZoom != 1.0f
        if (hasTransform) {
            val scaleX = (if (clip.flipHorizontal) -1f else 1f) * clip.cropZoom.coerceIn(1f, 4f)
            val scaleY = (if (clip.flipVertical) -1f else 1f) * clip.cropZoom.coerceIn(1f, 4f)
            effects.add(
                ScaleAndRotateTransformation.Builder()
                    .setRotationDegrees(clip.rotationDegrees.toFloat())
                    .setScale(scaleX, scaleY)
                    .build(),
            )
        }

        val activeFilter = clip.filter ?: globalFilter
        if (activeFilter.preset != FilterPreset.ORIGINAL && activeFilter.intensity > 0f) {
            effects.addAll(filterPresetEffects(activeFilter))
        }

        val activeAdjust = clip.adjustments ?: globalAdjustments
        if (!activeAdjust.isNeutral) {
            effects.addAll(adjustmentEffects(activeAdjust))
        }

        return effects
    }

    private fun filterPresetEffects(config: FilterConfig): List<Effect> {
        val amount = config.intensity.coerceIn(0f, 1f)
        val result = mutableListOf<Effect>()
        when (config.preset) {
            FilterPreset.ORIGINAL -> Unit

            FilterPreset.BRIGHT -> {
                val boost = 1f + 0.16f * amount
                result.add(
                    RgbAdjustment.Builder()
                        .setRedScale(boost)
                        .setGreenScale(boost)
                        .setBlueScale(boost)
                        .build(),
                )
            }

            FilterPreset.BLUSH -> {
                result.add(
                    RgbAdjustment.Builder()
                        .setRedScale(1f + 0.14f * amount)
                        .setGreenScale(1f + 0.02f * amount)
                        .setBlueScale(1f + 0.08f * amount)
                        .build(),
                )
            }

            FilterPreset.LATTE -> {
                result.add(
                    RgbAdjustment.Builder()
                        .setRedScale(1f + 0.12f * amount)
                        .setGreenScale(1f + 0.05f * amount)
                        .setBlueScale(1f - 0.10f * amount)
                        .build(),
                )
                result.add(Contrast(0.12f * amount))
            }

            FilterPreset.VINTAGE -> {
                result.add(
                    HslAdjustment.Builder()
                        .adjustSaturation(-22f * amount)
                        .build(),
                )
                result.add(
                    RgbAdjustment.Builder()
                        .setRedScale(1f + 0.10f * amount)
                        .setGreenScale(1f + 0.04f * amount)
                        .setBlueScale(1f - 0.12f * amount)
                        .build(),
                )
            }

            FilterPreset.MOODY -> {
                result.add(Contrast(0.24f * amount))
                result.add(
                    HslAdjustment.Builder()
                        .adjustSaturation(-18f * amount)
                        .adjustLightness(-6f * amount)
                        .build(),
                )
            }

            FilterPreset.CREAM -> {
                result.add(
                    RgbAdjustment.Builder()
                        .setRedScale(1f + 0.08f * amount)
                        .setGreenScale(1f + 0.07f * amount)
                        .setBlueScale(1f + 0.02f * amount)
                        .build(),
                )
                result.add(Contrast(-0.08f * amount))
            }

            FilterPreset.MINT -> {
                result.add(
                    RgbAdjustment.Builder()
                        .setRedScale(1f - 0.06f * amount)
                        .setGreenScale(1f + 0.08f * amount)
                        .setBlueScale(1f + 0.10f * amount)
                        .build(),
                )
            }

            FilterPreset.AMBER -> {
                result.add(
                    RgbAdjustment.Builder()
                        .setRedScale(1f + 0.18f * amount)
                        .setGreenScale(1f + 0.06f * amount)
                        .setBlueScale(1f - 0.18f * amount)
                        .build(),
                )
            }

            FilterPreset.MONO -> {
                result.add(
                    HslAdjustment.Builder()
                        .adjustSaturation(-100f * amount)
                        .build(),
                )
            }
        }
        return result
    }

    private fun adjustmentEffects(adjust: ColorAdjustments): List<Effect> {
        val result = mutableListOf<Effect>()
        if (adjust.lightness != 0f || adjust.saturation != 0f) {
            result.add(
                HslAdjustment.Builder()
                    .adjustLightness((adjust.lightness * 35f).coerceIn(-100f, 100f))
                    .adjustSaturation((adjust.saturation * 65f).coerceIn(-100f, 100f))
                    .build(),
            )
        }
        val combinedContrast = (adjust.contrast * 0.6f) - (adjust.fade * 0.25f)
        if (combinedContrast != 0f) {
            result.add(Contrast(combinedContrast.coerceIn(-1f, 1f)))
        }
        if (adjust.warmth != 0f || adjust.tint != 0f) {
            val r = (1f + adjust.warmth * 0.18f + adjust.tint * 0.06f).coerceIn(0.5f, 1.5f)
            val g = (1f - adjust.tint * 0.12f).coerceIn(0.5f, 1.5f)
            val b = (1f - adjust.warmth * 0.18f + adjust.tint * 0.06f).coerceIn(0.5f, 1.5f)
            result.add(
                RgbAdjustment.Builder()
                    .setRedScale(r)
                    .setGreenScale(g)
                    .setBlueScale(b)
                    .build(),
            )
        }
        return result
    }
}
