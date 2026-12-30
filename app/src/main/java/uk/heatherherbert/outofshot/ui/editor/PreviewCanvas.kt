package uk.heatherherbert.outofshot.ui.editor

import android.os.Build
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.FrameLayout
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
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
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import uk.heatherherbert.outofshot.R
import uk.heatherherbert.outofshot.domain.editor.TimelineOperations
import uk.heatherherbert.outofshot.domain.model.CanvasBackground
import uk.heatherherbert.outofshot.domain.model.CanvasFitMode
import uk.heatherherbert.outofshot.domain.model.ColorAdjustments
import uk.heatherherbert.outofshot.domain.model.DoodleBrush
import uk.heatherherbert.outofshot.domain.model.EffectRange
import uk.heatherherbert.outofshot.domain.model.FilterConfig
import uk.heatherherbert.outofshot.domain.model.FilterPreset
import uk.heatherherbert.outofshot.domain.model.MediaKind
import uk.heatherherbert.outofshot.domain.model.OverlayFont
import uk.heatherherbert.outofshot.domain.model.OverlayItem
import uk.heatherherbert.outofshot.domain.model.PipBlendMode
import uk.heatherherbert.outofshot.domain.model.PipMaskShape
import uk.heatherherbert.outofshot.domain.model.ProjectState
import uk.heatherherbert.outofshot.domain.model.VideoEffectType
import uk.heatherherbert.outofshot.ui.common.rememberMediaThumbnail
import uk.heatherherbert.outofshot.ui.theme.BangersFontFamily
import uk.heatherherbert.outofshot.ui.theme.FredokaFontFamily
import uk.heatherherbert.outofshot.ui.theme.NunitoSansFontFamily
import uk.heatherherbert.outofshot.ui.theme.PolyculeColors

/**
 * Live portrait composition preview combining Media3 ExoPlayer video playback, real-time visual
 * effects & colour filters, and interactive drag/pinch/rotate/stretch/skew overlay layers.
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

    LaunchedEffect(
        isPlaying,
        activeClip?.speed,
        activeClip?.volume,
        activeClip?.isReversed,
        project.clipAudioMuted,
    ) {
        player.setPlaybackSpeed(activeClip?.speed ?: 1.0f)
        player.volume = if (
            project.clipAudioMuted ||
            activeClip?.isMuted == true ||
            activeClip?.isReversed == true
        ) {
            0f
        } else {
            activeClip?.volume ?: 1.0f
        }
        // Reversed playback steps frames backward via seekTo on each playhead tick.
        player.playWhenReady = isPlaying && activeClip?.isReversed != true
    }

    LaunchedEffect(playheadMs, activeClipStartMs, isPlaying, activeClip?.isReversed) {
        if (activeClip?.kind == MediaKind.VIDEO && (!isPlaying || activeClip.isReversed)) {
            val offsetInClip = (playheadMs - activeClipStartMs).coerceAtLeast(0L)
            val sourcePosMs = TimelineOperations.resolveClipPlaybackPositionMs(
                clip = activeClip,
                offsetWithinClipMs = offsetInClip,
            )
            // MediaItem clipping starts at trimStartMs, so ExoPlayer position is relative to it.
            val playerLocalMs = (sourcePosMs - activeClip.trimStartMs).coerceAtLeast(0L)
            player.seekTo(playerLocalMs)
        }
    }

    val aspectRatio =
        (project.canvas.aspectRatio.widthRatio / project.canvas.aspectRatio.heightRatio)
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

    // Compute live motion/blur transform from active timed effects.
    val liveEffectTransform = remember(activeEffects, playheadMs) {
        computeLiveEffectTransform(activeEffects, playheadMs)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable { onSelectOverlay(null) },
        contentAlignment = Alignment.Center,
    ) {
        val blurModifier = if (
            liveEffectTransform.blurRadiusDp > 0f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        ) {
            Modifier.blur(liveEffectTransform.blurRadiusDp.dp)
        } else {
            Modifier
        }

        Box(
            modifier = Modifier
                .aspectRatio(aspectRatio)
                .clip(RoundedCornerShape(12.dp))
                .background(backgroundColor)
                .border(1.dp, PolyculeColors.WarmDarkSurface, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(blurModifier)
                    .graphicsLayer {
                        scaleX = liveEffectTransform.scale
                        scaleY = liveEffectTransform.scale
                        translationX = liveEffectTransform.translateX
                        translationY = liveEffectTransform.translateY
                        rotationZ = liveEffectTransform.rotationDeg
                    },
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
                            (
                                LayoutInflater.from(ctx).inflate(
                                    R.layout.view_texture_player,
                                    FrameLayout(ctx),
                                    false,
                                ) as PlayerView
                                ).apply {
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
                    val imageThumb = if (activeClip.kind == MediaKind.IMAGE &&
                        !activeClip.isMissing
                    ) {
                        rememberMediaThumbnail(
                            uriString = activeClip.uriString,
                            kind = MediaKind.IMAGE,
                        )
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
            }

            // Real-time colour filter, adjustment, and effect visual overlays.
            LiveVisualEffectsOverlay(
                filter = project.globalFilter,
                adjustments = project.globalAdjustments,
                activeEffects = activeEffects,
                playheadMs = playheadMs,
            )

            if (activeClip?.isReversed == true) {
                Text(
                    text = "REV",
                    style = MaterialTheme.typography.labelSmall,
                    color = PolyculeColors.WarmDark,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(PolyculeColors.TransPink)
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
                        playheadMs = playheadMs,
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

internal data class LiveEffectTransform(
    val scale: Float = 1f,
    val translateX: Float = 0f,
    val translateY: Float = 0f,
    val rotationDeg: Float = 0f,
    val blurRadiusDp: Float = 0f,
)

internal fun computeLiveEffectTransform(
    effects: List<EffectRange>,
    playheadMs: Long,
): LiveEffectTransform {
    var scale = 1f
    var tx = 0f
    var ty = 0f
    var rot = 0f
    var blur = 0f

    effects.forEach { range ->
        val progress = (
            (playheadMs - range.startMs).toFloat() /
                range.durationMs.coerceAtLeast(1L).toFloat()
            ).coerceIn(0f, 1f)
        val strength = range.intensity.coerceIn(0.2f, 1f)
        when (range.effect) {
            VideoEffectType.ZOOM_IN -> scale *= (1f + 0.45f * strength * progress)

            VideoEffectType.ZOOM_OUT -> scale *= (1f + 0.45f * strength * (1f - progress))

            VideoEffectType.TREMBLE -> {
                val phase = (playheadMs % 140L) / 140f * 2f * PI.toFloat()
                tx += sin(phase) * 24f * strength
                ty += sin(phase * 1.7f) * 18f * strength
                rot += sin(phase * 1.3f) * 4.0f * strength
            }

            VideoEffectType.VHS -> {
                val jitter = sin((playheadMs % 120L) / 120f * 2f * PI.toFloat())
                tx += jitter * 8f * strength
            }

            VideoEffectType.RGB_SPLIT -> {
                val glitch = sin((playheadMs % 90L) / 90f * 2f * PI.toFloat())
                tx += glitch * 12f * strength
                scale *= (1f + 0.04f * strength)
            }

            VideoEffectType.PULSE -> {
                val beat = sin((playheadMs % 450L) / 450f * PI.toFloat())
                scale *= (1f + 0.22f * strength * beat)
            }

            VideoEffectType.SOFT_BLUR -> blur = maxOf(blur, 14f * strength)

            else -> Unit
        }
    }
    return LiveEffectTransform(
        scale = scale,
        translateX = tx,
        translateY = ty,
        rotationDeg = rot,
        blurRadiusDp = blur,
    )
}

@Composable
private fun LiveVisualEffectsOverlay(
    filter: FilterConfig,
    adjustments: ColorAdjustments,
    activeEffects: List<EffectRange>,
    playheadMs: Long,
) {
    // Filter tint scrim.
    val filterOverlay = when (filter.preset) {
        FilterPreset.ORIGINAL -> Color.Transparent
        FilterPreset.BRIGHT -> Color.White.copy(alpha = 0.16f * filter.intensity)
        FilterPreset.BLUSH -> PolyculeColors.TransPink.copy(alpha = 0.22f * filter.intensity)
        FilterPreset.LATTE -> Color(0xFFD4A373).copy(alpha = 0.22f * filter.intensity)
        FilterPreset.VINTAGE -> Color(0xFF9C7A4C).copy(alpha = 0.26f * filter.intensity)
        FilterPreset.MOODY -> Color(0xFF1A142B).copy(alpha = 0.32f * filter.intensity)
        FilterPreset.CREAM -> Color(0xFFFFF3E0).copy(alpha = 0.20f * filter.intensity)
        FilterPreset.MINT -> Color(0xFF80CBC4).copy(alpha = 0.20f * filter.intensity)
        FilterPreset.AMBER -> Color(0xFFFFB74D).copy(alpha = 0.24f * filter.intensity)
        FilterPreset.MONO -> Color(0xFF2B2B2B).copy(alpha = 0.45f * filter.intensity)
    }
    if (filterOverlay.alpha > 0f) {
        Box(modifier = Modifier.fillMaxSize().background(filterOverlay))
    }

    // Manual Lightness / Warmth / Fade preview scrims.
    if (adjustments.lightness > 0f) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White.copy(alpha = (adjustments.lightness * 0.35f))),
        )
    } else if (adjustments.lightness < 0f) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = (-adjustments.lightness * 0.45f))),
        )
    }
    if (adjustments.warmth > 0f) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFFF9800).copy(alpha = adjustments.warmth * 0.22f)),
        )
    } else if (adjustments.warmth < 0f) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PolyculeColors.TransBlue.copy(alpha = -adjustments.warmth * 0.22f)),
        )
    }
    if (adjustments.fade > 0f) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF5A5468).copy(alpha = adjustments.fade * 0.35f)),
        )
    }

    // Timed visual effects (RGB Split, VHS scanlines, White/Black Fade, Warm Grain, Noir).
    activeEffects.forEach { range ->
        val progress = (
            (playheadMs - range.startMs).toFloat() /
                range.durationMs.coerceAtLeast(1L).toFloat()
            ).coerceIn(0f, 1f)
        val strength = range.intensity.coerceIn(0.1f, 1f)
        when (range.effect) {
            VideoEffectType.WHITE_FADE -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = progress * strength)),
                )
            }

            VideoEffectType.BLACK_FADE -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = progress * strength)),
                )
            }

            VideoEffectType.RGB_SPLIT -> {
                val shift = ((playheadMs / 70L) % 2L == 0L)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val bandH = size.height / 6f
                    drawRect(
                        color = PolyculeColors.TransBlue.copy(alpha = 0.42f * strength),
                        topLeft = Offset(if (shift) 14f else -14f, bandH * 1.5f),
                        size = size.copy(height = bandH),
                    )
                    drawRect(
                        color = PolyculeColors.TransPink.copy(alpha = 0.42f * strength),
                        topLeft = Offset(if (shift) -14f else 14f, bandH * 3.8f),
                        size = size.copy(height = bandH),
                    )
                    drawRect(
                        color = Color(0xFF00E5FF).copy(alpha = 0.18f * strength),
                        topLeft = Offset(0f, 0f),
                        size = size.copy(width = 12f),
                    )
                    drawRect(
                        color = Color(0xFFFF4081).copy(alpha = 0.18f * strength),
                        topLeft = Offset(size.width - 12f, 0f),
                        size = size.copy(width = 12f),
                    )
                }
            }

            VideoEffectType.VHS -> {
                val trackingRatio = ((playheadMs % 1_800L) / 1_800f)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Retro purple/cyan VHS colour cast.
                    drawRect(
                        color = Color(0xFF311B92).copy(alpha = 0.22f * strength),
                    )
                    // Bold CRT scanlines.
                    var y = 0f
                    while (y < size.height) {
                        drawLine(
                            color = Color.Black.copy(alpha = 0.48f * strength),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 3f,
                        )
                        y += 9f
                    }
                    // Rolling VHS tracking distortion bar.
                    val barY = trackingRatio * size.height
                    drawRect(
                        color = Color.White.copy(alpha = 0.34f * strength),
                        topLeft = Offset(0f, barY),
                        size = size.copy(height = 18f),
                    )
                    drawRect(
                        color = PolyculeColors.TransBlue.copy(alpha = 0.32f * strength),
                        topLeft = Offset(0f, (barY + 18f).coerceAtMost(size.height)),
                        size = size.copy(height = 8f),
                    )
                }
            }

            VideoEffectType.WARM_GRAIN -> {
                val seed = (playheadMs / 60L).toInt()
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(color = Color(0xFFFFA726).copy(alpha = 0.28f * strength))
                    for (i in 0 until 45) {
                        val px = ((i * 73 + seed * 31) % 100) / 100f * size.width
                        val py = ((i * 41 + seed * 19) % 100) / 100f * size.height
                        drawCircle(
                            color = Color.White.copy(alpha = 0.35f * strength),
                            radius = 2.5f,
                            center = Offset(px, py),
                        )
                    }
                }
            }

            VideoEffectType.SEPIA_NOIR -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF3E2723).copy(alpha = 0.52f * strength)),
                )
            }

            else -> Unit
        }
    }
}

@Composable
private fun InteractiveOverlayLayer(
    overlay: OverlayItem,
    playheadMs: Long,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onTransform: (Float, Float, Float, Float) -> Unit,
) {
    val borderColor = if (isSelected) PolyculeColors.TransBlue else Color.Transparent
    val evaluated = TimelineOperations.evaluateOverlayTransformAt(overlay, playheadMs)
    val pipStretchX = if (overlay is OverlayItem.Pip) overlay.scaleX else 1f
    val pipStretchY = if (overlay is OverlayItem.Pip) overlay.scaleY else 1f
    val pipSkewX = if (overlay is OverlayItem.Pip) overlay.skewX else 0f
    val pipSkewY = if (overlay is OverlayItem.Pip) overlay.skewY else 0f

    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    x = (evaluated.offsetX * 260f).roundToInt(),
                    y = (evaluated.offsetY * 360f).roundToInt(),
                )
            }
            .graphicsLayer {
                scaleX = evaluated.scale * pipStretchX
                scaleY = evaluated.scale * pipStretchY
                rotationZ = evaluated.rotationDegrees
                alpha = evaluated.opacity
            }
            .drawWithContent {
                if (pipSkewX != 0f || pipSkewY != 0f) {
                    drawIntoCanvas { canvas ->
                        canvas.nativeCanvas.save()
                        canvas.nativeCanvas.skew(pipSkewX, pipSkewY)
                        drawContent()
                        canvas.nativeCanvas.restore()
                    }
                } else {
                    drawContent()
                }
            }
            .border(1.5.dp, borderColor, RoundedCornerShape(8.dp))
            .clickable(onClick = onSelect)
            .pointerInput(overlay.id) {
                detectTransformGestures { _, pan, zoom, rotation ->
                    onTransform(pan.x / 260f, pan.y / 360f, zoom, rotation)
                }
            }
            .padding(horizontal = 6.dp, vertical = 4.dp),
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
                val imageSticker = overlay.imageUriString?.let { uri ->
                    rememberMediaThumbnail(uriString = uri, kind = MediaKind.IMAGE)
                }
                if (imageSticker != null) {
                    Image(
                        bitmap = imageSticker,
                        contentDescription = overlay.emojiOrLabel,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(96.dp),
                    )
                } else {
                    Text(
                        text = overlay.emojiOrLabel,
                        fontSize = 44.sp,
                    )
                }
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
                val pipBitmap = rememberMediaThumbnail(
                    uriString = overlay.uriString,
                    kind = overlay.kind,
                )
                val maskShape = when (overlay.maskShape) {
                    PipMaskShape.NONE -> RoundedCornerShape(0.dp)
                    PipMaskShape.ROUNDED -> RoundedCornerShape(14.dp)
                    PipMaskShape.CIRCLE -> CircleShape
                    PipMaskShape.PILL -> RoundedCornerShape(50)
                }
                val blendFilter = when (overlay.blendMode) {
                    PipBlendMode.NORMAL -> null

                    PipBlendMode.SCREEN -> ColorFilter.tint(
                        Color.White.copy(alpha = 0.22f),
                        BlendMode.Screen,
                    )

                    PipBlendMode.MULTIPLY -> ColorFilter.tint(
                        PolyculeColors.WarmDarkElevated.copy(alpha = 0.35f),
                        BlendMode.Multiply,
                    )

                    PipBlendMode.OVERLAY -> ColorFilter.tint(
                        PolyculeColors.TransPink.copy(alpha = 0.25f),
                        BlendMode.Overlay,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(width = 160.dp, height = 160.dp)
                        .clip(maskShape)
                        .background(
                            if (overlay.chromaKey.enabled) {
                                Color.Transparent
                            } else {
                                PolyculeColors.WarmDarkSurface
                            },
                        )
                        .border(2.dp, PolyculeColors.TransPink, maskShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (pipBitmap != null) {
                        Image(
                            bitmap = pipBitmap,
                            contentDescription = overlay.displayName,
                            contentScale = ContentScale.Crop,
                            colorFilter = blendFilter,
                            alpha = if (overlay.chromaKey.enabled) {
                                (1f - overlay.chromaKey.similarity * 0.4f).coerceIn(0.4f, 1f)
                            } else {
                                1f
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Text(
                            text = overlay.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = PolyculeColors.White,
                            modifier = Modifier.padding(8.dp),
                        )
                    }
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
                    color = strokeColor.copy(alpha = stroke.opacity * 0.35f),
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
