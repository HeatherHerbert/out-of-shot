package uk.heatherherbert.outofshot.media

import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import uk.heatherherbert.outofshot.domain.model.DEFAULT_STILL_DURATION_MS
import uk.heatherherbert.outofshot.domain.model.MediaKind
import uk.heatherherbert.outofshot.domain.model.ProjectState

/**
 * Converts a non-destructive [ProjectState] into a Media3 [Composition] with zero watermarks.
 */
@UnstableApi
object CompositionBuilder {
    /**
     * Builds a [Composition] containing the main video sequence and any additional audio tracks.
     *
     * Returns `null` when there are no exportable non-missing media clips.
     */
    fun build(state: ProjectState): Composition? {
        val usableClips = state.videoClips.filter { !it.isMissing && it.kind != MediaKind.BLANK }
        if (usableClips.isEmpty()) {
            return null
        }

        val videoItems = usableClips.map { clip ->
            val clipping = MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(clip.trimStartMs.coerceAtLeast(0L))
                .setEndPositionMs(
                    clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 100L),
                )
                .build()
            val mediaItemBuilder = MediaItem.Builder()
                .setUri(clip.uriString.toUri())
                .setClippingConfiguration(clipping)
            if (clip.kind == MediaKind.IMAGE) {
                mediaItemBuilder.setImageDurationMs(
                    clip.effectiveDurationMs.coerceAtLeast(DEFAULT_STILL_DURATION_MS),
                )
            }
            val videoEffects = EffectsPipeline.buildClipEffects(
                clip = clip,
                globalFilter = state.globalFilter,
                globalAdjustments = state.globalAdjustments,
            )
            EditedMediaItem.Builder(mediaItemBuilder.build())
                .setEffects(Effects(emptyList<AudioProcessor>(), videoEffects))
                .setRemoveAudio(state.clipAudioMuted || clip.isMuted || clip.volume <= 0f)
                .build()
        }

        val sequences = mutableListOf(
            EditedMediaItemSequence.Builder(videoItems).build(),
        )

        if (state.audioClips.isNotEmpty()) {
            val audioItems = state.audioClips.map { audio ->
                val clipping = MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(audio.trimStartMs.coerceAtLeast(0L))
                    .setEndPositionMs(
                        audio.trimEndMs.coerceAtLeast(audio.trimStartMs + 100L),
                    )
                    .build()
                val mediaItem = MediaItem.Builder()
                    .setUri(audio.uriString.toUri())
                    .setClippingConfiguration(clipping)
                    .build()
                EditedMediaItem.Builder(mediaItem)
                    .setRemoveVideo(true)
                    .build()
            }
            sequences.add(
                EditedMediaItemSequence.Builder(audioItems).build(),
            )
        }

        val compositionEffects = Effects(
            emptyList<AudioProcessor>(),
            EffectsPipeline.buildCompositionExportEffects(state),
        )
        return Composition.Builder(sequences)
            .setEffects(compositionEffects)
            .build()
    }
}
