package com.devson.vedlink.domain.usecase

import com.devson.vedlink.domain.model.LibraryItem
import com.devson.vedlink.domain.repository.LinkRepository
import com.devson.vedlink.domain.repository.NoteRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

class GetLibraryItemsUseCase @Inject constructor(
    private val linkRepository: LinkRepository,
    private val noteRepository: NoteRepository
) {
    operator fun invoke(folderId: Int? = null): Flow<List<LibraryItem>> {
        val linksFlow = if (folderId != null) {
            linkRepository.getLinksByFolder(folderId)
        } else {
            linkRepository.getAllLinks()
        }
        val notesFlow = noteRepository.getNotesByFolder(folderId)

        return combine(linksFlow, notesFlow) { links, notes ->
            val linkItems: List<LibraryItem> = links.map { LibraryItem.LinkItem(it) }
            val noteItems: List<LibraryItem> = notes.map { LibraryItem.NoteItem(it) }

            (linkItems + noteItems).sortedWith(
                compareByDescending<LibraryItem> { it.itemPinned }
                    .thenByDescending { it.itemUpdatedAt.coerceAtLeast(it.itemCreatedAt) }
            )
        }
    }
}
