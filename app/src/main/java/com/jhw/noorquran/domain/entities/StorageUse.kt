package com.jhw.noorquran.domain.entities

/** Bytes on the phone. [audio] is the downloads and what was kept from streaming. */
data class StorageUse(val audio: Long, val quran: Long, val otherTexts: Long)
