package com.devson.vedlink.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devson.vedlink.domain.model.Folder
import com.devson.vedlink.domain.model.Link
import com.devson.vedlink.domain.model.Note
import com.devson.vedlink.domain.model.Tag
import com.devson.vedlink.domain.repository.FolderRepository
import com.devson.vedlink.domain.repository.LinkRepository
import com.devson.vedlink.domain.repository.NoteRepository
import com.devson.vedlink.domain.repository.TagRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SmartCollectionItem(
    val id: String,
    val title: String,
    val count: Int,
    val iconType: String // "articles", "videos", "code", "domains"
)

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
    val smartCollections: List<SmartCollectionItem> = emptyList(),
    val tags: List<TagWithCount> = emptyList(),
    val totalFavorites: Int = 0,
    val totalArchived: Int = 0,
    val totalUnread: Int = 0,
    val selectedFolder: Folder? = null,
    val selectedCollectionId: String? = null,
    val filteredLinks: List<Link> = emptyList(),
    val filteredNotes: List<Note> = emptyList(),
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
    private val tagRepository: TagRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState(isLoading = true))
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<LibraryUiEvent>()
    val uiEvent: SharedFlow<LibraryUiEvent> = _uiEvent.asSharedFlow()

    private val _allLinks = MutableStateFlow<List<Link>>(emptyList())
    private val _allNotes = MutableStateFlow<List<Note>>(emptyList())
    private val _allFolders = MutableStateFlow<List<Folder>>(emptyList())
    private val _allTags = MutableStateFlow<List<Tag>>(emptyList())

    init {
        observeLibraryData()
    }

    private fun observeLibraryData() {
        viewModelScope.launch {
            combine(
                folderRepository.getAllFolders(),
                linkRepository.getAllLinks(),
                noteRepository.getAllNotes(),
                tagRepository.getAllTags()
            ) { folders: List<Folder>, links: List<Link>, notes: List<Note>, tags: List<Tag> ->
                _allFolders.value = folders
                _allLinks.value = links
                _allNotes.value = notes
                _allTags.value = tags

                val foldersWithCounts = folders.map { folder ->
                    val linkCount = links.count { it.folderId == folder.id }
                    val noteCount = notes.count { it.folderId == folder.id }
                    FolderWithCounts(folder, linkCount, noteCount)
                }

                // Compute Smart Collections
                val articlesCount = links.count { l ->
                    l.provider.isArticle ||
                            l.url.contains("blog", ignoreCase = true) ||
                            l.url.contains("article", ignoreCase = true)
                }

                val videosCount = links.count { l ->
                    l.provider.isVideo ||
                            l.url.contains("youtube.com", ignoreCase = true) ||
                            l.url.contains("youtu.be", ignoreCase = true)
                }

                val codeCount = links.count { l ->
                    l.provider.isCode ||
                            l.url.contains("github.com", ignoreCase = true) ||
                            l.url.contains("gitlab.com", ignoreCase = true) ||
                            l.url.contains("gist.github.com", ignoreCase = true)
                }

                val distinctDomainsCount = links.mapNotNull { it.domain }.filter { it.isNotBlank() }.distinct().size

                val smartCollections = listOf(
                    SmartCollectionItem("articles", "Articles & Reading", articlesCount, "articles"),
                    SmartCollectionItem("videos", "Videos & Media", videosCount, "videos"),
                    SmartCollectionItem("code", "Code & Repositories", codeCount, "code"),
                    SmartCollectionItem("domains", "Domains Hub", distinctDomainsCount, "domains")
                )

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
                    isLoading = false
                )
            }.catch { e ->
                _uiState.update { it.copy(isLoading = false) }
                _uiEvent.emit(LibraryUiEvent.ShowError(e.message ?: "Failed to load library"))
            }.collect { state ->
                _uiState.value = state
            }
        }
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

    fun createTag(name: String) {
        val clean = name.trim().lowercase()
        if (clean.isBlank()) return
        viewModelScope.launch {
            try {
                tagRepository.insertTag(Tag(name = clean))
                _uiEvent.emit(LibraryUiEvent.ShowSuccess("Tag #$clean created"))
            } catch (e: Exception) {
                _uiEvent.emit(LibraryUiEvent.ShowError(e.message ?: "Failed to create tag"))
            }
        }
    }

    fun deleteTag(tagId: Long) {
        viewModelScope.launch {
            try {
                tagRepository.deleteTagById(tagId)
                _uiEvent.emit(LibraryUiEvent.ShowSuccess("Tag deleted"))
            } catch (e: Exception) {
                _uiEvent.emit(LibraryUiEvent.ShowError(e.message ?: "Failed to delete tag"))
            }
        }
    }
}
