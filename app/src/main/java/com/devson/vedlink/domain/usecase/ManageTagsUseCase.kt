package com.devson.vedlink.domain.usecase

import com.devson.vedlink.domain.model.Link
import com.devson.vedlink.domain.model.Note
import com.devson.vedlink.domain.model.Tag
import com.devson.vedlink.domain.repository.NoteRepository
import com.devson.vedlink.domain.repository.TagRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ManageTagsUseCase @Inject constructor(
    private val tagRepository: TagRepository,
    private val noteRepository: NoteRepository
) {
    fun getAllTags(): Flow<List<Tag>> = tagRepository.getAllTags()

    suspend fun createTag(name: String, colorHex: Int? = null): Result<Tag> {
        val trimmed = name.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Tag name cannot be blank"))
        }
        return try {
            val existing = tagRepository.getTagByName(trimmed)
            if (existing != null) {
                Result.success(existing)
            } else {
                val tag = Tag(name = trimmed, colorHex = colorHex)
                val id = tagRepository.insertTag(tag)
                Result.success(tag.copy(id = id))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addTagToLink(linkId: Int, tagId: Long): Result<Unit> {
        return try {
            tagRepository.addTagToLink(linkId, tagId)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun removeTagFromLink(linkId: Int, tagId: Long): Result<Unit> {
        return try {
            tagRepository.removeTagFromLink(linkId, tagId)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getTagsForLink(linkId: Int): Flow<List<Tag>> {
        return tagRepository.getTagsForLink(linkId)
    }

    suspend fun addTagToNote(noteId: Long, tagId: Long): Result<Unit> {
        return try {
            noteRepository.addTagToNote(noteId, tagId)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun removeTagFromNote(noteId: Long, tagId: Long): Result<Unit> {
        return try {
            noteRepository.removeTagFromNote(noteId, tagId)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getTagsForNote(noteId: Long): Flow<List<Tag>> {
        return noteRepository.getTagsForNote(noteId)
    }

    fun getLinksForTag(tagId: Long): Flow<List<Link>> {
        return tagRepository.getLinksForTag(tagId)
    }

    fun getNotesForTag(tagId: Long): Flow<List<Note>> {
        return noteRepository.getNotesForTag(tagId)
    }
}
