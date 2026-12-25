package com.devson.vedlink.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.devson.vedlink.data.local.entity.LinkTagCrossRef
import com.devson.vedlink.data.local.entity.TagEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TagDao {

    @Query("SELECT * FROM tags ORDER BY name ASC")
    fun getAllTags(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags WHERE id = :id LIMIT 1")
    suspend fun getTagById(id: Long): TagEntity?

    @Query("SELECT * FROM tags WHERE name = :name LIMIT 1")
    suspend fun getTagByName(name: String): TagEntity?

    @Query("SELECT * FROM tags WHERE name LIKE '%' || :query || '%' ORDER BY name ASC")
    fun searchTags(query: String): Flow<List<TagEntity>>

    @Query(
        """
        SELECT tags.* FROM tags
        INNER JOIN link_tag_cross_ref ON tags.id = link_tag_cross_ref.tagId
        WHERE link_tag_cross_ref.linkId = :linkId
        ORDER BY tags.name ASC
        """
    )
    fun getTagsForLink(linkId: Long): Flow<List<TagEntity>>

    @Query("SELECT * FROM link_tag_cross_ref")
    fun getAllLinkTagCrossRefs(): Flow<List<LinkTagCrossRef>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTag(tag: TagEntity): Long

    @Update
    suspend fun updateTag(tag: TagEntity)

    @Query("DELETE FROM tags WHERE id = :id")
    suspend fun deleteTagById(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addTagToLink(crossRef: LinkTagCrossRef)

    @Query("DELETE FROM link_tag_cross_ref WHERE linkId = :linkId AND tagId = :tagId")
    suspend fun removeTagFromLink(linkId: Long, tagId: Long)

    @Query("DELETE FROM link_tag_cross_ref WHERE linkId = :linkId")
    suspend fun removeAllTagsFromLink(linkId: Long)
}
