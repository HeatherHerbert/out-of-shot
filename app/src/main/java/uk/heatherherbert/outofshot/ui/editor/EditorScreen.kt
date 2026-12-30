package uk.heatherherbert.outofshot.ui.editor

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
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.delay
import uk.heatherherbert.outofshot.R
import uk.heatherherbert.outofshot.data.media.DeviceMediaItem
import uk.heatherherbert.outofshot.domain.model.DEFAULT_STILL_DURATION_MS
import uk.heatherherbert.outofshot.domain.model.MediaKind
import uk.heatherherbert.outofshot.media.ExportUiState
import uk.heatherherbert.outofshot.ui.theme.PolyculeColors
import uk.heatherherbert.outofshot.ui.tools.EditorToolSheetHost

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
    val pipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.addPipOverlay(
                DeviceMediaItem(
                    id = System.currentTimeMillis(),
                    uriString = uri.toString(),
                    displayName = uri.lastPathSegment ?: "PIP",
                    kind = MediaKind.VIDEO,
                    durationMs = DEFAULT_STILL_DURATION_MS,
                    bucketName = "PIP",
                    dateModifiedSeconds = System.currentTimeMillis() / 1_000L,
                ),
            )
        }
    }

    // Advance playhead smoothly while playing.
    LaunchedEffect(uiState.isPlaying, uiState.totalDurationMs) {
        if (uiState.isPlaying) {
            while (uiState.isPlaying) {
                delay(50L)
                val next = uiState.playheadMs + 50L
                if (next >= uiState.totalDurationMs) {
                    viewModel.seekTo(0L)
                    viewModel.setPlaying(false)
                } else {
                    viewModel.seekTo(next)
                }
            }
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
                Text(
                    text = stringResource(R.string.editor_missing_media_banner),
                    style = MaterialTheme.typography.labelSmall,
                    color = PolyculeColors.WarmDark,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PolyculeColors.ErrorWarm)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                )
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
                    .weight(if (uiState.isFullscreenPreview) 1f else 0.56f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )

            // Playback Control Strip.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StripActionText(
                        label = "Undo",
                        enabled = uiState.canUndo,
                        onClick = viewModel::undo,
                    )
                    StripActionText(
                        label = "Redo",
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
                    if (uiState.isPlaying) {
                        Text(
                            text = "II",
                            style = MaterialTheme.typography.titleMedium,
                            color = PolyculeColors.TransBlue,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = stringResource(R.string.editor_play_cd),
                            tint = PolyculeColors.White,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StripActionText(
                        label = "Key",
                        enabled = uiState.selectedOverlayId != null,
                        onClick = viewModel::toggleKeyframeAtPlayhead,
                    )
                    StripActionText(
                        label = if (uiState.isFullscreenPreview) "Exit" else "Full",
                        enabled = true,
                        onClick = viewModel::toggleFullscreenPreview,
                    )
                }
            }

            if (!uiState.isFullscreenPreview) {
                // Main Horizontal Toolbar (mirrors InShot).
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PolyculeColors.WarmDark)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ToolbarButton(stringResource(R.string.tool_canvas)) {
                        viewModel.openSheet(EditorToolSheet.CANVAS)
                    }
                    ToolbarButton(stringResource(R.string.tool_audio)) {
                        viewModel.openSheet(EditorToolSheet.AUDIO)
                    }
                    ToolbarButton(stringResource(R.string.tool_sticker)) {
                        viewModel.openSheet(EditorToolSheet.STICKER)
                    }
                    ToolbarButton(stringResource(R.string.tool_text)) {
                        viewModel.openSheet(EditorToolSheet.TEXT)
                    }
                    ToolbarButton(stringResource(R.string.tool_captions)) {
                        viewModel.openSheet(EditorToolSheet.CAPTIONS)
                    }
                    ToolbarButton(stringResource(R.string.tool_doodle)) {
                        viewModel.openSheet(EditorToolSheet.DOODLE)
                    }
                    ToolbarButton(stringResource(R.string.tool_effect)) {
                        viewModel.openSheet(EditorToolSheet.EFFECT)
                    }
                    ToolbarButton(stringResource(R.string.tool_filter)) {
                        viewModel.openSheet(EditorToolSheet.FILTER)
                    }
                    ToolbarButton(stringResource(R.string.tool_adjust)) {
                        viewModel.openSheet(EditorToolSheet.ADJUST)
                    }
                    ToolbarButton(stringResource(R.string.tool_pip)) {
                        pipPicker.launch(arrayOf("video/*", "image/*"))
                    }
                    ToolbarButton(stringResource(R.string.tool_split)) {
                        viewModel.splitAtPlayhead()
                    }
                    ToolbarButton(stringResource(R.string.tool_delete)) {
                        viewModel.deleteSelected()
                    }
                    ToolbarButton(stringResource(R.string.tool_volume)) {
                        viewModel.openSheet(EditorToolSheet.VOLUME)
                    }
                    ToolbarButton(stringResource(R.string.tool_speed)) {
                        viewModel.openSheet(EditorToolSheet.SPEED)
                    }
                    ToolbarButton(stringResource(R.string.tool_crop)) {
                        viewModel.openSheet(EditorToolSheet.CROP)
                    }
                    ToolbarButton(stringResource(R.string.tool_rotate)) {
                        viewModel.rotateSelectedClip()
                    }
                    ToolbarButton(stringResource(R.string.tool_flip)) {
                        viewModel.flipSelectedClipHorizontal()
                    }
                    ToolbarButton(stringResource(R.string.tool_reverse)) {
                        viewModel.toggleSelectedClipReverse()
                    }
                    ToolbarButton(stringResource(R.string.tool_transition)) {
                        viewModel.openSheet(EditorToolSheet.TRANSITION)
                    }
                    ToolbarButton(stringResource(R.string.tool_animation)) {
                        viewModel.openSheet(EditorToolSheet.ANIMATION)
                    }
                    ToolbarButton(stringResource(R.string.tool_duplicate)) {
                        viewModel.duplicateSelectedClip()
                    }
                    ToolbarButton(stringResource(R.string.tool_chroma_key)) {
                        viewModel.openSheet(EditorToolSheet.CHROMA_KEY)
                    }
                    ToolbarButton(stringResource(R.string.tool_layer_front)) {
                        viewModel.bringSelectedOverlayToFront()
                    }
                    ToolbarButton(stringResource(R.string.tool_layer_back)) {
                        viewModel.sendSelectedOverlayToBack()
                    }
                }

                // Multi-Track Timeline.
                TimelinePanel(
                    project = uiState.project,
                    playheadMs = uiState.playheadMs,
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
    label: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(PolyculeColors.WarmDarkElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = PolyculeColors.White,
        )
    }
}

@Composable
private fun StripActionText(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (enabled) PolyculeColors.WarmDarkElevated else PolyculeColors.WarmDark,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Spacer(modifier = Modifier.width(0.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (enabled) PolyculeColors.White else PolyculeColors.MutedOnDark.copy(0.4f),
        )
    }
}
