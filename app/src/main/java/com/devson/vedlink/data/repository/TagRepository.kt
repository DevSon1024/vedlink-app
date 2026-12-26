package com.devson.vedlink.data.repository

import com.devson.vedlink.data.local.dao.TagDao
import com.devson.vedlink.data.local.entity.LinkTagCrossRef
import com.devson.vedlink.data.local.entity.TagEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TagRepository @Inject constructor(
    private val tagDao: TagDao
) {
    fun getAllTags(): Flow<List<TagEntity>> = tagDao.getAllTags()

    suspend fun getTagById(id: Long): TagEntity? = tagDao.getTagById(id)

    suspend fun getTagByName(name: String): TagEntity? = tagDao.getTagByName(name)

    fun searchTags(query: String): Flow<List<TagEntity>> = tagDao.searchTags(query)

    fun getTagsForLink(linkId: Long): Flow<List<TagEntity>> = tagDao.getTagsForLink(linkId)

    fun getAllLinkTagCrossRefs(): Flow<List<LinkTagCrossRef>> = tagDao.getAllLinkTagCrossRefs()

    suspend fun getOrCreateTag(name: String): Long {
        val cleanName = name.trim()
        val existing = tagDao.getTagByName(cleanName)
        if (existing != null) return existing.id
        val insertedId = tagDao.insertTag(TagEntity(name = cleanName))
        return if (insertedId != -1L) insertedId else (tagDao.getTagByName(cleanName)?.id ?: -1L)
    }

    suspend fun updateTag(tag: TagEntity) = tagDao.updateTag(tag)

    suspend fun deleteTagById(id: Long) = tagDao.deleteTagById(id)

    suspend fun addTagToLink(linkId: Long, tagName: String) {
        val tagId = getOrCreateTag(tagName)
        if (tagId > 0L) {
            tagDao.addTagToLink(LinkTagCrossRef(linkId = linkId, tagId = tagId))
        }
    }

    suspend fun removeTagFromLink(linkId: Long, tagId: Long) =
        tagDao.removeTagFromLink(linkId, tagId)

    suspend fun removeAllTagsFromLink(linkId: Long) =
        tagDao.removeAllTagsFromLink(linkId)
}
