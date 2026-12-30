package uk.heatherherbert.outofshot.ui.editor

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import uk.heatherherbert.outofshot.R
import uk.heatherherbert.outofshot.domain.editor.TimelineOperations
import uk.heatherherbert.outofshot.domain.model.OverlayItem
import uk.heatherherbert.outofshot.domain.model.ProjectState
import uk.heatherherbert.outofshot.domain.model.VideoClip
import uk.heatherherbert.outofshot.ui.common.rememberMediaThumbnail
import uk.heatherherbert.outofshot.ui.theme.PolyculeColors
import uk.heatherherbert.outofshot.util.TimecodeFormatter

private const val BASE_DP_PER_SECOND = 48f

/**
 * Multi-track timeline mirroring InShot's bottom strip: fixed `+` and Mute controls on the left,
 * timecode ruler, stacked overlay/effect/audio bars, main video track with thumbnails, and a
 * synced playhead indicator that scrolls smoothly during playback and scrubs when dragged.
 */
@Composable
fun TimelinePanel(
    project: ProjectState,
    playheadMs: Long,
    isPlaying: Boolean,
    timelineZoom: Float,
    selectedClipId: String?,
    selectedOverlayId: String?,
    selectedAudioId: String?,
    selectedEffectId: String?,
    onSeek: (Long) -> Unit,
    onAddClip: () -> Unit,
    onToggleMuteAll: () -> Unit,
    onSelectClip: (String) -> Unit,
    onSelectOverlay: (String) -> Unit,
    onSelectAudio: (String) -> Unit,
    onSelectEffect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val totalMs = TimelineOperations.totalDurationMs(project).coerceAtLeast(1_000L)
    val dpPerSecond = (BASE_DP_PER_SECOND * timelineZoom).coerceIn(24f, 140f)
    val totalWidthDp = ((totalMs / 1_000f) * dpPerSecond).coerceAtLeast(180f).dp
    val scrollState = rememberScrollState()
    val density = LocalDensity.current

    // Keep timeline scrolled under the playhead while playing.
    LaunchedEffect(playheadMs, isPlaying, dpPerSecond) {
        if (isPlaying || !scrollState.isScrollInProgress) {
            val targetPx = with(density) {
                ((playheadMs / 1_000f) * dpPerSecond).dp.toPx().roundToInt()
            }
            if (kotlin.math.abs(scrollState.value - targetPx) > 2) {
                scrollState.scrollTo(targetPx.coerceIn(0, scrollState.maxValue))
            }
        }
    }

    // Scrub playhead only when the user manually drags the timeline while paused.
    LaunchedEffect(scrollState, dpPerSecond, totalMs, isPlaying) {
        snapshotFlow { scrollState.value to scrollState.isScrollInProgress }
            .collect { (scrollPx, dragging) ->
                if (dragging && !isPlaying) {
                    val currentMs = with(density) {
                        val dpValue = scrollPx.toDp().value
                        ((dpValue / dpPerSecond) * 1_000f).toLong().coerceIn(0L, totalMs)
                    }
                    onSeek(currentMs)
                }
            }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(182.dp)
            .background(PolyculeColors.WarmDarkElevated)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .width(64.dp)
                .fillMaxHeight()
                .padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(PolyculeColors.TransPink)
                    .clickable(onClick = onAddClip),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(R.string.editor_add_clip_cd),
                    tint = PolyculeColors.WarmDark,
                )
            }
            Text(
                text = if (project.clipAudioMuted) {
                    stringResource(R.string.editor_unmute_clip)
                } else {
                    stringResource(R.string.editor_mute_clip)
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (project.clipAudioMuted) {
                    PolyculeColors.ErrorWarm
                } else {
                    PolyculeColors.MutedOnDark
                },
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onToggleMuteAll)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        ) {
            Column(
                modifier = Modifier
                    .horizontalScroll(scrollState)
                    .padding(end = 260.dp),
            ) {
                // Timecode ruler.
                Row(
                    modifier = Modifier
                        .width(totalWidthDp)
                        .height(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val tickSeconds = (totalMs / 2_000L).toInt().coerceAtLeast(1)
                    for (i in 0..tickSeconds) {
                        Text(
                            text = TimecodeFormatter.formatShort(i * 2_000L),
                            style = MaterialTheme.typography.labelSmall,
                            color = PolyculeColors.MutedOnDark,
                            modifier = Modifier.width((dpPerSecond * 2f).dp),
                        )
                    }
                }

                // Effect lane.
                if (project.effectRanges.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .width(totalWidthDp)
                            .height(24.dp),
                    ) {
                        project.effectRanges.forEach { effect ->
                            val xDp = ((effect.startMs / 1_000f) * dpPerSecond).dp
                            val wDp = ((effect.durationMs / 1_000f) * dpPerSecond)
                                .coerceAtLeast(36f).dp
                            TimelinePill(
                                label = effect.effect.label,
                                color = PolyculeColors.TrackEffect,
                                isSelected = effect.id == selectedEffectId,
                                onClick = { onSelectEffect(effect.id) },
                                modifier = Modifier
                                    .offset(x = xDp)
                                    .width(wDp)
                                    .height(20.dp),
                            )
                        }
                    }
                }

                // Overlay lane (Text, Sticker, Doodle, PIP, Captions).
                if (project.overlays.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .width(totalWidthDp)
                            .height(26.dp),
                    ) {
                        project.overlays.forEach { overlay ->
                            val xDp = ((overlay.startMs / 1_000f) * dpPerSecond).dp
                            val wDp = ((overlay.durationMs / 1_000f) * dpPerSecond)
                                .coerceAtLeast(36f).dp
                            val pillColor = when (overlay) {
                                is OverlayItem.Caption -> PolyculeColors.TrackCaption
                                else -> PolyculeColors.TrackOverlay
                            }
                            val label = when (overlay) {
                                is OverlayItem.Text -> overlay.text
                                is OverlayItem.Sticker -> overlay.emojiOrLabel
                                is OverlayItem.Doodle -> "Doodle"
                                is OverlayItem.Pip -> "PIP"
                                is OverlayItem.Caption -> overlay.text
                            }
                            TimelinePill(
                                label = label,
                                color = pillColor,
                                isSelected = overlay.id == selectedOverlayId,
                                onClick = { onSelectOverlay(overlay.id) },
                                modifier = Modifier
                                    .offset(x = xDp)
                                    .width(wDp)
                                    .height(22.dp),
                            )
                        }
                    }
                }

                // Audio lane.
                if (project.audioClips.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .width(totalWidthDp)
                            .height(26.dp),
                    ) {
                        project.audioClips.forEach { audio ->
                            val xDp = ((audio.timelineStartMs / 1_000f) * dpPerSecond).dp
                            val wDp = ((audio.effectiveDurationMs / 1_000f) * dpPerSecond)
                                .coerceAtLeast(42f).dp
                            TimelinePill(
                                label = audio.title,
                                color = PolyculeColors.TrackAudio,
                                isSelected = audio.id == selectedAudioId,
                                onClick = { onSelectAudio(audio.id) },
                                modifier = Modifier
                                    .offset(x = xDp)
                                    .width(wDp)
                                    .height(22.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Main video track with thumbnails.
                Row(
                    modifier = Modifier.height(52.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    project.videoClips.forEach { clip ->
                        val widthDp = ((clip.effectiveDurationMs / 1_000f) * dpPerSecond)
                            .coerceAtLeast(56f).dp
                        VideoClipBlock(
                            clip = clip,
                            isSelected = clip.id == selectedClipId,
                            onClick = { onSelectClip(clip.id) },
                            modifier = Modifier
                                .width(widthDp)
                                .height(50.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${TimecodeFormatter.formatWithTenths(playheadMs)} / " +
                        TimecodeFormatter.formatWithTenths(totalMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = PolyculeColors.MutedOnDark,
                )
            }

            // Crisp playhead indicator line with rounded top cap.
            Column(
                modifier = Modifier.fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 8.dp, height = 8.dp)
                        .clip(CircleShape)
                        .background(PolyculeColors.TransBlue),
                )
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .weight(1f)
                        .background(PolyculeColors.White),
                )
            }
        }
    }
}

@Composable
private fun VideoClipBlock(
    clip: VideoClip,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val thumb = rememberMediaThumbnail(uriString = clip.uriString, kind = clip.kind)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (clip.isMissing) {
                    PolyculeColors.ErrorWarm.copy(alpha = 0.25f)
                } else {
                    PolyculeColors.WarmDarkSurface
                },
            )
            .border(
                width = if (isSelected) 2.5.dp else 1.dp,
                color = if (isSelected) {
                    PolyculeColors.TransBlue
                } else {
                    PolyculeColors.MutedOnDark.copy(alpha = 0.3f)
                },
                shape = RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (thumb != null) {
            Image(
                bitmap = thumb,
                contentDescription = clip.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PolyculeColors.WarmDark.copy(alpha = 0.42f)),
            )
        }
        Column(modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = clip.displayName,
                style = MaterialTheme.typography.labelSmall,
                color = PolyculeColors.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = TimecodeFormatter.formatWithTenths(clip.effectiveDurationMs),
                style = MaterialTheme.typography.labelSmall,
                color = PolyculeColors.TransBlue,
            )
        }
    }
}

@Composable
private fun TimelinePill(
    label: String,
    color: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = if (isSelected) 1f else 0.85f))
            .border(
                width = if (isSelected) 2.dp else 0.dp,
                color = if (isSelected) PolyculeColors.White else color,
                shape = RoundedCornerShape(8.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = PolyculeColors.WarmDark,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
