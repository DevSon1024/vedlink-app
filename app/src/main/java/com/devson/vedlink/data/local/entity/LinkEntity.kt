package com.devson.vedlink.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class MetadataStatus {
    PENDING,
    LOADED,
    FAILED
}

@Entity(
    tableName = "links",
    indices = [
        Index(value = ["normalizedUrl"], unique = true),
        Index(value = ["folderId"]),
        Index(value = ["domain"]),
        Index(value = ["createdAt"]),
        Index(value = ["isFavorite"])
    ]
)
data class LinkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val url: String,
    val originalUrl: String,
    val normalizedUrl: String,
    val title: String? = null,
    val description: String? = null,
    val domain: String? = null,
    val previewImageUrl: String? = null,
    val faviconUrl: String? = null,
    val personalNote: String? = null,
    val folderId: Long? = null,
    val isFavorite: Boolean = false,
    val isRead: Boolean = false,
    val metadataStatus: String = MetadataStatus.PENDING.name,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
