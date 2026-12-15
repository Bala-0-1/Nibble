package com.nibble.app.core.drive

import com.nibble.app.core.auth.HttpBytesResponse
import com.nibble.app.core.auth.HttpUnreachable
import com.nibble.app.core.auth.httpRequest
import com.nibble.app.core.domain.Time
import com.nibble.app.core.text.UiText
import com.nibble.app.core.text.UiTextException
import com.nibble.app.core.text.textResource
import com.nibble.app.resources.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okio.ByteString.Companion.encodeUtf8
import kotlin.random.Random

/**
 * Google Drive sync (§ deferred "sync layer"). The user's OWN Drive is the backend:
 * imported EPUBs and one sync.json live in the hidden appDataFolder — no server of
 * ours, no cost, data the user owns. Spoken over plain REST (OAuth 2.0 PKCE, RFC 8252)
 * so the same common code serves Android, iOS and the future web target.
 */
object DriveConfig {
    /**
     * Google OAuth client id of type **iOS** with bundle id com.nibble.app (an iOS-type
     * client allows the bundle-id custom-scheme redirect and needs no client secret;
     * one client serves Android and iOS). Blank = the Drive section stays hidden.
     */
    const val GOOGLE_CLIENT_ID: String = "970480879622-q9huqe42fva8bsmeqe9rk657dd2f3vv5.apps.googleusercontent.com"

    /** The app's manifest registers this scheme; Google redirects here with ?code=. */
    const val REDIRECT_URI: String = "com.nibble.app:/oauth2redirect"

    const val SCOPES: String = "openid email https://www.googleapis.com/auth/drive.appdata"

    /** Dev-only mock origins (e.g. "http://127.0.0.1:9199"). null = real Google. */
    val OAUTH_ORIGIN: String? = null   // accounts.google.com + oauth2.googleapis.com
    val API_ORIGIN: String? = null     // www.googleapis.com

    val configured: Boolean get() = GOOGLE_CLIENT_ID.isNotBlank() || OAUTH_ORIGIN != null
}

/** Tokens for the user's Drive. Refresh token is long-lived; access token ~1h. */
@Serializable
data class DriveTokens(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtMillis: Long,
    val email: String? = null,
)

/** PLAIN-tone failure, safe to show verbatim (§11). */
class DriveException(uiText: UiText, cause: Throwable? = null) : UiTextException(uiText, cause)

private val OFFLINE = textResource(Res.string.error_drive_offline)

class GoogleOAuth(
    private val clientId: String = DriveConfig.GOOGLE_CLIENT_ID,
    oauthOrigin: String? = DriveConfig.OAUTH_ORIGIN,
    apiOrigin: String? = DriveConfig.API_ORIGIN,
) {
    private val authBase = oauthOrigin ?: "https://accounts.google.com"
    private val tokenBase = oauthOrigin ?: "https://oauth2.googleapis.com"
    private val apiBase = apiOrigin ?: "https://www.googleapis.com"
    private val json = Json { ignoreUnknownKeys = true }

    data class PendingAuth(val verifier: String, val url: String)

    /** One consent yields both: Drive tokens AND the OpenID id_token for Firebase sign-in. */
    class GoogleAuth(val tokens: DriveTokens, val idToken: String?)

    /** Start the PKCE dance: random verifier, S256 challenge, browser URL. */
    fun beginAuth(): PendingAuth {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"
        val verifier = buildString { repeat(64) { append(alphabet[Random.nextInt(alphabet.length)]) } }
        val challenge = verifier.encodeUtf8().sha256().base64Url().trimEnd('=')
        val url = "$authBase/o/oauth2/v2/auth" +
            "?client_id=${urlEncode(clientId)}" +
            "&redirect_uri=${urlEncode(DriveConfig.REDIRECT_URI)}" +
            "&response_type=code" +
            "&scope=${urlEncode(DriveConfig.SCOPES)}" +
            "&code_challenge=$challenge" +
            "&code_challenge_method=S256" +
            "&access_type=offline&prompt=consent"
        return PendingAuth(verifier, url)
    }

    suspend fun exchangeCode(code: String, verifier: String): Result<GoogleAuth> = runCatching {
        val body = "grant_type=authorization_code" +
            "&code=${urlEncode(code)}" +
            "&client_id=${urlEncode(clientId)}" +
            "&redirect_uri=${urlEncode(DriveConfig.REDIRECT_URI)}" +
            "&code_verifier=$verifier"
        val (tokens, idToken) = tokenCall(body, refreshFallback = null)
        GoogleAuth(tokens.copy(email = fetchEmail(tokens.accessToken)), idToken)
    }

    suspend fun refresh(tokens: DriveTokens): Result<DriveTokens> = runCatching {
        val body = "grant_type=refresh_token" +
            "&refresh_token=${urlEncode(tokens.refreshToken)}" +
            "&client_id=${urlEncode(clientId)}"
        tokenCall(body, refreshFallback = tokens.refreshToken).first.copy(email = tokens.email)
    }

    /** Best-effort revoke on disconnect; failure is irrelevant locally. */
    suspend fun revoke(tokens: DriveTokens) {
        runCatching {
            httpRequest(
                "POST", "$tokenBase/revoke?token=${urlEncode(tokens.refreshToken)}",
                contentType = "application/x-www-form-urlencoded", body = ByteArray(0),
            )
        }
    }

    private suspend fun tokenCall(formBody: String, refreshFallback: String?): Pair<DriveTokens, String?> {
        val resp = wrap { httpRequest("POST", "$tokenBase/token", body = formBody.encodeToByteArray(), contentType = "application/x-www-form-urlencoded") }
        if (resp.status !in 200..299) throw DriveException(tokenError(resp.text()))
        val o = json.parseToJsonElement(resp.text()).jsonObject
        val access = o["access_token"]?.jsonPrimitive?.content ?: throw DriveException(textResource(Res.string.error_drive_missing_token))
        val refresh = o["refresh_token"]?.jsonPrimitive?.content ?: refreshFallback
            ?: throw DriveException(textResource(Res.string.error_drive_offline_access))
        val expiresIn = o["expires_in"]?.jsonPrimitive?.content?.toLongOrNull() ?: 3600L
        val idToken = o["id_token"]?.jsonPrimitive?.content   // present because we request the openid scope
        return DriveTokens(access, refresh, Time.nowMillis() + expiresIn * 1000) to idToken
    }

    private suspend fun fetchEmail(accessToken: String): String? = runCatching {
        val resp = httpRequest("GET", "$apiBase/oauth2/v3/userinfo", headers = mapOf("Authorization" to "Bearer $accessToken"))
        if (resp.status in 200..299) {
            json.parseToJsonElement(resp.text()).jsonObject["email"]?.jsonPrimitive?.content
        } else null
    }.getOrNull()

    private fun tokenError(body: String): UiText {
        val code = runCatching {
            Json.parseToJsonElement(body).jsonObject["error"]?.jsonPrimitive?.content
        }.getOrNull()
        return when (code) {
            "invalid_grant" -> textResource(Res.string.error_drive_signed_out)
            "access_denied" -> textResource(Res.string.error_drive_declined)
            else -> textResource(Res.string.error_drive_sign_in)
        }
    }
}

/** One remote file in the app's hidden folder. */
data class DriveFile(val id: String, val name: String, val modifiedTime: String)

/**
 * Minimal Drive v3 client over the appDataFolder. Only GET/POST/DELETE are used —
 * updates are delete-and-recreate, so HttpURLConnection's missing PATCH never hurts.
 */
class DriveClient(
    apiOrigin: String? = DriveConfig.API_ORIGIN,
    /** Returns a valid access token, refreshing if needed; null = not connected. */
    private val token: suspend () -> String?,
) {
    private val base = apiOrigin ?: "https://www.googleapis.com"
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun list(): Result<List<DriveFile>> = runCatching {
        val resp = authed("GET", "$base/drive/v3/files?spaces=appDataFolder&fields=files(id,name,modifiedTime)&pageSize=200")
        if (resp.status !in 200..299) throw DriveException(driveError(resp))
        json.parseToJsonElement(resp.text()).jsonObject["files"]?.jsonArray?.map { f ->
            val o = f.jsonObject
            DriveFile(
                id = o["id"]!!.jsonPrimitive.content,
                name = o["name"]!!.jsonPrimitive.content,
                modifiedTime = o["modifiedTime"]?.jsonPrimitive?.content ?: "",
            )
        } ?: emptyList()
    }

    suspend fun download(fileId: String): Result<ByteArray> = runCatching {
        val resp = authed("GET", "$base/drive/v3/files/$fileId?alt=media")
        if (resp.status !in 200..299) throw DriveException(driveError(resp))
        resp.body
    }

    suspend fun upload(name: String, mimeType: String, bytes: ByteArray): Result<String> = runCatching {
        val resp = authed(
            "POST", "$base/upload/drive/v3/files?uploadType=multipart&fields=id",
            body = multipartBody(BOUNDARY, name, mimeType, bytes),
            contentType = "multipart/related; boundary=$BOUNDARY",
        )
        if (resp.status !in 200..299) throw DriveException(driveError(resp))
        json.parseToJsonElement(resp.text()).jsonObject["id"]!!.jsonPrimitive.content
    }

    suspend fun delete(fileId: String): Result<Unit> = runCatching {
        val resp = authed("DELETE", "$base/drive/v3/files/$fileId")
        if (resp.status !in 200..299 && resp.status != 404) throw DriveException(driveError(resp))
    }

    private suspend fun authed(
        method: String,
        url: String,
        body: ByteArray? = null,
        contentType: String? = null,
    ): HttpBytesResponse {
        val t = token() ?: throw DriveException(textResource(Res.string.error_drive_not_connected))
        return wrap { httpRequest(method, url, headers = mapOf("Authorization" to "Bearer $t"), body = body, contentType = contentType) }
    }

    /**
     * Surface Google's ACTUAL error, not a guess. Parses `error.message` / `error.status`
     * / `errors[].reason` and maps the few that have a clear user action; anything else
     * shows Google's own words so the cause is visible on the card (and in logs).
     */
    private fun driveError(resp: HttpBytesResponse): UiText {
        val body = resp.text()
        val obj = runCatching { json.parseToJsonElement(body).jsonObject["error"]?.jsonObject }.getOrNull()
        val message = obj?.get("message")?.jsonPrimitive?.content
        val status = obj?.get("status")?.jsonPrimitive?.content
        val reason = runCatching {
            obj?.get("errors")?.jsonArray?.firstOrNull()?.jsonObject?.get("reason")?.jsonPrimitive?.content
        }.getOrNull()

        // The two that actually happen when a fresh Google Cloud project isn't finished:
        if (reason == "accessNotConfigured" || status == "PERMISSION_DENIED" && message?.contains("has not been used", true) == true ||
            message?.contains("Drive API has not been used", true) == true
        ) {
            return textResource(Res.string.error_drive_api_disabled)
        }
        if (reason == "insufficientPermissions" || message?.contains("insufficient", true) == true) {
            return textResource(Res.string.error_drive_permission)
        }
        if (reason == "storageQuotaExceeded") return textResource(Res.string.error_drive_full)

        return when (resp.status) {
            401 -> textResource(Res.string.error_drive_signed_out)
            403 -> UiText.Joined(
                listOf(
                    textResource(Res.string.error_drive_refused),
                    message?.let { UiText.Raw(it) } ?: textResource(Res.string.error_drive_permission_denied),
                ),
                Res.string.error_colon_separator,
            )
            else -> if (message == null) textResource(Res.string.error_drive_hiccup, resp.status)
            else UiText.Joined(
                listOf(
                    UiText.Joined(
                        listOf(textResource(Res.string.error_drive_hiccup_status, resp.status), UiText.Raw(message)),
                        Res.string.error_colon_separator,
                    ),
                    textResource(Res.string.error_retry),
                ),
                Res.string.error_sentence_separator,
            )
        }
    }

    companion object {
        internal const val BOUNDARY = "nibble-multipart-7fd3"

        /** Multipart/related body: JSON metadata part + raw content part (Drive v3). */
        internal fun multipartBody(boundary: String, name: String, mimeType: String, bytes: ByteArray): ByteArray {
            val meta = """{"name":${Json.encodeToString(kotlinx.serialization.serializer<String>(), name)},"parents":["appDataFolder"]}"""
            val head = (
                "--$boundary\r\n" +
                    "Content-Type: application/json; charset=UTF-8\r\n\r\n" +
                    meta + "\r\n" +
                    "--$boundary\r\n" +
                    "Content-Type: $mimeType\r\n\r\n"
                ).encodeToByteArray()
            val tail = "\r\n--$boundary--\r\n".encodeToByteArray()
            return head + bytes + tail
        }
    }
}

private suspend fun wrap(block: suspend () -> HttpBytesResponse): HttpBytesResponse =
    try {
        block()
    } catch (e: HttpUnreachable) {
        throw DriveException(OFFLINE)
    }

private fun urlEncode(s: String): String = buildString {
    for (b in s.encodeToByteArray()) {
        val c = b.toInt().toChar()
        if (c.isLetterOrDigit() || c in "-._~") append(c)
        else append('%').append(((b.toInt() and 0xFF) or 0x100).toString(16).substring(1).uppercase())
    } }
