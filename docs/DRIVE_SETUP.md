# Nibble · Google Drive Sync Setup

Sync runs through **each reader's own Google Drive**: imported EPUBs and one `sync.json`
live in the hidden app-data folder (`drive.appdata`). No server, no cost, user-owned
data. Pure REST + OAuth 2.0 PKCE — no Google SDKs, same common code for Android/iOS/web.

> **Status: built and verified against a mock of Google's OAuth + Drive v3 APIs**
> (including a factory-wipe → reconnect → full restore test). To go live against real
> Google Drive, add the one OAuth client id below. Until then the Drive section stays
> hidden in the app.

Everything you configure lives in:

```
composeApp/src/commonMain/kotlin/com/nibble/app/core/drive/Drive.kt
```

## Going live (one-time, ~10 minutes)

1. **Google Cloud console** (same project as Firebase or any project) →
   *APIs & Services → Library* → enable **Google Drive API**.
2. *APIs & Services → OAuth consent screen*: External, app name "Nibble", your email.
   Add the scope `.../auth/drive.appdata` and yourself as a **test user**
   (testing mode allows 100 users with zero verification paperwork).
3. *Credentials → Create credentials → OAuth client ID* → **type: iOS** →
   bundle ID **`com.nibble.app`**.
   *(Yes, iOS-type even for Android: it allows the bundle-id custom-scheme redirect
   `com.nibble.app:/oauth2redirect` that the manifest registers, needs no client secret,
   and one client serves both platforms.)*
4. Paste the client id into `DriveConfig.GOOGLE_CLIENT_ID`. Rebuild.

The "Google Drive" section appears in **You**; Connect opens the browser consent, Google
redirects back into the app, and the first sync runs automatically.

## Sync visibility

- **Notifications** (channel "Sync", low-priority, no sound): one notification updates through
  a sync — "Uploading X…" / "Downloading X…" while working, then "Synced with Drive · N up ·
  N down · N lines kept" (or a failure line). Needs POST_NOTIFICATIONS; the app requests it
  on the first sync after connecting.
- **In-app:** the You → Google Drive card shows the live phase ("Uploading X…") while syncing.
- **Per-book:** each imported book on the Shelf shows a dot + label — **Synced to Drive** /
  **Backing up…** / **Not backed up yet**. Catalog (bundled) books show nothing. The synced
  set is persisted (Room v3), so the shelf shows status immediately on next launch.

## What syncs

| What | How |
|---|---|
| Imported EPUBs | original file uploaded once at import (`epub-<bookId>.epub`); other devices download + re-ingest — segmentation is deterministic, so positions stay valid |
| Reading positions | per book, newest `updatedAt` wins (same rule as the audio handoff) |
| Sessions (streaks/stats) | union; identity is (startedAt, bookId) |
| Saved lines | union by (book, chapter, offset) |
| Finished books | union |

Catalog books never upload (they're bundled). Deletions don't propagate in v1 — a line
deleted on one device can return from another; honest trade for not keeping tombstones.
Sync triggers: app launch (when connected), right after connecting, **Sync now**, and
**automatically** (debounced ~4s) after a syncable change — importing a book, saving or
deleting a line, or finishing a reading session. Routine auto-syncs (e.g. a saved line)
back up silently; a notification only appears when a book actually uploads or downloads.

## Dev / testing without real Google

Point both mock origins at a local server and use `adb reverse`:

```kotlin
val OAUTH_ORIGIN: String? = "http://127.0.0.1:9199"
val API_ORIGIN: String? = "http://127.0.0.1:9199"
```

```bash
python3 scratchpad/mock_drive.py &      # mock consent + token + Drive v3 subset
adb reverse tcp:9199 tcp:9199
```

(Use `127.0.0.1` + `adb reverse`, never `10.0.2.2` — our AVDs inherit the corporate
proxy, which blackholes host-loopback; see `docs/AUTH_SETUP.md` for the same note.)

## Security notes

- The OAuth client id is public by design (ships in every installed app); PKCE protects
  the code exchange. There is **no client secret**.
- Tokens are stored in the app's private Room DB; Disconnect revokes the refresh token
  (best-effort) and forgets it locally.
- `drive.appdata` is invisible to the user in Drive's UI and inaccessible to other apps;
  users can wipe it from Drive settings → Manage apps.
- Publishing beyond 100 test users requires Google's app verification for the
  `drive.appdata` scope (sensitive classification): privacy policy + branding review.
