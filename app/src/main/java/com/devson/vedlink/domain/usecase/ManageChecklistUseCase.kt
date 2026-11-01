package com.devson.vedlink.domain.usecase

import com.devson.vedlink.domain.model.ChecklistItem
import com.devson.vedlink.domain.repository.NoteRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ManageChecklistUseCase @Inject constructor(
    private val repository: NoteRepository
) {
    fun getItems(noteId: Long): Flow<List<ChecklistItem>> {
        return repository.getChecklistItems(noteId)
    }

    suspend fun addItem(noteId: Long, text: String, position: Int = 0): Result<Long> {
        return try {
            val now = System.currentTimeMillis()
            val item = ChecklistItem(
                noteId = noteId,
                text = text.trim(),
                isCompleted = false,
                position = position,
                createdAt = now,
                updatedAt = now
            )
            val id = repository.insertChecklistItem(item)
            Result.success(id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleItem(id: Long, isCompleted: Boolean): Result<Unit> {
        return try {
            repository.toggleChecklistItem(id, isCompleted)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateItem(item: ChecklistItem): Result<Unit> {
        return try {
            val updated = item.copy(updatedAt = System.currentTimeMillis())
            repository.updateChecklistItem(updated)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteItem(item: ChecklistItem): Result<Unit> {
        return try {
            repository.deleteChecklistItem(item)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun reorderItems(items: List<ChecklistItem>): Result<Unit> {
        return try {
            items.forEachIndexed { index, item ->
                repository.updateChecklistItem(item.copy(position = index, updatedAt = System.currentTimeMillis()))
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
