package com.jhw.noorquran.data.remote

import android.util.Log
import com.jhw.noorquran.BuildConfig
import com.jhw.noorquran.utils.SerializingHelper
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.delete
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.Headers
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * The house NetworkClient. What differs from the reference (CLAUDE.md "This app's differences"):
 * a failure carries an [ApiError] code, the timeouts are short, there is no session, and the log
 * has the path only. The query holds coordinates and search text, and so do the answers.
 */
class NetworkClient(
    val isOnline: () -> Boolean,
    engine: HttpClientEngine = OkHttp.create(),
) {
    val httpClient = HttpClient(engine) {
        install(ContentNegotiation) {
            json(SerializingHelper.getJson())
        }
        install(HttpTimeout) {
            connectTimeoutMillis = 20_000L
            socketTimeoutMillis = 30_000L
            requestTimeoutMillis = 45_000L
        }
    }
    /**
     * One silent second try after [RETRY_DELAY_MS] for a GET the server did not answer while the phone is
     * online: a first call right after an install sometimes fails once. Never for a 4xx, never offline.
     */
    suspend inline fun <reified T> makeNetworkRequest(
        requestType: RequestType,
        headers: Map<String, String>? = null,
    ): ApiResult<T> {
        val first = requestOnce<T>(requestType, headers)
        val isRetried = requestType is RequestType.Get && first is ApiResult.Failure &&
            first.message == ApiError.SERVER_UNREACHABLE && isOnline()
        if (!isRetried) return first
        delay(RETRY_DELAY_MS)
        return requestOnce(requestType, headers)
    }

    @PublishedApi
    internal suspend inline fun <reified T> requestOnce(
        requestType: RequestType,
        headers: Map<String, String>?,
    ): ApiResult<T> {
        return withContext(Dispatchers.Default) {
            val path = requestType.link.substringBefore('?')
            try {
                val httpResponse = requestType.getHttpBuilder(headers)
                val statusCode = httpResponse.status.value
                logIt("$statusCode $path")
                val statusError = errorOfStatus(statusCode)
                if (statusError != null) return@withContext ApiResult.Failure(statusError)
                val response: String = httpResponse.body()
                val newResponse: T = if (T::class == String::class) {
                    response as T
                } else {
                    SerializingHelper.getJson().decodeFromString(response)
                }
                ApiResult.Success(newResponse)
            } catch (e: CancellationException) {
                // A cancelled search or a closed screen is not a failure.
                throw e
            } catch (e: IOException) {
                // The class name only: Ktor's timeout message repeats the whole URL.
                logEx("${e.javaClass.simpleName} $path")
                ApiResult.Failure(if (isOnline()) ApiError.SERVER_UNREACHABLE else ApiError.NO_INTERNET)
            } catch (e: Exception) {
                logEx("${e.javaClass.simpleName} $path")
                ApiResult.Failure(ApiError.UNKNOWN)
            }
        }
    }

    /** Null when the body should be read: a 400 or 404 of this API carries a normal error body. */
    fun errorOfStatus(status: Int): String? = when {
        status in 200..299 || status == 400 || status == 404 -> null
        status == 429 || status >= 500 -> ApiError.SERVER_UNREACHABLE
        else -> ApiError.UNKNOWN
    }

    suspend fun RequestType.getHttpBuilder(
        headers: Map<String, String>? = null
    ): HttpResponse {
        return when (this) {
            is RequestType.Get -> {
                httpClient.get(url) {
                    headers?.forEach {
                        header(it.key, it.value)
                    }
                }
            }
            is RequestType.Post -> {
                httpClient.post(url) {
                    header("Content-Type", "application/json")
                    headers?.forEach {
                        header(it.key, it.value)
                    }
                    setBody((this@getHttpBuilder).body)
                }
            }
            is RequestType.Delete -> {
                httpClient.delete(url) {
                    headers?.forEach {
                        header(it.key, it.value)
                    }
                }
            }
            is RequestType.DeleteWithBody -> {
                httpClient.delete(url) {
                    header("Content-Type", "application/json")
                    headers?.forEach {
                        header(it.key, it.value)
                    }
                    setBody((this@getHttpBuilder).body)
                }
            }
            is RequestType.UploadFile -> {
                httpClient.post(url) {
                    headers?.forEach {
                        header(it.key, it.value)
                    }
                    setBody(
                        MultiPartFormDataContent(
                            formData {
                                append(
                                    key = fileParamName,
                                    value = fileBytes,
                                    headers = Headers.build {
                                        append(
                                            "Content-Disposition",
                                            "form-data; name=\"$fileParamName\"; filename=\"$fileName\""
                                        )
                                        append("Content-Type", "application/octet-stream")
                                    }
                                )
                                formData.forEach { (key, value) ->
                                    append(key, value)
                                }
                            }
                        ))
                }
            }
            is RequestType.Multipart -> {
                httpClient.post(url) {
                    headers?.forEach {
                        header(it.key, it.value)
                    }
                    setBody(
                        MultiPartFormDataContent(
                            formData {
                                fields.forEach { (key, value) ->
                                    append(key, value)
                                }
                                files.forEach { (key, pair) ->
                                    pair?.let { (bytes, name) ->
                                        append(
                                            key = key,
                                            value = bytes,
                                            headers = Headers.build {
                                                append(
                                                    "Content-Disposition",
                                                    "form-data; name=\"$key\"; filename=\"$name\""
                                                )
                                                append("Content-Type", "application/octet-stream")
                                            }
                                        )
                                    }
                                }
                            }
                        )
                    )
                }
            }
        }
    }
    /** Debug builds only. Never pass a query, a body or an exception message here. */
    fun logIt(msg: String) {
        if (BuildConfig.DEBUG) Log.d(TAG, msg)
    }
    fun logEx(msg: String) {
        if (BuildConfig.DEBUG) Log.e(TAG, msg)
    }

    companion object {
        const val TAG = "NetworkClient"
        const val RETRY_DELAY_MS = 1_500L
    }
}
