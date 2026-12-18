package com.jhw.noorquran.domain.repository

import com.jhw.noorquran.domain.entities.Bookmark
import com.jhw.noorquran.domain.entities.BookmarkType
import kotlinx.coroutines.flow.Flow

interface BookmarkRepository {
    /** The newest first; every type when [type] is null. */
    fun observeBookmarks(type: BookmarkType? = null): Flow<List<Bookmark>>
    fun observeIsSaved(type: BookmarkType, refId: String): Flow<Boolean>

    /** Saves or removes it, and answers whether it is saved now. */
    suspend fun toggle(bookmark: Bookmark): Boolean
    suspend fun delete(type: BookmarkType, refId: String)

    /** Back as it was, at its own place in time: "Undo" after a removal. */
    suspend fun restore(bookmark: Bookmark)
}
