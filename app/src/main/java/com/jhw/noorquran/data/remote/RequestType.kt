package com.jhw.noorquran.data.remote

sealed class RequestType(val link: String) {
    data class Get(val url: String) : RequestType(link = url)
    data class Post(val url: String, val body: Any?) : RequestType(link = url)
    data class Delete(val url: String) : RequestType(link = url)
    data class DeleteWithBody(val url: String, val body: Any?) : RequestType(link = url)
    data class UploadFile(
        val url: String,
        val fileBytes: ByteArray,
        val fileName: String,
        val fileParamName: String = "file",
        val formData: Map<String, String> = emptyMap()
    ) : RequestType(link = url)
    data class Multipart(
        val url: String,
        val fields: Map<String, String>,
        val files: Map<String, Pair<ByteArray, String>?> = emptyMap()
    ) : RequestType(link = url)
}
