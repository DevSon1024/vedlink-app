package com.devson.vedlink.domain.usecase

import com.devson.vedlink.domain.model.*
import com.devson.vedlink.domain.repository.LinkRepository
import com.devson.vedlink.domain.repository.NoteRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

data class EvaluatedSmartCollection(
    val collection: SmartCollection,
    val count: Int
)

class GetSmartCollectionsUseCase @Inject constructor(
    private val linkRepository: LinkRepository,
    private val noteRepository: NoteRepository
) {
    fun getSmartCollections(): Flow<List<EvaluatedSmartCollection>> {
        return combine(
            linkRepository.getAllLinks(),
            noteRepository.getAllNotes()
        ) { links, notes ->
            DefaultSmartCollections.ALL.map { collection ->
                val items = filterItemsByRule(links, notes, collection.rule)
                EvaluatedSmartCollection(collection, items.size)
            }
        }
    }

    fun getItemsForCollection(collectionId: String): Flow<List<LibraryItem>> {
        val collection = DefaultSmartCollections.ALL.find { it.id == collectionId }
            ?: when (collectionId) {
                "favorites" -> SmartCollection(
                    id = "favorites",
                    title = "Favorites",
                    description = "Starred links and favorite items",
                    iconType = "star",
                    rule = SmartCollectionRule.Favorite
                )
                "archived" -> SmartCollection(
                    id = "archived",
                    title = "Archived Items",
                    description = "Archived links and notes",
                    iconType = "archive",
                    rule = SmartCollectionRule.Archived
                )
                "unread" -> SmartCollection(
                    id = "unread",
                    title = "Unread",
                    description = "All unread items",
                    iconType = "unread",
                    rule = SmartCollectionRule.Unread
                )
                else -> SmartCollection(
                    id = collectionId,
                    title = "Smart Collection",
                    description = "Dynamic smart collection",
                    iconType = "default",
                    rule = SmartCollectionRule.Unread
                )
            }

        return combine(
            linkRepository.getAllLinks(),
            noteRepository.getAllNotes()
        ) { links, notes ->
            filterItemsByRule(links, notes, collection.rule)
        }
    }

    fun filterItemsByRule(
        links: List<Link>,
        notes: List<Note>,
        rule: SmartCollectionRule
    ): List<LibraryItem> {
        val now = System.currentTimeMillis()

        return when (rule) {
            is SmartCollectionRule.ByDomain -> {
                links.filter { link ->
                    rule.domains.any { domain ->
                        link.domain?.contains(domain, ignoreCase = true) == true ||
                                link.url.contains(domain, ignoreCase = true)
                    }
                }.map { LibraryItem.LinkItem(it) }
            }

            is SmartCollectionRule.ByTag -> {
                val matchingLinks = links.filter { link ->
                    link.tags.any { it.equals(rule.tagName, ignoreCase = true) }
                }.map { LibraryItem.LinkItem(it) }

                val matchingNotes = notes.filter { note ->
                    note.title.contains(rule.tagName, ignoreCase = true) ||
                            note.content.contains(rule.tagName, ignoreCase = true)
                }.map { LibraryItem.NoteItem(it) }

                matchingLinks + matchingNotes
            }

            is SmartCollectionRule.ByContentType -> {
                links.filter { link ->
                    val matchesVideo = rule.isVideo && (
                            link.provider.isVideo ||
                                    link.provider == WebsiteProvider.YOUTUBE ||
                                    link.url.contains("youtube.com", ignoreCase = true) ||
                                    link.url.contains("youtu.be", ignoreCase = true) ||
                                    link.url.contains("vimeo.com", ignoreCase = true)
                            )
                    val matchesArticle = rule.isArticle && (
                            link.provider.isArticle ||
                                    link.readingTimeMinutes != null ||
                                    link.url.contains("medium.com", ignoreCase = true) ||
                                    link.url.contains("substack.com", ignoreCase = true) ||
                                    link.url.contains("blog", ignoreCase = true) ||
                                    link.url.contains("article", ignoreCase = true)
                            )
                    val matchesCode = rule.isCode && (
                            link.provider.isCode ||
                                    link.provider == WebsiteProvider.GITHUB ||
                                    link.url.contains("github.com", ignoreCase = true) ||
                                    link.url.contains("gitlab.com", ignoreCase = true) ||
                                    link.url.contains("stackoverflow.com", ignoreCase = true)
                            )
                    matchesVideo || matchesArticle || matchesCode
                }.map { LibraryItem.LinkItem(it) }
            }

            is SmartCollectionRule.Favorite -> {
                links.filter { it.isFavorite }.map { LibraryItem.LinkItem(it) }
            }

            is SmartCollectionRule.Pinned -> {
                val pinnedLinks = links.filter { it.isPinned }.map { LibraryItem.LinkItem(it) }
                val pinnedNotes = notes.filter { it.isPinned }.map { LibraryItem.NoteItem(it) }
                pinnedLinks + pinnedNotes
            }

            is SmartCollectionRule.Archived -> {
                val archivedLinks = links.filter { it.isArchived }.map { LibraryItem.LinkItem(it) }
                val archivedNotes = notes.filter { it.isArchived }.map { LibraryItem.NoteItem(it) }
                archivedLinks + archivedNotes
            }

            is SmartCollectionRule.Unread -> {
                links.filter { it.isUnread && !it.isArchived }.map { LibraryItem.LinkItem(it) }
            }

            is SmartCollectionRule.CreatedWithinDays -> {
                val threshold = now - (rule.days.toLong() * 24 * 60 * 60 * 1000L)
                val recentLinks = links.filter { it.createdAt >= threshold && !it.isArchived }.map { LibraryItem.LinkItem(it) }
                val recentNotes = notes.filter { it.createdAt >= threshold && !it.isArchived }.map { LibraryItem.NoteItem(it) }
                (recentLinks + recentNotes).sortedByDescending { it.itemCreatedAt }
            }
        }
    }
}
