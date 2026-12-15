package com.nibble.app.core.auth

import com.nibble.app.core.text.textResource
import com.nibble.app.resources.*
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The REST client parses, maps errors to PLAIN sentences, and targets the right URLs. */
class FirebaseAuthTest {

    private class Recorder(val status: Int, val body: String) {
        var lastUrl: String? = null
        var lastBody: String? = null
        var lastType: String? = null
        val post: suspend (String, String, String) -> HttpTextResponse = { url, body, type ->
            lastUrl = url; lastBody = body; lastType = type
            HttpTextResponse(this.status, this.body)
        }
    }

    private val okCredential =
        """{"localId":"u1","email":"a@b.co","idToken":"tok","refreshToken":"ref","expiresIn":"3600"}"""

    @Test
    fun signInParsesAnAccount() = runTest {
        val rec = Recorder(200, okCredential)
        val account = FirebaseAuth(apiKey = "k", emulatorOrigin = null, post = rec.post)
            .signIn("a@b.co", "hunter22").getOrThrow()
        assertEquals("u1", account.uid)
        assertEquals("a@b.co", account.email)
        assertEquals("tok", account.idToken)
        assertEquals("ref", account.refreshToken)
        assertTrue(rec.lastUrl!!.startsWith("https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword"))
        assertTrue(rec.lastUrl!!.endsWith("key=k"))
        assertEquals("application/json", rec.lastType)
    }

    @Test
    fun signInWithGoogleHitsIdpEndpoint() = runTest {
        val rec = Recorder(200, okCredential)   // signInWithIdp returns the same shape
        val account = FirebaseAuth(apiKey = "k", emulatorOrigin = null, post = rec.post)
            .signInWithGoogle("goog-id-token").getOrThrow()
        assertEquals("u1", account.uid)
        assertTrue(rec.lastUrl!!.contains("accounts:signInWithIdp"))
        assertTrue(rec.lastBody!!.contains("providerId=google.com"))
        assertTrue(rec.lastBody!!.contains("id_token=goog-id-token"))
    }

    @Test
    fun googleProviderDisabledIsAPlainMessage() = runTest {
        val rec = Recorder(400, """{"error":{"message":"OPERATION_NOT_ALLOWED","code":400}}""")
        val result = FirebaseAuth(apiKey = "k", emulatorOrigin = null, post = rec.post).signInWithGoogle("x")
        assertEquals(textResource(Res.string.error_auth_google_disabled), (result.exceptionOrNull() as? AuthException)?.uiText)
    }

    @Test
    fun signUpTargetsTheSignUpEndpoint() = runTest {
        val rec = Recorder(200, okCredential)
        FirebaseAuth(apiKey = "k", emulatorOrigin = null, post = rec.post).signUp("a@b.co", "hunter22")
        assertTrue(rec.lastUrl!!.contains("accounts:signUp"))
        assertTrue(rec.lastBody!!.contains("returnSecureToken"))
    }

    @Test
    fun knownErrorsBecomePlainSentences() = runTest {
        val cases = mapOf(
            "EMAIL_EXISTS" to textResource(Res.string.error_auth_email_exists),
            "INVALID_LOGIN_CREDENTIALS" to textResource(Res.string.error_auth_credentials),
            "INVALID_EMAIL" to textResource(Res.string.error_auth_email),
            // Firebase suffixes some codes with an explanation — prefix matching handles it.
            "WEAK_PASSWORD : Password should be at least 6 characters" to textResource(Res.string.error_auth_password),
            "TOO_MANY_ATTEMPTS_TRY_LATER" to textResource(Res.string.error_auth_attempts),
        )
        for ((code, friendly) in cases) {
            val rec = Recorder(400, """{"error":{"message":"$code","code":400}}""")
            val result = FirebaseAuth(apiKey = "k", emulatorOrigin = null, post = rec.post).signIn("a@b.co", "x")
            assertEquals(friendly, (result.exceptionOrNull() as? AuthException)?.uiText, "for code $code")
        }
    }

    @Test
    fun refreshParsesTheSecureTokenShape() = runTest {
        val rec = Recorder(200, """{"id_token":"tok2","refresh_token":"ref2","expires_in":"3600","user_id":"u1"}""")
        val old = Account("u1", "a@b.co", "tok", "ref", 0L)
        val fresh = FirebaseAuth(apiKey = "k", emulatorOrigin = null, post = rec.post).refresh(old).getOrThrow()
        assertEquals("tok2", fresh.idToken)
        assertEquals("ref2", fresh.refreshToken)
        assertTrue(rec.lastUrl!!.startsWith("https://securetoken.googleapis.com/v1/token"))
        assertEquals("application/x-www-form-urlencoded", rec.lastType)
    }

    @Test
    fun transportFailureIsThePlainOfflineMessage() = runTest {
        val svc = FirebaseAuth(apiKey = "k", emulatorOrigin = null, post = { _, _, _ -> throw HttpUnreachable("boom") })
        val result = svc.signIn("a@b.co", "x")
        assertEquals(FirebaseAuth.OFFLINE, (result.exceptionOrNull() as? AuthException)?.uiText)
    }

    @Test
    fun emulatorOriginRewritesBothHosts() = runTest {
        val rec = Recorder(200, okCredential)
        val svc = FirebaseAuth(apiKey = "", emulatorOrigin = "http://10.0.2.2:9099", post = rec.post)
        assertTrue(svc.isConfigured)
        svc.signIn("a@b.co", "x")
        assertTrue(rec.lastUrl!!.startsWith("http://10.0.2.2:9099/identitytoolkit.googleapis.com/v1/"))
        val old = Account("u1", "a@b.co", "t", "r", 0L)
        svc.refresh(old)
        assertTrue(rec.lastUrl!!.startsWith("http://10.0.2.2:9099/securetoken.googleapis.com/v1/token"))
    }

    @Test
    fun blankKeyWithoutEmulatorIsUnconfigured() {
        assertTrue(!FirebaseAuth(apiKey = "", emulatorOrigin = null).isConfigured)
    }

    /** The shipped default (no emulator) must target Google's real hosts over https. */
    @Test
    fun defaultConfigTargetsProductionHttpsUrls() = runTest {
        val rec = Recorder(200, okCredential)
        val svc = FirebaseAuth(post = rec.post)   // all defaults = production
        svc.signIn("a@b.co", "x")
        assertTrue(rec.lastUrl!!.startsWith("https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key="))
        svc.refresh(Account("u", "a@b.co", "t", "r", 0))
        assertTrue(rec.lastUrl!!.startsWith("https://securetoken.googleapis.com/v1/token?key="))
    }
}
