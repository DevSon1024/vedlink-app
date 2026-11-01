package com.devson.vedlink.domain.model

import androidx.compose.runtime.Immutable

@Immutable
sealed interface LibraryItem {
    val itemId: String
    val itemTitle: String?
    val itemPinned: Boolean
    val itemArchived: Boolean
    val itemCreatedAt: Long
    val itemUpdatedAt: Long

    @Immutable
    data class LinkItem(
        val link: Link
    ) : LibraryItem {
        override val itemId: String = "link_${link.id}"
        override val itemTitle: String? = link.title ?: link.domain
        override val itemPinned: Boolean = link.isPinned
        override val itemArchived: Boolean = link.isArchived
        override val itemCreatedAt: Long = link.createdAt
        override val itemUpdatedAt: Long = link.updatedAt
    }

    @Immutable
    data class NoteItem(
        val note: Note,
        val checklistItems: List<ChecklistItem> = emptyList(),
        val tags: List<Tag> = emptyList()
    ) : LibraryItem {
        override val itemId: String = "note_${note.id}"
        override val itemTitle: String? = note.title.ifBlank { null }
        override val itemPinned: Boolean = note.isPinned
        override val itemArchived: Boolean = note.isArchived
        override val itemCreatedAt: Long = note.createdAt
        override val itemUpdatedAt: Long = note.updatedAt
    }
}
