package com.devson.vedlink.domain.usecase

import com.devson.vedlink.domain.model.Folder
import com.devson.vedlink.domain.model.Link
import com.devson.vedlink.domain.model.Note
import com.devson.vedlink.domain.model.SearchTopic
import com.devson.vedlink.domain.model.Tag
import com.devson.vedlink.domain.repository.FolderRepository
import com.devson.vedlink.domain.repository.LinkRepository
import com.devson.vedlink.domain.repository.NoteRepository
import com.devson.vedlink.domain.repository.TagRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject

enum class SearchFilterCategory(val displayName: String) {
    ALL("All"),
    LINKS("Links"),
    NOTES("Notes"),
    FOLDERS("Folders"),
    TAGS("Tags")
}

data class GlobalSearchResult(
    val query: String = "",
    val links: List<Link> = emptyList(),
    val notes: List<Note> = emptyList(),
    val folders: List<Folder> = emptyList(),
    val tags: List<Tag> = emptyList()
) {
    val totalCount: Int get() = links.size + notes.size + folders.size + tags.size
    val isEmpty: Boolean get() = totalCount == 0
}

class GlobalSearchUseCase @Inject constructor(
    private val linkRepository: LinkRepository,
    private val noteRepository: NoteRepository,
    private val folderRepository: FolderRepository,
    private val tagRepository: TagRepository,
    private val getSearchTopicsUseCase: GetSearchTopicsUseCase,
    private val addSearchTopicUseCase: AddSearchTopicUseCase,
    private val deleteSearchTopicUseCase: DeleteSearchTopicUseCase
) {
    fun search(
        query: String,
        category: SearchFilterCategory = SearchFilterCategory.ALL
    ): Flow<GlobalSearchResult> {
        val clean = query.trim()
        if (clean.isBlank()) {
            return flowOf(GlobalSearchResult(query = clean))
        }

        val linksFlow = if (category == SearchFilterCategory.ALL || category == SearchFilterCategory.LINKS) {
            linkRepository.searchLinks(clean)
        } else {
            flowOf(emptyList())
        }

        val notesFlow = if (category == SearchFilterCategory.ALL || category == SearchFilterCategory.NOTES) {
            noteRepository.searchNotes(clean)
        } else {
            flowOf(emptyList())
        }

        val foldersFlow = if (category == SearchFilterCategory.ALL || category == SearchFilterCategory.FOLDERS) {
            folderRepository.searchFolders(clean)
        } else {
            flowOf(emptyList())
        }

        val tagsFlow = if (category == SearchFilterCategory.ALL || category == SearchFilterCategory.TAGS) {
            tagRepository.searchTags(clean)
        } else {
            flowOf(emptyList())
        }

        return combine(linksFlow, notesFlow, foldersFlow, tagsFlow) { links, notes, folders, tags ->
            GlobalSearchResult(
                query = clean,
                links = links,
                notes = notes,
                folders = folders,
                tags = tags
            )
        }
    }

    fun getRecentSearches(): Flow<List<SearchTopic>> {
        return getSearchTopicsUseCase()
    }

    suspend fun recordSearch(query: String) {
        val clean = query.trim()
        if (clean.isNotBlank()) {
            addSearchTopicUseCase(clean)
        }
    }

    suspend fun removeRecentSearch(topic: SearchTopic) {
        deleteSearchTopicUseCase(topic)
    }
}
