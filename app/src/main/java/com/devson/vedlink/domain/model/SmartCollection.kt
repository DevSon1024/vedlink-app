package com.devson.vedlink.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class SmartCollection(
    val id: String,
    val title: String,
    val description: String,
    val iconType: String,
    val rule: SmartCollectionRule
)

sealed interface SmartCollectionRule {
    data class ByDomain(val domains: List<String>) : SmartCollectionRule
    data class ByTag(val tagName: String) : SmartCollectionRule
    data class ByContentType(
        val isVideo: Boolean = false,
        val isArticle: Boolean = false,
        val isCode: Boolean = false
    ) : SmartCollectionRule
    object Favorite : SmartCollectionRule
    object Pinned : SmartCollectionRule
    object Archived : SmartCollectionRule
    object Unread : SmartCollectionRule
    data class CreatedWithinDays(val days: Int = 7) : SmartCollectionRule
}

object DefaultSmartCollections {
    val ALL = listOf(
        SmartCollection(
            id = "unread_links",
            title = "Unread Links",
            description = "Links in your inbox waiting to be read",
            iconType = "unread",
            rule = SmartCollectionRule.Unread
        ),
        SmartCollection(
            id = "read_later",
            title = "Read Later",
            description = "Articles and long-form reads saved for later",
            iconType = "articles",
            rule = SmartCollectionRule.ByContentType(isArticle = true)
        ),
        SmartCollection(
            id = "youtube_videos",
            title = "YouTube Videos",
            description = "Videos, tutorials, and clips",
            iconType = "videos",
            rule = SmartCollectionRule.ByDomain(listOf("youtube.com", "youtu.be"))
        ),
        SmartCollection(
            id = "instagram_saves",
            title = "Instagram Saves",
            description = "Reels, posts, and creator profiles",
            iconType = "instagram",
            rule = SmartCollectionRule.ByDomain(listOf("instagram.com"))
        ),
        SmartCollection(
            id = "programming_resources",
            title = "Programming Resources",
            description = "GitHub repos, StackOverflow answers, and docs",
            iconType = "code",
            rule = SmartCollectionRule.ByContentType(isCode = true)
        ),
        SmartCollection(
            id = "saved_this_week",
            title = "Saved This Week",
            description = "Links and notes captured in the last 7 days",
            iconType = "calendar",
            rule = SmartCollectionRule.CreatedWithinDays(7)
        )
    )
}
