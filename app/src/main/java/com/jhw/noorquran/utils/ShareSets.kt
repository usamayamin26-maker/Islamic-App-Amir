package com.jhw.noorquran.utils

import java.io.File

/**
 * The share pictures in the cache, one folder per drawing. A set that was shared may still be read by another app,
 * so it stays [KEEP_SHARED_MS]; a set that was only looked at goes as soon as another look is chosen. Pure file work,
 * unit tested.
 */
object ShareSets {

    const val FOLDER = "share"
    const val KEEP_SHARED_MS = 24 * 60 * 60 * 1000L
    private const val SHARED_MARK = ".shared"

    fun root(cacheDir: File) = File(cacheDir, FOLDER)

    /** A new, empty folder for one drawing. */
    fun newSet(cacheDir: File, stamp: Long): File {
        var set = File(root(cacheDir), stamp.toString())
        var suffix = 1
        while (set.exists()) set = File(root(cacheDir), "$stamp-${suffix++}")
        set.mkdirs()
        return set
    }

    /** From now on [set] is kept for a day: another app may be reading it. */
    fun markShared(set: File, now: Long) {
        File(set, SHARED_MARK).apply {
            createNewFile()
            setLastModified(now)
        }
    }

    fun isShared(set: File) = File(set, SHARED_MARK).exists()

    /** A set nobody shared: of no use once another look is drawn. */
    fun dropIfUnshared(set: File) {
        if (!isShared(set)) set.deleteRecursively()
    }

    /**
     * When the screen opens: every set that was not shared, every set shared more than a day ago, and loose files
     * from older versions are deleted.
     */
    fun cleanUp(cacheDir: File, now: Long) {
        root(cacheDir).listFiles()?.forEach { entry ->
            val mark = File(entry, SHARED_MARK)
            val isKept = entry.isDirectory && mark.exists() && now - mark.lastModified() < KEEP_SHARED_MS
            if (!isKept) entry.deleteRecursively()
        }
    }

}
