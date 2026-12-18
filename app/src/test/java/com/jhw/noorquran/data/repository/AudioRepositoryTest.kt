package com.jhw.noorquran.data.repository

import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.domain.entities.ReciterList
import com.jhw.noorquran.testutil.FakeApi
import com.jhw.noorquran.testutil.RoomTest
import com.jhw.noorquran.testutil.answer
import com.jhw.noorquran.testutil.fixture
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioRepositoryTest : RoomTest() {

    private fun ayahs(reciter: Int) =
        "/api/quran/surah/112?script=uthmani&translation=sahih_international&reciter=$reciter"

    private val api = FakeApi(
        "/api/quran/reciters" to "reciters",
        "/api/quran/audio/1/1" to "audio_1_1",
        "/api/quran/audio/112" to "audio_112",
        ayahs(3) to "surah_112_r3",
        ayahs(12) to "surah_112_r12",
        ayahs(4) to "surah_112_r3", // the API answering with another reciter
    )
    private val repository = AudioRepositoryImp(api.client, db.audioDao())

    @Test
    fun `13 reciters, 13 different links, every one the API's own`() = runTest {
        repository.getSurahLinks(112)
        val links = repository.getSurahLinks(112).data!! // from Room
        val sent = answer<ReciterList>("audio_112").reciters.associate { it.id to it.fullSurahAudio }
        assertEquals((1..13).toList(), links.map { it.reciterId })
        assertEquals(13, links.map { it.url }.toSet().size)
        links.forEach {
            assertEquals(sent[it.reciterId], it.url)
            assertTrue(it.url in fixture("audio_112"))
            assertEquals(null, it.ayah)
        }
        assertEquals(1, api.requests.size)
    }

    @Test
    fun `Abdul Basit is not his Mujawwad`() = runTest {
        val murattal = repository.getSurahLink(112, 3).data!!.url
        val mujawwad = repository.getSurahLink(112, 4).data!!.url
        assertNotEquals(murattal, mujawwad)
        assertTrue("murattal" in murattal && "mujawwad" in mujawwad)
    }

    @Test
    fun `an unknown reciter has no link, not somebody else's`() = runTest {
        assertEquals(ApiError.NOT_FOUND, repository.getSurahLink(112, 99).message)
    }

    @Test
    fun `the reader offers 11 reciters`() = runTest {
        assertEquals(13, repository.getReciters().data?.size)
        assertEquals((1..11).toList(), repository.getAyahReciters().data?.map { it.id })
        assertEquals(2, api.requests.size)
    }

    @Test
    fun `ayah links per reciter, saved apart from the text`() = runTest {
        val links = repository.getAyahLinks(112, 3).data!!
        assertEquals(listOf(1, 2, 3, 4), links.map { it.ayah })
        assertTrue(links.all { "Abdul_Basit_Murattal" in it.url })
        assertTrue(db.quranDao().ayahs(112, "uthmani").isEmpty())
        api.online = false
        assertEquals(links, repository.getAyahLinks(112, 3).data)
        assertEquals(ApiError.NO_INTERNET, repository.getAyahLinks(112, 4).message)
    }

    @Test
    fun `reciter 12 has no ayah links, and another voice in the answer is refused`() = runTest {
        assertEquals(ApiError.NOT_FOUND, repository.getAyahLinks(112, 12).message)
        assertEquals(ApiError.NOT_FOUND, repository.getAyahLinks(112, 4).message)
        assertTrue(db.audioDao().ayahLinks(112, 4).isEmpty())
    }
}
