package com.devson.vedlink.domain.model

import androidx.compose.runtime.Immutable
import com.devson.vedlink.data.local.entity.ChecklistItemEntity
import java.util.UUID

@Immutable
data class ChecklistItem(
    val id: Long = 0L,
    val syncId: String = UUID.randomUUID().toString(),
    val noteId: Long,
    val text: String,
    val isCompleted: Boolean = false,
    val position: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

fun ChecklistItem.toEntity(): ChecklistItemEntity = ChecklistItemEntity(
    id = id,
    syncId = syncId,
    noteId = noteId,
    text = text,
    isCompleted = isCompleted,
    position = position,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun ChecklistItemEntity.toDomain(): ChecklistItem = ChecklistItem(
    id = id,
    syncId = syncId,
    noteId = noteId,
    text = text,
    isCompleted = isCompleted,
    position = position,
    createdAt = createdAt,
    updatedAt = updatedAt
)
