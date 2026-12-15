package com.nibble.app.core.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

actual suspend fun httpRequest(
    method: String,
    url: String,
    headers: Map<String, String>,
    body: ByteArray?,
    contentType: String?,
): HttpBytesResponse = withContext(Dispatchers.IO) {
    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = method
        connectTimeout = 20_000
        readTimeout = 60_000
        headers.forEach { (k, v) -> setRequestProperty(k, v) }
        contentType?.let { setRequestProperty("Content-Type", it) }
        if (body != null) doOutput = true
    }
    try {
        if (body != null) conn.outputStream.use { it.write(body) }
        val status = conn.responseCode
        val stream = if (status in 200..299) conn.inputStream else conn.errorStream
        HttpBytesResponse(status, stream?.use { it.readBytes() } ?: ByteArray(0))
    } catch (e: java.io.IOException) {
        android.util.Log.w("NibbleDrive", "$method ${url.substringBefore('?')} failed: ${e.javaClass.simpleName}: ${e.message}")
        throw HttpUnreachable(e.message ?: "network unreachable")
    } finally {
        conn.disconnect()
    }
}

actual suspend fun httpPost(url: String, body: String, contentType: String): HttpTextResponse =
    withContext(Dispatchers.IO) {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 15_000
            doOutput = true
            setRequestProperty("Content-Type", contentType)
        }
        try {
            conn.outputStream.use { it.write(body.encodeToByteArray()) }
            val status = conn.responseCode
            // 4xx/5xx bodies arrive on errorStream — they carry the Firebase error JSON.
            val stream = if (status in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            HttpTextResponse(status, text)
        } catch (e: java.io.IOException) {
            // Log the endpoint without its query (the ?key= param doesn't belong in logs).
            android.util.Log.w("NibbleAuth", "POST ${url.substringBefore('?')} failed: ${e.javaClass.simpleName}: ${e.message}")
            throw HttpUnreachable(e.message ?: "network unreachable")
        } finally {
            conn.disconnect()
        }
    }
