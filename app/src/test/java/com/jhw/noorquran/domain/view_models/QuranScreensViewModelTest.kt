package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.SavedStateHandle
import android.content.Context
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.jhw.noorquran.data.repository.BookmarkRepositoryImp
import com.jhw.noorquran.data.repository.QuranRepositoryImp
import com.jhw.noorquran.data.repository.SearchRepositoryImp
import com.jhw.noorquran.domain.entities.Bookmark
import com.jhw.noorquran.domain.entities.BookmarkType
import com.jhw.noorquran.domain.entities.QuranTranslation
import com.jhw.noorquran.testutil.FakeApi
import com.jhw.noorquran.testutil.RoomTest
import com.jhw.noorquran.utils.SharedPref
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The Quran tab, Translations and Search. */
@OptIn(ExperimentalCoroutinesApi::class)
class QuranScreensViewModelTest : RoomTest() {

    private val api = FakeApi(
        "/api/quran/surahs" to "surahs",
        "/api/quran/search?q=mercy&translation=sahih_international&limit=50" to "qsearch",
        "/api/hadith/search?q=mercy&limit=50" to "hsearch",
    )
    private val sharedPref = SharedPref(ApplicationProvider.getApplicationContext<Context>())
    private val quran = QuranRepositoryImp(api.client, db.quranDao())
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setMain() = Dispatchers.setMain(dispatcher)

    @After
    fun resetMain() = Dispatchers.resetMain()

    /** Runs the main dispatcher, without skipping time, until the state fits. */
    private fun <T> StateFlow<T>.await(condition: (T) -> Boolean): T = runBlocking {
        withTimeout(10_000) {
            while (!condition(value)) {
                dispatcher.scheduler.runCurrent()
                kotlinx.coroutines.delay(5)
            }
            value
        }
    }

    @Test
    fun `the tab has 30 juz with their starts and a live list of saved ayahs`() {
        val bookmarks = BookmarkRepositoryImp(db.bookmarkDao())
        val viewModel = QuranViewModel(quran, bookmarks, MutableStateFlow(true))
        val state = viewModel.state.await { it.surahs.isNotEmpty() && it.saved != null }
        assertEquals(30, state.juzs.size)
        assertEquals(6236, state.juzs.sumOf { it.ayahs })
        assertEquals(Triple("Al-Fatihah", 1, 148), state.juzs[0].let { Triple(it.surah.nameEnglish, it.ayah, it.ayahs) })
        assertEquals(78 to 564, state.juzs[29].let { it.surah.number to it.ayahs })
        runBlocking { bookmarks.toggle(Bookmark(BookmarkType.AYAH, "2:255", "Al-Baqarah", "ا", "", 1)) }
        assertEquals("2:255", viewModel.state.await { it.saved!!.isNotEmpty() }.saved!!.single().refId)
        viewModel.filter("yasin")
        assertEquals(listOf(36), viewModel.state.value.surahs.map { it.number })
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `the first and the second translation are never the same`() {
        val viewModel = TranslationViewModel(sharedPref)
        assertEquals(QuranTranslation.SAHIH_INTERNATIONAL, viewModel.state.value.selected)
        assertEquals(12, viewModel.state.value.choices.size)
        viewModel.showSecond(true)
        assertNull(viewModel.state.value.selected)
        assertEquals(12, viewModel.state.value.choices.size) // none, and the other eleven
        viewModel.choose(QuranTranslation.URDU)
        viewModel.showSecond(false)
        viewModel.choose(QuranTranslation.URDU)
        assertEquals("urdu" to "sahih_international", sharedPref.translation to sharedPref.secondTranslation)
        viewModel.showSecond(true)
        viewModel.choose(null)
        assertNull(sharedPref.secondTranslation)
    }

    private fun search() =
        SearchViewModel(SavedStateHandle(), SearchRepositoryImp(api.client, db.recentSearchDao(), db.quranDao()), quran, sharedPref)

    private fun searches() = api.requests.filter { "search" in it }

    @Test
    fun `one request after the pause, not one for each letter`() {
        val viewModel = search()
        listOf("m", "me", "mer", "merc", "mercy").forEach {
            viewModel.onTyped(it)
            dispatcher.scheduler.advanceTimeBy(SearchViewModel.PAUSE_MS - 1)
        }
        assertEquals(emptyList<String>(), searches())
        dispatcher.scheduler.advanceTimeBy(2)
        val state = viewModel.state.await { it.quran.isNotEmpty() }
        assertEquals(3, state.count)
        assertEquals(1, searches().size)
        assertTrue("only looking is not remembered", state.recents.isEmpty())
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `the other tab searches the same words at once, and an emptied field shows the recent ones`() {
        val viewModel = search()
        viewModel.onTyped("mercy")
        viewModel.onSubmitted()
        viewModel.state.await { it.quran.isNotEmpty() }
        viewModel.showHadith(true)
        assertEquals(0, viewModel.state.await { it.hadiths.isNotEmpty() }.quran.size)
        viewModel.onTyped("")
        val state = viewModel.state.await { it.query.isEmpty() && it.recents.isNotEmpty() }
        assertEquals(listOf("mercy"), state.recents)
        assertEquals(0, state.count)
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `an English word is searched in an English translation, also with Urdu chosen`() {
        sharedPref.translation = "urdu"
        val viewModel = search()
        assertEquals(QuranTranslation.URDU, viewModel.state.value.translation)
        viewModel.onTyped("mercy")
        viewModel.onSubmitted()
        assertEquals(QuranTranslation.SAHIH_INTERNATIONAL, viewModel.state.await { it.quran.isNotEmpty() }.translation)
        viewModel.viewModelScope.cancel()
    }
}
