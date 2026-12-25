package com.devson.vedlink.domain.model

import androidx.compose.runtime.Immutable
import com.devson.vedlink.data.local.entity.AttachmentEntity

@Immutable
data class Attachment(
    val id: Long = 0,
    val noteId: Long,
    val uri: String,
    val fileName: String,
    val mimeType: String,
    val fileSize: Long,
    val createdAt: Long = System.currentTimeMillis()
)

fun Attachment.toEntity() = AttachmentEntity(
    id = id,
    noteId = noteId,
    uri = uri,
    fileName = fileName,
    mimeType = mimeType,
    fileSize = fileSize,
    createdAt = createdAt
)

fun AttachmentEntity.toDomain() = Attachment(
    id = id,
    noteId = noteId,
    uri = uri,
    fileName = fileName,
    mimeType = mimeType,
    fileSize = fileSize,
    createdAt = createdAt
)
