package com.jhw.noorquran.testutil

import com.jhw.noorquran.data.remote.ApiData
import com.jhw.noorquran.data.remote.NetworkClient
import com.jhw.noorquran.utils.SerializingHelper
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import java.io.IOException

/** A real UmmahAPI answer of 17 Dec 2026, from src/test/resources/api (long lists shortened). */
fun fixture(name: String): String =
    requireNotNull(object {}.javaClass.getResource("/api/$name.json")) { "No fixture $name" }.readText()

inline fun <reified T> decode(name: String): ApiData<T> =
    SerializingHelper.getJson().decodeFromString<ApiData<T>>(fixture(name))

inline fun <reified T> answer(name: String): T = requireNotNull(decode<T>(name).data)

/**
 * The API with fixtures behind it. A request is matched on path and query; one that nothing matches
 * fails the test. [online] = false is a phone without internet.
 */
class FakeApi(vararg routes: Pair<String, String>) {
    private val routes = routes.toMap()
    val requests = mutableListOf<String>()
    var online = true

    private val engine = MockEngine { request ->
        val link = request.url.toString().substringAfter("https://ummahapi.com")
        synchronized(requests) { requests += link }
        if (!online) throw IOException("offline")
        val name = checkNotNull(this@FakeApi.routes[link]) { "No route for $link" }
        val body = fixture(name)
        val status = when {
            !body.startsWith("{\"success\":false") -> HttpStatusCode.OK
            "not found" in body -> HttpStatusCode.NotFound
            else -> HttpStatusCode.BadRequest
        }
        respond(body, status)
    }
    val client = NetworkClient(isOnline = { online }, engine = engine)
}
