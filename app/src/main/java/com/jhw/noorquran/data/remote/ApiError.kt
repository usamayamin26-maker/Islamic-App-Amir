package com.jhw.noorquran.data.remote

/** What an [ApiResult.Failure] carries as its message. The screen maps it to a string resource. */
object ApiError {
    const val NO_INTERNET = "NO_INTERNET"
    const val SERVER_UNREACHABLE = "SERVER_UNREACHABLE"
    const val NOT_FOUND = "NOT_FOUND"
    const val UNKNOWN = "UNKNOWN"

    /** Not the API's: the phone is full. */
    const val NO_SPACE = "NO_SPACE"
}

/**
 * Opens the envelope. `success = false` is the API's 400 or 404 (surah 200, a wrong year, an unknown
 * hadith): what was asked for does not exist. Its English text is dropped here.
 */
fun <T> ApiResult<ApiData<T>>.unwrap(): ApiResult<T> = when (this) {
    is ApiResult.Failure -> ApiResult.Failure(message ?: ApiError.UNKNOWN)
    is ApiResult.Success -> {
        val body = data
        val value = body?.data
        when {
            body == null -> ApiResult.Failure(ApiError.UNKNOWN)
            !body.success -> ApiResult.Failure(ApiError.NOT_FOUND)
            value == null -> ApiResult.Failure(ApiError.UNKNOWN)
            else -> ApiResult.Success(value)
        }
    }
}

/** A Success passed through [transform], a Failure as it is. */
inline fun <T, R> ApiResult<T>.map(transform: (T) -> R): ApiResult<R> {
    val value = data
    return if (this is ApiResult.Success && value != null) {
        ApiResult.Success(transform(value))
    } else {
        ApiResult.Failure(message ?: ApiError.UNKNOWN)
    }
}
