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
import com.devson.vedlink.ui.viewmodel.NotesViewModel
import kotlinx.coroutines.flow.collectLatest

@Composable
fun NotesScreen(
    isActive: Boolean = false,
    onUpdateTopBarConfig: (TopBarConfig) -> Unit = {},
    viewModel: NotesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var isSearchActive by rememberSaveable { mutableStateOf(false) }
    var selectedNoteForEdit by remember { mutableStateOf<Note?>(null) }
    var showCreateNoteSheet by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by rememberSaveable { mutableStateOf(false) }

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

    LaunchedEffect(isActive, isSelectionMode, selectedNoteIdsList, uiState.isArchivedView, uiState.layoutMode) {
        if (!isActive) return@LaunchedEffect
        if (isSelectionMode) {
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
                        IconButton(onClick = { viewModel.togglePinMultiple(selectedNoteIdsList) }) {
                            Icon(Icons.Outlined.PushPin, contentDescription = "Pin")
                        }
                        IconButton(onClick = { viewModel.toggleArchiveMultiple(selectedNoteIdsList) }) {
                            Icon(Icons.Outlined.Archive, contentDescription = "Archive")
                        }
                        IconButton(onClick = { showDeleteConfirmDialog = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                )
            )
        } else {
            onUpdateTopBarConfig(
                TopBarConfig(
                    title = if (uiState.isArchivedView) "Archived Notes" else "Notes",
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
            if (!isSelectionMode && uiState.availableTags.isNotEmpty()) {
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
                            selected = uiState.selectedTag == tag,
                            onClick = { viewModel.selectTag(tag) },
                            label = "#$tag"
                        )
                    }
                }
            }

            // Main Content Area
            if (uiState.notes.isEmpty()) {
                VedLinkEmptyState(
                    title = if (uiState.isArchivedView) "No archived notes" else "No notes yet",
                    description = if (uiState.isArchivedView) "Notes you archive will appear here." else "Capture standalone notes, checklists, thoughts, and ideas without needing a URL.",
                    icon = Icons.Outlined.NoteAdd,
                    actionLabel = if (!uiState.isArchivedView) "Create First Note" else null,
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
                    if (uiState.pinnedNotes.isNotEmpty()) {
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

                    // Other notes section
                    items(
                        items = uiState.otherNotes,
                        key = { "other-note-${it.id}" }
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
                onDismiss = { showCreateNoteSheet = false },
                onSaveNote = { title, content, isPinned, isArchived, colorHex, checklists ->
                    viewModel.createNote(
                        title = title,
                        content = content,
                        isPinned = isPinned,
                        isArchived = isArchived,
                        colorHex = colorHex,
                        checklists = checklists
                    )
                }
            )
        }

        // Note Editor Sheet (for editing existing note)
        selectedNoteForEdit?.let { noteToEdit ->
            NoteEditorBottomSheet(
                note = noteToEdit,
                onDismiss = { selectedNoteForEdit = null },
                onSaveNote = { title, content, isPinned, isArchived, colorHex, checklists ->
                    viewModel.updateNote(
                        note = noteToEdit,
                        title = title,
                        content = content,
                        isPinned = isPinned,
                        isArchived = isArchived,
                        colorHex = colorHex,
                        checklists = checklists
                    )
                }
            )
        }

        // Delete Confirm Dialog
        if (showDeleteConfirmDialog) {
            VedLinkConfirmDialog(
                title = "Delete Notes",
                message = "Are you sure you want to delete ${selectedNoteIdsList.size} selected note(s)? This cannot be undone.",
                confirmButtonText = "Delete",
                isDestructive = true,
                onConfirm = {
                    showDeleteConfirmDialog = false
                    viewModel.deleteNotes(selectedNoteIdsList)
                    exitSelectionMode()
                },
                onDismiss = { showDeleteConfirmDialog = false }
            )
        }
    }
}
