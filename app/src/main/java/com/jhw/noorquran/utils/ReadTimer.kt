package com.jhw.noorquran.utils

import com.jhw.noorquran.domain.entities.AyahId

/** Tells which ayahs have stayed on screen for [limitMs] without a break. Once each, until they leave it. */
class ReadTimer(private val limitMs: Long = 2_000) {

    private val since = HashMap<AyahId, Long>()

    fun onVisible(ids: Set<AyahId>, nowMs: Long): List<AyahId> {
        since.keys.retainAll(ids)
        return ids.filter { id ->
            val start = since.getOrPut(id) { nowMs }
            val isRead = start != COUNTED && nowMs - start >= limitMs
            if (isRead) since[id] = COUNTED
            isRead
        }
    }

    /** The app went to the background: the seconds start again. */
    fun pause() = since.clear()

    private companion object {
        const val COUNTED = Long.MIN_VALUE
    }
}
