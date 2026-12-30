package uk.heatherherbert.outofshot.ui.editor

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.delay
import uk.heatherherbert.outofshot.R
import uk.heatherherbert.outofshot.data.media.DeviceMediaItem
import uk.heatherherbert.outofshot.domain.model.DEFAULT_STILL_DURATION_MS
import uk.heatherherbert.outofshot.domain.model.MediaKind
import uk.heatherherbert.outofshot.media.ExportUiState
import uk.heatherherbert.outofshot.ui.icons.EditorIcons
import uk.heatherherbert.outofshot.ui.theme.PolyculeColors
import uk.heatherherbert.outofshot.ui.tools.EditorToolSheetHost
import uk.heatherherbert.outofshot.util.TimecodeFormatter

private const val PLAYBACK_TICK_MS = 50L

/**
 * Main portrait video editor screen mirroring InShot's layout with The Polycule palette.
 */
@UnstableApi
@Composable
fun EditorScreen(
    uiState: EditorUiState,
    exportState: ExportUiState,
    viewModel: EditorViewModel,
    onBack: () -> Unit,
    onAddClipPicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val pipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val mime = context.contentResolver.getType(uri).orEmpty()
            val kind = if (mime.startsWith("image/")) MediaKind.IMAGE else MediaKind.VIDEO
            viewModel.addPipOverlay(
                DeviceMediaItem(
                    id = System.currentTimeMillis(),
                    uriString = uri.toString(),
                    displayName = uri.lastPathSegment ?: "PIP",
                    kind = kind,
                    durationMs = DEFAULT_STILL_DURATION_MS,
                    bucketName = "PIP",
                    dateModifiedSeconds = System.currentTimeMillis() / 1_000L,
                ),
            )
        }
    }

    val replaceClipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val mime = context.contentResolver.getType(uri).orEmpty()
            val kind = if (mime.startsWith("image/")) MediaKind.IMAGE else MediaKind.VIDEO
            viewModel.replaceSelectedOrMissingClip(
                DeviceMediaItem(
                    id = System.currentTimeMillis(),
                    uriString = uri.toString(),
                    displayName = uri.lastPathSegment ?: "Replaced clip",
                    kind = kind,
                    durationMs = DEFAULT_STILL_DURATION_MS,
                    bucketName = "Replaced",
                    dateModifiedSeconds = System.currentTimeMillis() / 1_000L,
                ),
            )
        }
    }

    // Advance playhead atomically inside the ViewModel so playback never gets stuck on stale state.
    LaunchedEffect(uiState.isPlaying) {
        while (uiState.isPlaying) {
            delay(PLAYBACK_TICK_MS)
            viewModel.advancePlayhead(PLAYBACK_TICK_MS)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = PolyculeColors.WarmDark,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // Top Bar: Back, title, Export pill.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.editor_back_cd),
                        tint = PolyculeColors.White,
                    )
                }
                Text(
                    text = uiState.project.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = PolyculeColors.White,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = { viewModel.openSheet(EditorToolSheet.EXPORT) },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PolyculeColors.TransBlue,
                        contentColor = PolyculeColors.WarmDark,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.editor_export),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            if (uiState.project.videoClips.any { it.isMissing }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PolyculeColors.ErrorWarm)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.editor_missing_media_banner),
                        style = MaterialTheme.typography.labelSmall,
                        color = PolyculeColors.WarmDark,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = stringResource(R.string.editor_replace),
                        style = MaterialTheme.typography.labelMedium,
                        color = PolyculeColors.WarmDark,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(PolyculeColors.TransBlue)
                            .clickable { replaceClipPicker.launch(arrayOf("video/*", "image/*")) }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                    Text(
                        text = stringResource(R.string.editor_remove),
                        style = MaterialTheme.typography.labelMedium,
                        color = PolyculeColors.White,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(PolyculeColors.WarmDark)
                            .clickable(onClick = viewModel::removeMissingClips)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            // Preview Canvas.
            PreviewCanvas(
                project = uiState.project,
                playheadMs = uiState.playheadMs,
                isPlaying = uiState.isPlaying,
                selectedOverlayId = uiState.selectedOverlayId,
                onSelectOverlay = viewModel::selectOverlay,
                onTransformOverlay = viewModel::updateOverlayTransform,
                modifier = Modifier
                    .weight(if (uiState.isFullscreenPreview) 1f else 0.52f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            )

            // Live playback position scrubber synced with the player and timeline.
            val totalDurationMs = uiState.totalDurationMs.coerceAtLeast(1L)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = TimecodeFormatter.formatWithTenths(uiState.playheadMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = PolyculeColors.TransBlue,
                )
                Slider(
                    value = uiState.playheadMs.toFloat().coerceIn(0f, totalDurationMs.toFloat()),
                    onValueChange = { viewModel.seekTo(it.toLong()) },
                    valueRange = 0f..totalDurationMs.toFloat(),
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = PolyculeColors.TransBlue,
                        activeTrackColor = PolyculeColors.TransBlue,
                        inactiveTrackColor = PolyculeColors.WarmDarkSurface,
                    ),
                )
                Text(
                    text = TimecodeFormatter.formatWithTenths(totalDurationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = PolyculeColors.MutedOnDark,
                )
            }

            // Playback Control Strip with icons.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StripIconAction(
                        icon = EditorIcons.Undo,
                        contentDescription = stringResource(R.string.editor_undo_cd),
                        enabled = uiState.canUndo,
                        onClick = viewModel::undo,
                    )
                    StripIconAction(
                        icon = EditorIcons.Redo,
                        contentDescription = stringResource(R.string.editor_redo_cd),
                        enabled = uiState.canRedo,
                        onClick = viewModel::redo,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(PolyculeColors.WarmDarkElevated)
                        .clickable { viewModel.togglePlayback() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (uiState.isPlaying) {
                            EditorIcons.Pause
                        } else {
                            Icons.Default.PlayArrow
                        },
                        contentDescription = stringResource(
                            if (uiState.isPlaying) {
                                R.string.editor_pause_cd
                            } else {
                                R.string.editor_play_cd
                            },
                        ),
                        tint = if (uiState.isPlaying) {
                            PolyculeColors.TransBlue
                        } else {
                            PolyculeColors.White
                        },
                        modifier = Modifier.size(24.dp),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StripIconAction(
                        icon = EditorIcons.Keyframe,
                        contentDescription = stringResource(R.string.editor_keyframe_cd),
                        enabled = uiState.selectedOverlayId != null,
                        onClick = viewModel::toggleKeyframeAtPlayhead,
                    )
                    StripIconAction(
                        icon = EditorIcons.Fullscreen,
                        contentDescription = stringResource(R.string.editor_fullscreen_cd),
                        enabled = true,
                        onClick = viewModel::toggleFullscreenPreview,
                    )
                }
            }

            if (!uiState.isFullscreenPreview) {
                // Main Horizontal Toolbar with icons + labels (mirrors InShot).
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PolyculeColors.WarmDark)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ToolbarButton(EditorIcons.Canvas, stringResource(R.string.tool_canvas)) {
                        viewModel.openSheet(EditorToolSheet.CANVAS)
                    }
                    ToolbarButton(EditorIcons.Audio, stringResource(R.string.tool_audio)) {
                        viewModel.openSheet(EditorToolSheet.AUDIO)
                    }
                    ToolbarButton(EditorIcons.Sticker, stringResource(R.string.tool_sticker)) {
                        viewModel.openSheet(EditorToolSheet.STICKER)
                    }
                    ToolbarButton(EditorIcons.Text, stringResource(R.string.tool_text)) {
                        viewModel.openSheet(EditorToolSheet.TEXT)
                    }
                    ToolbarButton(EditorIcons.Captions, stringResource(R.string.tool_captions)) {
                        viewModel.openSheet(EditorToolSheet.CAPTIONS)
                    }
                    ToolbarButton(EditorIcons.Doodle, stringResource(R.string.tool_doodle)) {
                        viewModel.openSheet(EditorToolSheet.DOODLE)
                    }
                    ToolbarButton(EditorIcons.Effect, stringResource(R.string.tool_effect)) {
                        viewModel.openSheet(EditorToolSheet.EFFECT)
                    }
                    ToolbarButton(EditorIcons.Filter, stringResource(R.string.tool_filter)) {
                        viewModel.openSheet(EditorToolSheet.FILTER)
                    }
                    ToolbarButton(EditorIcons.Adjust, stringResource(R.string.tool_adjust)) {
                        viewModel.openSheet(EditorToolSheet.ADJUST)
                    }
                    ToolbarButton(EditorIcons.Pip, stringResource(R.string.tool_pip)) {
                        pipPicker.launch(arrayOf("image/*", "video/*"))
                    }
                    ToolbarButton(
                        EditorIcons.Crop,
                        stringResource(R.string.tool_pip_transform),
                    ) {
                        viewModel.openSheet(EditorToolSheet.PIP_TRANSFORM)
                    }
                    ToolbarButton(EditorIcons.Split, stringResource(R.string.tool_split)) {
                        viewModel.splitAtPlayhead()
                    }
                    ToolbarButton(EditorIcons.Delete, stringResource(R.string.tool_delete)) {
                        viewModel.deleteSelected()
                    }
                    ToolbarButton(EditorIcons.Volume, stringResource(R.string.tool_volume)) {
                        viewModel.openSheet(EditorToolSheet.VOLUME)
                    }
                    ToolbarButton(EditorIcons.Speed, stringResource(R.string.tool_speed)) {
                        viewModel.openSheet(EditorToolSheet.SPEED)
                    }
                    ToolbarButton(EditorIcons.Crop, stringResource(R.string.tool_crop)) {
                        viewModel.openSheet(EditorToolSheet.CROP)
                    }
                    ToolbarButton(EditorIcons.Rotate, stringResource(R.string.tool_rotate)) {
                        viewModel.rotateSelectedClip()
                    }
                    ToolbarButton(EditorIcons.Flip, stringResource(R.string.tool_flip)) {
                        viewModel.flipSelectedClipHorizontal()
                    }
                    val selectedClip = uiState.project.videoClips
                        .firstOrNull { it.id == uiState.selectedClipId }
                    ToolbarButton(
                        icon = EditorIcons.Reverse,
                        label = stringResource(R.string.tool_reverse),
                        isActive = selectedClip?.isReversed == true,
                    ) {
                        viewModel.toggleSelectedClipReverse()
                    }
                    ToolbarButton(
                        EditorIcons.Transition,
                        stringResource(R.string.tool_transition),
                    ) {
                        viewModel.openSheet(EditorToolSheet.TRANSITION)
                    }
                    ToolbarButton(
                        EditorIcons.Animation,
                        stringResource(R.string.tool_animation),
                    ) {
                        viewModel.openSheet(EditorToolSheet.ANIMATION)
                    }
                    ToolbarButton(
                        EditorIcons.Duplicate,
                        stringResource(R.string.tool_duplicate),
                    ) {
                        viewModel.duplicateSelectedClip()
                    }
                    ToolbarButton(
                        EditorIcons.Pip,
                        stringResource(R.string.clip_replace),
                    ) {
                        replaceClipPicker.launch(arrayOf("video/*", "image/*"))
                    }
                    ToolbarButton(
                        EditorIcons.Undo,
                        stringResource(R.string.clip_move_left),
                    ) {
                        viewModel.moveSelectedClipLeft()
                    }
                    ToolbarButton(
                        EditorIcons.Redo,
                        stringResource(R.string.clip_move_right),
                    ) {
                        viewModel.moveSelectedClipRight()
                    }
                    ToolbarButton(
                        EditorIcons.Crop,
                        stringResource(R.string.timeline_zoom_out),
                    ) {
                        viewModel.setTimelineZoom(uiState.timelineZoom - 0.35f)
                    }
                    ToolbarButton(
                        EditorIcons.Fullscreen,
                        stringResource(R.string.timeline_zoom_in),
                    ) {
                        viewModel.setTimelineZoom(uiState.timelineZoom + 0.35f)
                    }
                    ToolbarButton(
                        EditorIcons.ChromaKey,
                        stringResource(R.string.tool_chroma_key),
                    ) {
                        viewModel.openSheet(EditorToolSheet.CHROMA_KEY)
                    }
                    ToolbarButton(
                        EditorIcons.LayerFront,
                        stringResource(R.string.tool_layer_front),
                    ) {
                        viewModel.bringSelectedOverlayToFront()
                    }
                    ToolbarButton(
                        EditorIcons.LayerBack,
                        stringResource(R.string.tool_layer_back),
                    ) {
                        viewModel.sendSelectedOverlayToBack()
                    }
                }

                // Multi-Track Timeline.
                TimelinePanel(
                    project = uiState.project,
                    playheadMs = uiState.playheadMs,
                    isPlaying = uiState.isPlaying,
                    timelineZoom = uiState.timelineZoom,
                    selectedClipId = uiState.selectedClipId,
                    selectedOverlayId = uiState.selectedOverlayId,
                    selectedAudioId = uiState.selectedAudioId,
                    selectedEffectId = uiState.selectedEffectId,
                    onSeek = viewModel::seekTo,
                    onAddClip = onAddClipPicker,
                    onToggleMuteAll = viewModel::toggleGlobalClipMute,
                    onSelectClip = viewModel::selectClip,
                    onSelectOverlay = viewModel::selectOverlay,
                    onSelectAudio = viewModel::selectAudio,
                    onSelectEffect = viewModel::selectEffect,
                    onTrimClip = viewModel::trimVideoClipByDelta,
                    onMoveOverlay = viewModel::moveOverlay,
                    onResizeOverlay = viewModel::resizeOverlay,
                    onMoveAudio = viewModel::moveAudio,
                    onResizeAudio = viewModel::resizeAudio,
                    onMoveEffect = viewModel::moveEffect,
                    onResizeEffect = viewModel::resizeEffect,
                )
            }
        }
    }

    if (uiState.activeSheet != EditorToolSheet.NONE) {
        EditorToolSheetHost(
            sheet = uiState.activeSheet,
            uiState = uiState,
            exportState = exportState,
            viewModel = viewModel,
            onDismiss = viewModel::closeSheet,
        )
    }
}

@Composable
private fun ToolbarButton(
    icon: ImageVector,
    label: String,
    isActive: Boolean = false,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .widthIn(min = 58.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (isActive) PolyculeColors.TransBlue else PolyculeColors.WarmDarkElevated,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isActive) PolyculeColors.WarmDark else PolyculeColors.TransBlue,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isActive) PolyculeColors.WarmDark else PolyculeColors.White,
        )
    }
}

@Composable
private fun StripIconAction(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (enabled) PolyculeColors.WarmDarkElevated else PolyculeColors.WarmDark,
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) PolyculeColors.White else PolyculeColors.MutedOnDark.copy(0.35f),
            modifier = Modifier.size(20.dp),
        )
    }
}
