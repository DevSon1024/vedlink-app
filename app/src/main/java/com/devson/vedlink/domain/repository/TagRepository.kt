package com.devson.vedlink.domain.repository

import com.devson.vedlink.domain.model.Link
import com.devson.vedlink.domain.model.Tag
import kotlinx.coroutines.flow.Flow

interface TagRepository {
    fun getAllTags(): Flow<List<Tag>>
    suspend fun getTagById(id: Long): Tag?
    suspend fun getTagByName(name: String): Tag?
    fun searchTags(query: String): Flow<List<Tag>>
    suspend fun insertTag(tag: Tag): Long
    suspend fun updateTag(tag: Tag)
    suspend fun deleteTag(tag: Tag)
    suspend fun deleteTagById(id: Long)
    suspend fun getTagCount(): Int

    // Link Tag operations
    fun getTagsForLink(linkId: Int): Flow<List<Tag>>
    suspend fun addTagToLink(linkId: Int, tagId: Long)
    suspend fun removeTagFromLink(linkId: Int, tagId: Long)
    fun getLinksForTag(tagId: Long): Flow<List<Link>>
}
