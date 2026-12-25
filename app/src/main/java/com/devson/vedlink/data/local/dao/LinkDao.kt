package com.devson.vedlink.data.local.dao

import androidx.room.*
import com.devson.vedlink.data.local.entity.LinkEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LinkDao {

    @Query("SELECT * FROM links ORDER BY isPinned DESC, createdAt DESC")
    fun getAllLinks(): Flow<List<LinkEntity>>

    @Query("SELECT * FROM links ORDER BY createdAt ASC")
    suspend fun getAllLinksSync(): List<LinkEntity>

    @Query("SELECT * FROM links WHERE id = :id")
    suspend fun getLinkById(id: Int): LinkEntity?

    @Query("SELECT * FROM links WHERE url = :url LIMIT 1")
    suspend fun getLinkByUrl(url: String): LinkEntity?

    @Query("SELECT * FROM links WHERE canonicalUrl = :canonicalUrl LIMIT 1")
    suspend fun getLinkByCanonicalUrl(canonicalUrl: String): LinkEntity?

    @Query("SELECT * FROM links WHERE isFavorite = 1 ORDER BY isPinned DESC, createdAt DESC")
    fun getFavoriteLinks(): Flow<List<LinkEntity>>

    @Query("SELECT * FROM links WHERE folderId = :folderId ORDER BY isPinned DESC, createdAt DESC")
    fun getLinksByFolder(folderId: Int): Flow<List<LinkEntity>>

    @Query("SELECT * FROM links WHERE folderId IS NULL ORDER BY isPinned DESC, createdAt DESC")
    fun getRootLinks(): Flow<List<LinkEntity>>

    @Query("SELECT * FROM links WHERE tags LIKE '%' || :tag || '%' ORDER BY isPinned DESC, createdAt DESC")
    fun getLinksByTag(tag: String): Flow<List<LinkEntity>>

    @Query("SELECT tags FROM links WHERE tags IS NOT NULL")
    fun getAllTagsRaw(): Flow<List<String>>

    @Query("SELECT * FROM links WHERE title LIKE '%' || :query || '%' OR description LIKE '%' || :query || '%' OR url LIKE '%' || :query || '%' OR notes LIKE '%' || :query || '%' OR noteTitle LIKE '%' || :query || '%' OR noteBodyMarkdown LIKE '%' || :query || '%' OR tags LIKE '%' || :query || '%' OR domain LIKE '%' || :query || '%' ORDER BY isPinned DESC, createdAt DESC")
    fun searchLinks(query: String): Flow<List<LinkEntity>>

    @Query("UPDATE links SET metadataState = :state WHERE id = :id")
    suspend fun updateMetadataState(id: Int, state: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLink(link: LinkEntity): Long

    @Update
    suspend fun updateLink(link: LinkEntity)

    @Delete
    suspend fun deleteLink(link: LinkEntity)

    @Query("DELETE FROM links WHERE id = :id")
    suspend fun deleteLinkById(id: Int)

    @Query("DELETE FROM links")
    suspend fun deleteAllLinks()

    @Query("UPDATE links SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun toggleFavorite(id: Int, isFavorite: Boolean)

    @Query("UPDATE links SET isPinned = :isPinned, updatedAt = :updatedAt WHERE id = :linkId")
    suspend fun togglePin(linkId: Long, isPinned: Boolean, updatedAt: Long)

    @Query("UPDATE links SET lastHealthCheckAt = :checkedAt, healthStatus = :status, healthStatusCode = :code WHERE id = :linkId")
    suspend fun updateLinkHealth(linkId: Int, checkedAt: Long, status: String, code: Int?)

    @Query("UPDATE links SET cachedArticleContent = :content, cachedArticleAuthor = :author, readingTimeMinutes = :readingTime WHERE id = :linkId")
    suspend fun updateCachedArticle(linkId: Int, content: String?, author: String?, readingTime: Int?)

    @Query("SELECT COUNT(*) FROM links")
    suspend fun getLinksCount(): Int
}