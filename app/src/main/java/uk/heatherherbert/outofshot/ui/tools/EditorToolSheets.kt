package uk.heatherherbert.outofshot.ui.tools

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.media3.common.util.UnstableApi
import uk.heatherherbert.outofshot.R
import uk.heatherherbert.outofshot.data.media.DeviceAudioItem
import uk.heatherherbert.outofshot.domain.model.AspectRatioPreset
import uk.heatherherbert.outofshot.domain.model.CanvasBackground
import uk.heatherherbert.outofshot.domain.model.CanvasFitMode
import uk.heatherherbert.outofshot.domain.model.CaptionTemplate
import uk.heatherherbert.outofshot.domain.model.ChromaKeyConfig
import uk.heatherherbert.outofshot.domain.model.ColorAdjustments
import uk.heatherherbert.outofshot.domain.model.DoodleBrush
import uk.heatherherbert.outofshot.domain.model.DoodleStroke
import uk.heatherherbert.outofshot.domain.model.EffectCategory
import uk.heatherherbert.outofshot.domain.model.ExportConfig
import uk.heatherherbert.outofshot.domain.model.FilterPreset
import uk.heatherherbert.outofshot.domain.model.NormalizedPoint
import uk.heatherherbert.outofshot.domain.model.OverlayAnimation
import uk.heatherherbert.outofshot.domain.model.OverlayFont
import uk.heatherherbert.outofshot.domain.model.OverlayItem
import uk.heatherherbert.outofshot.domain.model.PipBlendMode
import uk.heatherherbert.outofshot.domain.model.PipMaskShape
import uk.heatherherbert.outofshot.domain.model.SpeedCurvePreset
import uk.heatherherbert.outofshot.domain.model.TransitionType
import uk.heatherherbert.outofshot.domain.model.VideoEffectType
import uk.heatherherbert.outofshot.media.DeviceEncoderCapabilities
import uk.heatherherbert.outofshot.media.ExportUiState
import uk.heatherherbert.outofshot.ui.editor.EditorToolSheet
import uk.heatherherbert.outofshot.ui.editor.EditorUiState
import uk.heatherherbert.outofshot.ui.editor.EditorViewModel
import uk.heatherherbert.outofshot.ui.icons.EditorIcons
import uk.heatherherbert.outofshot.ui.theme.PolyculeColors
import uk.heatherherbert.outofshot.util.StorageEstimator
import uk.heatherherbert.outofshot.util.TimecodeFormatter

private val BUNDLED_STICKERS = listOf(
    "🔥",
    "🏳️‍⚧️",
    "✨",
    "💖",
    "😂",
    "👏",
    "🎉",
    "👀",
    "🌈",
    "🎬",
    "💜",
    "⭐",
)

private val PALETTE_SWATCHES = listOf(
    0xFF1F1B2EL,
    0xFF55CDFCL,
    0xFFF7A8B8L,
    0xFFFFFFFFL,
    0xFFF2EEFFL,
    0xFF2D2B35L,
)

/** Routes the active [EditorToolSheet] to its dedicated Compose bottom sheet UI. */
@OptIn(ExperimentalMaterial3Api::class)
@UnstableApi
@Composable
fun EditorToolSheetHost(
    sheet: EditorToolSheet,
    uiState: EditorUiState,
    exportState: ExportUiState,
    viewModel: EditorViewModel,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PolyculeColors.WarmDarkElevated,
        contentColor = PolyculeColors.White,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (sheet) {
                EditorToolSheet.NONE -> Unit
                EditorToolSheet.CANVAS -> CanvasSheet(uiState, viewModel)
                EditorToolSheet.AUDIO -> AudioSheet(uiState, viewModel)
                EditorToolSheet.STICKER -> StickerSheet(viewModel, onDismiss)
                EditorToolSheet.TEXT -> TextSheet(viewModel, onDismiss)
                EditorToolSheet.DOODLE -> DoodleSheet(viewModel, onDismiss)
                EditorToolSheet.EFFECT -> EffectSheet(viewModel, onDismiss)
                EditorToolSheet.FILTER -> FilterSheet(uiState, viewModel)
                EditorToolSheet.ADJUST -> AdjustSheet(uiState, viewModel)
                EditorToolSheet.SPEED -> SpeedSheet(uiState, viewModel)
                EditorToolSheet.VOLUME -> VolumeSheet(uiState, viewModel)
                EditorToolSheet.CROP -> CropSheet(uiState, viewModel)
                EditorToolSheet.TRANSITION -> TransitionSheet(uiState, viewModel, onDismiss)
                EditorToolSheet.CAPTIONS -> CaptionsSheet(uiState, viewModel, onDismiss)
                EditorToolSheet.CHROMA_KEY -> ChromaKeySheet(uiState, viewModel)
                EditorToolSheet.PIP_TRANSFORM -> PipTransformSheet(uiState, viewModel)
                EditorToolSheet.ANIMATION -> AnimationSheet(viewModel, onDismiss)
                EditorToolSheet.EXPORT -> ExportSheet(uiState, exportState, viewModel, onDismiss)
            }
        }
    }
}

@Composable
private fun SheetTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        color = PolyculeColors.White,
    )
}

@Composable
private fun ToolChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector? = null,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) PolyculeColors.TransBlue else PolyculeColors.WarmDarkSurface,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) PolyculeColors.WarmDark else PolyculeColors.TransBlue,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) PolyculeColors.WarmDark else PolyculeColors.White,
        )
    }
}

@UnstableApi
@Composable
private fun CanvasSheet(uiState: EditorUiState, viewModel: EditorViewModel) {
    SheetTitle(stringResource(R.string.tool_canvas))
    Text(stringResource(R.string.canvas_ratio), color = PolyculeColors.MutedOnDark)
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AspectRatioPreset.entries.forEach { preset ->
            ToolChip(
                label = preset.label,
                selected = uiState.project.canvas.aspectRatio == preset,
                onClick = { viewModel.updateCanvas(aspectRatio = preset) },
                icon = EditorIcons.Canvas,
            )
        }
    }
    Text(stringResource(R.string.canvas_fit), color = PolyculeColors.MutedOnDark)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ToolChip(
            label = "Fit",
            selected = uiState.project.canvas.fitMode == CanvasFitMode.FIT,
            onClick = { viewModel.updateCanvas(fitMode = CanvasFitMode.FIT) },
            icon = EditorIcons.Crop,
        )
        ToolChip(
            label = "Fill",
            selected = uiState.project.canvas.fitMode == CanvasFitMode.FILL,
            onClick = { viewModel.updateCanvas(fitMode = CanvasFitMode.FILL) },
            icon = EditorIcons.Fullscreen,
        )
    }
    Text(stringResource(R.string.canvas_background), color = PolyculeColors.MutedOnDark)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PALETTE_SWATCHES.forEach { argb ->
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(1.5.dp, PolyculeColors.White.copy(0.4f), CircleShape)
                    .clickable {
                        viewModel.updateCanvas(background = CanvasBackground.ColorFill(argb))
                    },
            )
        }
        ToolChip(
            label = stringResource(R.string.canvas_blur),
            selected = uiState.project.canvas.background is CanvasBackground.BlurredFrame,
            onClick = {
                viewModel.updateCanvas(background = CanvasBackground.BlurredFrame())
            },
        )
    }
}

@UnstableApi
@Composable
private fun AudioSheet(uiState: EditorUiState, viewModel: EditorViewModel) {
    val context = LocalContext.current
    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.addAudioClip(
                DeviceAudioItem(
                    id = System.currentTimeMillis(),
                    uriString = uri.toString(),
                    title = uri.lastPathSegment ?: "Audio",
                    artist = "",
                    durationMs = 10_000L,
                ),
            )
        }
    }
    val extractPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.extractAudioFromVideo(uri)
        }
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.toggleVoiceOverRecording()
        }
    }

    SheetTitle(stringResource(R.string.audio_title))
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ToolChip(
            label = stringResource(R.string.audio_open_file),
            selected = false,
            onClick = { audioPicker.launch(arrayOf("audio/*")) },
            icon = EditorIcons.Audio,
        )
        ToolChip(
            label = stringResource(R.string.tool_extract_audio),
            selected = false,
            onClick = { extractPicker.launch(arrayOf("video/*")) },
            icon = EditorIcons.Split,
        )
        ToolChip(
            label = if (uiState.isRecordingVoiceOver) {
                stringResource(R.string.audio_record_stop)
            } else {
                stringResource(R.string.audio_record_start)
            },
            selected = uiState.isRecordingVoiceOver,
            onClick = {
                val hasMic = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO,
                ) == PackageManager.PERMISSION_GRANTED
                if (hasMic) {
                    viewModel.toggleVoiceOverRecording()
                } else {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            icon = EditorIcons.Volume,
        )
    }
    var audioTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var previewingUri by remember { mutableStateOf<String?>(null) }
    val previewPlayer = remember { MediaPlayer() }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { previewPlayer.release() }
        }
    }

    fun togglePreview(uriString: String) {
        if (previewingUri == uriString) {
            runCatching { previewPlayer.stop() }
            previewingUri = null
        } else {
            runCatching {
                previewPlayer.reset()
                previewPlayer.setDataSource(context, uriString.toUri())
                previewPlayer.prepare()
                previewPlayer.start()
                previewPlayer.setOnCompletionListener { previewingUri = null }
                previewingUri = uriString
            }
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ToolChip(
            label = stringResource(R.string.audio_tab_music),
            selected = audioTab == 0,
            onClick = { audioTab = 0 },
            icon = EditorIcons.Audio,
        )
        ToolChip(
            label = stringResource(R.string.audio_tab_sfx),
            selected = audioTab == 1,
            onClick = { audioTab = 1 },
            icon = EditorIcons.Effect,
        )
    }

    if (audioTab == 1) {
        viewModel.bundledSfxPresets.forEach { sfx ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(PolyculeColors.WarmDarkSurface)
                    .clickable { viewModel.addBundledSfx(sfx) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = sfx.title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = PolyculeColors.White,
                    )
                    Text(
                        text = TimecodeFormatter.formatWithTenths(sfx.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = PolyculeColors.MutedOnDark,
                    )
                }
                Text(
                    text = "+",
                    style = MaterialTheme.typography.titleLarge,
                    color = PolyculeColors.TransPink,
                )
            }
        }
    } else {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            singleLine = true,
            label = { Text(stringResource(R.string.audio_search_hint)) },
            modifier = Modifier.fillMaxWidth(),
        )
        val filteredAudio = remember(uiState.deviceAudioItems, searchQuery) {
            if (searchQuery.isBlank()) {
                uiState.deviceAudioItems
            } else {
                uiState.deviceAudioItems.filter {
                    it.title.contains(searchQuery, ignoreCase = true)
                }
            }
        }
        if (filteredAudio.isEmpty()) {
            Text(
                text = stringResource(R.string.audio_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = PolyculeColors.MutedOnDark,
            )
        } else {
            filteredAudio.take(15).forEach { track ->
                val isPreviewing = previewingUri == track.uriString
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(PolyculeColors.WarmDarkSurface)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { togglePreview(track.uriString) },
                    ) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (isPreviewing) {
                                PolyculeColors.TransBlue
                            } else {
                                PolyculeColors.White
                            },
                        )
                        Text(
                            text = "${TimecodeFormatter.formatShort(track.durationMs)} • " +
                                if (isPreviewing) {
                                    stringResource(R.string.audio_preview_stop)
                                } else {
                                    stringResource(R.string.audio_preview_play)
                                },
                            style = MaterialTheme.typography.labelSmall,
                            color = PolyculeColors.MutedOnDark,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(PolyculeColors.TransPink)
                            .clickable { viewModel.addAudioClip(track) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "+",
                            style = MaterialTheme.typography.titleMedium,
                            color = PolyculeColors.WarmDark,
                        )
                    }
                }
            }
        }
    }
}

@UnstableApi
@Composable
private fun StickerSheet(viewModel: EditorViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val stickerImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            viewModel.addStickerOverlay(
                emojiOrLabel = uri.lastPathSegment ?: "Sticker",
                imageUriString = uri.toString(),
            )
            onDismiss()
        }
    }

    SheetTitle(stringResource(R.string.tool_sticker))
    OutlinedButton(
        onClick = { stickerImagePicker.launch(arrayOf("image/*")) },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(
            imageVector = EditorIcons.Sticker,
            contentDescription = null,
            tint = PolyculeColors.TransPink,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.sticker_import_image), color = PolyculeColors.TransPink)
    }
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BUNDLED_STICKERS.forEach { emoji ->
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(PolyculeColors.WarmDarkSurface)
                    .clickable {
                        viewModel.addStickerOverlay(emoji)
                        onDismiss()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(text = emoji, fontSize = 28.sp)
            }
        }
    }
}

@UnstableApi
@Composable
private fun TextSheet(viewModel: EditorViewModel, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var font by remember { mutableStateOf(OverlayFont.FREDOKA) }
    var colorArgb by remember { mutableLongStateOf(0xFFFFFFFFL) }
    var usePill by remember { mutableStateOf(true) }
    var animation by remember { mutableStateOf(OverlayAnimation.NONE) }

    SheetTitle(stringResource(R.string.tool_text))
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text(stringResource(R.string.text_placeholder)) },
        modifier = Modifier.fillMaxWidth(),
    )
    Text(stringResource(R.string.text_font), color = PolyculeColors.MutedOnDark)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OverlayFont.entries.forEach { option ->
            ToolChip(
                label = option.label,
                selected = font == option,
                onClick = { font = option },
            )
        }
    }
    Text(stringResource(R.string.text_colour), color = PolyculeColors.MutedOnDark)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PALETTE_SWATCHES.forEach { swatch ->
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color(swatch))
                    .border(
                        width = if (colorArgb == swatch) 3.dp else 1.dp,
                        color = PolyculeColors.TransBlue,
                        shape = CircleShape,
                    )
                    .clickable { colorArgb = swatch },
            )
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(stringResource(R.string.text_background))
        Switch(checked = usePill, onCheckedChange = { usePill = it })
    }
    Button(
        onClick = {
            viewModel.addTextOverlay(
                text = text,
                font = font,
                textColorArgb = colorArgb,
                backgroundColorArgb = 0xB31F1B2E,
                useBackgroundPill = usePill,
                animation = animation,
            )
            onDismiss()
        },
        enabled = text.isNotBlank(),
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(
            containerColor = PolyculeColors.TransBlue,
            contentColor = PolyculeColors.WarmDark,
        ),
    ) {
        Text(stringResource(R.string.text_add))
    }
}

@UnstableApi
@Composable
private fun DoodleSheet(viewModel: EditorViewModel, onDismiss: () -> Unit) {
    var brush by remember { mutableStateOf(DoodleBrush.SOLID) }
    var colorArgb by remember { mutableLongStateOf(0xFF55CDFCL) }
    var brushWidth by remember { mutableFloatStateOf(6f) }
    var opacity by remember { mutableFloatStateOf(1f) }
    val strokes = remember { mutableStateListOf<DoodleStroke>() }
    val undoneStrokes = remember { mutableStateListOf<DoodleStroke>() }
    val activePoints = remember { mutableStateListOf<NormalizedPoint>() }

    SheetTitle(stringResource(R.string.tool_doodle))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(PolyculeColors.WarmDark)
            .border(1.dp, PolyculeColors.TransPink, RoundedCornerShape(16.dp))
            .pointerInput(brush, colorArgb, brushWidth, opacity) {
                detectDragGestures(
                    onDragStart = { offset ->
                        activePoints.clear()
                        activePoints.add(
                            NormalizedPoint(
                                x = (offset.x / size.width).coerceIn(0f, 1f),
                                y = (offset.y / size.height).coerceIn(0f, 1f),
                            ),
                        )
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        activePoints.add(
                            NormalizedPoint(
                                x = (change.position.x / size.width).coerceIn(0f, 1f),
                                y = (change.position.y / size.height).coerceIn(0f, 1f),
                            ),
                        )
                    },
                    onDragEnd = {
                        if (activePoints.size >= 2) {
                            strokes.add(
                                DoodleStroke(
                                    brush = brush,
                                    colorArgb = colorArgb,
                                    widthDp = brushWidth,
                                    opacity = opacity,
                                    points = activePoints.toList(),
                                ),
                            )
                        }
                        activePoints.clear()
                    },
                )
            },
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(180.dp)) {
            val all = if (activePoints.size >= 2) {
                strokes + DoodleStroke(brush, colorArgb, brushWidth, opacity, activePoints.toList())
            } else {
                strokes.toList()
            }
            all.forEach { stroke ->
                val path = Path().apply {
                    moveTo(
                        stroke.points.first().x * size.width,
                        stroke.points.first().y * size.height,
                    )
                    stroke.points.drop(1).forEach { pt ->
                        lineTo(pt.x * size.width, pt.y * size.height)
                    }
                }
                val color = Color(stroke.colorArgb).copy(alpha = stroke.opacity)
                val effect = if (stroke.brush == DoodleBrush.DASHED) {
                    PathEffect.dashPathEffect(floatArrayOf(16f, 12f), 0f)
                } else {
                    null
                }
                drawPath(
                    path = path,
                    color = color,
                    style = Stroke(
                        width = stroke.widthDp.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = effect,
                    ),
                )
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DoodleBrush.entries.forEach { option ->
            ToolChip(
                label = option.label,
                selected = brush == option,
                onClick = { brush = option },
                icon = EditorIcons.Doodle,
            )
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PALETTE_SWATCHES.forEach { swatch ->
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color(swatch))
                    .border(
                        width = if (colorArgb == swatch) 3.dp else 1.dp,
                        color = PolyculeColors.TransBlue,
                        shape = CircleShape,
                    )
                    .clickable { colorArgb = swatch },
            )
        }
    }
    SliderRow(stringResource(R.string.doodle_size), brushWidth, 2f..24f) { brushWidth = it }
    SliderRow(stringResource(R.string.doodle_opacity), opacity, 0.2f..1f) { opacity = it }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = {
                if (strokes.isNotEmpty()) {
                    undoneStrokes.add(strokes.removeAt(strokes.lastIndex))
                }
            },
            enabled = strokes.isNotEmpty(),
            modifier = Modifier.weight(1f),
        ) {
            Text(stringResource(R.string.editor_undo_cd), color = PolyculeColors.White)
        }
        OutlinedButton(
            onClick = {
                if (undoneStrokes.isNotEmpty()) {
                    strokes.add(undoneStrokes.removeAt(undoneStrokes.lastIndex))
                }
            },
            enabled = undoneStrokes.isNotEmpty(),
            modifier = Modifier.weight(1f),
        ) {
            Text(stringResource(R.string.editor_redo_cd), color = PolyculeColors.White)
        }
        OutlinedButton(
            onClick = {
                strokes.clear()
                undoneStrokes.clear()
            },
            modifier = Modifier.weight(1f),
        ) {
            Text(stringResource(R.string.tool_clear), color = PolyculeColors.TransPink)
        }
    }
    Button(
        onClick = {
            viewModel.addDoodleOverlay(strokes.toList())
            onDismiss()
        },
        enabled = strokes.isNotEmpty(),
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(
            containerColor = PolyculeColors.TransBlue,
            contentColor = PolyculeColors.WarmDark,
        ),
    ) {
        Text(stringResource(R.string.tool_apply))
    }
}

@UnstableApi
@Composable
private fun EffectSheet(viewModel: EditorViewModel, onDismiss: () -> Unit) {
    var selectedCategory by remember { mutableIntStateOf(0) }
    val categories = EffectCategory.entries
    val activeCategory = categories[selectedCategory]
    val effects = VideoEffectType.entries.filter { it.category == activeCategory }

    SheetTitle(stringResource(R.string.tool_effect))
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        categories.forEachIndexed { index, category ->
            ToolChip(
                label = category.label,
                selected = index == selectedCategory,
                onClick = { selectedCategory = index },
                icon = EditorIcons.Effect,
            )
        }
    }
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        effects.forEach { effect ->
            ToolChip(
                label = effect.label,
                selected = false,
                onClick = {
                    viewModel.addEffect(effect)
                    onDismiss()
                },
                icon = EditorIcons.Sticker,
            )
        }
    }
}

@UnstableApi
@Composable
private fun FilterSheet(uiState: EditorUiState, viewModel: EditorViewModel) {
    val active = uiState.project.globalFilter
    SheetTitle(stringResource(R.string.tool_filter))
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterPreset.entries.forEach { preset ->
            ToolChip(
                label = preset.label,
                selected = active.preset == preset,
                onClick = { viewModel.updateGlobalFilter(preset, active.intensity) },
                icon = EditorIcons.Filter,
            )
        }
    }
    SliderRow("Intensity", active.intensity, 0f..1f) {
        viewModel.updateGlobalFilter(active.preset, it)
    }
}

@UnstableApi
@Composable
private fun AdjustSheet(uiState: EditorUiState, viewModel: EditorViewModel) {
    val adj = uiState.project.globalAdjustments
    SheetTitle(stringResource(R.string.tool_adjust))
    SliderRow(stringResource(R.string.adjust_lightness), adj.lightness, -1f..1f) {
        viewModel.updateGlobalAdjustments(adj.copy(lightness = it))
    }
    SliderRow(stringResource(R.string.adjust_contrast), adj.contrast, -1f..1f) {
        viewModel.updateGlobalAdjustments(adj.copy(contrast = it))
    }
    SliderRow(stringResource(R.string.adjust_warmth), adj.warmth, -1f..1f) {
        viewModel.updateGlobalAdjustments(adj.copy(warmth = it))
    }
    SliderRow(stringResource(R.string.adjust_tint), adj.tint, -1f..1f) {
        viewModel.updateGlobalAdjustments(adj.copy(tint = it))
    }
    SliderRow(stringResource(R.string.adjust_saturation), adj.saturation, -1f..1f) {
        viewModel.updateGlobalAdjustments(adj.copy(saturation = it))
    }
    SliderRow(stringResource(R.string.adjust_hue), adj.hue, -1f..1f) {
        viewModel.updateGlobalAdjustments(adj.copy(hue = it))
    }
    SliderRow(stringResource(R.string.adjust_fade), adj.fade, 0f..1f) {
        viewModel.updateGlobalAdjustments(adj.copy(fade = it))
    }
    SliderRow(stringResource(R.string.adjust_highlights), adj.highlights, -1f..1f) {
        viewModel.updateGlobalAdjustments(adj.copy(highlights = it))
    }
    SliderRow(stringResource(R.string.adjust_shadows), adj.shadows, -1f..1f) {
        viewModel.updateGlobalAdjustments(adj.copy(shadows = it))
    }
    SliderRow(stringResource(R.string.adjust_curve_shadows), adj.curveShadows, -1f..1f) {
        viewModel.updateGlobalAdjustments(adj.copy(curveShadows = it))
    }
    SliderRow(stringResource(R.string.adjust_curve_midtones), adj.curveMidtones, -1f..1f) {
        viewModel.updateGlobalAdjustments(adj.copy(curveMidtones = it))
    }
    SliderRow(stringResource(R.string.adjust_curve_highlights), adj.curveHighlights, -1f..1f) {
        viewModel.updateGlobalAdjustments(adj.copy(curveHighlights = it))
    }
    SliderRow(stringResource(R.string.adjust_vignette), adj.vignette, 0f..1f) {
        viewModel.updateGlobalAdjustments(adj.copy(vignette = it))
    }
    SliderRow(stringResource(R.string.adjust_sharpen), adj.sharpen, 0f..1f) {
        viewModel.updateGlobalAdjustments(adj.copy(sharpen = it))
    }
    OutlinedButton(
        onClick = { viewModel.updateGlobalAdjustments(ColorAdjustments()) },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(R.string.tool_reset), color = PolyculeColors.TransPink)
    }
}

@UnstableApi
@Composable
private fun SpeedSheet(uiState: EditorUiState, viewModel: EditorViewModel) {
    val clip = uiState.project.videoClips.firstOrNull { it.id == uiState.selectedClipId }
    val currentSpeed = clip?.speed ?: 1f
    val currentCurve = clip?.speedCurve ?: SpeedCurvePreset.NONE
    SheetTitle(stringResource(R.string.tool_speed))
    SliderRow(
        stringResource(R.string.speed_value, currentSpeed),
        currentSpeed,
        0.1f..4f,
    ) { viewModel.updateSelectedClipSpeed(it, SpeedCurvePreset.NONE) }
    Text(stringResource(R.string.speed_curve), color = PolyculeColors.MutedOnDark)
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SpeedCurvePreset.entries.forEach { preset ->
            ToolChip(
                label = preset.label,
                selected = currentCurve == preset,
                onClick = { viewModel.updateSelectedClipSpeed(currentSpeed, preset) },
                icon = EditorIcons.Speed,
            )
        }
    }
}

@UnstableApi
@Composable
private fun VolumeSheet(uiState: EditorUiState, viewModel: EditorViewModel) {
    val clip = uiState.project.videoClips.firstOrNull { it.id == uiState.selectedClipId }
    SheetTitle(stringResource(R.string.tool_volume))
    SliderRow("Clip Volume", clip?.volume ?: 1f, 0f..2f) {
        viewModel.updateSelectedClipVolume(it)
    }
    SliderRow(
        stringResource(R.string.tool_fade_in),
        (clip?.fadeInMs ?: 0L) / 1_000f,
        0f..5f,
    ) { viewModel.updateSelectedClipFade(fadeInMs = (it * 1_000f).toLong()) }
    SliderRow(
        stringResource(R.string.tool_fade_out),
        (clip?.fadeOutMs ?: 0L) / 1_000f,
        0f..5f,
    ) { viewModel.updateSelectedClipFade(fadeOutMs = (it * 1_000f).toLong()) }
}

@UnstableApi
@Composable
private fun CropSheet(uiState: EditorUiState, viewModel: EditorViewModel) {
    val clip = uiState.project.videoClips.firstOrNull { it.id == uiState.selectedClipId }
    SheetTitle(stringResource(R.string.tool_crop))
    SliderRow("Zoom", clip?.cropZoom ?: 1f, 1f..4f) {
        viewModel.updateSelectedClipCropZoom(it)
    }
}

@UnstableApi
@Composable
private fun TransitionSheet(
    uiState: EditorUiState,
    viewModel: EditorViewModel,
    onDismiss: () -> Unit,
) {
    val clip = uiState.project.videoClips.firstOrNull { it.id == uiState.selectedClipId }
    SheetTitle(stringResource(R.string.tool_transition))
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TransitionType.entries.forEach { transition ->
            ToolChip(
                label = transition.label,
                selected = clip?.transitionAfter == transition,
                onClick = {
                    viewModel.updateSelectedClipTransition(transition)
                    onDismiss()
                },
                icon = EditorIcons.Transition,
            )
        }
    }
}

@UnstableApi
@Composable
private fun CaptionsSheet(
    uiState: EditorUiState,
    viewModel: EditorViewModel,
    onDismiss: () -> Unit,
) {
    var captionText by remember { mutableStateOf("") }
    var template by remember { mutableStateOf(CaptionTemplate.TRANS_BLUE_PILL) }
    var selectedLanguage by remember { mutableStateOf<String?>(null) }
    val languageOptions = remember {
        listOf(
            null to "Auto",
            "en-GB" to "English (UK)",
            "en-US" to "English (US)",
            "fr-FR" to "Français",
            "de-DE" to "Deutsch",
            "es-ES" to "Español",
        )
    }

    SheetTitle(stringResource(R.string.captions_title))
    Text(
        text = stringResource(R.string.captions_notice),
        style = MaterialTheme.typography.bodyMedium,
        color = PolyculeColors.TransPink,
    )
    Text(stringResource(R.string.captions_language), color = PolyculeColors.MutedOnDark)
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        languageOptions.forEach { (tag, label) ->
            ToolChip(
                label = label,
                selected = selectedLanguage == tag,
                onClick = { selectedLanguage = tag },
                icon = EditorIcons.Captions,
            )
        }
    }
    Text(stringResource(R.string.captions_style), color = PolyculeColors.MutedOnDark)
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CaptionTemplate.entries.forEach { option ->
            ToolChip(
                label = option.label,
                selected = template == option,
                onClick = { template = option },
                icon = EditorIcons.Captions,
            )
        }
    }
    Button(
        onClick = { viewModel.generateAutoCaptions(template, selectedLanguage) },
        enabled = !uiState.isGeneratingCaptions,
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(
            containerColor = PolyculeColors.TransPink,
            contentColor = PolyculeColors.WarmDark,
        ),
    ) {
        Icon(
            imageVector = EditorIcons.Captions,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.captions_generate))
    }
    if (uiState.isGeneratingCaptions) {
        LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth(),
            color = PolyculeColors.TransBlue,
            trackColor = PolyculeColors.WarmDarkSurface,
        )
    }
    uiState.captionStatusMessage?.let { status ->
        Text(
            text = status,
            style = MaterialTheme.typography.bodyMedium,
            color = PolyculeColors.TransBlue,
        )
    }
    OutlinedTextField(
        value = captionText,
        onValueChange = { captionText = it },
        label = { Text(stringResource(R.string.captions_placeholder)) },
        modifier = Modifier.fillMaxWidth(),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(
            onClick = { viewModel.removeAllCaptions() },
            modifier = Modifier.weight(1f),
        ) {
            Text(stringResource(R.string.captions_remove_all), color = PolyculeColors.ErrorWarm)
        }
        Button(
            onClick = {
                viewModel.addCaptionOverlay(captionText, template)
                onDismiss()
            },
            enabled = captionText.isNotBlank(),
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.buttonColors(
                containerColor = PolyculeColors.TransBlue,
                contentColor = PolyculeColors.WarmDark,
            ),
        ) {
            Text(stringResource(R.string.captions_add_manual))
        }
    }
}

@UnstableApi
@Composable
private fun PipTransformSheet(uiState: EditorUiState, viewModel: EditorViewModel) {
    val pip = uiState.project.overlays
        .firstOrNull { it.id == uiState.selectedOverlayId } as? OverlayItem.Pip
    SheetTitle(stringResource(R.string.pip_transform_title))
    if (pip == null) {
        Text(
            text = stringResource(R.string.pip_select_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = PolyculeColors.MutedOnDark,
        )
        return
    }
    SliderRow(stringResource(R.string.pip_stretch_x), pip.scaleX, 0.3f..2.5f) {
        viewModel.updateSelectedPipGeometry(scaleX = it)
    }
    SliderRow(stringResource(R.string.pip_stretch_y), pip.scaleY, 0.3f..2.5f) {
        viewModel.updateSelectedPipGeometry(scaleY = it)
    }
    SliderRow(stringResource(R.string.pip_skew_x), pip.skewX, -0.7f..0.7f) {
        viewModel.updateSelectedPipGeometry(skewX = it)
    }
    SliderRow(stringResource(R.string.pip_skew_y), pip.skewY, -0.7f..0.7f) {
        viewModel.updateSelectedPipGeometry(skewY = it)
    }
    SliderRow(stringResource(R.string.pip_rotation), pip.rotationDegrees, -180f..180f) {
        viewModel.updateSelectedPipGeometry(rotationDegrees = it)
    }
    SliderRow(stringResource(R.string.text_opacity), pip.opacity, 0.1f..1.0f) {
        viewModel.updateSelectedPipGeometry(opacity = it)
    }
    Text(stringResource(R.string.pip_mask_shape), color = PolyculeColors.MutedOnDark)
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PipMaskShape.entries.forEach { shape ->
            ToolChip(
                label = shape.label,
                selected = pip.maskShape == shape,
                onClick = { viewModel.updateSelectedPipMaskAndBlend(maskShape = shape) },
                icon = EditorIcons.Crop,
            )
        }
    }
    Text(stringResource(R.string.pip_blend_mode), color = PolyculeColors.MutedOnDark)
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PipBlendMode.entries.forEach { mode ->
            ToolChip(
                label = mode.label,
                selected = pip.blendMode == mode,
                onClick = { viewModel.updateSelectedPipMaskAndBlend(blendMode = mode) },
                icon = EditorIcons.Filter,
            )
        }
    }
    OutlinedButton(
        onClick = {
            viewModel.updateSelectedPipGeometry(
                scaleX = 1f,
                scaleY = 1f,
                skewX = 0f,
                skewY = 0f,
                rotationDegrees = 0f,
                opacity = 1f,
            )
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(R.string.tool_reset), color = PolyculeColors.TransPink)
    }
}

@UnstableApi
@Composable
private fun ChromaKeySheet(uiState: EditorUiState, viewModel: EditorViewModel) {
    val pip = uiState.project.overlays
        .firstOrNull { it.id == uiState.selectedOverlayId } as? OverlayItem.Pip
    val config = pip?.chromaKey ?: ChromaKeyConfig()
    SheetTitle(stringResource(R.string.tool_chroma_key))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(stringResource(R.string.chroma_enable))
        Switch(
            checked = config.enabled,
            onCheckedChange = {
                viewModel.updateSelectedPipChromaKey(config.copy(enabled = it))
            },
        )
    }
    SliderRow(stringResource(R.string.chroma_similarity), config.similarity, 0.05f..0.9f) {
        viewModel.updateSelectedPipChromaKey(config.copy(similarity = it))
    }
    SliderRow(stringResource(R.string.chroma_smoothness), config.smoothness, 0.01f..0.6f) {
        viewModel.updateSelectedPipChromaKey(config.copy(smoothness = it))
    }
}

@UnstableApi
@Composable
private fun AnimationSheet(viewModel: EditorViewModel, onDismiss: () -> Unit) {
    SheetTitle(stringResource(R.string.tool_animation))
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OverlayAnimation.entries.forEach { anim ->
            ToolChip(
                label = anim.label,
                selected = false,
                onClick = {
                    viewModel.updateSelectedOverlayAnimation(anim)
                    onDismiss()
                },
                icon = EditorIcons.Animation,
            )
        }
    }
}

@UnstableApi
@Composable
private fun ExportSheet(
    uiState: EditorUiState,
    exportState: ExportUiState,
    viewModel: EditorViewModel,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val resolutions = remember { DeviceEncoderCapabilities.supportedResolutions() }
    val frameRates = remember { DeviceEncoderCapabilities.supportedFrameRates() }
    val config = uiState.project.exportConfig
    val estimatedBytes = StorageEstimator.estimateBytes(uiState.totalDurationMs, config)

    SheetTitle(stringResource(R.string.export_title))
    Text(
        text = stringResource(R.string.export_watermark_none),
        style = MaterialTheme.typography.labelLarge,
        color = PolyculeColors.TransPink,
    )

    when (exportState) {
        ExportUiState.Idle -> {
            Text(stringResource(R.string.export_resolution), color = PolyculeColors.MutedOnDark)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                resolutions.forEach { res ->
                    ToolChip(
                        label = res.label,
                        selected = config.resolution == res,
                        onClick = {
                            viewModel.updateExportConfig(config.copy(resolution = res))
                        },
                    )
                }
            }
            Text(stringResource(R.string.export_fps), color = PolyculeColors.MutedOnDark)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                frameRates.forEach { fps ->
                    ToolChip(
                        label = fps.label,
                        selected = config.frameRate == fps,
                        onClick = {
                            viewModel.updateExportConfig(config.copy(frameRate = fps))
                        },
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(stringResource(R.string.export_estimated_size))
                Text(
                    text = StorageEstimator.formatSize(estimatedBytes),
                    color = PolyculeColors.TransBlue,
                )
            }
            Button(
                onClick = viewModel::startExport,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PolyculeColors.TransBlue,
                    contentColor = PolyculeColors.WarmDark,
                ),
            ) {
                Text(stringResource(R.string.export_start))
            }
        }

        is ExportUiState.Running -> {
            Text(
                text = "${exportState.progressPercent}%",
                style = MaterialTheme.typography.headlineMedium,
                color = PolyculeColors.TransBlue,
            )
            LinearProgressIndicator(
                progress = { exportState.progressPercent / 100f },
                modifier = Modifier.fillMaxWidth(),
                color = PolyculeColors.TransBlue,
                trackColor = PolyculeColors.WarmDarkSurface,
            )
            OutlinedButton(
                onClick = viewModel::cancelExport,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.export_cancel), color = PolyculeColors.ErrorWarm)
            }
        }

        is ExportUiState.Completed -> {
            val shareChooserTitle = stringResource(R.string.export_share)
            Text(
                text = stringResource(R.string.export_done_title),
                style = MaterialTheme.typography.titleLarge,
                color = PolyculeColors.TransBlue,
            )
            Button(
                onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "video/mp4"
                        putExtra(Intent.EXTRA_STREAM, exportState.outputUriString.toUri())
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(
                        Intent.createChooser(shareIntent, shareChooserTitle),
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PolyculeColors.TransPink,
                    contentColor = PolyculeColors.WarmDark,
                ),
            ) {
                Text(stringResource(R.string.export_share))
            }
            OutlinedButton(
                onClick = {
                    viewModel.resetExportState()
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.editor_done), color = PolyculeColors.White)
            }
        }

        is ExportUiState.Failed -> {
            Text(
                text = stringResource(R.string.export_error_title),
                style = MaterialTheme.typography.titleMedium,
                color = PolyculeColors.ErrorWarm,
            )
            Text(text = exportState.message, color = PolyculeColors.MutedOnDark)
            Button(
                onClick = viewModel::resetExportState,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PolyculeColors.TransBlue,
                    contentColor = PolyculeColors.WarmDark,
                ),
            ) {
                Text(stringResource(R.string.editor_done))
            }
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = PolyculeColors.MutedOnDark,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = PolyculeColors.TransBlue,
                activeTrackColor = PolyculeColors.TransBlue,
                inactiveTrackColor = PolyculeColors.WarmDarkSurface,
            ),
        )
    }
}
