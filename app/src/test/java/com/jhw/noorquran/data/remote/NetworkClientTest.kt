package com.jhw.noorquran.data.remote

import android.app.Application
import com.jhw.noorquran.domain.entities.PrayerQuery
import com.jhw.noorquran.domain.entities.Surah
import com.jhw.noorquran.domain.entities.SurahDetail
import com.jhw.noorquran.testutil.fixture
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog
import java.io.IOException
import java.net.UnknownHostException
import java.time.LocalDate
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class NetworkClientTest {

    private var online = true

    private suspend fun ask(
        url: String = NetworkUtil.surah(1, "uthmani", "urdu"),
        respond: (HttpRequestData) -> Pair<String, HttpStatusCode>,
    ): ApiResult<SurahDetail> {
        val engine = MockEngine { request -> respond(request).let { (body, status) -> respond(body, status) } }
        return NetworkClient(isOnline = { online }, engine = engine)
            .makeNetworkRequest<ApiData<SurahDetail>>(RequestType.Get(url)).unwrap()
    }

    private fun failure(expected: String, result: ApiResult<*>) {
        assertTrue(result is ApiResult.Failure)
        assertEquals(expected, result.message)
        assertNull(result.data)
    }

    @Test
    fun `a good answer is opened`() = runTest {
        val result = ask { fixture("surah_112_urdu") to HttpStatusCode.OK }
        assertEquals(112, result.data?.surah?.number)
        assertNull(result.message)
    }

    @Test
    fun `the 400 for surah 200 is a code, not the API's sentence`() = runTest {
        failure(ApiError.NOT_FOUND, ask { fixture("surah_200") to HttpStatusCode.BadRequest })
    }

    @Test
    fun `a 404 with a body, and one without, are NOT_FOUND or UNKNOWN but never text`() = runTest {
        failure(ApiError.NOT_FOUND, ask { fixture("hadith_missing") to HttpStatusCode.NotFound })
        failure(ApiError.UNKNOWN, ask { "<html>" to HttpStatusCode.NotFound })
    }

    @Test
    fun `a broken or busy server is SERVER_UNREACHABLE`() = runTest {
        failure(ApiError.SERVER_UNREACHABLE, ask { "<html>" to HttpStatusCode.BadGateway })
        failure(ApiError.SERVER_UNREACHABLE, ask { "{}" to HttpStatusCode.TooManyRequests })
    }

    @Test
    fun `unreadable and empty answers are UNKNOWN`() = runTest {
        failure(ApiError.UNKNOWN, ask { "not json" to HttpStatusCode.OK })
        failure(ApiError.UNKNOWN, ask { "{\"success\":true}" to HttpStatusCode.OK })
        failure(ApiError.UNKNOWN, ask { "{}" to HttpStatusCode.Forbidden })
    }

    @Test
    fun `no connection is NO_INTERNET offline and SERVER_UNREACHABLE online`() = runTest {
        online = false
        failure(ApiError.NO_INTERNET, ask { throw UnknownHostException("ummahapi.com") })
        online = true
        failure(ApiError.SERVER_UNREACHABLE, ask { throw IOException("refused") })
        failure(ApiError.SERVER_UNREACHABLE, ask { throw SocketTimeoutException("slow") })
    }

    @Test
    fun `a cancelled request stays cancelled`() = runTest {
        try {
            ask { throw CancellationException("closed") }
            fail("should have been cancelled")
        } catch (_: CancellationException) {
        }
    }

    @Test
    fun `coordinates and search text never reach the log`() = runTest {
        ShadowLog.clear()
        val query = PrayerQuery(29.3956, 71.6836, "Asia/Karachi", "Karachi", "Hanafi")
        ask(NetworkUtil.prayerMonth(query, 12, 2026)) { fixture("prayer_month") to HttpStatusCode.OK }
        ask(NetworkUtil.searchQuran("my secret", "urdu", 5)) { throw IOException("url=?q=my secret&lat=29.40") }
        val log = ShadowLog.getLogs().filter { it.tag == NetworkClient.TAG }.joinToString("\n") { it.msg }
        assertTrue("/api/prayer-times/month" in log)
        listOf("29.4", "71.68", "secret", "Karachi", "?").forEach { assertFalse(it, it in log) }
    }

    @Test
    fun `map keeps a failure and changes a success`() {
        val surah = Surah(1, "a", "b")
        assertEquals(1, ApiResult.Success(surah).map { it.number }.data)
        assertEquals("X", ApiResult.Failure<Surah>("X").map { it.number }.message)
    }

    @Test
    fun `urls carry no key, two decimals and encoded text in every language`() {
        val before = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag("ar-EG"))
        try {
            val query = PrayerQuery(-29.395, 71.6836, "Asia/Karachi", "Karachi", "Hanafi")
            assertEquals(
                "https://ummahapi.com/api/prayer-times?lat=-29.40&lng=71.68&method=Karachi&madhab=Hanafi" +
                    "&timezone=Asia%2FKarachi&highLatitudeRule=recommended&date=2026-12-17",
                NetworkUtil.prayerDay(query, LocalDate.of(2026, 12, 17)),
            )
            assertEquals(-2940, query.latitudeE2)
        } finally {
            Locale.setDefault(before)
        }
        assertEquals(
            "https://ummahapi.com/api/hadith/search?q=day%20%26%20%D8%B5&limit=5&collection=bukhari",
            NetworkUtil.searchHadith("day & ص", "bukhari", 5),
        )
    }

    @Test
    fun `a GET the server did not answer is tried once more after a moment, and only then`() = runTest {
        var calls = 0
        // Fails once, then answers: the second try is silent.
        val recovered = ask { calls++; if (calls == 1) "<html>" to HttpStatusCode.BadGateway else fixture("surah_112_urdu") to HttpStatusCode.OK }
        assertEquals(112, recovered.data?.surah?.number)
        assertEquals(2, calls)
        assertEquals(NetworkClient.RETRY_DELAY_MS, currentTime)

        calls = 0
        failure(ApiError.SERVER_UNREACHABLE, ask { calls++; "<html>" to HttpStatusCode.BadGateway })
        assertEquals("one retry, not more", 2, calls)

        calls = 0
        failure(ApiError.NOT_FOUND, ask { calls++; fixture("surah_200") to HttpStatusCode.BadRequest })
        assertEquals("a 4xx is not retried", 1, calls)

        calls = 0
        online = false
        failure(ApiError.NO_INTERNET, ask { calls++; throw UnknownHostException("ummahapi.com") })
        assertEquals("offline is not retried", 1, calls)
        online = true

        calls = 0
        val engine = MockEngine { calls++; respond("<html>", HttpStatusCode.BadGateway) }
        val post = NetworkClient(isOnline = { true }, engine = engine)
            .makeNetworkRequest<ApiData<SurahDetail>>(RequestType.Post(NetworkUtil.BASE_URL, "{}")).unwrap()
        failure(ApiError.SERVER_UNREACHABLE, post)
        assertEquals("a POST is not retried", 1, calls)
    }
}
