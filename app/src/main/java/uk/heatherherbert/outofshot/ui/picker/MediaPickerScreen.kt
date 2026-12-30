package uk.heatherherbert.outofshot.ui.picker

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import uk.heatherherbert.outofshot.R
import uk.heatherherbert.outofshot.data.media.DeviceMediaItem
import uk.heatherherbert.outofshot.data.media.MediaPickerFilter
import uk.heatherherbert.outofshot.domain.model.DEFAULT_STILL_DURATION_MS
import uk.heatherherbert.outofshot.domain.model.MediaKind
import uk.heatherherbert.outofshot.ui.common.rememberMediaThumbnail
import uk.heatherherbert.outofshot.ui.theme.PolyculeColors
import uk.heatherherbert.outofshot.util.TimecodeFormatter

/**
 * In-app Video/Photo/All picker mirroring InShot's grid with a Blank canvas tile and SAF fallback.
 */
@Composable
fun MediaPickerScreen(
    uiState: MediaPickerUiState,
    onFilterChange: (MediaPickerFilter) -> Unit,
    onAlbumChange: (String) -> Unit,
    onToggleItem: (DeviceMediaItem) -> Unit,
    onConfirm: (List<DeviceMediaItem>) -> Unit,
    onPickBlank: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val requiredPermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_IMAGES,
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    fun checkHasPermission(): Boolean = requiredPermissions.any { perm ->
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

    var hasPermission by remember { mutableStateOf(checkHasPermission()) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        hasPermission = checkHasPermission()
        if (hasPermission) {
            onFilterChange(uiState.filter)
        }
    }

    val safLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            val picked = uris.mapIndexed { idx, uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                }
                val mime = context.contentResolver.getType(uri).orEmpty()
                val isImage = mime.startsWith("image/")
                DeviceMediaItem(
                    id = System.currentTimeMillis() + idx,
                    uriString = uri.toString(),
                    displayName = uri.lastPathSegment ?: "Clip ${idx + 1}",
                    kind = if (isImage) MediaKind.IMAGE else MediaKind.VIDEO,
                    durationMs = DEFAULT_STILL_DURATION_MS,
                    bucketName = "Files",
                    dateModifiedSeconds = System.currentTimeMillis() / 1_000L,
                )
            }
            onConfirm(picked)
        }
    }

    LaunchedEffect(hasPermission) {
        if (hasPermission) {
            onFilterChange(uiState.filter)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = PolyculeColors.WarmDark,
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PolyculeColors.WarmDarkElevated)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (uiState.selectedItems.isEmpty()) {
                        stringResource(R.string.picker_confirm_empty)
                    } else {
                        stringResource(R.string.picker_confirm, uiState.selectedItems.size)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = PolyculeColors.MutedOnDark,
                )
                Button(
                    onClick = { onConfirm(uiState.selectedItems) },
                    enabled = uiState.selectedItems.isNotEmpty(),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PolyculeColors.TransBlue,
                        contentColor = PolyculeColors.WarmDark,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.editor_done))
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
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
                    text = stringResource(R.string.picker_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = PolyculeColors.White,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = { safLauncher.launch(arrayOf("video/*", "image/*")) },
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(
                        text = stringResource(R.string.picker_permission_saf),
                        color = PolyculeColors.TransPink,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                var albumMenuOpen by remember { mutableStateOf(false) }
                Box {
                    FilterTabChip(
                        label = "${uiState.selectedAlbum} ▾",
                        selected = uiState.selectedAlbum != "Recent",
                        onClick = { albumMenuOpen = true },
                    )
                    DropdownMenu(
                        expanded = albumMenuOpen,
                        onDismissRequest = { albumMenuOpen = false },
                    ) {
                        uiState.albums.forEach { album ->
                            DropdownMenuItem(
                                text = { Text(album) },
                                onClick = {
                                    albumMenuOpen = false
                                    onAlbumChange(album)
                                },
                            )
                        }
                    }
                }
                FilterTabChip(
                    label = stringResource(R.string.picker_tab_video),
                    selected = uiState.filter == MediaPickerFilter.VIDEO,
                    onClick = { onFilterChange(MediaPickerFilter.VIDEO) },
                )
                FilterTabChip(
                    label = stringResource(R.string.picker_tab_photo),
                    selected = uiState.filter == MediaPickerFilter.PHOTO,
                    onClick = { onFilterChange(MediaPickerFilter.PHOTO) },
                )
                FilterTabChip(
                    label = stringResource(R.string.picker_tab_all),
                    selected = uiState.filter == MediaPickerFilter.ALL,
                    onClick = { onFilterChange(MediaPickerFilter.ALL) },
                )
            }

            if (!hasPermission) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.picker_permission_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = PolyculeColors.White,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.picker_permission_body),
                        style = MaterialTheme.typography.bodyLarge,
                        color = PolyculeColors.MutedOnDark,
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = { permissionLauncher.launch(requiredPermissions) },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PolyculeColors.TransBlue,
                            contentColor = PolyculeColors.WarmDark,
                        ),
                    ) {
                        Text(stringResource(R.string.picker_permission_grant))
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(onClick = onPickBlank) {
                        Text(
                            text = stringResource(R.string.picker_blank_canvas),
                            color = PolyculeColors.TransPink,
                        )
                    }
                }
            } else if (uiState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PolyculeColors.TransBlue)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item(key = "blank_canvas_tile") {
                        BlankCanvasTile(onClick = onPickBlank)
                    }
                    items(uiState.items, key = { it.uriString }) { item ->
                        val selectionIndex = uiState.selectedItems.indexOfFirst {
                            it.uriString == item.uriString
                        }
                        MediaGridTile(
                            item = item,
                            selectionNumber = if (selectionIndex >= 0) {
                                selectionIndex + 1
                            } else {
                                null
                            },
                            onClick = { onToggleItem(item) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterTabChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) PolyculeColors.TransBlue else PolyculeColors.WarmDarkElevated,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) PolyculeColors.WarmDark else PolyculeColors.White,
        )
    }
}

@Composable
private fun BlankCanvasTile(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(PolyculeColors.WarmDarkElevated)
            .border(1.5.dp, PolyculeColors.TransPink, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                tint = PolyculeColors.TransPink,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.picker_blank_canvas),
                style = MaterialTheme.typography.labelMedium,
                color = PolyculeColors.White,
            )
        }
    }
}

@Composable
private fun MediaGridTile(item: DeviceMediaItem, selectionNumber: Int?, onClick: () -> Unit) {
    val isSelected = selectionNumber != null
    val thumbnail = rememberMediaThumbnail(uriString = item.uriString, kind = item.kind)
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(PolyculeColors.WarmDarkSurface)
            .then(
                if (isSelected) {
                    Modifier.border(3.dp, PolyculeColors.TransBlue, RoundedCornerShape(14.dp))
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick),
    ) {
        if (thumbnail != null) {
            Image(
                bitmap = thumbnail,
                contentDescription = item.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, PolyculeColors.WarmDark.copy(0.85f)),
                        ),
                    ),
            )
        } else {
            Text(
                text = item.displayName,
                style = MaterialTheme.typography.labelSmall,
                color = PolyculeColors.MutedOnDark,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(8.dp),
            )
        }
        if (item.kind == MediaKind.VIDEO) {
            Text(
                text = TimecodeFormatter.formatShort(item.durationMs),
                style = MaterialTheme.typography.labelSmall,
                color = PolyculeColors.White,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(PolyculeColors.WarmDark.copy(alpha = 0.78f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        if (selectionNumber != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(PolyculeColors.TransBlue),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = selectionNumber.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = PolyculeColors.WarmDark,
                )
            }
        }
    }
}
