package com.devson.vedlink.ui.presentation.screens

import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devson.vedlink.domain.model.Note
import com.devson.vedlink.ui.presentation.components.*
import com.devson.vedlink.ui.viewmodel.NotesUiEvent
import com.devson.vedlink.ui.presentation.components.SelectionActionItem
import com.devson.vedlink.ui.presentation.components.SelectionBottomBarConfig
import com.devson.vedlink.ui.viewmodel.NotesViewModel
import kotlinx.coroutines.flow.collectLatest

@Composable
fun NotesScreen(
    isActive: Boolean = false,
    onUpdateTopBarConfig: (TopBarConfig) -> Unit = {},
    onUpdateSelectionBottomBar: (SelectionBottomBarConfig) -> Unit = {},
    noteIdToEdit: Long? = null,
    onNoteEdited: () -> Unit = {},
    viewModel: NotesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var isSearchActive by rememberSaveable { mutableStateOf(false) }
    var selectedNoteForEdit by remember { mutableStateOf<Note?>(null) }
    var showCreateNoteSheet by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(noteIdToEdit, uiState.notes) {
        if (noteIdToEdit != null && noteIdToEdit > 0L) {
            val found = uiState.notes.firstOrNull { it.id == noteIdToEdit }
            if (found != null) {
                selectedNoteForEdit = found
                onNoteEdited()
            }
        }
    }

    // Bulk action dialogs
    var showBulkTagDialog by rememberSaveable { mutableStateOf(false) }
    var showBulkMoveFolderDialog by rememberSaveable { mutableStateOf(false) }

    // Multi-selection state
    var isSelectionMode by rememberSaveable { mutableStateOf(false) }
    var selectedNoteIdsList by rememberSaveable { mutableStateOf<List<Long>>(emptyList()) }
    val selectedNoteIds by remember(selectedNoteIdsList) { derivedStateOf { selectedNoteIdsList.toSet() } }

    val haptic = LocalHapticFeedback.current

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collectLatest { event ->
            when (event) {
                is NotesUiEvent.ShowError -> snackbarHostState.showSnackbar(event.message)
                is NotesUiEvent.ShowSuccess -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    fun exitSelectionMode() {
        isSelectionMode = false
        selectedNoteIdsList = emptyList()
    }

    fun handleLongPress(noteId: Long) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (!isSelectionMode) {
            isSelectionMode = true
            selectedNoteIdsList = listOf(noteId)
        }
    }

    fun handleSelectionClick(noteId: Long) {
        selectedNoteIdsList = if (selectedNoteIdsList.contains(noteId)) {
            val next = selectedNoteIdsList - noteId
            if (next.isEmpty()) isSelectionMode = false
            next
        } else {
            selectedNoteIdsList + noteId
        }
    }

    fun handleSelectAll() {
        if (selectedNoteIdsList.size == uiState.notes.size) {
            exitSelectionMode()
        } else {
            selectedNoteIdsList = uiState.notes.map { it.id }
        }
    }

    LaunchedEffect(isActive) {
        if (!isActive && isSelectionMode) {
            exitSelectionMode()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onUpdateSelectionBottomBar(SelectionBottomBarConfig())
        }
    }

    LaunchedEffect(
        isActive,
        isSelectionMode,
        selectedNoteIdsList,
        uiState.isArchivedView,
        uiState.isTrashView,
        uiState.layoutMode
    ) {
        if (!isActive) {
            onUpdateSelectionBottomBar(SelectionBottomBarConfig())
            return@LaunchedEffect
        }
        if (isSelectionMode) {
            val actions = buildList {
                if (!uiState.isTrashView) {
                    add(
                        SelectionActionItem(
                            icon = Icons.Outlined.Label,
                            label = "Tag",
                            onClick = { showBulkTagDialog = true }
                        )
                    )
                    add(
                        SelectionActionItem(
                            icon = Icons.Outlined.Folder,
                            label = "Folder",
                            onClick = { showBulkMoveFolderDialog = true }
                        )
                    )
                    add(
                        SelectionActionItem(
                            icon = Icons.Outlined.PushPin,
                            label = "Pin",
                            onClick = { viewModel.togglePinMultiple(selectedNoteIdsList) }
                        )
                    )
                    add(
                        SelectionActionItem(
                            icon = Icons.Outlined.Archive,
                            label = "Archive",
                            onClick = { viewModel.toggleArchiveMultiple(selectedNoteIdsList) }
                        )
                    )
                } else {
                    add(
                        SelectionActionItem(
                            icon = Icons.Outlined.Restore,
                            label = "Restore",
                            onClick = {
                                viewModel.restoreNotes(selectedNoteIdsList)
                                exitSelectionMode()
                            }
                        )
                    )
                }
                add(
                    SelectionActionItem(
                        icon = Icons.Default.Delete,
                        label = "Delete",
                        isDestructive = true,
                        onClick = { showDeleteConfirmDialog = true }
                    )
                )
            }
            onUpdateSelectionBottomBar(
                SelectionBottomBarConfig(
                    isSelectionMode = true,
                    actions = actions
                )
            )
            onUpdateTopBarConfig(
                TopBarConfig(
                    title = "${selectedNoteIdsList.size} Selected",
                    navigationIcon = {
                        IconButton(onClick = { exitSelectionMode() }) {
                            Icon(Icons.Default.Close, contentDescription = "Close selection")
                        }
                    },
                    actions = {
                        IconButton(onClick = { handleSelectAll() }) {
                            Icon(
                                imageVector = if (selectedNoteIdsList.size == uiState.notes.size) Icons.Default.Deselect else Icons.Default.SelectAll,
                                contentDescription = "Select all"
                            )
                        }
                    }
                )
            )
        } else {
            onUpdateSelectionBottomBar(SelectionBottomBarConfig())
            val titleText = when {
                uiState.isTrashView -> "Trash (${uiState.deletedNotesCount})"
                uiState.isArchivedView -> "Archived Notes"
                else -> "Notes"
            }

            onUpdateTopBarConfig(
                TopBarConfig(
                    title = titleText,
                    actions = {
                        IconButton(onClick = { viewModel.toggleLayoutMode() }) {
                            Icon(
                                imageVector = if (uiState.layoutMode == "grid") Icons.Default.GridView else Icons.Default.ViewAgenda,
                                contentDescription = "Toggle layout",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { isSearchActive = !isSearchActive }) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search",
                                tint = if (isSearchActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { viewModel.toggleArchivedView() }) {
                            Icon(
                                imageVector = if (uiState.isArchivedView) Icons.Filled.Archive else Icons.Outlined.Archive,
                                contentDescription = "Toggle archive",
                                tint = if (uiState.isArchivedView) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { viewModel.toggleTrashView() }) {
                            BadgedBox(
                                badge = {
                                    if (uiState.deletedNotesCount > 0) {
                                        Badge { Text("${uiState.deletedNotesCount}") }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = if (uiState.isTrashView) Icons.Filled.DeleteSweep else Icons.Outlined.DeleteSweep,
                                    contentDescription = "Trash",
                                    tint = if (uiState.isTrashView) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                )
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Search Bar
            AnimatedVisibility(visible = isSearchActive && !isSelectionMode) {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    VedLinkSearchField(
                        query = uiState.searchQuery,
                        onQueryChange = { viewModel.onSearchQueryChange(it) },
                        placeholderText = "Search notes by title or content...",
                        onSearch = { viewModel.onSearchQueryChange(it) }
                    )
                }
            }

            // Tag Filter Chips Bar
            if (!isSelectionMode && uiState.availableTags.isNotEmpty() && !uiState.isTrashView) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        VedLinkFilterChip(
                            selected = uiState.selectedTag == null,
                            onClick = { viewModel.selectTag(null) },
                            label = "All Notes"
                        )
                    }

                    items(uiState.availableTags) { tag ->
                        VedLinkFilterChip(
                            selected = uiState.selectedTag == tag.name,
                            onClick = { viewModel.selectTag(tag.name) },
                            label = "#${tag.name}"
                        )
                    }
                }
            }

            // Main Content Area
            if (uiState.notes.isEmpty()) {
                val emptyTitle = when {
                    uiState.isTrashView -> "Trash is empty"
                    uiState.isArchivedView -> "No archived notes"
                    else -> "No notes yet"
                }
                val emptyDesc = when {
                    uiState.isTrashView -> "Deleted notes will appear here before being permanently removed."
                    uiState.isArchivedView -> "Notes you archive will appear here."
                    else -> "Capture standalone notes, checklists, thoughts, and ideas."
                }
                VedLinkEmptyState(
                    title = emptyTitle,
                    description = emptyDesc,
                    icon = if (uiState.isTrashView) Icons.Outlined.DeleteSweep else Icons.Outlined.NoteAdd,
                    actionLabel = if (!uiState.isArchivedView && !uiState.isTrashView) "Create First Note" else null,
                    onActionClick = { showCreateNoteSheet = true },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val gridCols = if (uiState.layoutMode == "grid") StaggeredGridCells.Fixed(2) else StaggeredGridCells.Fixed(1)

                LazyVerticalStaggeredGrid(
                    columns = gridCols,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalItemSpacing = 10.dp,
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Pinned notes section
                    if (uiState.pinnedNotes.isNotEmpty() && !uiState.isTrashView) {
                        item(span = StaggeredGridItemSpan.FullLine) {
                            Text(
                                text = "PINNED",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                            )
                        }

                        items(
                            items = uiState.pinnedNotes,
                            key = { "pinned-note-${it.id}" }
                        ) { note ->
                            NoteCard(
                                note = note,
                                onClick = {
                                    if (isSelectionMode) handleSelectionClick(note.id)
                                    else selectedNoteForEdit = note
                                },
                                onLongClick = { handleLongPress(note.id) },
                                isSelected = note.id in selectedNoteIds,
                                isSelectionMode = isSelectionMode
                            )
                        }

                        if (uiState.otherNotes.isNotEmpty()) {
                            item(span = StaggeredGridItemSpan.FullLine) {
                                Text(
                                    text = "OTHERS",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                                )
                            }
                        }
                    }

                    // Other notes / trash notes section
                    items(
                        items = uiState.otherNotes,
                        key = { "other-note-${it.id}" }
                    ) { note ->
                        NoteCard(
                            note = note,
                            onClick = {
                                if (isSelectionMode) handleSelectionClick(note.id)
                                else if (!uiState.isTrashView) selectedNoteForEdit = note
                            },
                            onLongClick = { handleLongPress(note.id) },
                            isSelected = note.id in selectedNoteIds,
                            isSelectionMode = isSelectionMode
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 80.dp)
        )

        // Note Editor Sheet (for creating new note)
        if (showCreateNoteSheet) {
            NoteEditorBottomSheet(
                note = null,
                allTags = uiState.availableTags,
                onDismiss = { showCreateNoteSheet = false },
                onSaveNote = { title, content, isPinned, isArchived, colorHex, checklists, tagIds, reminderTimeMillis ->
                    viewModel.createNote(
                        title = title,
                        content = content,
                        isPinned = isPinned,
                        isArchived = isArchived,
                        colorHex = colorHex,
                        checklists = checklists,
                        tagIds = tagIds,
                        reminderTimeMillis = reminderTimeMillis
                    )
                },
                onConvertToLink = { url, title, content ->
                    viewModel.convertNoteToLink(url, title, content)
                }
            )
        }

        // Note Editor Sheet (for editing existing note)
        selectedNoteForEdit?.let { noteToEdit ->
            val noteAttachments by viewModel.getAttachmentsForNote(noteToEdit.id)
                .collectAsStateWithLifecycle(emptyList())

            NoteEditorBottomSheet(
                note = noteToEdit,
                allTags = uiState.availableTags,
                initialAttachments = noteAttachments,
                onDismiss = { selectedNoteForEdit = null },
                onSaveNote = { title, content, isPinned, isArchived, colorHex, checklists, tagIds, reminderTimeMillis ->
                    viewModel.updateNote(
                        note = noteToEdit,
                        title = title,
                        content = content,
                        isPinned = isPinned,
                        isArchived = isArchived,
                        colorHex = colorHex,
                        checklists = checklists,
                        tagIds = tagIds,
                        reminderTimeMillis = reminderTimeMillis
                    )
                },
                onConvertToLink = { url, title, content ->
                    viewModel.convertNoteToLink(url, title, content)
                },
                onAddAttachment = { uri, name, mime, size ->
                    viewModel.addAttachment(noteToEdit.id, uri, name, mime, size)
                },
                onRemoveAttachment = { att ->
                    viewModel.removeAttachment(att)
                }
            )
        }

        // Bulk Tag Dialog
        if (showBulkTagDialog) {
            AlertDialog(
                onDismissRequest = { showBulkTagDialog = false },
                title = { Text("Assign Tag to Selected", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Select a tag to assign to ${selectedNoteIdsList.size} notes:")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(uiState.availableTags) { tag ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        viewModel.bulkAssignTag(selectedNoteIdsList, tag.id)
                                        showBulkTagDialog = false
                                        exitSelectionMode()
                                    },
                                    label = { Text("#${tag.name}") }
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showBulkTagDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        // Bulk Move Folder Dialog
        if (showBulkMoveFolderDialog) {
            AlertDialog(
                onDismissRequest = { showBulkMoveFolderDialog = false },
                title = { Text("Move to Folder", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = {
                                viewModel.bulkMoveToFolder(selectedNoteIdsList, null)
                                showBulkMoveFolderDialog = false
                                exitSelectionMode()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Remove from folder (No folder)")
                        }

                        uiState.folders.forEach { folder ->
                            OutlinedButton(
                                onClick = {
                                    viewModel.bulkMoveToFolder(selectedNoteIdsList, folder.id)
                                    showBulkMoveFolderDialog = false
                                    exitSelectionMode()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(folder.name)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showBulkMoveFolderDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        // Delete Confirm Dialog
        if (showDeleteConfirmDialog) {
            val isPermanent = uiState.isTrashView
            VedLinkConfirmDialog(
                title = if (isPermanent) "Delete Permanently" else "Move to Trash",
                message = if (isPermanent) {
                    "Are you sure you want to permanently delete ${selectedNoteIdsList.size} selected note(s)? This cannot be undone."
                } else {
                    "Move ${selectedNoteIdsList.size} selected note(s) to Trash? You can restore them anytime from Trash."
                },
                confirmButtonText = if (isPermanent) "Delete Forever" else "Move to Trash",
                isDestructive = true,
                onConfirm = {
                    showDeleteConfirmDialog = false
                    if (isPermanent) {
                        viewModel.permanentlyDeleteNotes(selectedNoteIdsList)
                    } else {
                        viewModel.deleteNotes(selectedNoteIdsList)
                    }
                    exitSelectionMode()
                },
                onDismiss = { showDeleteConfirmDialog = false }
            )
        }
    }
}
