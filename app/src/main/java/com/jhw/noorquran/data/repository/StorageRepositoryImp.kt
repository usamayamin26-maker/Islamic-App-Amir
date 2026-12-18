package com.jhw.noorquran.data.repository

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.Cache
import com.jhw.noorquran.data.local.dao.StorageDao
import com.jhw.noorquran.domain.entities.StorageUse
import com.jhw.noorquran.domain.repository.StorageRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(UnstableApi::class)
class StorageRepositoryImp(
    private val audioFolder: File,
    private val streamCache: Cache,
    private val storageDao: StorageDao,
) : StorageRepository {

    override suspend fun getUse(): StorageUse {
        val audio = withContext(Dispatchers.IO) {
            audioFolder.walkTopDown().filter { it.isFile }.sumOf { it.length() } + streamCache.cacheSpace
        }
        return StorageUse(audio, storageDao.quranBytes(), storageDao.otherTextBytes())
    }

    override suspend fun clearTexts() = storageDao.clearTexts()
}
