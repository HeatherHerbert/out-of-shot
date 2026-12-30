package uk.heatherherbert.outofshot.domain.editor

import java.util.UUID
import uk.heatherherbert.outofshot.domain.model.AudioClip
import uk.heatherherbert.outofshot.domain.model.EffectRange
import uk.heatherherbert.outofshot.domain.model.Keyframe
import uk.heatherherbert.outofshot.domain.model.MIN_CLIP_DURATION_MS
import uk.heatherherbert.outofshot.domain.model.MediaKind
import uk.heatherherbert.outofshot.domain.model.OverlayItem
import uk.heatherherbert.outofshot.domain.model.ProjectState
import uk.heatherherbert.outofshot.domain.model.VideoClip

/** Result of advancing the playback position by one tick. */
data class PlayheadStep(val nextPositionMs: Long, val reachedEnd: Boolean)

/** Evaluated spatial transform for an overlay at a specific timeline timestamp. */
data class EvaluatedTransform(
    val offsetX: Float,
    val offsetY: Float,
    val scale: Float,
    val rotationDegrees: Float,
    val opacity: Float,
)

/**
 * Pure, side-effect-free timeline editing operations returning updated [ProjectState] copies.
 */
object TimelineOperations {
    /**
     * Advances [currentMs] by [deltaMs] within `0..totalDurationMs`.
     *
     * When the end of the timeline is reached, resets to `0L` and flags [PlayheadStep.reachedEnd].
     */
    fun advancePlayhead(currentMs: Long, deltaMs: Long, totalDurationMs: Long): PlayheadStep {
        if (totalDurationMs <= 0L) {
            return PlayheadStep(nextPositionMs = 0L, reachedEnd = true)
        }
        val next = currentMs.coerceAtLeast(0L) + deltaMs.coerceAtLeast(0L)
        return if (next >= totalDurationMs) {
            PlayheadStep(nextPositionMs = 0L, reachedEnd = true)
        } else {
            PlayheadStep(nextPositionMs = next, reachedEnd = false)
        }
    }

    /** Returns the total timeline duration across main video clips (or overlays if empty). */
    fun totalDurationMs(state: ProjectState): Long {
        val videoTotal = state.videoClips.sumOf { it.effectiveDurationMs }
        if (videoTotal > 0L) {
            return videoTotal
        }
        val audioMax = state.audioClips.maxOfOrNull { it.timelineStartMs + it.effectiveDurationMs }
            ?: 0L
        val overlayMax = state.overlays.maxOfOrNull { it.endMs } ?: 0L
        val effectMax = state.effectRanges.maxOfOrNull { it.endMs } ?: 0L
        return maxOf(audioMax, overlayMax, effectMax)
    }

    /**
     * Maps a timeline offset [offsetWithinClipMs] into the clip's source playback position.
     *
     * Plays forward from [VideoClip.trimStartMs] normally, or backward from [VideoClip.trimEndMs]
     * when [VideoClip.isReversed] is true.
     */
    fun resolveClipPlaybackPositionMs(clip: VideoClip, offsetWithinClipMs: Long): Long {
        val scaledOffset = (offsetWithinClipMs.coerceAtLeast(0L) * clip.speed.coerceIn(0.1f, 10f))
            .toLong()
        val maxEnd = clip.trimEndMs.coerceAtLeast(clip.trimStartMs)
        return if (clip.isReversed) {
            (maxEnd - scaledOffset).coerceIn(clip.trimStartMs, maxEnd)
        } else {
            (clip.trimStartMs + scaledOffset).coerceIn(clip.trimStartMs, maxEnd)
        }
    }

    /** Returns the timeline start offset in milliseconds for each clip in order. */
    fun clipOffsetsMs(clips: List<VideoClip>): List<Long> {
        var cursor = 0L
        return clips.map { clip ->
            val start = cursor
            cursor += clip.effectiveDurationMs
            start
        }
    }

    /** Finds the clip index spanning [positionMs], or `null` when [clips] is empty. */
    fun findClipIndexAt(clips: List<VideoClip>, positionMs: Long): Int? {
        if (clips.isEmpty()) {
            return null
        }
        val clamped = positionMs.coerceAtLeast(0L)
        var cursor = 0L
        clips.forEachIndexed { index, clip ->
            val end = cursor + clip.effectiveDurationMs
            if (clamped < end || index == clips.lastIndex) {
                return index
            }
            cursor = end
        }
        return clips.lastIndex
    }

    /** Splits the video clip spanning [playheadMs] into two independent clips. */
    fun splitVideoClipAt(
        state: ProjectState,
        playheadMs: Long,
        newIdProvider: () -> String = { UUID.randomUUID().toString() },
    ): ProjectState {
        var cursor = 0L
        val updatedClips = mutableListOf<VideoClip>()
        var didSplit = false

        for (clip in state.videoClips) {
            val clipStart = cursor
            val clipEnd = clipStart + clip.effectiveDurationMs
            if (!didSplit && playheadMs > clipStart && playheadMs < clipEnd) {
                val relativeTimelineMs = playheadMs - clipStart
                val splitSourceMs = clip.trimStartMs + (relativeTimelineMs * clip.speed).toLong()
                val minEnd = clip.trimStartMs + MIN_CLIP_DURATION_MS
                val maxStart = clip.trimEndMs - MIN_CLIP_DURATION_MS
                if (splitSourceMs in minEnd..maxStart) {
                    val leftClip = clip.copy(trimEndMs = splitSourceMs)
                    val rightClip = clip.copy(
                        id = newIdProvider(),
                        trimStartMs = splitSourceMs,
                        transitionAfter = clip.transitionAfter,
                    )
                    updatedClips.add(leftClip)
                    updatedClips.add(rightClip)
                    didSplit = true
                } else {
                    updatedClips.add(clip)
                }
            } else {
                updatedClips.add(clip)
            }
            cursor = clipEnd
        }

        return if (didSplit) {
            state.copy(videoClips = updatedClips)
        } else {
            state
        }
    }

    /** Trims a clip's source window while enforcing [MIN_CLIP_DURATION_MS]. */
    fun trimVideoClip(
        state: ProjectState,
        clipId: String,
        newTrimStartMs: Long,
        newTrimEndMs: Long,
    ): ProjectState {
        val updated = state.videoClips.map { clip ->
            if (clip.id != clipId) {
                clip
            } else {
                val clampedStart = newTrimStartMs.coerceIn(
                    0L,
                    (clip.sourceDurationMs - MIN_CLIP_DURATION_MS).coerceAtLeast(0L),
                )
                val clampedEnd = newTrimEndMs.coerceIn(
                    (clampedStart + MIN_CLIP_DURATION_MS).coerceAtMost(clip.sourceDurationMs),
                    clip.sourceDurationMs.coerceAtLeast(MIN_CLIP_DURATION_MS),
                )
                clip.copy(trimStartMs = clampedStart, trimEndMs = clampedEnd)
            }
        }
        return state.copy(videoClips = updated)
    }

    /** Removes the clip matching [clipId]. */
    fun deleteVideoClip(state: ProjectState, clipId: String): ProjectState = state.copy(
        videoClips = state.videoClips.filterNot { it.id == clipId },
    )

    /** Duplicates the clip matching [clipId] immediately after it. */
    fun duplicateVideoClip(
        state: ProjectState,
        clipId: String,
        newIdProvider: () -> String = { UUID.randomUUID().toString() },
    ): ProjectState {
        val index = state.videoClips.indexOfFirst { it.id == clipId }
        if (index == -1) {
            return state
        }
        val copy = state.videoClips[index].copy(id = newIdProvider())
        val updated = state.videoClips.toMutableList().apply {
            add(index + 1, copy)
        }
        return state.copy(videoClips = updated)
    }

    /** Moves a video clip from [fromIndex] to [toIndex]. */
    fun reorderVideoClip(state: ProjectState, fromIndex: Int, toIndex: Int): ProjectState {
        if (fromIndex !in state.videoClips.indices ||
            toIndex !in state.videoClips.indices ||
            fromIndex == toIndex
        ) {
            return state
        }
        val updated = state.videoClips.toMutableList()
        val moved = updated.removeAt(fromIndex)
        updated.add(toIndex, moved)
        return state.copy(videoClips = updated)
    }

    /** Replaces a clip's underlying source media in place and clears any missing-media flag. */
    fun replaceVideoClipMedia(
        state: ProjectState,
        clipId: String,
        newUriString: String,
        newDisplayName: String,
        newKind: MediaKind,
        newDurationMs: Long,
    ): ProjectState = updateVideoClip(state, clipId) { clip ->
        val safeDuration = newDurationMs.coerceAtLeast(MIN_CLIP_DURATION_MS)
        clip.copy(
            uriString = newUriString,
            displayName = newDisplayName,
            kind = newKind,
            sourceDurationMs = safeDuration,
            trimStartMs = 0L,
            trimEndMs = safeDuration,
            isMissing = false,
        )
    }

    /** Evaluates an overlay's transform at [playheadMs], interpolating smoothly across keyframes. */
    fun evaluateOverlayTransformAt(overlay: OverlayItem, playheadMs: Long): EvaluatedTransform {
        val keys = overlay.keyframes
        if (keys.isEmpty()) {
            return EvaluatedTransform(
                offsetX = overlay.offsetX,
                offsetY = overlay.offsetY,
                scale = overlay.scale,
                rotationDegrees = overlay.rotationDegrees,
                opacity = overlay.opacity,
            )
        }
        val localMs = (playheadMs - overlay.startMs).coerceIn(0L, overlay.durationMs)
        val first = keys.first()
        val last = keys.last()
        if (localMs <= first.timeOffsetMs) {
            return EvaluatedTransform(
                first.offsetX,
                first.offsetY,
                first.scale,
                first.rotationDegrees,
                first.opacity,
            )
        }
        if (localMs >= last.timeOffsetMs) {
            return EvaluatedTransform(
                last.offsetX,
                last.offsetY,
                last.scale,
                last.rotationDegrees,
                last.opacity,
            )
        }
        for (i in 0 until keys.lastIndex) {
            val a = keys[i]
            val b = keys[i + 1]
            if (localMs in a.timeOffsetMs..b.timeOffsetMs) {
                val span = (b.timeOffsetMs - a.timeOffsetMs).coerceAtLeast(1L).toFloat()
                val t = ((localMs - a.timeOffsetMs) / span).coerceIn(0f, 1f)
                return EvaluatedTransform(
                    offsetX = a.offsetX + (b.offsetX - a.offsetX) * t,
                    offsetY = a.offsetY + (b.offsetY - a.offsetY) * t,
                    scale = a.scale + (b.scale - a.scale) * t,
                    rotationDegrees =
                        a.rotationDegrees + (b.rotationDegrees - a.rotationDegrees) * t,
                    opacity = a.opacity + (b.opacity - a.opacity) * t,
                )
            }
        }
        return EvaluatedTransform(
            overlay.offsetX,
            overlay.offsetY,
            overlay.scale,
            overlay.rotationDegrees,
            overlay.opacity,
        )
    }

    /** Updates a single clip using [transform]. */
    fun updateVideoClip(
        state: ProjectState,
        clipId: String,
        transform: (VideoClip) -> VideoClip,
    ): ProjectState = state.copy(
        videoClips = state.videoClips.map { clip ->
            if (clip.id == clipId) transform(clip) else clip
        },
    )

    /** Adds or replaces an audio clip on the audio lane. */
    fun addAudioClip(state: ProjectState, clip: AudioClip): ProjectState =
        state.copy(audioClips = state.audioClips + clip)

    /** Removes the audio clip matching [audioId]. */
    fun deleteAudioClip(state: ProjectState, audioId: String): ProjectState =
        state.copy(audioClips = state.audioClips.filterNot { it.id == audioId })

    /** Updates a single audio clip using [transform]. */
    fun updateAudioClip(
        state: ProjectState,
        audioId: String,
        transform: (AudioClip) -> AudioClip,
    ): ProjectState = state.copy(
        audioClips = state.audioClips.map { clip ->
            if (clip.id == audioId) transform(clip) else clip
        },
    )

    /** Adds an overlay item to the project. */
    fun addOverlay(state: ProjectState, overlay: OverlayItem): ProjectState =
        state.copy(overlays = state.overlays + overlay)

    /** Removes the overlay matching [overlayId]. */
    fun deleteOverlay(state: ProjectState, overlayId: String): ProjectState =
        state.copy(overlays = state.overlays.filterNot { it.id == overlayId })

    /** Updates the overlay matching [overlayId] using [transform]. */
    fun updateOverlay(
        state: ProjectState,
        overlayId: String,
        transform: (OverlayItem) -> OverlayItem,
    ): ProjectState = state.copy(
        overlays = state.overlays.map { item ->
            if (item.id == overlayId) transform(item) else item
        },
    )

    /** Brings the overlay matching [overlayId] above all other overlays. */
    fun bringOverlayToFront(state: ProjectState, overlayId: String): ProjectState {
        val maxZ = state.overlays.maxOfOrNull { it.zIndex } ?: 0
        return updateOverlay(state, overlayId) { item ->
            copyOverlayWithZIndex(item, maxZ + 1)
        }
    }

    /** Sends the overlay matching [overlayId] behind all other overlays. */
    fun sendOverlayToBack(state: ProjectState, overlayId: String): ProjectState {
        val minZ = state.overlays.minOfOrNull { it.zIndex } ?: 0
        return updateOverlay(state, overlayId) { item ->
            copyOverlayWithZIndex(item, (minZ - 1).coerceAtLeast(0))
        }
    }

    /** Toggles a spatial keyframe on [overlayId] at [timelinePositionMs]. */
    fun toggleKeyframe(
        state: ProjectState,
        overlayId: String,
        timelinePositionMs: Long,
    ): ProjectState = updateOverlay(state, overlayId) { item ->
        val offset = (timelinePositionMs - item.startMs).coerceIn(0L, item.durationMs)
        val existing = item.keyframes.firstOrNull {
            kotlin.math.abs(it.timeOffsetMs - offset) < 50L
        }
        val updatedKeys = if (existing != null) {
            item.keyframes.filterNot { it == existing }
        } else {
            (
                item.keyframes + Keyframe(
                    timeOffsetMs = offset,
                    offsetX = item.offsetX,
                    offsetY = item.offsetY,
                    scale = item.scale,
                    rotationDegrees = item.rotationDegrees,
                    opacity = item.opacity,
                )
                ).sortedBy { it.timeOffsetMs }
        }
        copyOverlayWithKeyframes(item, updatedKeys)
    }

    /** Adds a timed video effect range. */
    fun addEffectRange(state: ProjectState, effect: EffectRange): ProjectState =
        state.copy(effectRanges = state.effectRanges + effect)

    /** Removes a timed video effect range by [effectId]. */
    fun deleteEffectRange(state: ProjectState, effectId: String): ProjectState =
        state.copy(effectRanges = state.effectRanges.filterNot { it.id == effectId })

    /** Moves an overlay horizontally along the timeline by [deltaMs], clamped at `0L`. */
    fun moveOverlay(state: ProjectState, overlayId: String, deltaMs: Long): ProjectState =
        updateOverlay(state, overlayId) { item ->
            val nextStart = (item.startMs + deltaMs).coerceAtLeast(0L)
            copyOverlayTiming(item, startMs = nextStart, durationMs = item.durationMs)
        }

    /** Shortens or lengthens an overlay from its start and/or end edge. */
    fun resizeOverlay(
        state: ProjectState,
        overlayId: String,
        deltaStartMs: Long,
        deltaEndMs: Long,
    ): ProjectState = updateOverlay(state, overlayId) { item ->
        val rawStart = (item.startMs + deltaStartMs).coerceAtLeast(0L)
        val rawEnd = (item.endMs + deltaEndMs).coerceAtLeast(rawStart + MIN_CLIP_DURATION_MS)
        val clampedStart = rawStart.coerceAtMost(rawEnd - MIN_CLIP_DURATION_MS)
        val nextDuration = (rawEnd - clampedStart).coerceAtLeast(MIN_CLIP_DURATION_MS)
        copyOverlayTiming(item, startMs = clampedStart, durationMs = nextDuration)
    }

    /** Moves an audio clip along the timeline by [deltaMs], clamped at `0L`. */
    fun moveAudioClip(state: ProjectState, audioId: String, deltaMs: Long): ProjectState =
        updateAudioClip(state, audioId) { clip ->
            clip.copy(timelineStartMs = (clip.timelineStartMs + deltaMs).coerceAtLeast(0L))
        }

    /** Shortens or lengthens an audio clip from its left or right edge within source bounds. */
    fun resizeAudioClip(
        state: ProjectState,
        audioId: String,
        deltaStartMs: Long,
        deltaEndMs: Long,
    ): ProjectState = updateAudioClip(state, audioId) { clip ->
        val nextTrimStart = (clip.trimStartMs + deltaStartMs)
            .coerceIn(0L, (clip.trimEndMs - MIN_CLIP_DURATION_MS).coerceAtLeast(0L))
        val appliedStartDelta = nextTrimStart - clip.trimStartMs
        val nextTimelineStart = (clip.timelineStartMs + appliedStartDelta).coerceAtLeast(0L)
        val nextTrimEnd = (clip.trimEndMs + deltaEndMs)
            .coerceIn(
                (nextTrimStart + MIN_CLIP_DURATION_MS).coerceAtMost(clip.sourceDurationMs),
                clip.sourceDurationMs.coerceAtLeast(MIN_CLIP_DURATION_MS),
            )
        clip.copy(
            timelineStartMs = nextTimelineStart,
            trimStartMs = nextTrimStart,
            trimEndMs = nextTrimEnd,
        )
    }

    /** Moves a timed effect range along the timeline by [deltaMs], clamped at `0L`. */
    fun moveEffectRange(state: ProjectState, effectId: String, deltaMs: Long): ProjectState =
        state.copy(
            effectRanges = state.effectRanges.map { range ->
                if (range.id == effectId) {
                    range.copy(startMs = (range.startMs + deltaMs).coerceAtLeast(0L))
                } else {
                    range
                }
            },
        )

    /** Shortens or lengthens a timed effect range from its start or end edge. */
    fun resizeEffectRange(
        state: ProjectState,
        effectId: String,
        deltaStartMs: Long,
        deltaEndMs: Long,
    ): ProjectState = state.copy(
        effectRanges = state.effectRanges.map { range ->
            if (range.id != effectId) {
                range
            } else {
                val rawStart = (range.startMs + deltaStartMs).coerceAtLeast(0L)
                val rawEnd = (range.endMs + deltaEndMs)
                    .coerceAtLeast(rawStart + MIN_CLIP_DURATION_MS)
                val clampedStart = rawStart.coerceAtMost(rawEnd - MIN_CLIP_DURATION_MS)
                val nextDuration = (rawEnd - clampedStart).coerceAtLeast(MIN_CLIP_DURATION_MS)
                range.copy(startMs = clampedStart, durationMs = nextDuration)
            }
        },
    )

    private fun copyOverlayTiming(
        item: OverlayItem,
        startMs: Long,
        durationMs: Long,
    ): OverlayItem = when (item) {
        is OverlayItem.Text -> item.copy(startMs = startMs, durationMs = durationMs)
        is OverlayItem.Sticker -> item.copy(startMs = startMs, durationMs = durationMs)
        is OverlayItem.Doodle -> item.copy(startMs = startMs, durationMs = durationMs)
        is OverlayItem.Pip -> item.copy(startMs = startMs, durationMs = durationMs)
        is OverlayItem.Caption -> item.copy(startMs = startMs, durationMs = durationMs)
    }

    /** Applies a uniform position, scale, rotation, or opacity update to any [OverlayItem]. */
    fun copyOverlayTransform(
        item: OverlayItem,
        offsetX: Float = item.offsetX,
        offsetY: Float = item.offsetY,
        scale: Float = item.scale,
        rotationDegrees: Float = item.rotationDegrees,
        opacity: Float = item.opacity,
    ): OverlayItem = when (item) {
        is OverlayItem.Text -> item.copy(
            offsetX = offsetX,
            offsetY = offsetY,
            scale = scale,
            rotationDegrees = rotationDegrees,
            opacity = opacity,
        )

        is OverlayItem.Sticker -> item.copy(
            offsetX = offsetX,
            offsetY = offsetY,
            scale = scale,
            rotationDegrees = rotationDegrees,
            opacity = opacity,
        )

        is OverlayItem.Doodle -> item.copy(
            offsetX = offsetX,
            offsetY = offsetY,
            scale = scale,
            rotationDegrees = rotationDegrees,
            opacity = opacity,
        )

        is OverlayItem.Pip -> item.copy(
            offsetX = offsetX,
            offsetY = offsetY,
            scale = scale,
            rotationDegrees = rotationDegrees,
            opacity = opacity,
        )

        is OverlayItem.Caption -> item.copy(
            offsetX = offsetX,
            offsetY = offsetY,
            scale = scale,
            rotationDegrees = rotationDegrees,
            opacity = opacity,
        )
    }

    private fun copyOverlayWithZIndex(item: OverlayItem, zIndex: Int): OverlayItem = when (item) {
        is OverlayItem.Text -> item.copy(zIndex = zIndex)
        is OverlayItem.Sticker -> item.copy(zIndex = zIndex)
        is OverlayItem.Doodle -> item.copy(zIndex = zIndex)
        is OverlayItem.Pip -> item.copy(zIndex = zIndex)
        is OverlayItem.Caption -> item.copy(zIndex = zIndex)
    }

    private fun copyOverlayWithKeyframes(
        item: OverlayItem,
        keyframes: List<Keyframe>,
    ): OverlayItem = when (item) {
        is OverlayItem.Text -> item.copy(keyframes = keyframes)
        is OverlayItem.Sticker -> item.copy(keyframes = keyframes)
        is OverlayItem.Doodle -> item.copy(keyframes = keyframes)
        is OverlayItem.Pip -> item.copy(keyframes = keyframes)
        is OverlayItem.Caption -> item.copy(keyframes = keyframes)
    }
}
