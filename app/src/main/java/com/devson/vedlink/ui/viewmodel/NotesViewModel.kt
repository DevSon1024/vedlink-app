package com.devson.vedlink.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devson.vedlink.domain.model.ChecklistItem
import com.devson.vedlink.domain.model.Note
import com.devson.vedlink.domain.repository.NoteRepository
import com.devson.vedlink.domain.repository.TagRepository
import com.devson.vedlink.domain.usecase.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NotesViewModel @Inject constructor(
    private val noteRepository: NoteRepository,
    private val createNoteUseCase: CreateNoteUseCase,
    private val updateNoteUseCase: UpdateNoteUseCase,
    private val deleteNoteUseCase: DeleteNoteUseCase,
    private val tagRepository: TagRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(NotesUiState(isLoading = true))
    val uiState: StateFlow<NotesUiState> = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<NotesUiEvent>()
    val uiEvent: SharedFlow<NotesUiEvent> = _uiEvent.asSharedFlow()

    private val _searchQuery = MutableStateFlow("")
    private val _selectedTag = MutableStateFlow<String?>(null)
    private val _isArchivedView = MutableStateFlow(false)
    private val _layoutMode = MutableStateFlow("grid") // "grid" or "list"

    init {
        observeNotes()
    }

    private fun observeNotes() {
        viewModelScope.launch {
            combine(
                noteRepository.getAllNotes(),
                tagRepository.getAllTags(),
                _searchQuery,
                _selectedTag,
                _isArchivedView,
                _layoutMode
            ) { args: Array<Any?> ->
                @Suppress("UNCHECKED_CAST")
                val notes = args[0] as List<Note>
                @Suppress("UNCHECKED_CAST")
                val tags = args[1] as List<com.devson.vedlink.domain.model.Tag>
                val query = args[2] as String
                val tag = args[3] as String?
                val isArchived = args[4] as Boolean
                val layout = args[5] as String

                val availableTagNames = tags.map { it.name }.distinct().sorted()

                var filtered = notes.filter { it.isArchived == isArchived }

                if (query.isNotBlank()) {
                    filtered = filtered.filter { n ->
                        n.title.contains(query, ignoreCase = true) ||
                                n.content.contains(query, ignoreCase = true)
                    }
                }

                val pinned = filtered.filter { it.isPinned }
                val others = filtered.filter { !it.isPinned }

                NotesBundle(
                    notes = filtered,
                    pinnedNotes = pinned,
                    otherNotes = others,
                    availableTags = availableTagNames,
                    layoutMode = layout,
                    isArchivedView = isArchived,
                    searchQuery = query,
                    selectedTag = tag
                )
            }.catch { e ->
                _uiState.update { it.copy(isLoading = false) }
                _uiEvent.emit(NotesUiEvent.ShowError(e.message ?: "Failed to load notes"))
            }.collect { bundle ->
                _uiState.update {
                    it.copy(
                        notes = bundle.notes,
                        pinnedNotes = bundle.pinnedNotes,
                        otherNotes = bundle.otherNotes,
                        availableTags = bundle.availableTags,
                        layoutMode = bundle.layoutMode,
                        isArchivedView = bundle.isArchivedView,
                        searchQuery = bundle.searchQuery,
                        selectedTag = bundle.selectedTag,
                        isLoading = false
                    )
                }
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun selectTag(tag: String?) {
        _selectedTag.value = if (_selectedTag.value == tag) null else tag
    }

    fun toggleArchivedView() {
        _isArchivedView.value = !_isArchivedView.value
    }

    fun toggleLayoutMode() {
        _layoutMode.value = if (_layoutMode.value == "grid") "list" else "grid"
    }

    fun createNote(
        title: String,
        content: String,
        isPinned: Boolean = false,
        isArchived: Boolean = false,
        colorHex: Int? = null,
        checklists: List<ChecklistItem> = emptyList()
    ) {
        viewModelScope.launch {
            val checklistTexts = checklists.map { it.text }
            createNoteUseCase(
                title = title,
                content = content,
                isPinned = isPinned,
                colorHex = colorHex,
                checklistItems = checklistTexts
            ).onSuccess {
                _uiEvent.emit(NotesUiEvent.ShowSuccess("Note created"))
            }.onFailure { e ->
                _uiEvent.emit(NotesUiEvent.ShowError(e.message ?: "Failed to create note"))
            }
        }
    }

    fun updateNote(
        note: Note,
        title: String,
        content: String,
        isPinned: Boolean,
        isArchived: Boolean,
        colorHex: Int?,
        checklists: List<ChecklistItem>
    ) {
        viewModelScope.launch {
            val updated = note.copy(
                title = title,
                content = content,
                isPinned = isPinned,
                isArchived = isArchived,
                colorHex = colorHex,
                updatedAt = System.currentTimeMillis()
            )
            updateNoteUseCase(updated)
                .onSuccess {
                    _uiEvent.emit(NotesUiEvent.ShowSuccess("Note updated"))
                }
                .onFailure { e ->
                    _uiEvent.emit(NotesUiEvent.ShowError(e.message ?: "Failed to update note"))
                }
        }
    }

    fun togglePin(note: Note) {
        viewModelScope.launch {
            updateNoteUseCase.togglePin(note.id, !note.isPinned)
                .onSuccess {
                    _uiEvent.emit(NotesUiEvent.ShowSuccess(if (!note.isPinned) "Note pinned" else "Note unpinned"))
                }
        }
    }

    fun toggleArchive(note: Note) {
        viewModelScope.launch {
            updateNoteUseCase.toggleArchive(note.id, !note.isArchived)
                .onSuccess {
                    _uiEvent.emit(NotesUiEvent.ShowSuccess(if (!note.isArchived) "Note archived" else "Note unarchived"))
                }
        }
    }

    fun deleteNote(noteId: Long) {
        viewModelScope.launch {
            deleteNoteUseCase(noteId)
                .onSuccess { _uiEvent.emit(NotesUiEvent.ShowSuccess("Note deleted")) }
                .onFailure { e -> _uiEvent.emit(NotesUiEvent.ShowError(e.message ?: "Failed to delete note")) }
        }
    }

    fun deleteNotes(noteIds: List<Long>) {
        viewModelScope.launch {
            noteIds.forEach { deleteNoteUseCase(it) }
            _uiEvent.emit(NotesUiEvent.ShowSuccess("${noteIds.size} note(s) deleted"))
        }
    }

    fun togglePinMultiple(noteIds: List<Long>) {
        viewModelScope.launch {
            val selected = _uiState.value.notes.filter { it.id in noteIds }
            val shouldPin = selected.any { !it.isPinned }
            selected.forEach { note ->
                updateNoteUseCase(note.copy(isPinned = shouldPin, updatedAt = System.currentTimeMillis()))
            }
            _uiEvent.emit(NotesUiEvent.ShowSuccess(if (shouldPin) "Pinned selected notes" else "Unpinned selected notes"))
        }
    }

    fun toggleArchiveMultiple(noteIds: List<Long>) {
        viewModelScope.launch {
            val selected = _uiState.value.notes.filter { it.id in noteIds }
            val shouldArchive = selected.any { !it.isArchived }
            selected.forEach { note ->
                updateNoteUseCase(note.copy(isArchived = shouldArchive, updatedAt = System.currentTimeMillis()))
            }
            _uiEvent.emit(NotesUiEvent.ShowSuccess(if (shouldArchive) "Archived selected notes" else "Unarchived selected notes"))
        }
    }
}

private data class NotesBundle(
    val notes: List<Note>,
    val pinnedNotes: List<Note>,
    val otherNotes: List<Note>,
    val availableTags: List<String>,
    val layoutMode: String,
    val isArchivedView: Boolean,
    val searchQuery: String,
    val selectedTag: String?
)

data class NotesUiState(
    val notes: List<Note> = emptyList(),
    val pinnedNotes: List<Note> = emptyList(),
    val otherNotes: List<Note> = emptyList(),
    val availableTags: List<String> = emptyList(),
    val layoutMode: String = "grid",
    val isArchivedView: Boolean = false,
    val searchQuery: String = "",
    val selectedTag: String? = null,
    val isLoading: Boolean = false
)

sealed class NotesUiEvent {
    data class ShowError(val message: String) : NotesUiEvent()
    data class ShowSuccess(val message: String) : NotesUiEvent()
}
