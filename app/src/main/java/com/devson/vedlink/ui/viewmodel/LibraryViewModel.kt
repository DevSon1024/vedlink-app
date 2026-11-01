package com.devson.vedlink.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devson.vedlink.domain.model.*
import com.devson.vedlink.domain.repository.FolderRepository
import com.devson.vedlink.domain.repository.LinkRepository
import com.devson.vedlink.domain.repository.NoteRepository
import com.devson.vedlink.domain.repository.TagRepository
import com.devson.vedlink.domain.usecase.EvaluatedSmartCollection
import com.devson.vedlink.domain.usecase.GetSmartCollectionsUseCase
import com.devson.vedlink.domain.usecase.ManageTagsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FolderWithCounts(
    val folder: Folder,
    val linkCount: Int,
    val noteCount: Int
)

data class TagWithCount(
    val tag: Tag,
    val count: Int
)

data class LibraryUiState(
    val folders: List<FolderWithCounts> = emptyList(),
    val smartCollections: List<EvaluatedSmartCollection> = emptyList(),
    val tags: List<TagWithCount> = emptyList(),
    val totalFavorites: Int = 0,
    val totalArchived: Int = 0,
    val totalUnread: Int = 0,
    val trashNotesCount: Int = 0,
    val trashNotes: List<Note> = emptyList(),
    val selectedCollectionId: String? = null,
    val selectedCollectionTitle: String? = null,
    val selectedCollectionItems: List<LibraryItem> = emptyList(),
    val isLoading: Boolean = false
)

sealed class LibraryUiEvent {
    data class ShowError(val message: String) : LibraryUiEvent()
    data class ShowSuccess(val message: String) : LibraryUiEvent()
}

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val folderRepository: FolderRepository,
    private val linkRepository: LinkRepository,
    private val noteRepository: NoteRepository,
    private val tagRepository: TagRepository,
    private val getSmartCollectionsUseCase: GetSmartCollectionsUseCase,
    private val manageTagsUseCase: ManageTagsUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState(isLoading = true))
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<LibraryUiEvent>()
    val uiEvent: SharedFlow<LibraryUiEvent> = _uiEvent.asSharedFlow()

    private val _selectedCollectionId = MutableStateFlow<String?>(null)

    init {
        observeLibraryData()
        observeSelectedCollection()
    }

    private fun observeLibraryData() {
        viewModelScope.launch {
            val contentFlow = combine(
                folderRepository.getAllFolders(),
                linkRepository.getAllLinks(),
                noteRepository.getAllNotes()
            ) { folders, links, notes ->
                Triple(folders, links, notes)
            }

            val metaFlow = combine(
                noteRepository.getDeletedNotes(),
                tagRepository.getAllTags(),
                getSmartCollectionsUseCase.getSmartCollections()
            ) { deletedNotes, tags, smartCollections ->
                Triple(deletedNotes, tags, smartCollections)
            }

            combine(contentFlow, metaFlow) { (folders, links, notes), (deletedNotes, tags, smartCollections) ->
                val foldersWithCounts = folders.map { folder ->
                    val linkCount = links.count { it.folderId == folder.id }
                    val noteCount = notes.count { it.folderId == folder.id }
                    FolderWithCounts(folder, linkCount, noteCount)
                }

                // Tags with counts
                val tagsWithCounts = tags.map { tag ->
                    val lCount = links.count { l -> l.tags.any { it.equals(tag.name, ignoreCase = true) } }
                    val nCount = notes.count { n -> n.title.contains(tag.name, ignoreCase = true) || n.content.contains(tag.name, ignoreCase = true) }
                    TagWithCount(tag, lCount + nCount)
                }

                val favoritesCount = links.count { it.isFavorite }
                val archivedCount = links.count { it.isArchived } + notes.count { it.isArchived }
                val unreadCount = links.count { it.isUnread }

                LibraryUiState(
                    folders = foldersWithCounts,
                    smartCollections = smartCollections,
                    tags = tagsWithCounts,
                    totalFavorites = favoritesCount,
                    totalArchived = archivedCount,
                    totalUnread = unreadCount,
                    trashNotesCount = deletedNotes.size,
                    trashNotes = deletedNotes,
                    selectedCollectionId = _selectedCollectionId.value,
                    isLoading = false
                )
            }.catch { e ->
                _uiState.update { it.copy(isLoading = false) }
                _uiEvent.emit(LibraryUiEvent.ShowError(e.message ?: "Failed to load library"))
            }.collect { state ->
                _uiState.update { current ->
                    state.copy(
                        selectedCollectionId = current.selectedCollectionId,
                        selectedCollectionTitle = current.selectedCollectionTitle,
                        selectedCollectionItems = current.selectedCollectionItems
                    )
                }
            }
        }
    }

    private fun observeSelectedCollection() {
        viewModelScope.launch {
            _selectedCollectionId.collectLatest { collectionId ->
                if (collectionId == null) {
                    _uiState.update { it.copy(selectedCollectionId = null, selectedCollectionTitle = null, selectedCollectionItems = emptyList()) }
                } else {
                    val title = DefaultSmartCollections.ALL.find { it.id == collectionId }?.title
                        ?: when (collectionId) {
                            "favorites" -> "Favorites"
                            "archived" -> "Archived"
                            "unread" -> "Unread"
                            else -> "Smart Collection"
                        }

                    getSmartCollectionsUseCase.getItemsForCollection(collectionId).collectLatest { items ->
                        _uiState.update {
                            it.copy(
                                selectedCollectionId = collectionId,
                                selectedCollectionTitle = title,
                                selectedCollectionItems = items
                            )
                        }
                    }
                }
            }
        }
    }

    fun selectCollection(collectionId: String?) {
        _selectedCollectionId.value = collectionId
    }

    fun clearSelectedCollection() {
        _selectedCollectionId.value = null
    }

    fun createFolder(name: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            try {
                folderRepository.insertFolder(
                    Folder(
                        name = trimmed,
                        createdAt = System.currentTimeMillis(),
                        updatedAt = System.currentTimeMillis()
                    )
                )
                _uiEvent.emit(LibraryUiEvent.ShowSuccess("Folder '$trimmed' created"))
            } catch (e: Exception) {
                _uiEvent.emit(LibraryUiEvent.ShowError(e.message ?: "Failed to create folder"))
            }
        }
    }

    fun renameFolder(folder: Folder, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank() || trimmed == folder.name) return
        viewModelScope.launch {
            try {
                folderRepository.updateFolder(folder.copy(name = trimmed, updatedAt = System.currentTimeMillis()))
                _uiEvent.emit(LibraryUiEvent.ShowSuccess("Folder renamed"))
            } catch (e: Exception) {
                _uiEvent.emit(LibraryUiEvent.ShowError(e.message ?: "Failed to rename folder"))
            }
        }
    }

    fun deleteFolder(folder: Folder) {
        viewModelScope.launch {
            try {
                folderRepository.deleteFolder(folder)
                _uiEvent.emit(LibraryUiEvent.ShowSuccess("Folder deleted"))
            } catch (e: Exception) {
                _uiEvent.emit(LibraryUiEvent.ShowError(e.message ?: "Failed to delete folder"))
            }
        }
    }

    fun createTag(name: String, colorHex: Int? = null) {
        viewModelScope.launch {
            manageTagsUseCase.createTag(name, colorHex)
                .onSuccess { tag ->
                    _uiEvent.emit(LibraryUiEvent.ShowSuccess("Tag #${tag.name} created"))
                }
                .onFailure { e ->
                    _uiEvent.emit(LibraryUiEvent.ShowError(e.message ?: "Failed to create tag"))
                }
        }
    }

    fun renameTag(tagId: Long, newName: String) {
        viewModelScope.launch {
            manageTagsUseCase.renameTag(tagId, newName)
                .onSuccess { tag ->
                    _uiEvent.emit(LibraryUiEvent.ShowSuccess("Tag renamed to #${tag.name}"))
                }
                .onFailure { e ->
                    _uiEvent.emit(LibraryUiEvent.ShowError(e.message ?: "Failed to rename tag"))
                }
        }
    }

    fun changeTagColor(tagId: Long, colorHex: Int?) {
        viewModelScope.launch {
            manageTagsUseCase.changeTagColor(tagId, colorHex)
                .onSuccess {
                    _uiEvent.emit(LibraryUiEvent.ShowSuccess("Tag color updated"))
                }
                .onFailure { e ->
                    _uiEvent.emit(LibraryUiEvent.ShowError(e.message ?: "Failed to update color"))
                }
        }
    }

    fun deleteTag(tagId: Long) {
        viewModelScope.launch {
            manageTagsUseCase.deleteTag(tagId)
                .onSuccess {
                    _uiEvent.emit(LibraryUiEvent.ShowSuccess("Tag deleted"))
                }
                .onFailure { e ->
                    _uiEvent.emit(LibraryUiEvent.ShowError(e.message ?: "Failed to delete tag"))
                }
        }
    }

    // Trash operations
    fun restoreNote(noteId: Long) {
        viewModelScope.launch {
            try {
                noteRepository.restoreNote(noteId)
                _uiEvent.emit(LibraryUiEvent.ShowSuccess("Note restored"))
            } catch (e: Exception) {
                _uiEvent.emit(LibraryUiEvent.ShowError(e.message ?: "Failed to restore note"))
            }
        }
    }

    fun permanentlyDeleteNote(noteId: Long) {
        viewModelScope.launch {
            try {
                noteRepository.deleteNoteById(noteId)
                _uiEvent.emit(LibraryUiEvent.ShowSuccess("Note permanently deleted"))
            } catch (e: Exception) {
                _uiEvent.emit(LibraryUiEvent.ShowError(e.message ?: "Failed to delete note"))
            }
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            try {
                val trash = _uiState.value.trashNotes
                trash.forEach { noteRepository.deleteNoteById(it.id) }
                _uiEvent.emit(LibraryUiEvent.ShowSuccess("Trash emptied (${trash.size} items)"))
            } catch (e: Exception) {
                _uiEvent.emit(LibraryUiEvent.ShowError(e.message ?: "Failed to empty trash"))
            }
        }
    }
}
