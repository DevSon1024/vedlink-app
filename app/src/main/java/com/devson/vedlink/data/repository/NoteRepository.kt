package com.devson.vedlink.data.repository

import com.devson.vedlink.data.local.dao.NoteDao
import com.devson.vedlink.data.local.entity.NoteEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NoteRepository @Inject constructor(
    private val noteDao: NoteDao
) {
    fun getAllNotes(): Flow<List<NoteEntity>> = noteDao.getAllNotes()

    fun getPinnedNotes(): Flow<List<NoteEntity>> = noteDao.getPinnedNotes()

    fun searchNotes(query: String): Flow<List<NoteEntity>> = noteDao.searchNotes(query)

    fun getNoteById(id: Long): Flow<NoteEntity?> = noteDao.getNoteById(id)

    suspend fun getNoteByIdSync(id: Long): NoteEntity? = noteDao.getNoteByIdSync(id)

    fun getNotesCount(): Flow<Int> = noteDao.getNotesCount()

    suspend fun insertNote(note: NoteEntity): Long = noteDao.insertNote(note)

    suspend fun updateNote(note: NoteEntity) =
        noteDao.updateNote(note.copy(updatedAt = System.currentTimeMillis()))

    suspend fun deleteNoteById(id: Long) = noteDao.deleteNoteById(id)

    suspend fun deleteNotesByIds(ids: List<Long>) = noteDao.deleteNotesByIds(ids)

    suspend fun setPinned(id: Long, isPinned: Boolean) = noteDao.setPinned(id, isPinned)
}
