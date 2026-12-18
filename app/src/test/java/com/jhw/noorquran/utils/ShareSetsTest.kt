package com.jhw.noorquran.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** N7 deleted a set as soon as another look was chosen, while another app could still be reading it. */
class ShareSetsTest {

    @get:Rule
    val temporary = TemporaryFolder()

    private val now = 1_800_000_000_000L
    private val hour = 60 * 60 * 1000L

    private fun picture(set: File) = File(set, "noor-quran-1-1.jpg").apply { writeText("x") }

    @Test
    fun `every drawing has its own folder`() {
        val cache = temporary.root
        val first = ShareSets.newSet(cache, now)
        val second = ShareSets.newSet(cache, now)
        assertTrue(first.isDirectory && second.isDirectory)
        assertFalse(first == second)
        assertEquals(File(cache, ShareSets.FOLDER), first.parentFile)
    }

    @Test
    fun `a set nobody shared goes when another look is drawn, a shared one stays`() {
        val cache = temporary.root
        val looked = ShareSets.newSet(cache, now).also(::picture)
        val shared = ShareSets.newSet(cache, now + 1).also(::picture)
        ShareSets.markShared(shared, now)
        ShareSets.dropIfUnshared(looked)
        ShareSets.dropIfUnshared(shared)
        assertFalse(looked.exists())
        assertTrue(File(shared, "noor-quran-1-1.jpg").exists())
    }

    @Test
    fun `when the screen opens, shared sets younger than a day stay and everything else goes`() {
        val cache = temporary.root
        val recent = ShareSets.newSet(cache, now).also(::picture).also { ShareSets.markShared(it, now - 23 * hour) }
        val old = ShareSets.newSet(cache, now + 1).also(::picture).also { ShareSets.markShared(it, now - 25 * hour) }
        val unshared = ShareSets.newSet(cache, now + 2).also(::picture)
        val loose = File(ShareSets.root(cache), "noor-quran-5-1.jpg").apply { writeText("x") }
        ShareSets.cleanUp(cache, now)
        assertTrue(recent.exists())
        assertFalse(old.exists())
        assertFalse(unshared.exists())
        assertFalse(loose.exists())
    }

    @Test
    fun `a missing share folder is no problem`() {
        ShareSets.cleanUp(File(temporary.root, "nothing"), now)
    }
}
