package com.jhw.noorquran.data.repository

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.jhw.noorquran.data.local.CityCatalog
import com.jhw.noorquran.data.local.entities.DownloadEntity
import com.jhw.noorquran.domain.entities.DownloadState
import com.jhw.noorquran.data.local.entities.RecentSearchEntity
import com.jhw.noorquran.domain.entities.AyahId
import com.jhw.noorquran.domain.entities.Bookmark
import com.jhw.noorquran.domain.entities.BookmarkType
import com.jhw.noorquran.testutil.FakeApi
import com.jhw.noorquran.testutil.RoomTest
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What lives on the phone only: bookmarks, goals, tasbeeh, recent searches, downloads, cities. */
class UserRepositoriesTest : RoomTest() {

    private val today = LocalDate.of(2026, 12, 17)

    private fun ayahs(count: Int) = (1..count).map { AyahId(2, it) }

    @Test
    fun `a bookmark is toggled, and types do not mix`() = runTest {
        val repository = BookmarkRepositoryImp(db.bookmarkDao())
        val ayah = Bookmark(BookmarkType.AYAH, "2:255", "Al-Baqarah 255", "ٱللَّهُ", "Allah", 1)
        val dua = Bookmark(BookmarkType.DUA, "5", "Dua", "ا", "b", 2)
        assertTrue(repository.toggle(ayah))
        assertTrue(repository.toggle(dua))
        assertEquals(listOf(dua, ayah), repository.observeBookmarks().first())
        assertEquals(listOf(ayah), repository.observeBookmarks(BookmarkType.AYAH).first())
        assertFalse(repository.observeIsSaved(BookmarkType.DUA, "2:255").first())
        assertFalse(repository.toggle(ayah))
        assertFalse(repository.observeIsSaved(BookmarkType.AYAH, "2:255").first())
    }

    @Test
    fun `a goal carries its target over and starts each day at zero`() = runTest {
        val repository = GoalRepositoryImp(db.goalDao())
        assertEquals(20 to 0, repository.observeGoal(today).first().let { it.target to it.read })
        repository.setTarget(today, 10)
        repository.addRead(today, ayahs(4))
        repository.addRead(today, ayahs(5)) // four of them again
        repository.addRead(today, ayahs(5))
        assertEquals(10 to 5, repository.observeGoal(today).first().let { it.target to it.read })
        assertEquals(10 to 0, repository.observeGoal(today.plusDays(1)).first().let { it.target to it.read })
    }

    @Test
    fun `adding ayahs says once when the day's goal is reached`() = runTest {
        val repository = GoalRepositoryImp(db.goalDao())
        repository.setTarget(today, 5)
        assertFalse(repository.addRead(today, ayahs(4)))
        assertTrue(repository.addRead(today, ayahs(6)))
        assertFalse(repository.addRead(today, ayahs(6)))
        assertFalse(repository.addRead(today, ayahs(9)))
    }

    @Test
    fun `recent searches are kept once each, the newest twenty`() = runTest {
        val repository = SearchRepositoryImp(FakeApi().client, db.recentSearchDao(), db.quranDao())
        val dao = db.recentSearchDao()
        (1..25).forEach { dao.add(RecentSearchEntity("q$it", it.toLong()), 20) }
        assertEquals((25 downTo 6).map { "q$it" }, repository.observeRecent().first())
        repository.addRecent(" q10 ")
        repository.addRecent("  ")
        assertEquals("q10", repository.observeRecent().first().first())
        assertEquals(20, repository.observeRecent().first().size)
        repository.deleteRecent("q10")
        assertEquals(19, repository.observeRecent().first().size)
        repository.clearRecent()
        assertTrue(repository.observeRecent().first().isEmpty())
    }

    @Test
    fun `a download row is per reciter and surah`() = runTest {
        val dao = db.downloadDao()
        val row = DownloadEntity(3, 112, DownloadState.COMPLETE, 10, 10, 1)
        dao.save(row)
        assertEquals(row, dao.find(3, 112))
        assertNull(dao.find(4, 112))
        assertEquals(1, dao.observeAll().first().size)
        dao.delete(3, 112)
        assertNull(dao.find(3, 112))
    }

    @Test
    fun `cities are well formed, Pakistan first, and found in English and Urdu`() = runTest {
        val repository = CityRepositoryImp(CityCatalog(ApplicationProvider.getApplicationContext<Application>()))
        val all = repository.getCities().data!!
        assertTrue(all.size >= 60)
        assertEquals("PK", all.first().country)
        assertEquals(all.size, all.map { it.name to it.country }.toSet().size)
        all.forEach {
            ZoneId.of(it.timezone)
            assertTrue(it.name, it.latitude in -60.0..70.0 && it.longitude in -180.0..180.0 && it.nameUrdu.isNotBlank())
        }
        assertEquals("Asia/Karachi", repository.getCities("bahawal").data!!.single().timezone)
        assertEquals("Lahore", repository.getCities("لاہور").data!!.single().name)
        assertTrue(repository.getCities("nowhere").data!!.isEmpty())
    }
}
