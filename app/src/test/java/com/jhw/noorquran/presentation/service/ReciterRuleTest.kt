package com.jhw.noorquran.presentation.service

import androidx.core.net.toUri
import androidx.media3.datasource.DataSpec
import com.jhw.noorquran.data.local.entities.AudioLinkEntity
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.data.repository.AudioDownloadRepositoryImp
import com.jhw.noorquran.data.repository.AudioRepositoryImp
import com.jhw.noorquran.data.repository.QuranRepositoryImp
import com.jhw.noorquran.domain.entities.ReciterList
import com.jhw.noorquran.domain.entities.Track
import com.jhw.noorquran.testutil.FakeApi
import com.jhw.noorquran.testutil.RoomTest
import com.jhw.noorquran.testutil.answer
import com.jhw.noorquran.utils.PlayQueue
import com.jhw.noorquran.utils.SharedPref
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** What is shown and what is heard is the same reciter, or there is an error. */
class ReciterRuleTest : RoomTest() {

    private fun ayahs(surah: Int, reciter: Int) =
        "/api/quran/surah/$surah?script=uthmani&translation=sahih_international&reciter=$reciter"

    private val api = FakeApi(
        "/api/quran/surahs" to "surahs",
        "/api/quran/reciters" to "reciters",
        "/api/quran/audio/1/1" to "audio_1_1",
        "/api/quran/audio/1" to "audio_1",
        "/api/quran/audio/2" to "audio_2",
        "/api/quran/audio/112" to "audio_112",
        ayahs(112, 3) to "surah_112_r3",
        ayahs(112, 4) to "surah_112_r3", // the API answering with another reciter
        ayahs(112, 12) to "surah_112_r12",
    )
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val sharedPref = SharedPref(context)
    private val audio = AudioRepositoryImp(api.client, db.audioDao())
    private val links = TrackLinks(
        audio, AudioDownloadRepositoryImp(File(context.filesDir, "audio"), api.client, audio, db.downloadDao(), sharedPref, { }),
    )
    private val items = TrackItems(context, QuranRepositoryImp(api.client, db.quranDao()), audio, sharedPref)

    private fun resolve(track: Track) = links.resolveDataSpec(DataSpec(TrackLinks.uri(track))).uri.toString()

    @Test
    fun `13 reciters have 13 different links, for surah 1, 2 and 112`() {
        for (surah in listOf(1, 2, 112)) {
            val sent = answer<ReciterList>("audio_$surah").reciters.associate { it.id to it.fullSurahAudio }
            val heard = (1..13).associateWith { resolve(Track(it, surah)) }
            assertEquals(sent, heard)
            assertEquals(13, heard.values.toSet().size)
        }
    }

    @Test
    fun `after a change of reciter in the middle the next item has the new one's link`() = runTest {
        val before = items.surah(reciterId = 3, surah = 1).data!!
        val playing = before.items.map { Track.of(it.mediaId)!! }
        val after = items.queue(PlayQueue.withReciter(playing, 4), before.index).data!!
        val now = after.items[after.index]
        val next = after.items[after.index + 1]
        val sent = answer<ReciterList>("audio_2").reciters.find { it.id == 4 }!!
        assertEquals(sent.fullSurahAudio, links.resolveDataSpec(DataSpec(next.localConfiguration!!.uri)).uri.toString())
        // Name, id, uri and cache key all say the same.
        listOf(now, next).forEach {
            assertEquals(sent.name, it.mediaMetadata.artist.toString())
            assertEquals(4, Track.of(it.mediaId)!!.reciterId)
            assertEquals(4, TrackLinks.trackOf(it.localConfiguration!!.uri)!!.reciterId)
            assertTrue(it.localConfiguration!!.customCacheKey!!.startsWith("4:"))
        }
        assertEquals(114, after.items.map { it.localConfiguration!!.customCacheKey }.toSet().size)
    }

    @Test
    fun `a failed link never becomes another reciter's`() = runTest {
        // Somebody else's ayahs are on the phone; they are no help.
        db.audioDao().saveLinks((1..4).map { AudioLinkEntity(112, it, 3, "https://example.org/3/$it.mp3") })
        for (reciter in listOf(4, 12)) {
            val error = assertThrows(TrackLinks.LinkException::class.java) { resolve(Track(reciter, 112, 1)) }
            assertEquals(ApiError.NOT_FOUND, error.code)
        }
        assertEquals(ApiError.NOT_FOUND, links.find(Track(99, 112)).message)
        api.online = false
        assertEquals(ApiError.NO_INTERNET, links.find(Track(5, 2)).message)
    }

    @Test
    fun `an ayah is its own link, the bismillah is the same reciter's 1 to 1`() = runTest {
        db.audioDao().saveLinks(
            listOf(3, 5).flatMap { r -> (1..7).map { AudioLinkEntity(1, it, r, "https://example.org/$r/001$it.mp3") } }
        )
        assertEquals("https://example.org/5/0011.mp3", resolve(Track(5, 112, 0)))
        assertEquals("https://example.org/3/0011.mp3", resolve(Track(3, 2, 0)))
        assertTrue("Abdul_Basit_Murattal" in resolve(Track(3, 112, 4)))
        // Its sound is kept once, whatever surah it stands in front of.
        assertEquals(Track(5, 112, 0).source, Track(5, 2, 0).source)
        assertNull(Track(5, 112, 0).ayahId)
    }

    @Test
    fun `anything but a track of ours is left alone`() {
        val spec = DataSpec("https://example.org/a.mp3".toUri())
        assertEquals(spec, links.resolveDataSpec(spec))
        assertNull(Track.of("x:1"))
        assertEquals(Track(5, 112, 0), Track.of(Track(5, 112, 0).key))
    }
}
