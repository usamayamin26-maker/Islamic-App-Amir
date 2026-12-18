package com.jhw.noorquran.data.repository

import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.data.remote.NetworkClient
import com.jhw.noorquran.domain.entities.QuranScript
import com.jhw.noorquran.domain.entities.QuranTranslation
import com.jhw.noorquran.testutil.RoomTest
import com.jhw.noorquran.testutil.fixture
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The download behind SurahDownloadWorker, with a server that makes up 114 surahs of three ayahs. */
class WholeQuranTest : RoomTest() {

    private val running = AtomicInteger()
    private val most = AtomicInteger()
    private val asked = java.util.Collections.synchronizedList(mutableListOf<Int>())
    private var stopsAfter = Int.MAX_VALUE

    private val engine = MockEngine { request ->
        val link = request.url.toString()
        if ("/surahs" in link) return@MockEngine respond(fixture("surahs"))
        val surah = link.substringAfter("/surah/").substringBefore('?').toInt()
        if (asked.size >= stopsAfter) throw IOException("offline")
        asked += surah
        most.accumulateAndGet(running.incrementAndGet(), ::maxOf)
        delay(5)
        running.decrementAndGet()
        val translation = link.substringAfter("translation=")
        val verses = (1..3).joinToString(",") {
            """{"verse_key":"$surah:$it","ayah":$it,"arabic":"ا","translation":"t","translation_source":"$translation"}"""
        }
        respond(
            """{"success":true,"data":{"surah":{"number":$surah,"name_arabic":"ا","name_english":"S"},""" +
                """"total_verses":3,"verses":[$verses]}}"""
        )
    }
    private val repository =
        QuranRepositoryImp(NetworkClient(isOnline = { asked.size < stopsAfter }, engine = engine), db.quranDao())
    private val two = listOf(QuranTranslation.URDU, QuranTranslation.SAHIH_INTERNATIONAL)

    private suspend fun saved() = repository.observeSavedSurahs(QuranScript.UTHMANI, two).first()

    @Test
    fun `it stops without internet, goes on where it stopped, and never asks for more than two at once`() = runBlocking {
        val total = repository.getSurahs().data!!.size
        stopsAfter = 41
        assertEquals(ApiError.NO_INTERNET, repository.saveWholeQuran(QuranScript.UTHMANI, two).message)
        val first = saved()
        assertTrue("saved ${first.size}", first.size in 15..20)
        stopsAfter = Int.MAX_VALUE
        asked.clear()
        assertNotNull(repository.saveWholeQuran(QuranScript.UTHMANI, two).data)
        assertEquals(total, saved().size)
        assertTrue("what was saved is not asked for again", asked.none { it in first })
        assertEquals(2, most.get())
        asked.clear()
        assertNotNull(repository.saveWholeQuran(QuranScript.UTHMANI, two).data)
        assertTrue(asked.isEmpty())
    }
}
