package com.devson.vedlink.domain.model

import androidx.compose.runtime.Immutable
import com.devson.vedlink.data.local.entity.TagEntity
import java.util.UUID

@Immutable
data class Tag(
    val id: Long = 0L,
    val syncId: String = UUID.randomUUID().toString(),
    val name: String,
    val colorHex: Int? = null,
    val createdAt: Long = System.currentTimeMillis()
)

fun Tag.toEntity(): TagEntity = TagEntity(
    id = id,
    syncId = syncId,
    name = name,
    colorHex = colorHex,
    createdAt = createdAt
)

fun TagEntity.toDomain(): Tag = Tag(
    id = id,
    syncId = syncId,
    name = name,
    colorHex = colorHex,
    createdAt = createdAt
)
