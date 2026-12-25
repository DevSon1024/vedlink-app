package com.devson.vedlink.data.repository

import com.devson.vedlink.data.local.dao.AttachmentDao
import com.devson.vedlink.domain.model.Attachment
import com.devson.vedlink.domain.model.toDomain
import com.devson.vedlink.domain.model.toEntity
import com.devson.vedlink.domain.repository.AttachmentRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AttachmentRepositoryImpl @Inject constructor(
    private val attachmentDao: AttachmentDao
) : AttachmentRepository {

    override fun getAttachmentsForNote(noteId: Long): Flow<List<Attachment>> {
        return attachmentDao.getAttachmentsForNote(noteId).map { list ->
            list.map { it.toDomain() }
        }
    }

    override suspend fun getAttachmentsForNoteSync(noteId: Long): List<Attachment> {
        return attachmentDao.getAttachmentsForNoteSync(noteId).map { it.toDomain() }
    }

    override suspend fun insertAttachment(attachment: Attachment): Long {
        return attachmentDao.insertAttachment(attachment.toEntity())
    }

    override suspend fun insertAttachments(attachments: List<Attachment>): List<Long> {
        return attachmentDao.insertAttachments(attachments.map { it.toEntity() })
    }

    override suspend fun deleteAttachment(attachment: Attachment) {
        attachmentDao.deleteAttachment(attachment.toEntity())
    }

    override suspend fun deleteAttachmentById(id: Long) {
        attachmentDao.deleteAttachmentById(id)
    }

    override suspend fun deleteAttachmentsForNote(noteId: Long) {
        attachmentDao.deleteAttachmentsForNote(noteId)
    }
}
