package com.nibble.app.core.auth

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSData
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSMutableURLRequest
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSURLSession
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataTaskWithRequest
import platform.Foundation.dataUsingEncoding
import platform.Foundation.setHTTPBody
import platform.Foundation.setHTTPMethod
import platform.Foundation.setValue
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@OptIn(ExperimentalForeignApi::class)
actual suspend fun httpRequest(
    method: String,
    url: String,
    headers: Map<String, String>,
    body: ByteArray?,
    contentType: String?,
): HttpBytesResponse = suspendCancellableCoroutine { cont ->
    val request = NSMutableURLRequest(uRL = NSURL(string = url)).apply {
        setHTTPMethod(method)
        headers.forEach { (k, v) -> setValue(v, forHTTPHeaderField = k) }
        contentType?.let { setValue(it, forHTTPHeaderField = "Content-Type") }
        if (body != null) {
            setHTTPBody(body.usePinned { pinned ->
                platform.Foundation.NSData.create(bytes = pinned.addressOf(0), length = body.size.toULong())
            })
        }
    }
    val task = NSURLSession.sharedSession.dataTaskWithRequest(request) { data: NSData?, response, error ->
        when {
            error != null -> cont.resumeWithException(HttpUnreachable(error.localizedDescription))
            else -> {
                val status = (response as? NSHTTPURLResponse)?.statusCode?.toInt() ?: 0
                val bytes = data?.let { d ->
                    ByteArray(d.length.toInt()).also { arr ->
                        if (arr.isNotEmpty()) arr.usePinned { p ->
                            platform.posix.memcpy(p.addressOf(0), d.bytes, d.length)
                        }
                    }
                } ?: ByteArray(0)
                cont.resume(HttpBytesResponse(status, bytes))
            }
        }
    }
    cont.invokeOnCancellation { task.cancel() }
    task.resume()
}

@OptIn(ExperimentalForeignApi::class)
actual suspend fun httpPost(url: String, body: String, contentType: String): HttpTextResponse =
    suspendCancellableCoroutine { cont ->
        val request = NSMutableURLRequest(uRL = NSURL(string = url)).apply {
            setHTTPMethod("POST")
            setValue(contentType, forHTTPHeaderField = "Content-Type")
            @Suppress("CAST_NEVER_SUCCEEDS")
            setHTTPBody((body as NSString).dataUsingEncoding(NSUTF8StringEncoding))
        }
        val task = NSURLSession.sharedSession.dataTaskWithRequest(request) { data: NSData?, response, error ->
            when {
                error != null -> cont.resumeWithException(HttpUnreachable(error.localizedDescription))
                else -> {
                    val status = (response as? NSHTTPURLResponse)?.statusCode?.toInt() ?: 0
                    val text = data?.let { NSString.create(data = it, encoding = NSUTF8StringEncoding)?.toString() } ?: ""
                    cont.resume(HttpTextResponse(status, text))
                }
            }
        }
        cont.invokeOnCancellation { task.cancel() }
        task.resume()
    }
