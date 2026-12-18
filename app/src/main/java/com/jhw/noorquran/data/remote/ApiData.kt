package com.jhw.noorquran.data.remote

import kotlinx.serialization.Serializable

/** UmmahAPI's envelope. [error] is `true` in some answers (tafsir): the lenient Json reads it as text. */
@Serializable
data class ApiData<T>(
    val success: Boolean = false,
    val data: T? = null,
    val error: String? = null,
    val message: String? = null,
)
