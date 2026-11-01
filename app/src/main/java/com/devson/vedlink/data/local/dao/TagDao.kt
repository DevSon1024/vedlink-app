package com.devson.vedlink.data.local.dao

import androidx.room.*
import com.devson.vedlink.data.local.entity.LinkEntity
import com.devson.vedlink.data.local.entity.LinkTagCrossRef
import com.devson.vedlink.data.local.entity.TagEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TagDao {

    @Query("SELECT * FROM tags ORDER BY name ASC")
    fun getAllTags(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags WHERE id = :id LIMIT 1")
    suspend fun getTagById(id: Long): TagEntity?

    @Query("SELECT * FROM tags WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun getTagByName(name: String): TagEntity?

    @Query("SELECT * FROM tags WHERE name LIKE '%' || :query || '%' ORDER BY name ASC")
    fun searchTags(query: String): Flow<List<TagEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTag(tag: TagEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTags(tags: List<TagEntity>): List<Long>

    @Update
    suspend fun updateTag(tag: TagEntity)

    @Delete
    suspend fun deleteTag(tag: TagEntity)

    @Query("DELETE FROM tags WHERE id = :id")
    suspend fun deleteTagById(id: Long)

    @Query("SELECT COUNT(*) FROM tags")
    suspend fun getTagCount(): Int

    // --- Link Tags Cross Reference ---

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLinkTagCrossRef(crossRef: LinkTagCrossRef)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLinkTagCrossRefs(crossRefs: List<LinkTagCrossRef>)

    @Delete
    suspend fun deleteLinkTagCrossRef(crossRef: LinkTagCrossRef)

    @Query("DELETE FROM link_tag_cross_ref WHERE linkId = :linkId AND tagId = :tagId")
    suspend fun deleteLinkTagCrossRef(linkId: Int, tagId: Long)

    @Query("DELETE FROM link_tag_cross_ref WHERE linkId = :linkId")
    suspend fun deleteAllTagsForLink(linkId: Int)

    @Transaction
    @Query("SELECT tags.* FROM tags INNER JOIN link_tag_cross_ref ON tags.id = link_tag_cross_ref.tagId WHERE link_tag_cross_ref.linkId = :linkId ORDER BY tags.name ASC")
    fun getTagsForLink(linkId: Int): Flow<List<TagEntity>>

    @Transaction
    @Query("SELECT links.* FROM links INNER JOIN link_tag_cross_ref ON links.id = link_tag_cross_ref.linkId WHERE link_tag_cross_ref.tagId = :tagId ORDER BY links.isPinned DESC, links.createdAt DESC")
    fun getLinksForTag(tagId: Long): Flow<List<LinkEntity>>

    @Query("SELECT * FROM tags ORDER BY id ASC")
    suspend fun getAllTagsSync(): List<TagEntity>

    @Query("SELECT * FROM link_tag_cross_ref")
    suspend fun getAllLinkTagCrossRefsSync(): List<LinkTagCrossRef>
}
