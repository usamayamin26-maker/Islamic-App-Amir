package com.jhw.noorquran.data.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.data.remote.NetworkClient
import com.jhw.noorquran.domain.entities.DownloadState
import com.jhw.noorquran.testutil.RoomTest
import com.jhw.noorquran.testutil.fixture
import com.jhw.noorquran.utils.SharedPref
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteReadChannel
import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioDownloadRepositoryTest : RoomTest() {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val root = File(context.filesDir, "audio")
    private var sound = ByteArray(300_000) { (it * 31).toByte() }
    private var version = "Mon, 01 Jan 2024 00:00:00 GMT"
    private var online = true

    /** The server sends this many bytes and hangs up. */
    private var cutAfter: Int? = null
    private var hasRanges = true
    private val ranges = mutableListOf<String?>()
    private var free = 10_000_000_000L
    private val scheduled = mutableListOf<Boolean>()

    private val engine = MockEngine { request ->
        if (!online) throw IOException("offline")
        if (request.url.host == "ummahapi.com") return@MockEngine respond(fixture("audio_112"))
        val range = request.headers[HttpHeaders.Range]
        ranges += range
        val isSame = request.headers[HttpHeaders.IfRange].let { it == null || it == version }
        val (from, to) = if (range == null || !hasRanges || !isSame) 0 to sound.size - 1 else {
            range.removePrefix("bytes=").split('-').let { (a, b) -> a.toInt() to (b.toIntOrNull() ?: (sound.size - 1)) }
        }
        val isPart = range != null && hasRanges && isSame
        val body = sound.copyOfRange(from, to + 1)
        respond(
            content = ByteReadChannel(body.copyOf(minOf(body.size, cutAfter ?: body.size))),
            status = if (isPart) HttpStatusCode.PartialContent else HttpStatusCode.OK,
            headers = headersOf(
                HttpHeaders.LastModified to listOf(version),
                if (isPart) HttpHeaders.ContentRange to listOf("bytes $from-$to/${sound.size}")
                else HttpHeaders.ContentLength to listOf(sound.size.toString()),
            ),
        )
    }
    private val client = NetworkClient(isOnline = { online }, engine = engine)
    private val repository = AudioDownloadRepositoryImp(
        root, client, AudioRepositoryImp(client, db.audioDao()), db.downloadDao(), SharedPref(context),
        schedule = { scheduled += it }, freeSpace = { free },
    )

    @After
    fun tidy() {
        root.deleteRecursively()
    }

    private fun row() = runBlocking { repository.observeDownloads().first().single() }

    @Test
    fun `the size first, then the whole file under its own name`() = runBlocking {
        assertEquals(300_000L, repository.getSize(7, 112).data)
        assertNotNull(repository.start(7, 112, 300_000).data)
        assertEquals(DownloadState.QUEUED, row().state)
        assertNull(repository.getFile(7, 112))
        assertNull(repository.loadQueue(false).message)
        assertEquals(DownloadState.COMPLETE, row().state)
        val file = repository.getFile(7, 112)!!
        assertEquals(File(root, "7/112.mp3"), file)
        assertArrayEquals(sound, file.readBytes())
        assertNull(repository.getFile(8, 112)) // not another reciter's
    }

    @Test
    fun `cut in the middle it goes on from there`() = runBlocking {
        repository.start(7, 112, 300_000)
        cutAfter = 100_000
        assertEquals(ApiError.SERVER_UNREACHABLE, repository.loadQueue(false).message)
        assertEquals(DownloadState.QUEUED, row().state)
        assertEquals(100_000L, row().downloadedBytes)
        assertFalse(File(root, "7/112.mp3").exists())
        cutAfter = null
        repository.loadQueue(false)
        assertEquals(listOf(null, "bytes=100000-"), ranges)
        assertArrayEquals(sound, repository.getFile(7, 112)!!.readBytes())
    }

    @Test
    fun `another file on the server, or one without ranges, starts from the beginning`() = runBlocking {
        for (change in listOf({ version = "Tue, 02 Jan 2024 00:00:00 GMT"; sound = sound.reversedArray() }, { hasRanges = false })) {
            repository.remove(7, 112)
            repository.start(7, 112, 300_000)
            cutAfter = 100_000
            repository.loadQueue(false)
            change()
            cutAfter = null
            repository.loadQueue(false)
            assertArrayEquals(sound, repository.getFile(7, 112)!!.readBytes())
        }
    }

    @Test
    fun `offline it waits, after the last attempt it has failed`() = runBlocking {
        repository.start(7, 112, 300_000)
        repository.getSize(7, 112) // the link is known
        online = false
        assertEquals(ApiError.NO_INTERNET, repository.loadQueue(true).message)
        assertEquals(DownloadState.QUEUED, row().state)
        online = true
        cutAfter = 10
        repository.loadQueue(isLastAttempt = true)
        assertEquals(DownloadState.FAILED, row().state)
        assertEquals(ApiError.SERVER_UNREACHABLE, row().error)
    }

    @Test
    fun `a full phone is told at once`() = runBlocking {
        free = 1_000_000
        assertEquals(ApiError.NO_SPACE, repository.start(7, 112, 300_000).message)
        assertTrue(repository.observeDownloads().first().isEmpty())
        free = 10_000_000_000
        repository.start(7, 112, 300_000)
        free = 1_000_000 // filled while it waited
        repository.loadQueue(false)
        assertEquals(ApiError.NO_SPACE, row().error)
    }

    @Test
    fun `a row whose file is gone counts as not downloaded`() = runBlocking {
        repository.start(7, 112, 300_000)
        repository.loadQueue(false)
        File(root, "7/112.mp3").delete()
        assertNull(repository.getFile(7, 112))
        assertTrue(repository.observeDownloads().first().isEmpty())
        assertNull(db.downloadDao().find(7, 112))
    }

    @Test
    fun `cancelled and deleted leave nothing behind`() = runBlocking {
        repository.start(7, 112, 300_000)
        cutAfter = 100_000
        repository.loadQueue(false)
        repository.remove(7, 112)
        assertTrue(root.walk().none { it.isFile })
        cutAfter = null
        repository.start(7, 112, 300_000)
        repository.loadQueue(false)
        repository.remove(7, 112)
        assertTrue(root.walk().none { it.isFile })
    }

    @Test
    fun `the Wi-Fi switch is asked of WorkManager again only while something waits`() = runBlocking {
        assertTrue(SharedPref(context).isWifiOnly)
        repository.setWifiOnly(false)
        assertTrue(scheduled.isEmpty())
        repository.start(7, 112, 300_000)
        repository.setWifiOnly(true)
        assertEquals(listOf(false, true), scheduled)
    }
}
