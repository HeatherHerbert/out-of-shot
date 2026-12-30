package uk.heatherherbert.outofshot.ui.home

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import java.text.DateFormat
import java.util.Date
import uk.heatherherbert.outofshot.R
import uk.heatherherbert.outofshot.data.preferences.TELEPROMPTER_REPO_URL
import uk.heatherherbert.outofshot.data.repository.DraftSummary
import uk.heatherherbert.outofshot.domain.model.MediaKind
import uk.heatherherbert.outofshot.ui.common.rememberMediaThumbnail
import uk.heatherherbert.outofshot.ui.theme.PolyculeColors
import uk.heatherherbert.outofshot.util.TimecodeFormatter

/** Entry screen showing "New Project" and the user's autosaved drafts. */
@Composable
fun HomeScreen(
    drafts: List<DraftSummary>,
    showTeleprompterPromo: Boolean,
    onDismissTeleprompterPromo: () -> Unit,
    onNewProject: () -> Unit,
    onOpenDraft: (String) -> Unit,
    onRenameDraft: (String, String) -> Unit,
    onDuplicateDraft: (String) -> Unit,
    onDeleteDraft: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var renameTarget by remember { mutableStateOf<DraftSummary?>(null) }
    var deleteTarget by remember { mutableStateOf<DraftSummary?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = PolyculeColors.WarmDark,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp),
        ) {
            Spacer(modifier = Modifier.height(20.dp))
            HomeHeader()
            Spacer(modifier = Modifier.height(24.dp))
            NewProjectBanner(onClick = onNewProject)
            Spacer(modifier = Modifier.height(28.dp))
            Text(
                text = stringResource(R.string.home_drafts_title),
                style = MaterialTheme.typography.titleLarge,
                color = PolyculeColors.White,
            )
            Spacer(modifier = Modifier.height(12.dp))

            if (drafts.isEmpty()) {
                EmptyDraftsState(modifier = Modifier.weight(1f))
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    items(drafts, key = { it.id }) { draft ->
                        DraftCard(
                            draft = draft,
                            onClick = { onOpenDraft(draft.id) },
                            onRename = { renameTarget = draft },
                            onDuplicate = { onDuplicateDraft(draft.id) },
                            onDelete = { deleteTarget = draft },
                        )
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        RenameDraftDialog(
            initialTitle = target.title,
            onDismiss = { renameTarget = null },
            onConfirm = { newTitle ->
                onRenameDraft(target.id, newTitle)
                renameTarget = null
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = PolyculeColors.WarmDarkElevated,
            title = {
                Text(
                    text = stringResource(R.string.home_delete_confirm),
                    color = PolyculeColors.White,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.home_delete_message, target.title),
                    color = PolyculeColors.MutedOnDark,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteDraft(target.id)
                        deleteTarget = null
                    },
                ) {
                    Text(
                        text = stringResource(R.string.home_delete),
                        color = PolyculeColors.ErrorWarm,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(
                        text = stringResource(R.string.home_cancel),
                        color = PolyculeColors.MutedOnDark,
                    )
                }
            },
        )
    }

    if (showTeleprompterPromo) {
        AlertDialog(
            onDismissRequest = onDismissTeleprompterPromo,
            containerColor = PolyculeColors.WarmDarkElevated,
            title = {
                Text(
                    text = stringResource(R.string.promo_teleprompter_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = PolyculeColors.TransPink,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.promo_teleprompter_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = PolyculeColors.White,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDismissTeleprompterPromo()
                        val viewIntent = Intent(
                            Intent.ACTION_VIEW,
                            TELEPROMPTER_REPO_URL.toUri(),
                        )
                        context.startActivity(viewIntent)
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PolyculeColors.TransBlue,
                        contentColor = PolyculeColors.WarmDark,
                    ),
                ) {
                    Text(stringResource(R.string.promo_teleprompter_open))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissTeleprompterPromo) {
                    Text(
                        text = stringResource(R.string.promo_teleprompter_dismiss),
                        color = PolyculeColors.MutedOnDark,
                    )
                }
            },
        )
    }
}

@Composable
private fun HomeHeader(modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(PolyculeColors.TransBlue, PolyculeColors.TransPink),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = PolyculeColors.WarmDark,
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                color = PolyculeColors.White,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.home_tagline),
            style = MaterialTheme.typography.bodyMedium,
            color = PolyculeColors.MutedOnDark,
        )
    }
}

@Composable
private fun NewProjectBanner(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(68.dp),
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = PolyculeColors.TransBlue,
            contentColor = PolyculeColors.WarmDark,
        ),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(PolyculeColors.WarmDark.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                tint = PolyculeColors.WarmDark,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = stringResource(R.string.home_new_project),
            style = MaterialTheme.typography.titleLarge,
            color = PolyculeColors.WarmDark,
        )
    }
}

@Composable
private fun DraftCard(
    draft: DraftSummary,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val dateLabel = remember(draft.updatedAtMs) {
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
            .format(Date(draft.updatedAtMs))
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = PolyculeColors.WarmDarkElevated),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val draftThumb = rememberMediaThumbnail(
                uriString = draft.thumbnailUri,
                kind = MediaKind.VIDEO,
            )
            Box(
                modifier = Modifier
                    .size(width = 56.dp, height = 56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(PolyculeColors.WarmDarkSurface),
                contentAlignment = Alignment.Center,
            ) {
                if (draftThumb != null) {
                    Image(
                        bitmap = draftThumb,
                        contentDescription = draft.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = PolyculeColors.TransPink,
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = draft.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = PolyculeColors.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${TimecodeFormatter.formatWithTenths(draft.durationMs)} • $dateLabel",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PolyculeColors.MutedOnDark,
                )
                if (draft.hasMissingMedia) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.home_missing_media_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = PolyculeColors.ErrorWarm,
                    )
                }
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = null,
                        tint = PolyculeColors.MutedOnDark,
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.home_rename)) },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.home_duplicate)) },
                        onClick = {
                            menuExpanded = false
                            onDuplicate()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.home_delete)) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyDraftsState(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.home_empty_title),
                style = MaterialTheme.typography.titleLarge,
                color = PolyculeColors.TransPink,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.home_empty_body),
                style = MaterialTheme.typography.bodyLarge,
                color = PolyculeColors.MutedOnDark,
            )
        }
    }
}

@Composable
private fun RenameDraftDialog(
    initialTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember(initialTitle) { mutableStateOf(initialTitle) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PolyculeColors.WarmDarkElevated,
        title = {
            Text(
                text = stringResource(R.string.home_rename_title),
                color = PolyculeColors.White,
            )
        },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                label = { Text(stringResource(R.string.home_draft_name_label)) },
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }) {
                Text(
                    text = stringResource(R.string.home_save),
                    color = PolyculeColors.TransBlue,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.home_cancel),
                    color = PolyculeColors.MutedOnDark,
                )
            }
        },
    )
}
