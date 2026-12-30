package uk.heatherherbert.outofshot.media

import android.text.SpannableString
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Contrast
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.effect.TextOverlay
import androidx.media3.effect.TextureOverlay
import com.google.common.collect.ImmutableList
import uk.heatherherbert.outofshot.domain.model.ColorAdjustments
import uk.heatherherbert.outofshot.domain.model.FilterConfig
import uk.heatherherbert.outofshot.domain.model.FilterPreset
import uk.heatherherbert.outofshot.domain.model.OverlayItem
import uk.heatherherbert.outofshot.domain.model.ProjectState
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

    /** Builds composition-level export effects: target resolution, FPS, and burned-in overlays. */
    fun buildCompositionExportEffects(state: ProjectState): List<Effect> {
        val effects = mutableListOf<Effect>()
        val targetHeight = state.exportConfig.resolution.shortSidePx
        effects.add(Presentation.createForHeight(targetHeight))
        effects.add(
            FrameDropEffect.createDefaultFrameDropEffect(
                state.exportConfig.frameRate.fps.toFloat(),
            ),
        )

        val textureOverlays = mutableListOf<TextureOverlay>()
        state.overlays.sortedBy { it.zIndex }.forEach { overlay ->
            when (overlay) {
                is OverlayItem.Text -> {
                    val spannable = SpannableString(overlay.text).apply {
                        setSpan(
                            ForegroundColorSpan(overlay.textColorArgb.toInt()),
                            0,
                            length,
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                        )
                        if (overlay.useBackgroundPill) {
                            setSpan(
                                BackgroundColorSpan(overlay.backgroundColorArgb.toInt()),
                                0,
                                length,
                                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                            )
                        }
                    }
                    val settings = StaticOverlaySettings.Builder()
                        .setBackgroundFrameAnchor(
                            overlay.offsetX.coerceIn(-0.9f, 0.9f),
                            (-overlay.offsetY).coerceIn(-0.9f, 0.9f),
                        )
                        .setScale(overlay.scale, overlay.scale)
                        .setRotationDegrees(-overlay.rotationDegrees)
                        .setAlphaScale(overlay.opacity)
                        .build()
                    textureOverlays.add(TextOverlay.createStaticTextOverlay(spannable, settings))
                }

                is OverlayItem.Caption -> {
                    val spannable = SpannableString(overlay.text).apply {
                        setSpan(
                            ForegroundColorSpan(overlay.template.textColorArgb.toInt()),
                            0,
                            length,
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                        )
                        setSpan(
                            BackgroundColorSpan(overlay.template.backgroundColorArgb.toInt()),
                            0,
                            length,
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                        )
                    }
                    val settings = StaticOverlaySettings.Builder()
                        .setBackgroundFrameAnchor(
                            overlay.offsetX.coerceIn(-0.9f, 0.9f),
                            (-overlay.offsetY).coerceIn(-0.9f, 0.9f),
                        )
                        .setAlphaScale(overlay.opacity)
                        .build()
                    textureOverlays.add(TextOverlay.createStaticTextOverlay(spannable, settings))
                }

                is OverlayItem.Sticker -> {
                    if (overlay.imageUriString == null) {
                        val settings = StaticOverlaySettings.Builder()
                            .setBackgroundFrameAnchor(
                                overlay.offsetX.coerceIn(-0.9f, 0.9f),
                                (-overlay.offsetY).coerceIn(-0.9f, 0.9f),
                            )
                            .setScale(overlay.scale * 1.4f, overlay.scale * 1.4f)
                            .setRotationDegrees(-overlay.rotationDegrees)
                            .setAlphaScale(overlay.opacity)
                            .build()
                        textureOverlays.add(
                            TextOverlay.createStaticTextOverlay(
                                SpannableString(overlay.emojiOrLabel),
                                settings,
                            ),
                        )
                    }
                }

                is OverlayItem.Doodle -> Unit

                is OverlayItem.Pip -> Unit
            }
        }

        if (textureOverlays.isNotEmpty()) {
            effects.add(OverlayEffect(ImmutableList.copyOf(textureOverlays)))
        }
        return effects
    }

    private fun adjustmentEffects(adjust: ColorAdjustments): List<Effect> {
        val result = mutableListOf<Effect>()
        val combinedLightness = (
            adjust.lightness * 35f +
                adjust.curveMidtones * 20f +
                adjust.curveHighlights * 10f -
                adjust.curveShadows * 10f
            ).coerceIn(-100f, 100f)
        if (combinedLightness != 0f || adjust.saturation != 0f || adjust.hue != 0f) {
            result.add(
                HslAdjustment.Builder()
                    .adjustHue((adjust.hue * 180f).coerceIn(-180f, 180f))
                    .adjustLightness(combinedLightness)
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
