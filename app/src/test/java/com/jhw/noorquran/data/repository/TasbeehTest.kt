package com.jhw.noorquran.data.repository

import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.jhw.noorquran.data.local.CityCatalog
import com.jhw.noorquran.domain.entities.Dhikr
import com.jhw.noorquran.domain.entities.DhikrPreset
import com.jhw.noorquran.domain.entities.Dua
import com.jhw.noorquran.domain.entities.Place
import com.jhw.noorquran.domain.entities.TasbeehCount
import com.jhw.noorquran.domain.view_models.TasbeehUiState
import com.jhw.noorquran.domain.view_models.TasbeehViewModel
import com.jhw.noorquran.testutil.RoomTest
import com.jhw.noorquran.testutil.answer
import com.jhw.noorquran.utils.SharedPref
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TasbeehTest : RoomTest() {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val sharedPref = SharedPref(context)
    private val places = PlaceRepositoryImp(context, sharedPref, CityCatalog(context))
    private val repository = TasbeehRepositoryImp(db.tasbeehDao())
    private val created = mutableListOf<TasbeehViewModel>()
    private val today = LocalDate.of(2026, 12, 17)
    private var now = OffsetDateTime.parse("2026-12-17T16:06:00+05:00").toInstant()
    private val clock = object : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = fixed(now, zone)
        override fun instant(): Instant = now
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        places.savePlace(Place("Bahawalpur", null, "PK", 29.3956, 71.6836, "Asia/Karachi"))
    }

    @After
    fun tearDown() {
        runBlocking { created.forEach { it.viewModelScope.coroutineContext.job.cancelAndJoin() } }
        Dispatchers.resetMain()
    }

    private fun viewModel() = TasbeehViewModel(repository, places, sharedPref, clock).also { created += it }

    private fun TasbeehViewModel.awaitState(isRight: (TasbeehUiState) -> Boolean): TasbeehUiState =
        runBlocking { withTimeout(5_000) { state.first(isRight) } }

    private fun saved(day: LocalDate = today) = runBlocking { repository.getDay(day) }

    @Test
    fun `the texts are the API's duas, letter for letter`() {
        val duas = answer<List<Dua>>("duas_dhikr").associate { it.id to it.arabic }
        DhikrPreset.entries.forEach { assertEquals(it.name, duas[it.duaId], it.arabic) }
    }

    @Test
    fun `a round ends at the target and the next tap begins a new one`() {
        var count = TasbeehCount(today, "x", target = 3)
        repeat(3) { count = count.plusOne() }
        assertTrue(count.isRoundFull)
        assertEquals(listOf(3, 1, 3), listOf(count.count, count.rounds, count.inRound))
        count = count.plusOne()
        assertFalse(count.isRoundFull)
        assertEquals(listOf(4, 1, 1), listOf(count.count, count.rounds, count.inRound))
        // Another target keeps what was counted; a round that is too long for it begins again.
        assertEquals(listOf(4, 1, 1), count.withTarget(34).let { listOf(it.count, it.rounds, it.inRound) })
        assertEquals(0, count.plusOne().withTarget(2).inRound)
    }

    @Test
    fun `two hundred fast taps are two hundred, also for the next process`() {
        val viewModel = viewModel()
        viewModel.awaitState { it.count != null }
        val targets = (1..200).count { viewModel.onCounted() }
        assertEquals(6, targets)
        val count = saved().single()
        assertEquals(listOf(200, 6, 2), listOf(count.count, count.rounds, count.inRound))
        val again = viewModel().awaitState { it.count != null }
        assertEquals(count, again.count)
        assertEquals(200, again.week.last())
    }

    @Test
    fun `a tap before Room has answered is not lost`() {
        val viewModel = viewModel()
        repeat(5) { viewModel.onCounted() }
        assertEquals(5, viewModel.awaitState { (it.count?.count ?: 0) >= 5 }.count?.count)
    }

    @Test
    fun `after midnight the count begins at zero and yesterday stays`() {
        val viewModel = viewModel()
        viewModel.awaitState { it.count != null }
        repeat(40) { viewModel.onCounted() }
        now = OffsetDateTime.parse("2026-12-18T00:00:01+05:00").toInstant()
        viewModel.onCounted()
        val state = viewModel.awaitState { it.count?.day == today.plusDays(1) }
        assertEquals(1, state.count?.count)
        assertEquals(listOf(0, 0, 0, 0, 0, 40, 1), state.week)
        assertEquals(40, saved().single().count)
    }

    @Test
    fun `a reset is for today's dhikr only`() {
        val viewModel = viewModel()
        viewModel.awaitState { it.count != null }
        repeat(35) { viewModel.onCounted() }
        val second = viewModel.state.value.dhikrs[1]
        viewModel.onDhikrSelected(second)
        viewModel.awaitState { it.count?.dhikr == second.key }
        viewModel.onCounted()
        viewModel.onReset()
        assertEquals(listOf(0, 0, 0), viewModel.state.value.count?.let { listOf(it.count, it.rounds, it.inRound) })
        assertEquals(mapOf("subhanallah" to 35, "alhamdulillah" to 0), saved().associate { it.dhikr to it.count })
    }

    @Test
    fun `Allahu Akbar can be 33, and that stays`() {
        val viewModel = viewModel()
        val takbir = viewModel.awaitState { it.dhikrs.isNotEmpty() }.dhikrs.first { it.key == "allahuakbar" }
        assertEquals(34, takbir.target)
        viewModel.onDhikrSaved(takbir.key, "another text", 33)
        val changed = viewModel.awaitState { state -> state.dhikrs.any { it.key == takbir.key && it.target == 33 } }
        assertEquals(6, changed.dhikrs.size)
        assertEquals(DhikrPreset.ALLAHU_AKBAR.arabic, changed.dhikrs.first { it.key == takbir.key }.text)
    }

    @Test
    fun `an own dhikr is added, changed and deleted with its counts`() {
        val viewModel = viewModel()
        viewModel.awaitState { it.count != null }
        viewModel.onDhikrSaved(null, "  Ya Latif ", 129)
        val added = viewModel.awaitState { it.selected?.isOwn == true && it.count != null }
        assertEquals(Dhikr(added.selected!!.key, "Ya Latif", 129, isOwn = true), added.selected)
        viewModel.onCounted()
        viewModel.onDhikrSaved(added.selected.key, "Ya Karim", 7)
        assertEquals("Ya Karim", viewModel.awaitState { it.selected?.target == 7 }.selected?.text)
        assertEquals(7, viewModel.awaitState { it.count?.target == 7 }.count?.target)
        viewModel.onDhikrDeleted(added.selected.key)
        assertEquals("subhanallah", viewModel.awaitState { it.dhikrs.size == 6 && it.count != null }.selected?.key)
        assertEquals(emptyList<TasbeehCount>(), saved().filter { it.dhikr == added.selected.key })
    }
}
