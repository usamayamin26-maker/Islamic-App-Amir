package com.jhw.noorquran.data.repository

import com.jhw.noorquran.data.local.dao.BookmarkDao
import com.jhw.noorquran.data.mapper.toDomain
import com.jhw.noorquran.data.mapper.toEntity
import com.jhw.noorquran.data.remote.map
import com.jhw.noorquran.domain.entities.Bookmark
import com.jhw.noorquran.domain.entities.BookmarkType
import com.jhw.noorquran.domain.repository.BookmarkRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map as flowMap

class BookmarkRepositoryImp(private val bookmarkDao: BookmarkDao) : BookmarkRepository {

    override fun observeBookmarks(type: BookmarkType?): Flow<List<Bookmark>> =
        (if (type == null) bookmarkDao.observeAll() else bookmarkDao.observe(type))
            .flowMap { rows -> rows.map { it.toDomain() } }

    override fun observeIsSaved(type: BookmarkType, refId: String): Flow<Boolean> =
        bookmarkDao.observeIsSaved(type, refId)

    override suspend fun toggle(bookmark: Bookmark): Boolean = bookmarkDao.toggle(bookmark.toEntity())

    override suspend fun delete(type: BookmarkType, refId: String) {
        bookmarkDao.delete(type, refId)
    }

    override suspend fun restore(bookmark: Bookmark) = bookmarkDao.save(bookmark.toEntity())
}
