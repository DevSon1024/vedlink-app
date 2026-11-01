package com.devson.vedlink.data.repository

import com.devson.vedlink.data.local.dao.NoteDao
import com.devson.vedlink.data.local.entity.NoteTagCrossRef
import com.devson.vedlink.domain.model.*
import com.devson.vedlink.domain.repository.NoteRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NoteRepositoryImpl @Inject constructor(
    private val noteDao: NoteDao
) : NoteRepository {

    override fun getAllNotes(): Flow<List<Note>> {
        return noteDao.getAllNotes()
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(Dispatchers.IO)
    }

    override fun getArchivedNotes(): Flow<List<Note>> {
        return noteDao.getArchivedNotes()
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(Dispatchers.IO)
    }

    override fun getNotesByFolder(folderId: Int?): Flow<List<Note>> {
        return if (folderId != null) {
            noteDao.getNotesByFolder(folderId)
                .map { entities -> entities.map { it.toDomain() } }
                .flowOn(Dispatchers.IO)
        } else {
            noteDao.getRootNotes()
                .map { entities -> entities.map { it.toDomain() } }
                .flowOn(Dispatchers.IO)
        }
    }

    override fun searchNotes(query: String): Flow<List<Note>> {
        return noteDao.searchNotes(query)
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(Dispatchers.IO)
    }

    override suspend fun getNoteById(id: Long): Note? = withContext(Dispatchers.IO) {
        noteDao.getNoteById(id)?.toDomain()
    }

    override suspend fun insertNote(note: Note): Long = withContext(Dispatchers.IO) {
        noteDao.insertNote(note.toEntity())
    }

    override suspend fun updateNote(note: Note) = withContext(Dispatchers.IO) {
        noteDao.updateNote(note.toEntity())
    }

    override suspend fun deleteNote(note: Note) = withContext(Dispatchers.IO) {
        noteDao.deleteNote(note.toEntity())
    }

    override suspend fun deleteNoteById(id: Long) = withContext(Dispatchers.IO) {
        noteDao.deleteNoteById(id)
    }

    override suspend fun softDeleteNote(id: Long) = withContext(Dispatchers.IO) {
        noteDao.softDeleteNote(id, System.currentTimeMillis())
    }

    override fun getDeletedNotes(): Flow<List<Note>> {
        return noteDao.getDeletedNotes()
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(Dispatchers.IO)
    }

    override suspend fun restoreNote(id: Long) = withContext(Dispatchers.IO) {
        noteDao.restoreNote(id, System.currentTimeMillis())
    }

    override suspend fun togglePin(id: Long, isPinned: Boolean) = withContext(Dispatchers.IO) {
        noteDao.togglePin(id, isPinned, System.currentTimeMillis())
    }

    override suspend fun toggleArchive(id: Long, isArchived: Boolean) = withContext(Dispatchers.IO) {
        noteDao.toggleArchive(id, isArchived, System.currentTimeMillis())
    }

    override suspend fun getNotesCount(): Int = withContext(Dispatchers.IO) {
        noteDao.getNotesCount()
    }

    // --- Checklist Operations ---

    override fun getChecklistItems(noteId: Long): Flow<List<ChecklistItem>> {
        return noteDao.getChecklistItemsForNote(noteId)
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(Dispatchers.IO)
    }

    override suspend fun getChecklistItemsSync(noteId: Long): List<ChecklistItem> = withContext(Dispatchers.IO) {
        noteDao.getChecklistItemsSync(noteId).map { it.toDomain() }
    }

    override suspend fun insertChecklistItem(item: ChecklistItem): Long = withContext(Dispatchers.IO) {
        noteDao.insertChecklistItem(item.toEntity())
    }

    override suspend fun insertChecklistItems(items: List<ChecklistItem>): List<Long> = withContext(Dispatchers.IO) {
        noteDao.insertChecklistItems(items.map { it.toEntity() })
    }

    override suspend fun updateChecklistItem(item: ChecklistItem) = withContext(Dispatchers.IO) {
        noteDao.updateChecklistItem(item.toEntity())
    }

    override suspend fun deleteChecklistItem(item: ChecklistItem) = withContext(Dispatchers.IO) {
        noteDao.deleteChecklistItem(item.toEntity())
    }

    override suspend fun deleteChecklistItemsForNote(noteId: Long) = withContext(Dispatchers.IO) {
        noteDao.deleteChecklistItemsForNote(noteId)
    }

    override suspend fun toggleChecklistItem(id: Long, isCompleted: Boolean) = withContext(Dispatchers.IO) {
        noteDao.toggleChecklistItem(id, isCompleted, System.currentTimeMillis())
    }

    // --- Note Tag Operations ---

    override fun getTagsForNote(noteId: Long): Flow<List<Tag>> {
        return noteDao.getTagsForNote(noteId)
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(Dispatchers.IO)
    }

    override suspend fun addTagToNote(noteId: Long, tagId: Long) = withContext(Dispatchers.IO) {
        noteDao.insertNoteTagCrossRef(NoteTagCrossRef(noteId = noteId, tagId = tagId))
    }

    override suspend fun removeTagFromNote(noteId: Long, tagId: Long) = withContext(Dispatchers.IO) {
        noteDao.deleteNoteTagCrossRef(noteId = noteId, tagId = tagId)
    }

    override fun getNotesForTag(tagId: Long): Flow<List<Note>> {
        return noteDao.getNotesForTag(tagId)
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(Dispatchers.IO)
    }
}
