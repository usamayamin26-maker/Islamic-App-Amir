package com.jhw.noorquran.domain.view_models

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.jhw.noorquran.data.local.CityCatalog
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.data.repository.AudioRepositoryImp
import com.jhw.noorquran.data.repository.BookmarkRepositoryImp
import com.jhw.noorquran.data.repository.GoalRepositoryImp
import com.jhw.noorquran.data.repository.PlaceRepositoryImp
import com.jhw.noorquran.data.repository.QuranRepositoryImp
import com.jhw.noorquran.domain.entities.AyahId
import com.jhw.noorquran.domain.entities.QuranScript
import com.jhw.noorquran.domain.entities.QuranTranslation
import com.jhw.noorquran.domain.repository.QuranDownloadRepository
import com.jhw.noorquran.domain.repository.QuranDownloadStatus
import com.jhw.noorquran.presentation.quran.ReaderItem
import com.jhw.noorquran.testutil.FakeApi
import com.jhw.noorquran.testutil.RoomTest
import com.jhw.noorquran.utils.SharedPref
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReaderViewModelTest : RoomTest() {

    private fun link(surah: Int, translation: String) = "/api/quran/surah/$surah?script=uthmani&translation=$translation"

    private val api = FakeApi(
        "/api/quran/surahs" to "surahs",
        link(1, "sahih_international") to "surah_1_sahih",
        link(112, "sahih_international") to "surah_112_sahih",
        link(112, "urdu") to "surah_112_urdu",
        link(36, "urdu") to "surah_36_uthmani",
    )
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val sharedPref = SharedPref(context)
    private val quran = QuranRepositoryImp(api.client, db.quranDao())
    private val goals = GoalRepositoryImp(db.goalDao())
    private val online = MutableStateFlow(true)
    private val today = LocalDate.of(2026, 12, 17)
    private var goalsReached = 0
    private val created = mutableListOf<ReaderViewModel>()

    private val downloads = object : QuranDownloadRepository {
        override fun observeStatus() = MutableStateFlow(QuranDownloadStatus.IDLE)
        override fun start(script: QuranScript, translations: List<QuranTranslation>) = Unit
        override fun cancel() = Unit
    }

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun stop() {
        created.forEach { it.viewModelScope.cancel() }
        Dispatchers.resetMain()
    }

    private fun reader(savedState: SavedStateHandle) = ReaderViewModel(
        savedState, quran, goals, BookmarkRepositoryImp(db.bookmarkDao()), downloads,
        PlaceRepositoryImp(context, sharedPref, CityCatalog(context)), AudioRepositoryImp(api.client, db.audioDao()), sharedPref, online, { today },
        onGoalReached = { goalsReached++ },
    ).also { created += it }

    private fun reader(surah: Int, ayah: Int = 1) = reader(SavedStateHandle(mapOf("surah" to surah, "ayah" to ayah)))

    private fun ReaderViewModel.await(condition: (ReaderUiState) -> Boolean): ReaderUiState =
        runBlocking { withTimeout(10_000) { state.first(condition) } }

    private fun ReaderUiState.items(isPageView: Boolean = false) = ReaderItem.list(content!!, isPageView)

    @Test
    fun `the bismillah above a surah is the API's own 1-1`() {
        val state = reader(112).await { it.content != null }
        val expected = runBlocking { db.quranDao().ayahs(1, "uthmani").first().text }
        assertEquals(expected, state.content!!.sections.single().bismillah)
        assertEquals(expected, (state.items().first() as ReaderItem.Header).bismillah)
        assertEquals(6, state.items().size) // header, four ayahs, footer
        assertEquals(1, state.items(isPageView = true).count { it is ReaderItem.Text })
        assertEquals(111 to 113, state.content.run { previous!!.number to next!!.number })
    }

    @Test
    fun `none above Al-Fatihah, whose first ayah it is`() {
        val state = reader(1).await { it.content != null }
        assertNull(state.content!!.sections.single().bismillah)
        assertTrue(state.items().first() is ReaderItem.Text)
        assertNull(state.content.previous)
    }

    @Test
    fun `a killed reader comes back to the ayah it was at`() {
        val savedState = SavedStateHandle(mapOf("surah" to 112, "ayah" to 1))
        val first = reader(savedState)
        first.await { it.content != null }
        first.onPlaceChanged(AyahId(112, 3))
        val again = reader(SavedStateHandle(savedState.keys().associateWith { savedState.get<Int>(it) }))
        assertEquals(AyahId(112, 3), again.place)
        runBlocking { withTimeout(5_000) { quran.observeLastRead().first { it?.ayah == 3 } } }
    }

    @Test
    fun `the next surah opens at its beginning`() {
        val reader = reader(1, 5)
        reader.await { it.content != null }
        reader.open(ReaderTarget(112))
        val state = reader.await { it.content?.target?.surah == 112 }
        assertEquals(AyahId(112, 1), reader.place)
        assertFalse(state.isLoading)
    }

    @Test
    fun `another translation keeps the text on screen, and without internet the Arabic stays`() {
        val reader = reader(112, 2)
        reader.await { it.content != null }
        sharedPref.translation = "urdu"
        sharedPref.secondTranslation = "sahih_international"
        reader.refreshSettings()
        val both = reader.await { it.content?.translations?.size == 2 }
        assertEquals(2, both.content!!.sections.single().ayahs.first().translations.size)
        assertEquals(AyahId(112, 2), reader.place)

        api.online = false
        online.value = false
        sharedPref.secondTranslation = "german"
        reader.refreshSettings()
        val offline = reader.await { it.isTranslationMissing }
        assertNull(offline.error)
        assertEquals(setOf("urdu"), offline.content!!.sections.single().ayahs.first().translations.keys)
    }

    @Test
    fun `a surah never opened has no text offline, and comes by itself with the internet`() {
        api.online = false
        online.value = false
        val reader = reader(112)
        assertEquals(ApiError.NO_INTERNET, reader.await { it.error != null }.error)
        api.online = true
        online.value = true
        assertNull(reader.await { it.content != null }.error)
    }

    @Test
    fun `without internet the title still names the surah`() {
        runBlocking { quran.getSurahs() }
        api.online = false
        online.value = false
        assertEquals(112, reader(112).await { it.error != null }.surah?.number)
    }

    @Test
    fun `reading the same ayahs twice counts them once`() {
        val reader = reader(112)
        reader.await { it.content != null }
        val ids = (1..4).map { AyahId(112, it) }
        reader.onAyahsRead(ids.take(3))
        reader.onAyahsRead(ids)
        val goal = runBlocking { withTimeout(5_000) { goals.observeGoal(today).first { it.read >= 4 } } }
        assertEquals(4, goal.read)
    }

    @Test
    fun `reaching the daily goal is told once`() {
        runBlocking { goals.setTarget(today, 2) }
        val reader = reader(112)
        reader.await { it.content != null }
        (1..4).forEach { read ->
            reader.onAyahsRead(listOf(AyahId(112, read)))
            runBlocking { withTimeout(5_000) { goals.observeGoal(today).first { it.read == read } } }
        }
        assertEquals(1, goalsReached)
    }
}
