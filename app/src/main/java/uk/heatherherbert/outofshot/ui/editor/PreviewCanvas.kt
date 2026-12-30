package uk.heatherherbert.outofshot.ui.editor

import android.view.ViewGroup
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlin.math.roundToInt
import uk.heatherherbert.outofshot.R
import uk.heatherherbert.outofshot.domain.editor.TimelineOperations
import uk.heatherherbert.outofshot.domain.model.CanvasBackground
import uk.heatherherbert.outofshot.domain.model.CanvasFitMode
import uk.heatherherbert.outofshot.domain.model.DoodleBrush
import uk.heatherherbert.outofshot.domain.model.MediaKind
import uk.heatherherbert.outofshot.domain.model.OverlayFont
import uk.heatherherbert.outofshot.domain.model.OverlayItem
import uk.heatherherbert.outofshot.domain.model.ProjectState
import uk.heatherherbert.outofshot.ui.common.rememberMediaThumbnail
import uk.heatherherbert.outofshot.ui.theme.BangersFontFamily
import uk.heatherherbert.outofshot.ui.theme.FredokaFontFamily
import uk.heatherherbert.outofshot.ui.theme.NunitoSansFontFamily
import uk.heatherherbert.outofshot.ui.theme.PolyculeColors

/**
 * Live portrait composition preview combining Media3 ExoPlayer video playback with interactive
 * drag/pinch/rotate overlay layers (Text, Stickers, Doodles, PIP, Captions).
 */
@UnstableApi
@Composable
fun PreviewCanvas(
    project: ProjectState,
    playheadMs: Long,
    isPlaying: Boolean,
    selectedOverlayId: String?,
    onSelectOverlay: (String?) -> Unit,
    onTransformOverlay: (String, Float, Float, Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            player.release()
        }
    }

    val activeClipIndex = TimelineOperations.findClipIndexAt(project.videoClips, playheadMs)
    val activeClip = activeClipIndex?.let { project.videoClips.getOrNull(it) }
    val activeClipStartMs = remember(project.videoClips, activeClipIndex) {
        if (activeClipIndex == null) {
            0L
        } else {
            TimelineOperations.clipOffsetsMs(project.videoClips).getOrElse(activeClipIndex) { 0L }
        }
    }

    LaunchedEffect(
        activeClip?.id,
        activeClip?.uriString,
        activeClip?.trimStartMs,
        activeClip?.trimEndMs,
    ) {
        if (activeClip != null && activeClip.kind == MediaKind.VIDEO && !activeClip.isMissing) {
            val item = MediaItem.Builder()
                .setUri(activeClip.uriString.toUri())
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(activeClip.trimStartMs)
                        .setEndPositionMs(activeClip.trimEndMs)
                        .build(),
                )
                .build()
            player.setMediaItem(item)
            player.prepare()
        } else {
            player.clearMediaItems()
        }
    }

    LaunchedEffect(isPlaying, activeClip?.speed, activeClip?.volume, project.clipAudioMuted) {
        player.setPlaybackSpeed(activeClip?.speed ?: 1.0f)
        player.volume = if (project.clipAudioMuted || activeClip?.isMuted == true) {
            0f
        } else {
            activeClip?.volume ?: 1.0f
        }
        player.playWhenReady = isPlaying
    }

    LaunchedEffect(playheadMs, activeClipStartMs, isPlaying) {
        if (!isPlaying && activeClip?.kind == MediaKind.VIDEO) {
            val localMs = (playheadMs - activeClipStartMs).coerceAtLeast(0L)
            player.seekTo(localMs)
        }
    }

    val aspectRatio = (
        project.canvas.aspectRatio.widthRatio /
            project.canvas.aspectRatio.heightRatio
        )
        .coerceIn(0.4f, 2.5f)
    val backgroundColor = when (val bg = project.canvas.background) {
        is CanvasBackground.ColorFill -> Color(bg.argbColor.toULong() shr 32)
        is CanvasBackground.BlurredFrame -> PolyculeColors.WarmDarkElevated
    }
    val visibleOverlays = remember(project.overlays, playheadMs) {
        project.overlays
            .filter { playheadMs in it.startMs..it.endMs }
            .sortedBy { it.zIndex }
    }
    val activeEffects = remember(project.effectRanges, playheadMs) {
        project.effectRanges.filter { playheadMs in it.startMs..it.endMs }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable { onSelectOverlay(null) },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .aspectRatio(aspectRatio)
                .clip(RoundedCornerShape(12.dp))
                .background(backgroundColor)
                .border(1.dp, PolyculeColors.WarmDarkSurface, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (activeClip == null) {
                Text(
                    text = stringResource(R.string.editor_no_clip_preview),
                    style = MaterialTheme.typography.bodyMedium,
                    color = PolyculeColors.MutedOnDark,
                    modifier = Modifier.padding(16.dp),
                )
            } else if (activeClip.kind == MediaKind.VIDEO && !activeClip.isMissing) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                        }
                    },
                    update = { view ->
                        view.player = player
                        view.resizeMode = if (project.canvas.fitMode == CanvasFitMode.FILL) {
                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        } else {
                            AspectRatioFrameLayout.RESIZE_MODE_FIT
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            rotationZ = activeClip.rotationDegrees.toFloat()
                            scaleX = (if (activeClip.flipHorizontal) -1f else 1f) *
                                activeClip.cropZoom
                            scaleY = (if (activeClip.flipVertical) -1f else 1f) *
                                activeClip.cropZoom
                        },
                )
            } else {
                val imageThumb = if (activeClip.kind == MediaKind.IMAGE && !activeClip.isMissing) {
                    rememberMediaThumbnail(uriString = activeClip.uriString, kind = MediaKind.IMAGE)
                } else {
                    null
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            if (activeClip.kind == MediaKind.BLANK) {
                                Color(activeClip.blankColorArgb)
                            } else {
                                PolyculeColors.WarmDarkElevated
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (imageThumb != null) {
                        Image(
                            bitmap = imageThumb,
                            contentDescription = activeClip.displayName,
                            contentScale = if (project.canvas.fitMode == CanvasFitMode.FILL) {
                                ContentScale.Crop
                            } else {
                                ContentScale.Fit
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    rotationZ = activeClip.rotationDegrees.toFloat()
                                    scaleX = (if (activeClip.flipHorizontal) -1f else 1f) *
                                        activeClip.cropZoom
                                    scaleY = (if (activeClip.flipVertical) -1f else 1f) *
                                        activeClip.cropZoom
                                },
                        )
                    } else {
                        Text(
                            text = if (activeClip.isMissing) {
                                stringResource(R.string.home_missing_media_badge)
                            } else {
                                activeClip.displayName
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = if (activeClip.isMissing) {
                                PolyculeColors.ErrorWarm
                            } else {
                                PolyculeColors.TransPink
                            },
                        )
                    }
                }
            }

            if (activeEffects.isNotEmpty()) {
                Text(
                    text = activeEffects.last().effect.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = PolyculeColors.WarmDark,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(PolyculeColors.TransBlue.copy(alpha = 0.88f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }

            visibleOverlays.forEach { overlay ->
                val isSelected = overlay.id == selectedOverlayId
                when (overlay) {
                    is OverlayItem.Doodle -> DoodlePreviewLayer(
                        overlay = overlay,
                        isSelected = isSelected,
                        onSelect = { onSelectOverlay(overlay.id) },
                    )

                    else -> InteractiveOverlayLayer(
                        overlay = overlay,
                        isSelected = isSelected,
                        onSelect = { onSelectOverlay(overlay.id) },
                        onTransform = { dx, dy, zoom, rot ->
                            onTransformOverlay(
                                overlay.id,
                                overlay.offsetX + dx,
                                overlay.offsetY + dy,
                                overlay.scale * zoom,
                                overlay.rotationDegrees + rot,
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun InteractiveOverlayLayer(
    overlay: OverlayItem,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onTransform: (Float, Float, Float, Float) -> Unit,
) {
    val borderColor = if (isSelected) PolyculeColors.TransBlue else Color.Transparent
    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    x = (overlay.offsetX * 260f).roundToInt(),
                    y = (overlay.offsetY * 360f).roundToInt(),
                )
            }
            .graphicsLayer {
                scaleX = overlay.scale
                scaleY = overlay.scale
                rotationZ = overlay.rotationDegrees
                alpha = overlay.opacity
            }
            .border(1.5.dp, borderColor, RoundedCornerShape(8.dp))
            .clickable(onClick = onSelect)
            .pointerInput(overlay.id) {
                detectTransformGestures { _, pan, zoom, rotation ->
                    onTransform(pan.x / 260f, pan.y / 360f, zoom, rotation)
                }
            }
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        when (overlay) {
            is OverlayItem.Text -> {
                val fontFamily = overlay.font.toFontFamily()
                Text(
                    text = overlay.text,
                    fontFamily = fontFamily,
                    fontSize = overlay.fontSizeSp.sp,
                    color = Color(overlay.textColorArgb),
                    modifier = if (overlay.useBackgroundPill) {
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(overlay.backgroundColorArgb))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    } else {
                        Modifier
                    },
                )
            }

            is OverlayItem.Sticker -> {
                Text(
                    text = overlay.emojiOrLabel,
                    fontSize = 44.sp,
                )
            }

            is OverlayItem.Caption -> {
                Text(
                    text = overlay.text,
                    fontFamily = overlay.font.toFontFamily(),
                    fontSize = 18.sp,
                    color = Color(overlay.template.textColorArgb),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(overlay.template.backgroundColorArgb))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }

            is OverlayItem.Pip -> {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(PolyculeColors.WarmDarkSurface)
                        .border(2.dp, PolyculeColors.TransPink, RoundedCornerShape(10.dp))
                        .padding(horizontal = 16.dp, vertical = 22.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "PIP: ${overlay.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = PolyculeColors.White,
                    )
                }
            }

            is OverlayItem.Doodle -> Unit
        }
    }
}

@Composable
private fun DoodlePreviewLayer(
    overlay: OverlayItem.Doodle,
    isSelected: Boolean,
    onSelect: () -> Unit,
) {
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .border(
                width = if (isSelected) 1.5.dp else 0.dp,
                color = if (isSelected) PolyculeColors.TransBlue else Color.Transparent,
            )
            .clickable(onClick = onSelect),
    ) {
        overlay.strokes.forEach { stroke ->
            if (stroke.points.size < 2) {
                return@forEach
            }
            val path = Path().apply {
                moveTo(stroke.points.first().x * size.width, stroke.points.first().y * size.height)
                stroke.points.drop(1).forEach { pt ->
                    lineTo(pt.x * size.width, pt.y * size.height)
                }
            }
            val strokeColor = Color(stroke.colorArgb).copy(alpha = stroke.opacity)
            val widthPx = stroke.widthDp.dp.toPx()
            val pathEffect = if (stroke.brush == DoodleBrush.DASHED) {
                PathEffect.dashPathEffect(floatArrayOf(18f, 14f), 0f)
            } else {
                null
            }
            if (stroke.brush == DoodleBrush.GLOW) {
                drawPath(
                    path = path,
                    color = strokeColor.copy(alpha = (stroke.opacity * 0.35f)),
                    style = Stroke(
                        width = widthPx * 2.4f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }
            drawPath(
                path = path,
                color = strokeColor,
                style = Stroke(
                    width = widthPx,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                    pathEffect = pathEffect,
                ),
            )
            if (stroke.brush == DoodleBrush.ARROW) {
                val end = stroke.points.last()
                drawCircle(
                    color = strokeColor,
                    radius = widthPx * 0.9f,
                    center = Offset(end.x * size.width, end.y * size.height),
                )
            }
        }
    }
}

private fun OverlayFont.toFontFamily() = when (this) {
    OverlayFont.FREDOKA -> FredokaFontFamily
    OverlayFont.NUNITO_SANS -> NunitoSansFontFamily
    OverlayFont.BANGERS -> BangersFontFamily
}
