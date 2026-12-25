package com.devson.vedlink.data.repository

import com.devson.vedlink.data.local.dao.TagDao
import com.devson.vedlink.data.local.entity.LinkTagCrossRef
import com.devson.vedlink.domain.model.*
import com.devson.vedlink.domain.repository.TagRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TagRepositoryImpl @Inject constructor(
    private val tagDao: TagDao
) : TagRepository {

    override fun getAllTags(): Flow<List<Tag>> {
        return tagDao.getAllTags()
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(Dispatchers.IO)
    }

    override suspend fun getTagById(id: Long): Tag? = withContext(Dispatchers.IO) {
        tagDao.getTagById(id)?.toDomain()
    }

    override suspend fun getTagByName(name: String): Tag? = withContext(Dispatchers.IO) {
        tagDao.getTagByName(name.trim())?.toDomain()
    }

    override fun searchTags(query: String): Flow<List<Tag>> {
        return tagDao.searchTags(query.trim())
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(Dispatchers.IO)
    }

    override suspend fun insertTag(tag: Tag): Long = withContext(Dispatchers.IO) {
        tagDao.insertTag(tag.toEntity())
    }

    override suspend fun updateTag(tag: Tag) = withContext(Dispatchers.IO) {
        tagDao.updateTag(tag.toEntity())
    }

    override suspend fun deleteTag(tag: Tag) = withContext(Dispatchers.IO) {
        tagDao.deleteTag(tag.toEntity())
    }

    override suspend fun deleteTagById(id: Long) = withContext(Dispatchers.IO) {
        tagDao.deleteTagById(id)
    }

    override suspend fun getTagCount(): Int = withContext(Dispatchers.IO) {
        tagDao.getTagCount()
    }

    // --- Link Tag Operations ---

    override fun getTagsForLink(linkId: Int): Flow<List<Tag>> {
        return tagDao.getTagsForLink(linkId)
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(Dispatchers.IO)
    }

    override suspend fun addTagToLink(linkId: Int, tagId: Long) = withContext(Dispatchers.IO) {
        tagDao.insertLinkTagCrossRef(LinkTagCrossRef(linkId = linkId, tagId = tagId))
    }

    override suspend fun removeTagFromLink(linkId: Int, tagId: Long) = withContext(Dispatchers.IO) {
        tagDao.deleteLinkTagCrossRef(linkId = linkId, tagId = tagId)
    }

    override fun getLinksForTag(tagId: Long): Flow<List<Link>> {
        return tagDao.getLinksForTag(tagId)
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(Dispatchers.IO)
    }
}
