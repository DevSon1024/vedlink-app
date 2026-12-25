package com.devson.vedlink.domain.usecase

import com.devson.vedlink.domain.model.Attachment
import com.devson.vedlink.domain.repository.AttachmentRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ManageAttachmentsUseCase @Inject constructor(
    private val attachmentRepository: AttachmentRepository
) {
    fun getAttachments(noteId: Long): Flow<List<Attachment>> {
        return attachmentRepository.getAttachmentsForNote(noteId)
    }

    suspend fun getAttachmentsSync(noteId: Long): List<Attachment> {
        return attachmentRepository.getAttachmentsForNoteSync(noteId)
    }

    suspend fun addAttachment(
        noteId: Long,
        uri: String,
        fileName: String,
        mimeType: String,
        fileSize: Long
    ): Result<Attachment> {
        return try {
            val attachment = Attachment(
                noteId = noteId,
                uri = uri,
                fileName = fileName,
                mimeType = mimeType,
                fileSize = fileSize,
                createdAt = System.currentTimeMillis()
            )
            val id = attachmentRepository.insertAttachment(attachment)
            Result.success(attachment.copy(id = id))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun removeAttachment(attachment: Attachment): Result<Unit> {
        return try {
            attachmentRepository.deleteAttachment(attachment)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun removeAttachmentById(id: Long): Result<Unit> {
        return try {
            attachmentRepository.deleteAttachmentById(id)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
