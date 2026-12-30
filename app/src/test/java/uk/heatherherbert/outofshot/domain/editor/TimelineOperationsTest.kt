package uk.heatherherbert.outofshot.domain.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uk.heatherherbert.outofshot.domain.model.AudioClip
import uk.heatherherbert.outofshot.domain.model.EffectCategory
import uk.heatherherbert.outofshot.domain.model.EffectRange
import uk.heatherherbert.outofshot.domain.model.MediaKind
import uk.heatherherbert.outofshot.domain.model.OverlayItem
import uk.heatherherbert.outofshot.domain.model.ProjectState
import uk.heatherherbert.outofshot.domain.model.VideoClip
import uk.heatherherbert.outofshot.domain.model.VideoEffectType

class TimelineOperationsTest {
    private fun baseProject(): ProjectState = ProjectState(
        id = "proj-1",
        title = "Test",
        createdAtMs = 1_000L,
        updatedAtMs = 1_000L,
        videoClips = listOf(
            VideoClip(
                id = "c1",
                uriString = "content://video/1",
                displayName = "clip1.mp4",
                kind = MediaKind.VIDEO,
                sourceDurationMs = 10_000L,
            ),
            VideoClip(
                id = "c2",
                uriString = "content://video/2",
                displayName = "clip2.mp4",
                kind = MediaKind.VIDEO,
                sourceDurationMs = 6_000L,
            ),
        ),
    )

    @Test
    fun totalDurationMs_sumsEffectiveClipDurations() {
        val state = baseProject()
        assertEquals(16_000L, TimelineOperations.totalDurationMs(state))
    }

    @Test
    fun splitVideoClipAt_splitsInsideClipAndPreservesTotalDuration() {
        val state = baseProject()
        val split = TimelineOperations.splitVideoClipAt(
            state = state,
            playheadMs = 4_000L,
            newIdProvider = { "c1-right" },
        )

        assertEquals(3, split.videoClips.size)
        assertEquals(4_000L, split.videoClips[0].trimEndMs)
        assertEquals("c1-right", split.videoClips[1].id)
        assertEquals(4_000L, split.videoClips[1].trimStartMs)
        assertEquals(16_000L, TimelineOperations.totalDurationMs(split))
    }

    @Test
    fun splitVideoClipAt_respectsClipSpeed() {
        val spedUp = baseProject().let { proj ->
            TimelineOperations.updateVideoClip(proj, "c1") { it.copy(speed = 2.0f) }
        }
        val split = TimelineOperations.splitVideoClipAt(
            state = spedUp,
            playheadMs = 2_000L,
            newIdProvider = { "c1-b" },
        )
        assertEquals(3, split.videoClips.size)
        assertEquals(4_000L, split.videoClips[0].trimEndMs)
        assertEquals(4_000L, split.videoClips[1].trimStartMs)
    }

    @Test
    fun trimVideoClip_clampsToMinimumDurationAndSourceBounds() {
        val trimmed = TimelineOperations.trimVideoClip(
            state = baseProject(),
            clipId = "c1",
            newTrimStartMs = -500L,
            newTrimEndMs = 99_999L,
        )
        assertEquals(0L, trimmed.videoClips[0].trimStartMs)
        assertEquals(10_000L, trimmed.videoClips[0].trimEndMs)
    }

    @Test
    fun reorderAndDuplicateAndDelete_updateClipSequence() {
        val reordered = TimelineOperations.reorderVideoClip(baseProject(), 0, 1)
        assertEquals(listOf("c2", "c1"), reordered.videoClips.map { it.id })

        val duplicated = TimelineOperations.duplicateVideoClip(
            reordered,
            clipId = "c2",
            newIdProvider = { "c2-dup" },
        )
        assertEquals(listOf("c2", "c2-dup", "c1"), duplicated.videoClips.map { it.id })

        val deleted = TimelineOperations.deleteVideoClip(duplicated, "c2-dup")
        assertEquals(listOf("c2", "c1"), deleted.videoClips.map { it.id })
    }

    @Test
    fun toggleKeyframe_addsAndRemovesAtPlayhead() {
        val textOverlay = OverlayItem.Text(
            id = "t1",
            text = "Hello",
            startMs = 1_000L,
            durationMs = 4_000L,
        )
        val withText = TimelineOperations.addOverlay(baseProject(), textOverlay)
        val withKey = TimelineOperations.toggleKeyframe(withText, "t1", 2_500L)
        val updated = withKey.overlays.first()
        assertEquals(1, updated.keyframes.size)
        assertEquals(1_500L, updated.keyframes.first().timeOffsetMs)

        val removed = TimelineOperations.toggleKeyframe(withKey, "t1", 2_500L)
        assertTrue(removed.overlays.first().keyframes.isEmpty())
    }

    @Test
    fun findClipIndexAt_returnsExpectedIndex() {
        val index = TimelineOperations.findClipIndexAt(baseProject().videoClips, 12_000L)
        assertNotNull(index)
        assertEquals(1, index)
    }

    @Test
    fun advancePlayhead_advancesAcrossTicksAndStopsAtEnd() {
        val step1 = TimelineOperations.advancePlayhead(
            currentMs = 0L,
            deltaMs = 50L,
            totalDurationMs = 150L,
        )
        assertEquals(50L, step1.nextPositionMs)
        assertFalse(step1.reachedEnd)

        val step2 = TimelineOperations.advancePlayhead(
            currentMs = step1.nextPositionMs,
            deltaMs = 50L,
            totalDurationMs = 150L,
        )
        assertEquals(100L, step2.nextPositionMs)
        assertFalse(step2.reachedEnd)

        val step3 = TimelineOperations.advancePlayhead(
            currentMs = step2.nextPositionMs,
            deltaMs = 50L,
            totalDurationMs = 150L,
        )
        assertEquals(0L, step3.nextPositionMs)
        assertTrue(step3.reachedEnd)
    }

    @Test
    fun moveAndResizeOverlay_updatesStartAndDurationWithinBounds() {
        val textOverlay = OverlayItem.Text(
            id = "ov1",
            text = "Title",
            startMs = 1_000L,
            durationMs = 2_000L,
        )
        val withOv = TimelineOperations.addOverlay(baseProject(), textOverlay)
        val moved = TimelineOperations.moveOverlay(withOv, "ov1", deltaMs = 500L)
        assertEquals(1_500L, moved.overlays.first().startMs)
        assertEquals(2_000L, moved.overlays.first().durationMs)

        val lengthened = TimelineOperations.resizeOverlay(
            moved,
            overlayId = "ov1",
            deltaStartMs = -500L,
            deltaEndMs = 1_000L,
        )
        assertEquals(1_000L, lengthened.overlays.first().startMs)
        assertEquals(3_500L, lengthened.overlays.first().durationMs)

        val shortened = TimelineOperations.resizeOverlay(
            lengthened,
            overlayId = "ov1",
            deltaStartMs = 0L,
            deltaEndMs = -10_000L,
        )
        assertEquals(100L, shortened.overlays.first().durationMs)
    }

    @Test
    fun captionSegmenter_splitsTranscriptAcrossWindow() {
        val segments = uk.heatherherbert.outofshot.media.CaptionSegmenter.splitIntoSegments(
            transcript = "one two three four five six seven eight nine ten",
            windowStartMs = 0L,
            windowDurationMs = 6_000L,
        )
        assertEquals(2, segments.size)
        assertEquals("one two three four five six seven", segments[0].text)
        assertEquals("eight nine ten", segments[1].text)
        assertEquals(0L, segments[0].startMs)
        assertEquals(3_000L, segments[1].startMs)
    }

    @Test
    fun resolveClipPlaybackPositionMs_playsBackwardWhenReversed() {
        val clip = VideoClip(
            id = "rev1",
            uriString = "content://video/rev",
            displayName = "rev.mp4",
            kind = MediaKind.VIDEO,
            sourceDurationMs = 10_000L,
            trimStartMs = 2_000L,
            trimEndMs = 8_000L,
            isReversed = false,
        )
        assertEquals(3_500L, TimelineOperations.resolveClipPlaybackPositionMs(clip, 1_500L))

        val reversed = clip.copy(isReversed = true)
        assertEquals(8_000L, TimelineOperations.resolveClipPlaybackPositionMs(reversed, 0L))
        assertEquals(6_500L, TimelineOperations.resolveClipPlaybackPositionMs(reversed, 1_500L))
        assertEquals(2_000L, TimelineOperations.resolveClipPlaybackPositionMs(reversed, 9_000L))
    }

    @Test
    fun moveAndResizeAudioAndEffects_respectBoundsAndLayerOrdering() {
        val audio = AudioClip(
            id = "a1",
            uriString = "content://audio/1",
            title = "Beat",
            sourceDurationMs = 10_000L,
            timelineStartMs = 1_000L,
        )
        val effect = EffectRange(
            id = "ef1",
            effect = VideoEffectType.VHS,
            category = EffectCategory.GLITCH,
            startMs = 500L,
            durationMs = 2_000L,
        )
        var state = TimelineOperations.addAudioClip(baseProject(), audio)
        state = TimelineOperations.addEffectRange(state, effect)

        state = TimelineOperations.moveAudioClip(state, "a1", deltaMs = 500L)
        assertEquals(1_500L, state.audioClips.first().timelineStartMs)

        state =
            TimelineOperations.resizeAudioClip(
                state,
                "a1",
                deltaStartMs = 1_000L,
                deltaEndMs = -2_000L,
            )
        assertEquals(1_000L, state.audioClips.first().trimStartMs)
        assertEquals(8_000L, state.audioClips.first().trimEndMs)

        state = TimelineOperations.moveEffectRange(state, "ef1", deltaMs = -1_000L)
        assertEquals(0L, state.effectRanges.first().startMs)

        state =
            TimelineOperations.resizeEffectRange(
                state,
                "ef1",
                deltaStartMs = 0L,
                deltaEndMs = 1_500L,
            )
        assertEquals(3_500L, state.effectRanges.first().durationMs)

        val t1 = OverlayItem.Text(id = "t1", text = "One", startMs = 0L, zIndex = 10)
        val t2 = OverlayItem.Text(id = "t2", text = "Two", startMs = 0L, zIndex = 11)
        state = TimelineOperations.addOverlay(state, t1)
        state = TimelineOperations.addOverlay(state, t2)
        state = TimelineOperations.bringOverlayToFront(state, "t1")
        val t1Z = state.overlays.first { it.id == "t1" }.zIndex
        val t2Z = state.overlays.first { it.id == "t2" }.zIndex
        assertTrue(t1Z > t2Z)
    }

    @Test
    fun evaluateOverlayTransformAt_interpolatesBetweenKeyframes() {
        val overlay = OverlayItem.Text(
            id = "k1",
            text = "Animated",
            startMs = 1_000L,
            durationMs = 4_000L,
            keyframes = listOf(
                uk.heatherherbert.outofshot.domain.model.Keyframe(
                    timeOffsetMs = 0L,
                    offsetX = 0f,
                    offsetY = 0f,
                    scale = 1f,
                    rotationDegrees = 0f,
                    opacity = 0.2f,
                ),
                uk.heatherherbert.outofshot.domain.model.Keyframe(
                    timeOffsetMs = 2_000L,
                    offsetX = 0.4f,
                    offsetY = -0.2f,
                    scale = 2f,
                    rotationDegrees = 90f,
                    opacity = 1.0f,
                ),
            ),
        )
        val mid = TimelineOperations.evaluateOverlayTransformAt(overlay, playheadMs = 2_000L)
        assertEquals(0.2f, mid.offsetX, 0.001f)
        assertEquals(-0.1f, mid.offsetY, 0.001f)
        assertEquals(1.5f, mid.scale, 0.001f)
        assertEquals(45f, mid.rotationDegrees, 0.001f)
        assertEquals(0.6f, mid.opacity, 0.001f)
    }

    @Test
    fun replaceVideoClipMedia_clearsMissingFlagAndUpdatesClip() {
        val missingProject = TimelineOperations.updateVideoClip(baseProject(), "c1") {
            it.copy(isMissing = true)
        }
        val replaced = TimelineOperations.replaceVideoClipMedia(
            state = missingProject,
            clipId = "c1",
            newUriString = "content://video/new",
            newDisplayName = "new.mp4",
            newKind = MediaKind.VIDEO,
            newDurationMs = 7_500L,
        )
        val clip = replaced.videoClips.first()
        assertFalse(clip.isMissing)
        assertEquals("content://video/new", clip.uriString)
        assertEquals("new.mp4", clip.displayName)
        assertEquals(7_500L, clip.effectiveDurationMs)
    }
}
