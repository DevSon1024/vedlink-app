package com.devson.vedlink.domain.repository

import com.devson.vedlink.domain.model.Attachment
import kotlinx.coroutines.flow.Flow

interface AttachmentRepository {
    fun getAttachmentsForNote(noteId: Long): Flow<List<Attachment>>
    suspend fun getAttachmentsForNoteSync(noteId: Long): List<Attachment>
    suspend fun insertAttachment(attachment: Attachment): Long
    suspend fun insertAttachments(attachments: List<Attachment>): List<Long>
    suspend fun deleteAttachment(attachment: Attachment)
    suspend fun deleteAttachmentById(id: Long)
    suspend fun deleteAttachmentsForNote(noteId: Long)
}
