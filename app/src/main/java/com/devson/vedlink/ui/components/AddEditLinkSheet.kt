package com.devson.vedlink.ui.components

import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.devson.vedlink.data.local.entity.TagEntity
import com.devson.vedlink.data.network.LinkMetadata
import com.devson.vedlink.ui.theme.appSurfaces
import com.devson.vedlink.ui.util.QrLinkScanner
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditLinkSheet(
    editingLink: LinkUiItem?,
    folders: List<FolderEntity>,
    existingTags: List<TagEntity>,
    onFetchPreview: suspend (String) -> LinkMetadata?,
    onSanitizeClipboard: (String?) -> String?,
    onCreateFolderInline: (suspend (String) -> Long?)? = null,
    initialUrl: String? = null,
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
    val scope = rememberCoroutineScope()
    val surfaces = MaterialTheme.appSurfaces
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var url by remember(editingLink, initialUrl) { mutableStateOf(editingLink?.url ?: initialUrl.orEmpty()) }
    var title by remember(editingLink) { mutableStateOf(editingLink?.title ?: "") }
    var description by remember(editingLink) { mutableStateOf(editingLink?.description ?: "") }
    var previewImageUrl by remember(editingLink) { mutableStateOf(editingLink?.previewImageUrl ?: "") }
    var faviconUrl by remember(editingLink) { mutableStateOf(editingLink?.faviconUrl ?: "") }
    var previewDomain by remember(editingLink) { mutableStateOf(editingLink?.domain ?: "") }
    var selectedFolderId by remember(editingLink) { mutableStateOf(editingLink?.folderId) }
    var personalNote by remember(editingLink) { mutableStateOf(editingLink?.personalNote ?: "") }
    var selectedTags by remember(editingLink) { mutableStateOf(editingLink?.tags ?: emptyList()) }
    var newTagInput by remember { mutableStateOf("") }
    var isFetchingPreview by remember { mutableStateOf(false) }
    var folderExpanded by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }

    suspend fun triggerFetch(targetUrl: String) {
        if (targetUrl.isBlank()) return
        isFetchingPreview = true
        val meta = onFetchPreview(targetUrl)
        isFetchingPreview = false
        if (meta != null) {
            if (title.isBlank() || editingLink == null) {
                title = meta.title ?: title
            }
            if (description.isBlank() || editingLink == null) {
                description = meta.description ?: description
            }
            if (previewImageUrl.isBlank() || editingLink == null) {
                previewImageUrl = meta.previewImageUrl ?: previewImageUrl
            }
            faviconUrl = meta.faviconUrl ?: faviconUrl
            previewDomain = meta.domain ?: previewDomain
        }
    }

    LaunchedEffect(url) {
        if (editingLink == null && url.isNotBlank()) {
            delay(500)
            triggerFetch(url)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = surfaces.cardContainer,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (editingLink == null) "Add Link" else "Edit Link",
                style = MaterialTheme.typography.titleLarge
            )

            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("URL") },
                singleLine = true,
                trailingIcon = {
                    if (url.isNotEmpty()) {
                        IconButton(onClick = { url = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear URL")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AssistChip(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val raw = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                        onSanitizeClipboard(raw)?.let { url = it }
                    },
                    label = { Text("Paste") },
                    leadingIcon = {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                )

                IconButton(
                    onClick = {
                        QrLinkScanner.scanQrUrl(
                            context = context,
                            onUrlScanned = { scannedUrl ->
                                url = scannedUrl
                                if (editingLink != null) {
                                    scope.launch { triggerFetch(scannedUrl) }
                                }
                            },
                            onNonUrlScanned = {
                                Toast.makeText(context, "Scanned QR does not contain a valid URL", Toast.LENGTH_SHORT).show()
                            },
                            onError = { message ->
                                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                ) {
                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = "Scan QR")
                }

                AssistChip(
                    enabled = url.isNotBlank() && !isFetchingPreview,
                    onClick = { scope.launch { triggerFetch(url) } },
                    label = { Text("Fetch") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                )

                if (editingLink != null && url.trim() != editingLink.originalUrl) {
                    AssistChip(
                        onClick = { url = editingLink.originalUrl },
                        label = { Text("Restore Original") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    )
                }
            }

            if (isFetchingPreview) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (url.isNotBlank() && (title.isNotBlank() || previewImageUrl.isNotBlank() || faviconUrl.isNotBlank())) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = surfaces.nestedContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(surfaces.cardContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            val img = previewImageUrl.takeIf { it.isNotBlank() } ?: faviconUrl.takeIf { it.isNotBlank() }
                            if (img != null) {
                                val req = remember(img) {
                                    ImageRequest.Builder(context).data(img).size(120, 120).crossfade(false).build()
                                }
                                AsyncImage(
                                    model = req,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(Icons.Rounded.Language, contentDescription = null)
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title.ifBlank { previewDomain.ifBlank { url } },
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (previewDomain.isNotBlank()) {
                                Text(
                                    text = previewDomain,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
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
                label = { Text("Custom Image URL (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExposedDropdownMenuBox(
                    expanded = folderExpanded,
                    onExpandedChange = { folderExpanded = it },
                    modifier = Modifier.weight(1f)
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

                if (onCreateFolderInline != null) {
                    IconButton(onClick = { showNewFolderDialog = true }) {
                        Icon(Icons.Rounded.CreateNewFolder, contentDescription = "New Folder")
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
                    Text(if (editingLink == null) "Save Link" else "Update Link")
                }
            }
        }
    }

    if (showNewFolderDialog && onCreateFolderInline != null) {
        var folderNameDraft by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            containerColor = surfaces.cardContainer,
            shape = RoundedCornerShape(28.dp),
            title = { Text("New Folder") },
            text = {
                OutlinedTextField(
                    value = folderNameDraft,
                    onValueChange = { folderNameDraft = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = folderNameDraft.isNotBlank(),
                    onClick = {
                        scope.launch {
                            val newId = onCreateFolderInline(folderNameDraft)
                            if (newId != null) selectedFolderId = newId
                            showNewFolderDialog = false
                        }
                    }
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel") }
            }
        )
    }
}
