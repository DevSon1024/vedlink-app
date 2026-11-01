package com.devson.vedlink.domain.model

import androidx.compose.runtime.Immutable
import com.devson.vedlink.data.local.entity.NoteEntity
import java.util.UUID

@Immutable
data class Note(
    val id: Long = 0L,
    val syncId: String = UUID.randomUUID().toString(),
    val title: String = "",
    val content: String = "",
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val colorHex: Int? = null,
    val folderId: Int? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null
)

fun Note.toEntity(): NoteEntity = NoteEntity(
    id = id,
    syncId = syncId,
    title = title,
    content = content,
    isPinned = isPinned,
    isArchived = isArchived,
    colorHex = colorHex,
    folderId = folderId,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt
)

fun NoteEntity.toDomain(): Note = Note(
    id = id,
    syncId = syncId,
    title = title,
    content = content,
    isPinned = isPinned,
    isArchived = isArchived,
    colorHex = colorHex,
    folderId = folderId,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt
)
