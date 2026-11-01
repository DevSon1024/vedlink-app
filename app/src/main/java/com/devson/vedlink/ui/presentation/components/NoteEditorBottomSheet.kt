package com.devson.vedlink.ui.presentation.components

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.devson.vedlink.domain.model.Attachment
import com.devson.vedlink.domain.model.ChecklistItem
import com.devson.vedlink.domain.model.Note
import com.devson.vedlink.domain.model.Tag
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

val KeepNotePastelColors = listOf(
    Pair("Default", null),
    Pair("Coral", 0xFFFFCDD2.toInt()),
    Pair("Peach", 0xFFFFE0B2.toInt()),
    Pair("Sand", 0xFFFFF9C4.toInt()),
    Pair("Mint", 0xFFC8E6C9.toInt()),
    Pair("Sage", 0xFFDCEDC8.toInt()),
    Pair("Fog", 0xFFB2EBF2.toInt()),
    Pair("Storm", 0xFFBBDEFB.toInt()),
    Pair("Dusk", 0xFFD1C4E9.toInt()),
    Pair("Blossom", 0xFFF8BBD0.toInt()),
    Pair("Clay", 0xFFD7CCC8.toInt()),
    Pair("Chalk", 0xFFCFD8DC.toInt())
)

private val URL_REGEX = Regex(
    "(https?://[a-zA-Z0-9.-]+(?:\\.[a-zA-Z]{2,})+(?::\\d+)?(?:/[^\\s]*)?)",
    RegexOption.IGNORE_CASE
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorBottomSheet(
    note: Note? = null,
    initialChecklists: List<ChecklistItem> = emptyList(),
    allTags: List<Tag> = emptyList(),
    initialAssignedTags: List<Tag> = emptyList(),
    initialAttachments: List<Attachment> = emptyList(),
    onDismiss: () -> Unit,
    onSaveNote: (
        title: String,
        content: String,
        isPinned: Boolean,
        isArchived: Boolean,
        colorHex: Int?,
        checklists: List<ChecklistItem>,
        tagIds: List<Long>,
        reminderTimeMillis: Long?
    ) -> Unit,
    onConvertToLink: ((url: String, title: String, content: String) -> Unit)? = null,
    onAddAttachment: ((uri: String, fileName: String, mimeType: String, fileSize: Long) -> Unit)? = null,
    onRemoveAttachment: ((Attachment) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current

    // Attachments state
    val attachments = remember {
        mutableStateListOf<Attachment>().apply {
            addAll(initialAttachments)
        }
    }

    val safPickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        uris.forEach { uri ->
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (ignored: Exception) {}

            var fileName = "attachment"
            var fileSize = 0L
            val mimeType = context.contentResolver.getType(uri) ?: "application/octet-stream"

            try {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                    if (cursor.moveToFirst()) {
                        if (nameIdx != -1) fileName = cursor.getString(nameIdx) ?: "attachment"
                        if (sizeIdx != -1) fileSize = cursor.getLong(sizeIdx)
                    }
                }
            } catch (ignored: Exception) {}

            val newAtt = Attachment(
                noteId = note?.id ?: 0L,
                uri = uri.toString(),
                fileName = fileName,
                mimeType = mimeType,
                fileSize = fileSize
            )
            attachments.add(newAtt)
            onAddAttachment?.invoke(uri.toString(), fileName, mimeType, fileSize)
        }
    }

    // Text field states preserving selection & cursor position
    var titleValue by remember { mutableStateOf(TextFieldValue(note?.title ?: "")) }
    var contentValue by remember { mutableStateOf(TextFieldValue(note?.content ?: "")) }

    // Undo / Redo history
    val undoStack = remember { mutableStateListOf<TextFieldValue>() }
    val redoStack = remember { mutableStateListOf<TextFieldValue>() }

    var isPinned by remember { mutableStateOf(note?.isPinned ?: false) }
    var isArchived by remember { mutableStateOf(note?.isArchived ?: false) }
    var selectedColorHex by remember { mutableStateOf<Int?>(note?.colorHex) }
    var showColorPicker by remember { mutableStateOf(false) }

    // Checklist items state
    val checklistItems = remember {
        mutableStateListOf<ChecklistItem>().apply {
            addAll(initialChecklists)
        }
    }
    var newChecklistText by remember { mutableStateOf("") }

    // Tag management state
    val assignedTags = remember {
        mutableStateListOf<Tag>().apply {
            addAll(initialAssignedTags)
        }
    }
    var showTagDialog by remember { mutableStateOf(false) }
    var newTagInput by remember { mutableStateOf("") }

    // Reminder state
    var reminderTimeMillis by remember { mutableStateOf<Long?>(null) }
    var showReminderPicker by remember { mutableStateOf(false) }

    // Detected URL in content or title
    val detectedUrl = remember(titleValue.text, contentValue.text) {
        val inTitle = URL_REGEX.find(titleValue.text)?.value
        inTitle ?: URL_REGEX.find(contentValue.text)?.value
    }

    // Debounced autosave tracker
    var hasUnsavedChanges by remember { mutableStateOf(false) }

    fun pushUndo(state: TextFieldValue) {
        if (undoStack.size > 30) undoStack.removeAt(0)
        undoStack.add(state)
        redoStack.clear()
    }

    fun applyFormatting(prefix: String, suffix: String = "") {
        pushUndo(contentValue)
        val text = contentValue.text
        val selection = contentValue.selection

        val selectedText = if (selection.start != selection.end) {
            text.substring(selection.min, selection.max)
        } else ""

        val newText = buildString {
            append(text.substring(0, selection.min))
            append(prefix)
            append(selectedText)
            append(suffix)
            append(text.substring(selection.max))
        }

        val newCursor = if (selectedText.isEmpty()) {
            selection.min + prefix.length
        } else {
            selection.min + prefix.length + selectedText.length + suffix.length
        }

        contentValue = TextFieldValue(
            text = newText,
            selection = TextRange(newCursor)
        )
        hasUnsavedChanges = true
    }

    fun applyLinePrefix(prefix: String) {
        pushUndo(contentValue)
        val text = contentValue.text
        val selection = contentValue.selection
        val lineStart = text.lastIndexOf('\n', (selection.min - 1).coerceAtLeast(0)).let {
            if (it == -1) 0 else it + 1
        }

        val newText = buildString {
            append(text.substring(0, lineStart))
            append(prefix)
            append(text.substring(lineStart))
        }

        val newCursor = selection.min + prefix.length
        contentValue = TextFieldValue(
            text = newText,
            selection = TextRange(newCursor)
        )
        hasUnsavedChanges = true
    }

    // Debounced autosave: trigger 1000ms after user pauses typing
    LaunchedEffect(
        titleValue.text,
        contentValue.text,
        isPinned,
        isArchived,
        selectedColorHex,
        checklistItems.size,
        assignedTags.size,
        reminderTimeMillis
    ) {
        if (hasUnsavedChanges) {
            delay(1000)
            if (titleValue.text.isNotBlank() || contentValue.text.isNotBlank() || checklistItems.isNotEmpty()) {
                onSaveNote(
                    titleValue.text.trim(),
                    contentValue.text.trim(),
                    isPinned,
                    isArchived,
                    selectedColorHex,
                    checklistItems.toList(),
                    assignedTags.map { it.id },
                    reminderTimeMillis
                )
                hasUnsavedChanges = false
            }
        }
    }

    val sheetBgColor = selectedColorHex?.let { Color(it).copy(alpha = 0.25f) }
        ?: MaterialTheme.colorScheme.surfaceContainerLow

    ModalBottomSheet(
        onDismissRequest = {
            if (hasUnsavedChanges && (titleValue.text.isNotBlank() || contentValue.text.isNotBlank() || checklistItems.isNotEmpty())) {
                onSaveNote(
                    titleValue.text.trim(),
                    contentValue.text.trim(),
                    isPinned,
                    isArchived,
                    selectedColorHex,
                    checklistItems.toList(),
                    assignedTags.map { it.id },
                    reminderTimeMillis
                )
            }
            onDismiss()
        },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = sheetBgColor,
        tonalElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(bottom = 32.dp)
        ) {
            // Header Row: Title, Pin, Color, Archive, Undo, Redo
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (note == null) "New Note" else "Edit Note",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = {
                            if (undoStack.isNotEmpty()) {
                                val prev = undoStack.removeAt(undoStack.lastIndex)
                                redoStack.add(contentValue)
                                contentValue = prev
                                hasUnsavedChanges = true
                            }
                        },
                        enabled = undoStack.isNotEmpty(),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Undo",
                            tint = if (undoStack.isNotEmpty()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                        )
                    }

                    IconButton(
                        onClick = {
                            if (redoStack.isNotEmpty()) {
                                val next = redoStack.removeAt(redoStack.lastIndex)
                                undoStack.add(contentValue)
                                contentValue = next
                                hasUnsavedChanges = true
                            }
                        },
                        enabled = redoStack.isNotEmpty(),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Redo,
                            contentDescription = "Redo",
                            tint = if (redoStack.isNotEmpty()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                        )
                    }

                    IconButton(
                        onClick = {
                            isPinned = !isPinned
                            hasUnsavedChanges = true
                        },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = "Pin Note",
                            tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = { showColorPicker = !showColorPicker },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ColorLens,
                            contentDescription = "Pick Color",
                            tint = if (selectedColorHex != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = {
                            isArchived = !isArchived
                            hasUnsavedChanges = true
                        },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = if (isArchived) Icons.Filled.Archive else Icons.Outlined.Archive,
                            contentDescription = "Archive Note",
                            tint = if (isArchived) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            AnimatedVisibility(visible = showColorPicker) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(KeepNotePastelColors) { (name, hex) ->
                        val isSelected = selectedColorHex == hex
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(hex?.let { Color(it) } ?: MaterialTheme.colorScheme.surfaceVariant)
                                .border(
                                    width = if (isSelected) 3.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = CircleShape
                                )
                                .clickable {
                                    selectedColorHex = hex
                                    hasUnsavedChanges = true
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = name,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Link Integration Banner (if URL is detected in note)
            if (detectedUrl != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Link,
                                contentDescription = "Detected Link",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = detectedUrl,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    try {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(detectedUrl))
                                        context.startActivity(intent)
                                    } catch (ignored: Exception) {}
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.OpenInBrowser,
                                    contentDescription = "Open Link",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }

                            if (onConvertToLink != null) {
                                TextButton(
                                    onClick = {
                                        onConvertToLink(
                                            detectedUrl,
                                            titleValue.text.ifBlank { "Note Link" },
                                            contentValue.text
                                        )
                                        onDismiss()
                                    }
                                ) {
                                    Text("Save as Link", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Reminder pill (if set)
            if (reminderTimeMillis != null) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = "Active Reminder",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(reminderTimeMillis!!)),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(
                            onClick = {
                                reminderTimeMillis = null
                                hasUnsavedChanges = true
                            },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear reminder",
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            // Title Input
            OutlinedTextField(
                value = titleValue,
                onValueChange = {
                    titleValue = it
                    hasUnsavedChanges = true
                },
                placeholder = {
                    Text(
                        "Title",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                    focusedIndicatorColor = MaterialTheme.colorScheme.primary,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Markdown Formatting Toolbar
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth()
            ) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        IconButton(
                            onClick = { applyFormatting("**", "**") },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(Icons.Default.FormatBold, contentDescription = "Bold", modifier = Modifier.size(20.dp))
                        }
                    }
                    item {
                        IconButton(
                            onClick = { applyFormatting("*", "*") },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(Icons.Default.FormatItalic, contentDescription = "Italic", modifier = Modifier.size(20.dp))
                        }
                    }
                    item {
                        IconButton(
                            onClick = { applyLinePrefix("## ") },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(Icons.Default.Title, contentDescription = "Heading", modifier = Modifier.size(20.dp))
                        }
                    }
                    item {
                        IconButton(
                            onClick = { applyLinePrefix("- ") },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(Icons.Default.FormatListBulleted, contentDescription = "Bullet List", modifier = Modifier.size(20.dp))
                        }
                    }
                    item {
                        IconButton(
                            onClick = { applyLinePrefix("1. ") },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(Icons.Default.FormatListNumbered, contentDescription = "Numbered List", modifier = Modifier.size(20.dp))
                        }
                    }
                    item {
                        IconButton(
                            onClick = { applyLinePrefix("[ ] ") },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(Icons.Outlined.CheckBox, contentDescription = "Checklist Markdown", modifier = Modifier.size(20.dp))
                        }
                    }
                    item {
                        IconButton(
                            onClick = { applyFormatting("[", "](https://)") },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(Icons.Outlined.Link, contentDescription = "Add Link", modifier = Modifier.size(20.dp))
                        }
                    }
                    item {
                        IconButton(
                            onClick = { showReminderPicker = true },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsActive,
                                contentDescription = "Set Reminder",
                                tint = if (reminderTimeMillis != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    item {
                        IconButton(
                            onClick = { showTagDialog = true },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Label,
                                contentDescription = "Tags",
                                tint = if (assignedTags.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    item {
                        IconButton(
                            onClick = {
                                safPickerLauncher.launch(
                                    arrayOf("image/*", "application/pdf", "text/plain")
                                )
                            },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AttachFile,
                                contentDescription = "Attach File",
                                tint = if (attachments.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Attachments Preview Strip
            if (attachments.isNotEmpty()) {
                Text(
                    text = "Attachments (${attachments.size})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(attachments, key = { it.id.takeIf { id -> id > 0 } ?: it.uri }) { att ->
                        val isImage = att.mimeType.startsWith("image/")
                        val isPdf = att.mimeType == "application/pdf" || att.fileName.endsWith(".pdf", ignoreCase = true)
                        val formattedSize = remember(att.fileSize) {
                            when {
                                att.fileSize <= 0 -> ""
                                att.fileSize < 1024 -> "${att.fileSize} B"
                                att.fileSize < 1024 * 1024 -> "${att.fileSize / 1024} KB"
                                else -> String.format(Locale.US, "%.1f MB", att.fileSize.toFloat() / (1024 * 1024))
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier.clickable {
                                try {
                                    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(Uri.parse(att.uri), att.mimeType)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(viewIntent)
                                } catch (e: Exception) {
                                    android.widget.Toast.makeText(
                                        context,
                                        "Cannot open file: inaccessible or deleted",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isImage) {
                                    AsyncImage(
                                        model = att.uri,
                                        contentDescription = att.fileName,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(8.dp)),
                                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isPdf) Icons.Default.PictureAsPdf else Icons.Default.Description,
                                        contentDescription = null,
                                        tint = if (isPdf) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }

                                Column(modifier = Modifier.widthIn(max = 140.dp)) {
                                    Text(
                                        text = att.fileName,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium
                                    )
                                    if (formattedSize.isNotBlank()) {
                                        Text(
                                            text = formattedSize,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        attachments.remove(att)
                                        onRemoveAttachment?.invoke(att)
                                    },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove attachment",
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Body / Markdown Content Input
            OutlinedTextField(
                value = contentValue,
                onValueChange = {
                    contentValue = it
                    hasUnsavedChanges = true
                },
                placeholder = { Text("Note content, markdown, or thoughts...") },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp, max = 280.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                    focusedIndicatorColor = MaterialTheme.colorScheme.primary,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
            )

            // Tags Chips Row
            if (assignedTags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(assignedTags) { tag ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                            ) {
                                Text(
                                    text = "#${tag.name}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                IconButton(
                                    onClick = {
                                        assignedTags.remove(tag)
                                        hasUnsavedChanges = true
                                    },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove tag",
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Checklist Items Section
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Checklist Items (${checklistItems.count { it.isCompleted }}/${checklistItems.size})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            checklistItems.forEachIndexed { index, item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            checklistItems[index] = item.copy(isCompleted = !item.isCompleted)
                            hasUnsavedChanges = true
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (item.isCompleted) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                            contentDescription = if (item.isCompleted) "Completed" else "Incomplete",
                            tint = if (item.isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Text(
                        text = item.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (item.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )

                    // Move Up
                    if (index > 0) {
                        IconButton(
                            onClick = {
                                val prev = checklistItems[index - 1]
                                checklistItems[index - 1] = item.copy(position = index - 1)
                                checklistItems[index] = prev.copy(position = index)
                                hasUnsavedChanges = true
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(16.dp))
                        }
                    }

                    // Move Down
                    if (index < checklistItems.lastIndex) {
                        IconButton(
                            onClick = {
                                val next = checklistItems[index + 1]
                                checklistItems[index + 1] = item.copy(position = index + 1)
                                checklistItems[index] = next.copy(position = index)
                                hasUnsavedChanges = true
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(16.dp))
                        }
                    }

                    IconButton(
                        onClick = {
                            checklistItems.removeAt(index)
                            hasUnsavedChanges = true
                        },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Remove item",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Add new checklist item row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newChecklistText,
                    onValueChange = { newChecklistText = it },
                    placeholder = { Text("Add checklist item...") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Button(
                    onClick = {
                        if (newChecklistText.isNotBlank()) {
                            checklistItems.add(
                                ChecklistItem(
                                    syncId = UUID.randomUUID().toString(),
                                    noteId = note?.id ?: 0,
                                    text = newChecklistText.trim(),
                                    isCompleted = false,
                                    position = checklistItems.size
                                )
                            )
                            newChecklistText = ""
                            hasUnsavedChanges = true
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(56.dp)
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "Add")
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Action Buttons: Save & Cancel
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Cancel")
                }

                Spacer(modifier = Modifier.width(12.dp))

                Button(
                    onClick = {
                        onSaveNote(
                            titleValue.text.trim(),
                            contentValue.text.trim(),
                            isPinned,
                            isArchived,
                            selectedColorHex,
                            checklistItems.toList(),
                            assignedTags.map { it.id },
                            reminderTimeMillis
                        )
                        hasUnsavedChanges = false
                        onDismiss()
                    },
                    enabled = titleValue.text.isNotBlank() || contentValue.text.isNotBlank() || checklistItems.isNotEmpty(),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Save Note", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    // Reminder Picker Dialog
    if (showReminderPicker) {
        val now = Calendar.getInstance()
        AlertDialog(
            onDismissRequest = { showReminderPicker = false },
            title = { Text("Set Reminder", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val cal = Calendar.getInstance().apply {
                                set(Calendar.HOUR_OF_DAY, 18)
                                set(Calendar.MINUTE, 0)
                                set(Calendar.SECOND, 0)
                                if (timeInMillis <= System.currentTimeMillis()) {
                                    add(Calendar.DAY_OF_YEAR, 1)
                                }
                            }
                            reminderTimeMillis = cal.timeInMillis
                            hasUnsavedChanges = true
                            showReminderPicker = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Later today (6:00 PM)")
                    }

                    OutlinedButton(
                        onClick = {
                            val cal = Calendar.getInstance().apply {
                                add(Calendar.DAY_OF_YEAR, 1)
                                set(Calendar.HOUR_OF_DAY, 8)
                                set(Calendar.MINUTE, 0)
                                set(Calendar.SECOND, 0)
                            }
                            reminderTimeMillis = cal.timeInMillis
                            hasUnsavedChanges = true
                            showReminderPicker = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Tomorrow morning (8:00 AM)")
                    }

                    OutlinedButton(
                        onClick = {
                            val cal = Calendar.getInstance().apply {
                                add(Calendar.WEEK_OF_YEAR, 1)
                                set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                                set(Calendar.HOUR_OF_DAY, 9)
                                set(Calendar.MINUTE, 0)
                                set(Calendar.SECOND, 0)
                            }
                            reminderTimeMillis = cal.timeInMillis
                            hasUnsavedChanges = true
                            showReminderPicker = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Next week (Monday 9:00 AM)")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showReminderPicker = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Tag Selection Dialog
    if (showTagDialog) {
        AlertDialog(
            onDismissRequest = { showTagDialog = false },
            title = { Text("Assign Tags", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (allTags.isNotEmpty()) {
                        Text("Existing Tags:", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(allTags) { tag ->
                                val isAssigned = assignedTags.any { it.id == tag.id }
                                FilterChip(
                                    selected = isAssigned,
                                    onClick = {
                                        if (isAssigned) {
                                            assignedTags.removeAll { it.id == tag.id }
                                        } else {
                                            assignedTags.add(tag)
                                        }
                                        hasUnsavedChanges = true
                                    },
                                    label = { Text("#${tag.name}") }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newTagInput,
                            onValueChange = { newTagInput = it },
                            placeholder = { Text("Add new tag...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val clean = newTagInput.trim().lowercase().removePrefix("#")
                                if (clean.isNotBlank()) {
                                    val tag = Tag(name = clean)
                                    if (assignedTags.none { it.name.equals(clean, ignoreCase = true) }) {
                                        assignedTags.add(tag)
                                        hasUnsavedChanges = true
                                    }
                                    newTagInput = ""
                                }
                            },
                            enabled = newTagInput.isNotBlank(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Add")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTagDialog = false }) {
                    Text("Done")
                }
            }
        )
    }
}
