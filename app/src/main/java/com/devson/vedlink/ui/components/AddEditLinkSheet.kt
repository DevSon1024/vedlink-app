package com.devson.vedlink.ui.components

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.devson.vedlink.ui.theme.appSurfaces
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.devson.vedlink.data.local.entity.FolderEntity
import com.devson.vedlink.data.local.entity.TagEntity
import com.devson.vedlink.data.network.LinkMetadata
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditLinkSheet(
    editingLink: LinkUiItem?,
    folders: List<FolderEntity>,
    existingTags: List<TagEntity>,
    onFetchPreview: suspend (String) -> LinkMetadata?,
    onSanitizeClipboard: (String?) -> String?,
    onSave: (
        url: String,
        title: String?,
        description: String?,
        previewImageUrl: String?,
        faviconUrl: String?,
        folderId: Long?,
        personalNote: String?,
        tagNames: List<String>
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var url by remember(editingLink) { mutableStateOf(editingLink?.url ?: "") }
    var title by remember(editingLink) { mutableStateOf(editingLink?.title ?: "") }
    var description by remember(editingLink) { mutableStateOf(editingLink?.description ?: "") }
    var previewImageUrl by remember(editingLink) { mutableStateOf(editingLink?.previewImageUrl ?: "") }
    var faviconUrl by remember(editingLink) { mutableStateOf(editingLink?.faviconUrl ?: "") }
    var selectedFolderId by remember(editingLink) { mutableStateOf(editingLink?.folderId) }
    var personalNote by remember(editingLink) { mutableStateOf(editingLink?.personalNote ?: "") }
    var selectedTags by remember(editingLink) { mutableStateOf(editingLink?.tags ?: emptyList()) }
    var newTagInput by remember { mutableStateOf("") }
    var isFetchingPreview by remember { mutableStateOf(false) }
    var folderExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(url) {
        if (editingLink == null && url.isNotBlank()) {
            delay(400)
            isFetchingPreview = true
            val meta = onFetchPreview(url)
            isFetchingPreview = false
            if (meta != null) {
                if (title.isBlank()) title = meta.title.orEmpty()
                if (description.isBlank()) description = meta.description.orEmpty()
                if (previewImageUrl.isBlank()) previewImageUrl = meta.previewImageUrl.orEmpty()
                if (faviconUrl.isBlank()) faviconUrl = meta.faviconUrl.orEmpty()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.appSurfaces.cardContainer,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (editingLink == null) "Add Link" else "Edit Link",
                style = MaterialTheme.typography.titleLarge
            )

            if (isFetchingPreview) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("URL") },
                singleLine = true,
                trailingIcon = {
                    IconButton(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val raw = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                        onSanitizeClipboard(raw)?.let { url = it }
                    }) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste URL")
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            if (editingLink != null && url.trim() != editingLink.originalUrl) {
                AssistChip(
                    onClick = { url = editingLink.originalUrl },
                    label = { Text("Restore Original URL") },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.Restore,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description (optional)") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = previewImageUrl,
                onValueChange = { previewImageUrl = it },
                label = { Text("Custom Preview Image URL (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            ExposedDropdownMenuBox(
                expanded = folderExpanded,
                onExpandedChange = { folderExpanded = it }
            ) {
                val folderName = folders.firstOrNull { it.id == selectedFolderId }?.name ?: "No Folder"
                OutlinedTextField(
                    value = folderName,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Folder") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = folderExpanded) },
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = folderExpanded,
                    onDismissRequest = { folderExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("No Folder") },
                        onClick = {
                            selectedFolderId = null
                            folderExpanded = false
                        }
                    )
                    folders.forEach { folder ->
                        DropdownMenuItem(
                            text = { Text(folder.name) },
                            onClick = {
                                selectedFolderId = folder.id
                                folderExpanded = false
                            }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = newTagInput,
                    onValueChange = { newTagInput = it },
                    label = { Text("Add Tag") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        val clean = newTagInput.trim()
                        if (clean.isNotBlank() && clean !in selectedTags) {
                            selectedTags = selectedTags + clean
                            newTagInput = ""
                        }
                    }
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add Tag")
                }
            }

            val allTagNames = remember(existingTags, selectedTags) {
                (existingTags.map { it.name } + selectedTags).distinct()
            }
            if (allTagNames.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    allTagNames.forEach { tagName ->
                        val active = tagName in selectedTags
                        FilterChip(
                            selected = active,
                            onClick = {
                                selectedTags = if (active) selectedTags - tagName else selectedTags + tagName
                            },
                            label = { Text("#$tagName") }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = personalNote,
                onValueChange = { personalNote = it },
                label = { Text("Personal Note (optional)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
                Button(
                    enabled = url.isNotBlank(),
                    onClick = {
                        onSave(
                            url.trim(),
                            title.ifBlank { null },
                            description.ifBlank { null },
                            previewImageUrl.ifBlank { null },
                            faviconUrl.ifBlank { null },
                            selectedFolderId,
                            personalNote.ifBlank { null },
                            selectedTags
                        )
                        onDismiss()
                    }
                ) {
                    Text(if (editingLink == null) "Save" else "Update")
                }
            }
        }
    }
}
