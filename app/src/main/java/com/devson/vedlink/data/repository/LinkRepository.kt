package com.devson.vedlink.data.repository

import com.devson.vedlink.data.local.dao.LinkDao
import com.devson.vedlink.data.local.entity.LinkEntity
import com.devson.vedlink.data.local.entity.MetadataStatus
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LinkRepository @Inject constructor(
    private val linkDao: LinkDao
) {
    fun getAllLinks(): Flow<List<LinkEntity>> = linkDao.getAllLinks()

    fun getFavoriteLinks(): Flow<List<LinkEntity>> = linkDao.getFavoriteLinks()

    fun getLinksByFolder(folderId: Long?): Flow<List<LinkEntity>> =
        if (folderId == null) linkDao.getUncategorizedLinks() else linkDao.getLinksByFolder(folderId)

    fun getLinksByDomain(domain: String): Flow<List<LinkEntity>> = linkDao.getLinksByDomain(domain)

    fun getLinksByTag(tagId: Long): Flow<List<LinkEntity>> = linkDao.getLinksByTag(tagId)

    fun searchLinks(query: String): Flow<List<LinkEntity>> = linkDao.searchLinks(query)

    fun getLinkById(id: Long): Flow<LinkEntity?> = linkDao.getLinkById(id)

    suspend fun getLinkByIdSync(id: Long): LinkEntity? = linkDao.getLinkByIdSync(id)

    suspend fun getLinkByNormalizedUrl(normalizedUrl: String): LinkEntity? =
        linkDao.getLinkByNormalizedUrl(normalizedUrl)

    fun getLinksCount(): Flow<Int> = linkDao.getLinksCount()

    fun getFavoritesCount(): Flow<Int> = linkDao.getFavoritesCount()

    fun getAllDomains(): Flow<List<String>> = linkDao.getAllDomains()

    suspend fun insertLink(link: LinkEntity): Long = linkDao.insertLink(link)

    suspend fun updateLink(link: LinkEntity) = linkDao.updateLink(link.copy(updatedAt = System.currentTimeMillis()))

    suspend fun deleteLinkById(id: Long) = linkDao.deleteLinkById(id)

    suspend fun deleteLinksByIds(ids: List<Long>) = linkDao.deleteLinksByIds(ids)

    suspend fun setFavorite(id: Long, isFavorite: Boolean) = linkDao.setFavorite(id, isFavorite)

    suspend fun setFavoriteMultiple(ids: List<Long>, isFavorite: Boolean) =
        linkDao.setFavoriteMultiple(ids, isFavorite)

    suspend fun setRead(id: Long, isRead: Boolean) = linkDao.setRead(id, isRead)

    suspend fun moveToFolder(ids: List<Long>, folderId: Long?) = linkDao.moveToFolder(ids, folderId)

    suspend fun updateMetadataStatus(id: Long, status: MetadataStatus) =
        linkDao.updateMetadataStatus(id, status.name)
}
