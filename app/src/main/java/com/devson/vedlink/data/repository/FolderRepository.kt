package com.devson.vedlink.data.repository

import com.devson.vedlink.data.local.dao.FolderDao
import com.devson.vedlink.data.local.entity.FolderEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FolderRepository @Inject constructor(
    private val folderDao: FolderDao
) {
    fun getAllFolders(): Flow<List<FolderEntity>> = folderDao.getAllFolders()

    fun getFolderById(id: Long): Flow<FolderEntity?> = folderDao.getFolderById(id)

    suspend fun getFolderByIdSync(id: Long): FolderEntity? = folderDao.getFolderByIdSync(id)

    fun searchFolders(query: String): Flow<List<FolderEntity>> = folderDao.searchFolders(query)

    fun getFolderLinkCount(folderId: Long): Flow<Int> = folderDao.getFolderLinkCount(folderId)

    suspend fun insertFolder(folder: FolderEntity): Long = folderDao.insertFolder(folder)

    suspend fun updateFolder(folder: FolderEntity) = folderDao.updateFolder(folder)

    suspend fun deleteFolderById(id: Long) {
        folderDao.unassignLinksFromFolder(id)
        folderDao.deleteFolderById(id)
    }
}
