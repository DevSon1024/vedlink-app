package com.devson.vedlink.domain.repository

import com.devson.vedlink.domain.model.ChecklistItem
import com.devson.vedlink.domain.model.Note
import com.devson.vedlink.domain.model.Tag
import kotlinx.coroutines.flow.Flow

interface NoteRepository {
    fun getAllNotes(): Flow<List<Note>>
    fun getArchivedNotes(): Flow<List<Note>>
    fun getNotesByFolder(folderId: Int?): Flow<List<Note>>
    fun searchNotes(query: String): Flow<List<Note>>
    suspend fun getNoteById(id: Long): Note?
    suspend fun insertNote(note: Note): Long
    suspend fun updateNote(note: Note)
    suspend fun deleteNote(note: Note)
    suspend fun deleteNoteById(id: Long)
    suspend fun softDeleteNote(id: Long)
    fun getDeletedNotes(): Flow<List<Note>>
    suspend fun restoreNote(id: Long)
    suspend fun togglePin(id: Long, isPinned: Boolean)
    suspend fun toggleArchive(id: Long, isArchived: Boolean)
    suspend fun getNotesCount(): Int

    // Checklist operations
    fun getChecklistItems(noteId: Long): Flow<List<ChecklistItem>>
    suspend fun getChecklistItemsSync(noteId: Long): List<ChecklistItem>
    suspend fun insertChecklistItem(item: ChecklistItem): Long
    suspend fun insertChecklistItems(items: List<ChecklistItem>): List<Long>
    suspend fun updateChecklistItem(item: ChecklistItem)
    suspend fun deleteChecklistItem(item: ChecklistItem)
    suspend fun deleteChecklistItemsForNote(noteId: Long)
    suspend fun toggleChecklistItem(id: Long, isCompleted: Boolean)

    // Note Tag operations
    fun getTagsForNote(noteId: Long): Flow<List<Tag>>
    suspend fun addTagToNote(noteId: Long, tagId: Long)
    suspend fun removeTagFromNote(noteId: Long, tagId: Long)
    fun getNotesForTag(tagId: Long): Flow<List<Note>>
}
