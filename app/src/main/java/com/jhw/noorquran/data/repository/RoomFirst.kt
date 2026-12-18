package com.jhw.noorquran.data.repository

import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.data.remote.ApiResult

/**
 * Room first, network after. [saved] answers at once when it has something; otherwise, or with
 * [refresh], [fetch] asks the API, [save] stores the answer and [saved] is read again, so what a
 * screen shows is always what is in Room.
 */
suspend fun <N, T> roomFirst(
    refresh: Boolean,
    saved: suspend () -> T?,
    fetch: suspend () -> ApiResult<N>,
    save: suspend (N) -> Unit,
): ApiResult<T> {
    if (!refresh) saved()?.let { return ApiResult.Success(it) }
    val answer = fetch()
    val value = answer.data ?: return ApiResult.Failure(answer.message ?: ApiError.UNKNOWN)
    save(value)
    return saved()?.let { ApiResult.Success(it) } ?: ApiResult.Failure(ApiError.UNKNOWN)
}
