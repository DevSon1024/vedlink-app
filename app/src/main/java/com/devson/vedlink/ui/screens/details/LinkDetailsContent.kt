package com.devson.vedlink.ui.screens.details

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.devson.vedlink.data.local.entity.FolderEntity
import com.devson.vedlink.data.local.entity.LinkEntity
import com.devson.vedlink.data.local.entity.TagEntity
import com.devson.vedlink.ui.theme.appSurfaces
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun LinkDetailsContent(
    link: LinkEntity,
    linkTags: List<TagEntity>,
    folders: List<FolderEntity>,
    allTags: List<TagEntity>,
    isRefreshingMetadata: Boolean,
    onOpenUrl: () -> Unit,
    onCopyUrl: () -> Unit,
    onUpdateUrl: (String) -> Unit,
    onRestoreOriginalUrl: () -> Unit,
    onAssignFolder: (Long?) -> Unit,
    onToggleTag: (String, Boolean) -> Unit,
    onSavePersonalNote: (String) -> Unit,
    onRefreshMetadata: () -> Unit
) {
    val context = LocalContext.current
    val surfaces = MaterialTheme.appSurfaces
    var previewFailed by remember(link.previewImageUrl) { mutableStateOf(false) }
    var showUrlDialog by remember { mutableStateOf(false) }
    var showFolderMenu by remember { mutableStateOf(false) }
    var showNewTagDialog by remember { mutableStateOf(false) }
    var noteDraft by remember(link.id, link.personalNote) { mutableStateOf(link.personalNote.orEmpty()) }

    val dateFormat = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }

    val previewRequest = remember(link.previewImageUrl) {
        link.previewImageUrl?.let {
            ImageRequest.Builder(context)
                .data(it)
                .size(720, 405)
                .crossfade(false)
                .build()
        }
    }

    val faviconRequest = remember(link.faviconUrl) {
        link.faviconUrl?.let {
            ImageRequest.Builder(context)
                .data(it)
                .size(64, 64)
                .crossfade(false)
                .build()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(24.dp))
                .background(surfaces.nestedContainer),
            contentAlignment = Alignment.Center
        ) {
            if (previewRequest != null && !previewFailed) {
                AsyncImage(
                    model = previewRequest,
                    contentDescription = link.title,
                    contentScale = ContentScale.Crop,
                    onError = { previewFailed = true },
                    modifier = Modifier.fillMaxSize()
                )
            } else if (faviconRequest != null) {
                AsyncImage(
                    model = faviconRequest,
                    contentDescription = link.domain,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(48.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Language,
                    contentDescription = null,
                    modifier = Modifier.size(42.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isRefreshingMetadata || link.metadataStatus == "PENDING") {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Text(
                        text = "Fetching...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            } else if (link.metadataStatus == "FAILED") {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.errorContainer,
                    onClick = onRefreshMetadata,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Text(
                        text = "Metadata failed - Retry",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Text(
            text = link.title?.takeIf { it.isNotBlank() } ?: link.domain ?: link.url,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = surfaces.cardContainer,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .combinedClickable(
                    onClick = onOpenUrl,
                    onLongClick = { showUrlDialog = true }
                )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (faviconRequest != null) {
                    AsyncImage(
                        model = faviconRequest,
                        contentDescription = null,
                        modifier = Modifier
                            .size(18.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = link.url,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (!link.description.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = surfaces.cardContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = link.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val activeFolder = folders.firstOrNull { it.id == link.folderId }
            Box {
                AssistChip(
                    onClick = { showFolderMenu = true },
                    label = { Text(activeFolder?.name ?: "No Folder") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                )
                DropdownMenu(
                    expanded = showFolderMenu,
                    onDismissRequest = { showFolderMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("No Folder") },
                        onClick = {
                            showFolderMenu = false
                            onAssignFolder(null)
                        }
                    )
                    folders.forEach { folder ->
                        DropdownMenuItem(
                            text = { Text(folder.name) },
                            onClick = {
                                showFolderMenu = false
                                onAssignFolder(folder.id)
                            }
                        )
                    }
                }
            }

            val attachedNames = linkTags.map { it.name }.toSet()
            allTags.forEach { tag ->
                val attached = tag.name in attachedNames
                FilterChip(
                    selected = attached,
                    onClick = { onToggleTag(tag.name, attached) },
                    label = { Text("#${tag.name}") }
                )
            }
            AssistChip(
                onClick = { showNewTagDialog = true },
                label = { Text("Add Tag") },
                leadingIcon = {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = noteDraft,
                onValueChange = { noteDraft = it },
                label = { Text("Personal Note") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )
            if (noteDraft.trim() != link.personalNote.orEmpty().trim()) {
                Button(
                    onClick = { onSavePersonalNote(noteDraft) },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Save Note")
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Saved ${dateFormat.format(Date(link.createdAt))}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Updated ${dateFormat.format(Date(link.updatedAt))}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedButton(
                enabled = !isRefreshingMetadata,
                onClick = onRefreshMetadata
            ) {
                if (isRefreshingMetadata) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text("Refresh Metadata")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showNewTagDialog) {
        var newTagDraft by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewTagDialog = false },
            containerColor = surfaces.cardContainer,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Add Tag") },
            text = {
                OutlinedTextField(
                    value = newTagDraft,
                    onValueChange = { newTagDraft = it },
                    label = { Text("Tag name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = newTagDraft.isNotBlank(),
                    onClick = {
                        onToggleTag(newTagDraft.trim(), false)
                        showNewTagDialog = false
                    }
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewTagDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showUrlDialog) {
        var urlDraft by remember(link.url) { mutableStateOf(link.url) }
        AlertDialog(
            onDismissRequest = { showUrlDialog = false },
            containerColor = surfaces.cardContainer,
            shape = RoundedCornerShape(28.dp),
            title = { Text("URL Actions") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = urlDraft,
                        onValueChange = { urlDraft = it },
                        label = { Text("Edit URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (urlDraft.trim() != link.originalUrl) {
                        AssistChip(
                            onClick = {
                                onRestoreOriginalUrl()
                                showUrlDialog = false
                            },
                            label = { Text("Restore Original URL") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = urlDraft.isNotBlank(),
                    onClick = {
                        onUpdateUrl(urlDraft)
                        showUrlDialog = false
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        onCopyUrl()
                        showUrlDialog = false
                    }) {
                        Text("Copy")
                    }
                    TextButton(onClick = { showUrlDialog = false }) {
                        Text("Cancel")
                    }
                }
            }
        )
    }
}
