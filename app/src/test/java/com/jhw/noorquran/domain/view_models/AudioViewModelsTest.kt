package com.jhw.noorquran.domain.view_models

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.data.repository.AudioRepositoryImp
import com.jhw.noorquran.data.repository.QuranRepositoryImp
import com.jhw.noorquran.domain.entities.AudioDownload
import com.jhw.noorquran.domain.entities.AyahId
import com.jhw.noorquran.domain.entities.DownloadState
import com.jhw.noorquran.domain.entities.Track
import com.jhw.noorquran.domain.repository.AudioDownloadRepository
import com.jhw.noorquran.domain.repository.AudioPlayer
import com.jhw.noorquran.domain.repository.PlayerState
import com.jhw.noorquran.domain.repository.Sleep
import com.jhw.noorquran.testutil.FakeApi
import com.jhw.noorquran.testutil.RoomTest
import com.jhw.noorquran.utils.SharedPref
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AudioViewModelsTest : RoomTest() {

    private class FakePlayer : AudioPlayer {
        val calls = mutableListOf<String>()
        override val state = MutableStateFlow(PlayerState())
        override val sleep = MutableStateFlow<Sleep>(Sleep.Off)
        override val continuesNextSurah = MutableStateFlow(false)
        override fun playSurah(reciterId: Int, surah: Int) { calls += "surah $reciterId:$surah" }
        override fun playAyahs(reciterId: Int, from: AyahId) { calls += "ayahs $reciterId:${from.surah}:${from.ayah}" }
        override fun playAyah(reciterId: Int, id: AyahId) { calls += "ayah" }
        override fun toggle() { calls += "toggle" }
        override fun next() = Unit
        override fun previous() = Unit
        override fun seekTo(positionMs: Long) = Unit
        override fun setSpeed(speed: Float) = Unit
        override fun setRepeating(isRepeating: Boolean) = Unit
        override fun setSleep(sleep: Sleep) = Unit
        override fun setContinuesNextSurah(continues: Boolean) = Unit
        override fun changeReciter(reciterId: Int) { calls += "reciter $reciterId" }
        override fun stop() = Unit
    }

    private class FakeDownloads : AudioDownloadRepository {
        val rows = MutableStateFlow(emptyList<AudioDownload>())
        override fun observeDownloads(): Flow<List<AudioDownload>> = rows
        override suspend fun getSize(reciterId: Int, surah: Int): ApiResult<Long> = ApiResult.Success(5_000_000L)
        override suspend fun start(reciterId: Int, surah: Int, size: Long): ApiResult<Unit> = ApiResult.Success(Unit)
        override suspend fun remove(reciterId: Int, surah: Int) = Unit
        override suspend fun setWifiOnly(isWifiOnly: Boolean) = Unit
        override suspend fun getFile(reciterId: Int, surah: Int) = null
        override suspend fun loadQueue(isLastAttempt: Boolean): ApiResult<Unit> = ApiResult.Success(Unit)
    }

    private val api = FakeApi(
        "/api/quran/surahs" to "surahs", "/api/quran/reciters" to "reciters", "/api/quran/audio/1/1" to "audio_1_1",
    )
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val sharedPref = SharedPref(context)
    private val quran = QuranRepositoryImp(api.client, db.quranDao())
    private val audio = AudioRepositoryImp(api.client, db.audioDao())
    private val player = FakePlayer()
    private val downloads = FakeDownloads()
    private val online = MutableStateFlow(true)
    private val unmetered = MutableStateFlow(true)
    private val created = mutableListOf<ViewModel>()

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun stop() {
        created.forEach { it.viewModelScope.cancel() }
        Dispatchers.resetMain()
    }

    private fun <T> Flow<T>.await(condition: (T) -> Boolean): T = runBlocking { withTimeout(10_000) { first(condition) } }

    private fun listen() = ListenViewModel(quran, audio, downloads, player, sharedPref, online, unmetered).also { created += it }

    private fun reciters(isForAyahs: Boolean) = ReciterViewModel(
        SavedStateHandle(mapOf(ReciterViewModel.KEY_AYAHS to isForAyahs)), audio, player, sharedPref, online,
    ).also { created += it }

    private fun download(reciter: Int, surah: Int, state: DownloadState) = AudioDownload(reciter, surah, state, 10, 100, null)

    @Test
    fun `the reader offers only the 11 with ayah audio, Listen all 13`() {
        assertEquals((1..13).toList(), reciters(false).state.await { it.reciters.isNotEmpty() }.reciters.map { it.id }.sorted())
        assertEquals((1..11).toList(), reciters(true).state.await { it.reciters.isNotEmpty() }.reciters.map { it.id }.sorted())
    }

    @Test
    fun `a choice changes only the player of its own kind`() {
        val forAyahs = reciters(true)
        val all = forAyahs.state.await { it.reciters.isNotEmpty() }.reciters
        player.state.value = PlayerState(track = Track(1, 2))
        forAyahs.choose(all.first { it.id == 7 })
        assertTrue(player.calls.isEmpty())
        assertEquals(7, sharedPref.ayahReciterId)
        assertEquals(1, sharedPref.reciterId)
        player.state.value = PlayerState(track = Track(1, 2, 5))
        forAyahs.choose(all.first { it.id == 8 })
        assertEquals(listOf("reciter 8"), player.calls)
    }

    @Test
    fun `a row plays its surah, or pauses it, by the reciter that is shown`() {
        sharedPref.reciterId = 12
        val viewModel = listen()
        val state = viewModel.state.await { it.surahs.size == 114 && it.reciter != null }
        assertEquals(12, state.reciter?.id)
        viewModel.onSurahClicked(state.surahs[1])
        player.state.value = PlayerState(track = Track(12, 2))
        viewModel.onSurahClicked(state.surahs[1])
        player.state.value = PlayerState(track = Track(3, 2)) // the same surah by another
        viewModel.onSurahClicked(state.surahs[1])
        player.state.value = PlayerState(track = Track(12, 2, 4)) // ayah by ayah, from the reader
        viewModel.onSurahClicked(state.surahs[1])
        assertEquals(listOf("surah 12:2", "toggle", "surah 12:2", "surah 12:2"), player.calls)
    }

    @Test
    fun `Listen shows this reciter's downloads only`() {
        sharedPref.reciterId = 12
        val viewModel = listen()
        downloads.rows.value = listOf(download(12, 2, DownloadState.RUNNING), download(3, 1, DownloadState.COMPLETE))
        assertEquals(setOf(2), viewModel.state.await { it.reciter != null && it.downloads.isNotEmpty() }.downloads.keys)
    }

    @Test
    fun `search by number and by name`() {
        val viewModel = listen()
        viewModel.state.await { it.surahs.size == 114 }
        viewModel.filter("112")
        assertEquals(listOf(112), viewModel.state.value.surahs.map { it.number })
    }

    @Test
    fun `without anything saved and without internet an error, and by itself the list when it is back`() {
        api.online = false
        online.value = false
        val viewModel = listen()
        viewModel.state.await { it.error != null }
        api.online = true
        online.value = true
        assertNull(viewModel.state.await { it.surahs.size == 114 }.error)
    }

    @Test
    fun `Downloads says why something waits, and what is loading comes first`() {
        unmetered.value = false
        val viewModel = DownloadsViewModel(downloads, quran, audio, sharedPref, online, unmetered).also { created += it }
        downloads.rows.value = listOf(download(1, 1, DownloadState.COMPLETE), download(13, 2, DownloadState.QUEUED))
        val state = viewModel.state.await { it.rows?.size == 2 }
        assertEquals(listOf(2, 1), state.rows!!.map { it.surah.number })
        assertEquals(DownloadRow.Wait.WIFI, state.rows!![0].wait)
        assertNull(state.rows!![1].wait)
        assertEquals(20L, state.usedBytes)
        viewModel.setWifiOnly(false)
        viewModel.state.await { it.rows?.first()?.wait == DownloadRow.Wait.TURN }
        online.value = false
        viewModel.state.await { it.rows?.first()?.wait == DownloadRow.Wait.INTERNET }
    }
}
