package com.nibble.app.core.drive

import com.nibble.app.core.domain.PositionSource
import com.nibble.app.core.domain.ReaderMode
import com.nibble.app.core.domain.ReadingPosition
import com.nibble.app.core.domain.SavedLine
import com.nibble.app.core.domain.Session
import okio.ByteString.Companion.encodeUtf8
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DriveTest {

    // ---- PKCE ----

    @Test
    fun pkceChallengeIsS256OfVerifier() {
        // RFC 7636 appendix B test vector.
        val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        val challenge = verifier.encodeUtf8().sha256().base64Url().trimEnd('=')
        assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM", challenge)
    }

    @Test
    fun beginAuthProducesDistinctVerifiersAndWellFormedUrl() {
        val oauth = GoogleOAuth(clientId = "cid.apps.googleusercontent.com", oauthOrigin = null, apiOrigin = null)
        val a = oauth.beginAuth()
        val b = oauth.beginAuth()
        assertTrue(a.verifier != b.verifier)
        assertEquals(64, a.verifier.length)
        assertTrue(a.url.startsWith("https://accounts.google.com/o/oauth2/v2/auth?"))
        assertTrue("code_challenge_method=S256" in a.url)
        assertTrue("redirect_uri=com.nibble.app%3A%2Foauth2redirect" in a.url)
        assertTrue("drive.appdata" in a.url)
    }

    // ---- Drive multipart upload body ----

    @Test
    fun multipartBodyHasMetadataAndContentParts() {
        val body = DriveClient.multipartBody("B", "sync.json", "application/json", "{\"x\":1}".encodeToByteArray())
            .decodeToString()
        assertTrue(body.startsWith("--B\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n"))
        assertTrue("\"name\":\"sync.json\"" in body)
        assertTrue("\"parents\":[\"appDataFolder\"]" in body)
        assertTrue("--B\r\nContent-Type: application/json\r\n\r\n{\"x\":1}" in body)
        assertTrue(body.endsWith("\r\n--B--\r\n"))
    }

    @Test
    fun multipartBodyEscapesQuotesInNames() {
        val body = DriveClient.multipartBody("B", "we\"ird.epub", "application/epub+zip", ByteArray(1))
            .decodeToString()
        assertTrue("\"name\":\"we\\\"ird.epub\"" in body)
    }

    // ---- merge ----

    private fun pos(book: String, at: Long, offset: Int) =
        ReadingPosition(book, 0, offset, at, PositionSource.NIBBLE)

    private fun session(id: Long, book: String, started: Long) =
        Session(id, book, started, 120, 400, ReaderMode.NIBBLES)

    private fun line(id: Long, book: String, start: Int, saved: Long) =
        SavedLine(id, book, 0, start, start + 10, "text", saved)

    @Test
    fun newerPositionWinsPerBook() {
        val local = SyncSnapshot(positions = mapOf("a" to pos("a", 100, 10), "b" to pos("b", 900, 50)))
        val remote = SyncSnapshot(positions = mapOf("a" to pos("a", 200, 99), "c" to pos("c", 50, 1)))
        val m = SyncMerge.merge(local, remote)
        assertEquals(99, m.positions["a"]!!.charOffset)   // remote newer
        assertEquals(50, m.positions["b"]!!.charOffset)   // local only
        assertEquals(1, m.positions["c"]!!.charOffset)    // remote only
    }

    @Test
    fun sessionsUnionIgnoresCollidingDeviceLocalIds() {
        // Both devices minted id=101 for DIFFERENT sessions — identity is (startedAt, bookId).
        val local = SyncSnapshot(sessions = listOf(session(101, "a", 1000), session(102, "a", 2000)))
        val remote = SyncSnapshot(sessions = listOf(session(101, "a", 3000), session(107, "a", 2000)))
        val m = SyncMerge.merge(local, remote)
        assertEquals(listOf(1000L, 2000L, 3000L), m.sessions.map { it.startedAt })
    }

    @Test
    fun savedLinesUnionByContentIdentity() {
        val local = SyncSnapshot(savedLines = listOf(line(1, "a", 10, 500)))
        val remote = SyncSnapshot(savedLines = listOf(line(9, "a", 10, 700), line(2, "b", 5, 600)))
        val m = SyncMerge.merge(local, remote)
        assertEquals(2, m.savedLines.size)                      // same line deduped
        assertEquals(setOf("a", "b"), m.savedLines.map { it.bookId }.toSet())
    }

    @Test
    fun finishedBooksAreAUnionAndEpubNamesRoundTrip() {
        val m = SyncMerge.merge(
            SyncSnapshot(finishedBookIds = setOf("a")),
            SyncSnapshot(finishedBookIds = setOf("b")),
        )
        assertEquals(setOf("a", "b"), m.finishedBookIds)
        assertEquals("epub-import-x1.epub", SyncMerge.epubName("import-x1"))
        assertTrue(SyncMerge.isEpubName("epub-import-x1.epub"))
        assertEquals("import-x1", SyncMerge.bookIdOf("epub-import-x1.epub"))
        assertTrue(!SyncMerge.isEpubName("sync.json"))
    }
}
