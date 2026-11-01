package com.devson.vedlink.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devson.vedlink.data.reminder.ReminderScheduler
import com.devson.vedlink.domain.model.ChecklistItem
import com.devson.vedlink.domain.model.Folder
import com.devson.vedlink.domain.model.Note
import com.devson.vedlink.domain.model.Tag
import com.devson.vedlink.domain.repository.FolderRepository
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
    private val tagRepository: TagRepository,
    private val manageTagsUseCase: ManageTagsUseCase,
    private val manageChecklistUseCase: ManageChecklistUseCase,
    private val reminderScheduler: ReminderScheduler,
    private val saveLinkUseCase: SaveLinkUseCase,
    private val folderRepository: FolderRepository,
    private val manageAttachmentsUseCase: ManageAttachmentsUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(NotesUiState(isLoading = true))
    val uiState: StateFlow<NotesUiState> = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<NotesUiEvent>()
    val uiEvent: SharedFlow<NotesUiEvent> = _uiEvent.asSharedFlow()

    private val _searchQuery = MutableStateFlow("")
    private val _selectedTag = MutableStateFlow<String?>(null)
    private val _isArchivedView = MutableStateFlow(false)
    private val _isTrashView = MutableStateFlow(false)
    private val _layoutMode = MutableStateFlow("grid") // "grid" or "list"

    init {
        observeNotes()
    }

    private fun observeNotes() {
        viewModelScope.launch {
            combine(
                noteRepository.getAllNotes(),
                noteRepository.getDeletedNotes(),
                tagRepository.getAllTags(),
                folderRepository.getAllFolders(),
                _searchQuery,
                _selectedTag,
                _isArchivedView,
                _isTrashView,
                _layoutMode
            ) { args: Array<Any?> ->
                @Suppress("UNCHECKED_CAST")
                val activeNotes = args[0] as List<Note>
                @Suppress("UNCHECKED_CAST")
                val deletedNotes = args[1] as List<Note>
                @Suppress("UNCHECKED_CAST")
                val tags = args[2] as List<Tag>
                @Suppress("UNCHECKED_CAST")
                val folders = args[3] as List<Folder>
                val query = args[4] as String
                val tag = args[5] as String?
                val isArchived = args[6] as Boolean
                val isTrash = args[7] as Boolean
                val layout = args[8] as String

                val notesPool = if (isTrash) deletedNotes else activeNotes

                var filtered = if (isTrash) {
                    notesPool
                } else {
                    notesPool.filter { it.isArchived == isArchived }
                }

                if (query.isNotBlank()) {
                    filtered = filtered.filter { n ->
                        n.title.contains(query, ignoreCase = true) ||
                                n.content.contains(query, ignoreCase = true)
                    }
                }

                if (tag != null) {
                    filtered = filtered.filter { n ->
                        n.title.contains(tag, ignoreCase = true) ||
                                n.content.contains(tag, ignoreCase = true)
                    }
                }

                val pinned = filtered.filter { it.isPinned }
                val others = filtered.filter { !it.isPinned }

                NotesBundle(
                    notes = filtered,
                    pinnedNotes = pinned,
                    otherNotes = others,
                    availableTags = tags,
                    folders = folders,
                    deletedNotesCount = deletedNotes.size,
                    layoutMode = layout,
                    isArchivedView = isArchived,
                    isTrashView = isTrash,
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
                        folders = bundle.folders,
                        deletedNotesCount = bundle.deletedNotesCount,
                        layoutMode = bundle.layoutMode,
                        isArchivedView = bundle.isArchivedView,
                        isTrashView = bundle.isTrashView,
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
        _isTrashView.value = false
        _isArchivedView.value = !_isArchivedView.value
    }

    fun toggleTrashView() {
        _isArchivedView.value = false
        _isTrashView.value = !_isTrashView.value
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
        checklists: List<ChecklistItem> = emptyList(),
        tagIds: List<Long> = emptyList(),
        reminderTimeMillis: Long? = null
    ) {
        viewModelScope.launch {
            val checklistTexts = checklists.map { it.text }
            createNoteUseCase(
                title = title,
                content = content,
                isPinned = isPinned,
                colorHex = colorHex,
                checklistItems = checklistTexts
            ).onSuccess { createdNote ->
                if (tagIds.isNotEmpty()) {
                    manageTagsUseCase.assignTagsToNote(createdNote.id, tagIds)
                }
                if (reminderTimeMillis != null) {
                    reminderScheduler.scheduleReminder(
                        itemId = createdNote.id,
                        itemType = "note",
                        title = createdNote.title.ifBlank { "VedLink Note" },
                        message = createdNote.content.take(100),
                        timeMillis = reminderTimeMillis
                    )
                }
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
        checklists: List<ChecklistItem>,
        tagIds: List<Long> = emptyList(),
        reminderTimeMillis: Long? = null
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
                    if (tagIds.isNotEmpty()) {
                        manageTagsUseCase.assignTagsToNote(note.id, tagIds)
                    }
                    if (checklists.isNotEmpty()) {
                        manageChecklistUseCase.reorderItems(checklists)
                    }
                    if (reminderTimeMillis != null) {
                        reminderScheduler.scheduleReminder(
                            itemId = note.id,
                            itemType = "note",
                            title = title.ifBlank { "VedLink Note" },
                            message = content.take(100),
                            timeMillis = reminderTimeMillis
                        )
                    }
                    _uiEvent.emit(NotesUiEvent.ShowSuccess("Note updated"))
                }
                .onFailure { e ->
                    _uiEvent.emit(NotesUiEvent.ShowError(e.message ?: "Failed to update note"))
                }
        }
    }

    fun convertNoteToLink(url: String, title: String, content: String) {
        viewModelScope.launch {
            val res = saveLinkUseCase(
                url = url,
                noteBodyMarkdown = content,
                noteTitle = title
            )
            if (res.isSuccess) {
                _uiEvent.emit(NotesUiEvent.ShowSuccess("Converted note to saved link"))
            } else {
                _uiEvent.emit(NotesUiEvent.ShowError("Failed to convert note to link"))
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
            noteRepository.softDeleteNote(noteId)
            _uiEvent.emit(NotesUiEvent.ShowSuccess("Moved note to Trash"))
        }
    }

    fun restoreNote(noteId: Long) {
        viewModelScope.launch {
            noteRepository.restoreNote(noteId)
            _uiEvent.emit(NotesUiEvent.ShowSuccess("Note restored"))
        }
    }

    fun permanentlyDeleteNote(noteId: Long) {
        viewModelScope.launch {
            deleteNoteUseCase(noteId)
            _uiEvent.emit(NotesUiEvent.ShowSuccess("Note permanently deleted"))
        }
    }

    // Bulk operations
    fun deleteNotes(noteIds: List<Long>) {
        viewModelScope.launch {
            noteIds.forEach { noteRepository.softDeleteNote(it) }
            _uiEvent.emit(NotesUiEvent.ShowSuccess("Moved ${noteIds.size} note(s) to Trash"))
        }
    }

    fun restoreNotes(noteIds: List<Long>) {
        viewModelScope.launch {
            noteIds.forEach { noteRepository.restoreNote(it) }
            _uiEvent.emit(NotesUiEvent.ShowSuccess("Restored ${noteIds.size} note(s)"))
        }
    }

    fun permanentlyDeleteNotes(noteIds: List<Long>) {
        viewModelScope.launch {
            noteIds.forEach { deleteNoteUseCase(it) }
            _uiEvent.emit(NotesUiEvent.ShowSuccess("Permanently deleted ${noteIds.size} note(s)"))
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

    fun bulkAssignTag(noteIds: List<Long>, tagId: Long) {
        viewModelScope.launch {
            noteIds.forEach { id ->
                manageTagsUseCase.addTagToNote(id, tagId)
            }
            _uiEvent.emit(NotesUiEvent.ShowSuccess("Tag assigned to ${noteIds.size} note(s)"))
        }
    }

    fun bulkMoveToFolder(noteIds: List<Long>, folderId: Int?) {
        viewModelScope.launch {
            val selected = _uiState.value.notes.filter { it.id in noteIds }
            selected.forEach { note ->
                updateNoteUseCase(note.copy(folderId = folderId, updatedAt = System.currentTimeMillis()))
            }
            _uiEvent.emit(NotesUiEvent.ShowSuccess("Moved ${noteIds.size} note(s) to folder"))
        }
    }

    fun getAttachmentsForNote(noteId: Long): Flow<List<com.devson.vedlink.domain.model.Attachment>> {
        return manageAttachmentsUseCase.getAttachments(noteId)
    }

    fun addAttachment(noteId: Long, uri: String, fileName: String, mimeType: String, fileSize: Long) {
        viewModelScope.launch {
            manageAttachmentsUseCase.addAttachment(noteId, uri, fileName, mimeType, fileSize)
        }
    }

    fun removeAttachment(attachment: com.devson.vedlink.domain.model.Attachment) {
        viewModelScope.launch {
            manageAttachmentsUseCase.removeAttachment(attachment)
        }
    }
}

private data class NotesBundle(
    val notes: List<Note>,
    val pinnedNotes: List<Note>,
    val otherNotes: List<Note>,
    val availableTags: List<Tag>,
    val folders: List<Folder>,
    val deletedNotesCount: Int,
    val layoutMode: String,
    val isArchivedView: Boolean,
    val isTrashView: Boolean,
    val searchQuery: String,
    val selectedTag: String?
)

data class NotesUiState(
    val notes: List<Note> = emptyList(),
    val pinnedNotes: List<Note> = emptyList(),
    val otherNotes: List<Note> = emptyList(),
    val availableTags: List<Tag> = emptyList(),
    val folders: List<Folder> = emptyList(),
    val deletedNotesCount: Int = 0,
    val layoutMode: String = "grid",
    val isArchivedView: Boolean = false,
    val isTrashView: Boolean = false,
    val searchQuery: String = "",
    val selectedTag: String? = null,
    val isLoading: Boolean = false
)

sealed class NotesUiEvent {
    data class ShowError(val message: String) : NotesUiEvent()
    data class ShowSuccess(val message: String) : NotesUiEvent()
}
