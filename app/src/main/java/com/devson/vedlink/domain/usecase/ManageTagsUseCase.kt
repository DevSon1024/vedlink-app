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

    fun normalizeTagName(name: String): String {
        return name.trim().removePrefix("#").trim()
    }

    suspend fun createTag(name: String, colorHex: Int? = null): Result<Tag> {
        val normalized = normalizeTagName(name)
        if (normalized.isBlank()) {
            return Result.failure(IllegalArgumentException("Tag name cannot be blank"))
        }
        return try {
            val existing = tagRepository.getTagByName(normalized)
            if (existing != null) {
                Result.success(existing)
            } else {
                val tag = Tag(name = normalized, colorHex = colorHex)
                val id = tagRepository.insertTag(tag)
                Result.success(tag.copy(id = id))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun renameTag(tagId: Long, newName: String): Result<Tag> {
        val normalized = normalizeTagName(newName)
        if (normalized.isBlank()) {
            return Result.failure(IllegalArgumentException("Tag name cannot be blank"))
        }
        return try {
            val existing = tagRepository.getTagById(tagId)
                ?: return Result.failure(NoSuchElementException("Tag not found"))
            val duplicate = tagRepository.getTagByName(normalized)
            if (duplicate != null && duplicate.id != tagId) {
                return Result.failure(IllegalArgumentException("Tag '#$normalized' already exists"))
            }
            val updated = existing.copy(name = normalized)
            tagRepository.updateTag(updated)
            Result.success(updated)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun changeTagColor(tagId: Long, colorHex: Int?): Result<Tag> {
        return try {
            val existing = tagRepository.getTagById(tagId)
                ?: return Result.failure(NoSuchElementException("Tag not found"))
            val updated = existing.copy(colorHex = colorHex)
            tagRepository.updateTag(updated)
            Result.success(updated)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteTag(tagId: Long): Result<Unit> {
        return try {
            tagRepository.deleteTagById(tagId)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun searchTags(query: String): Flow<List<Tag>> {
        return tagRepository.searchTags(normalizeTagName(query))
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

    suspend fun assignTagsToLink(linkId: Int, tagIds: List<Long>): Result<Unit> {
        return try {
            tagIds.forEach { tagId ->
                tagRepository.addTagToLink(linkId, tagId)
            }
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

    suspend fun assignTagsToNote(noteId: Long, tagIds: List<Long>): Result<Unit> {
        return try {
            tagIds.forEach { tagId ->
                noteRepository.addTagToNote(noteId, tagId)
            }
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
