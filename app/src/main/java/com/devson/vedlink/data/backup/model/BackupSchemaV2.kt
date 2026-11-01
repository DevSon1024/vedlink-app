package com.devson.vedlink.data.backup.model

import com.google.gson.annotations.SerializedName

data class BackupPayloadV2(
    @SerializedName("version")
    val version: Int = 2,

    @SerializedName("appName")
    val appName: String = "VedLink",

    @SerializedName("appVersion")
    val appVersion: String = "2.0.0",

    @SerializedName("exportTimestamp")
    val exportTimestamp: Long = System.currentTimeMillis(),

    @SerializedName("links")
    val links: List<BackupLinkItem> = emptyList(),

    @SerializedName("notes")
    val notes: List<BackupNoteItem> = emptyList(),

    @SerializedName("checklists")
    val checklists: List<BackupChecklistItem> = emptyList(),

    @SerializedName("folders")
    val folders: List<BackupFolderItem> = emptyList(),

    @SerializedName("tags")
    val tags: List<BackupTagItem> = emptyList(),

    @SerializedName("linkTagRefs")
    val linkTagRefs: List<BackupLinkTagRef> = emptyList(),

    @SerializedName("noteTagRefs")
    val noteTagRefs: List<BackupNoteTagRef> = emptyList(),

    @SerializedName("preferences")
    val preferences: Map<String, Any>? = null
)

data class BackupLinkItem(
    val url: String,
    val canonicalUrl: String? = null,
    val title: String? = null,
    val description: String? = null,
    val imageUrl: String? = null,
    val faviconUrl: String? = null,
    val domain: String? = null,
    val provider: String? = "GENERIC",
    val folderId: Int? = null,
    val folderName: String? = null,
    val isFavorite: Boolean = false,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isUnread: Boolean = false,
    val notes: String? = null,
    val noteTitle: String? = null,
    val noteBodyMarkdown: String? = null,
    val accentColorHex: Int? = null,
    val readingTimeMinutes: Int? = null,
    val cachedArticleContent: String? = null,
    val cachedArticleAuthor: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val tags: List<String> = emptyList()
)

data class BackupNoteItem(
    val syncId: String,
    val title: String,
    val content: String,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val colorHex: Int? = null,
    val folderId: Int? = null,
    val folderName: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null,
    val tags: List<String> = emptyList(),
    val checklists: List<BackupChecklistItem> = emptyList()
)

data class BackupChecklistItem(
    val syncId: String,
    val noteSyncId: String? = null,
    val text: String,
    val isCompleted: Boolean = false,
    val position: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class BackupFolderItem(
    val id: Int? = null,
    val name: String,
    val parentId: Int? = null,
    val parentName: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class BackupTagItem(
    val syncId: String,
    val name: String,
    val colorHex: Int? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class BackupLinkTagRef(
    val linkUrl: String,
    val tagName: String
)

data class BackupNoteTagRef(
    val noteSyncId: String,
    val tagName: String
)

enum class ConflictStrategy {
    SKIP_DUPLICATES,
    OVERWRITE_EXISTING,
    KEEP_BOTH
}

data class ImportPreview(
    val isValid: Boolean,
    val version: Int,
    val exportedAt: Long,
    val totalLinks: Int = 0,
    val newLinks: Int = 0,
    val duplicateLinks: Int = 0,
    val totalNotes: Int = 0,
    val newNotes: Int = 0,
    val duplicateNotes: Int = 0,
    val totalFolders: Int = 0,
    val totalTags: Int = 0,
    val errorMessage: String? = null
)

data class ImportReport(
    val success: Boolean,
    val linksImported: Int = 0,
    val notesImported: Int = 0,
    val foldersImported: Int = 0,
    val tagsImported: Int = 0,
    val checklistsImported: Int = 0,
    val skippedDuplicates: Int = 0,
    val errorMessage: String? = null
)
