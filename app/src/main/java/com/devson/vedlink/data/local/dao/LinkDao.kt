package com.devson.vedlink.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.devson.vedlink.data.local.entity.LinkEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LinkDao {

    @Query("SELECT * FROM links ORDER BY createdAt DESC")
    fun getAllLinks(): Flow<List<LinkEntity>>

    @Query("SELECT * FROM links WHERE isFavorite = 1 ORDER BY createdAt DESC")
    fun getFavoriteLinks(): Flow<List<LinkEntity>>

    @Query("SELECT * FROM links WHERE folderId = :folderId ORDER BY createdAt DESC")
    fun getLinksByFolder(folderId: Long): Flow<List<LinkEntity>>

    @Query("SELECT * FROM links WHERE folderId IS NULL ORDER BY createdAt DESC")
    fun getUncategorizedLinks(): Flow<List<LinkEntity>>

    @Query("SELECT * FROM links WHERE domain = :domain ORDER BY createdAt DESC")
    fun getLinksByDomain(domain: String): Flow<List<LinkEntity>>

    @Query(
        """
        SELECT links.* FROM links
        INNER JOIN link_tag_cross_ref ON links.id = link_tag_cross_ref.linkId
        WHERE link_tag_cross_ref.tagId = :tagId
        ORDER BY links.createdAt DESC
        """
    )
    fun getLinksByTag(tagId: Long): Flow<List<LinkEntity>>

    @Query(
        """
        SELECT * FROM links
        WHERE title LIKE '%' || :query || '%'
           OR description LIKE '%' || :query || '%'
           OR url LIKE '%' || :query || '%'
           OR domain LIKE '%' || :query || '%'
           OR personalNote LIKE '%' || :query || '%'
        ORDER BY createdAt DESC
        """
    )
    fun searchLinks(query: String): Flow<List<LinkEntity>>

    @Query("SELECT * FROM links WHERE id = :id LIMIT 1")
    fun getLinkById(id: Long): Flow<LinkEntity?>

    @Query("SELECT * FROM links WHERE id = :id LIMIT 1")
    suspend fun getLinkByIdSync(id: Long): LinkEntity?

    @Query("SELECT * FROM links WHERE metadataStatus != 'LOADED' OR title IS NULL OR title = ''")
    suspend fun getLinksMissingMetadata(): List<LinkEntity>

    @Query("SELECT COUNT(*) FROM links WHERE metadataStatus != 'LOADED' OR title IS NULL OR title = ''")
    fun getMissingMetadataCount(): Flow<Int>

    @Query("SELECT * FROM links WHERE normalizedUrl = :normalizedUrl LIMIT 1")
    suspend fun getLinkByNormalizedUrl(normalizedUrl: String): LinkEntity?

    @Query("SELECT COUNT(*) FROM links")
    fun getLinksCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM links WHERE isFavorite = 1")
    fun getFavoritesCount(): Flow<Int>

    @Query("SELECT DISTINCT domain FROM links WHERE domain IS NOT NULL AND domain != '' ORDER BY domain ASC")
    fun getAllDomains(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertLink(link: LinkEntity): Long

    @Update
    suspend fun updateLink(link: LinkEntity)

    @Query("DELETE FROM links WHERE id = :id")
    suspend fun deleteLinkById(id: Long)

    @Query("DELETE FROM links WHERE id IN (:ids)")
    suspend fun deleteLinksByIds(ids: List<Long>)

    @Query("UPDATE links SET isFavorite = :isFavorite, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setFavorite(id: Long, isFavorite: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE links SET isFavorite = :isFavorite, updatedAt = :updatedAt WHERE id IN (:ids)")
    suspend fun setFavoriteMultiple(ids: List<Long>, isFavorite: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE links SET isRead = :isRead, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setRead(id: Long, isRead: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE links SET folderId = :folderId, updatedAt = :updatedAt WHERE id IN (:ids)")
    suspend fun moveToFolder(ids: List<Long>, folderId: Long?, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE links SET metadataStatus = :status, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateMetadataStatus(id: Long, status: String, updatedAt: Long = System.currentTimeMillis())
}
