# Nibble · Authentication Setup

> **Status: LIVE.** The production Web API key is in `AuthConfig.FIREBASE_API_KEY` and
> Email/Password is enabled — verified end-to-end against production (test user
> `fable.verify@nibble.dev` exists in Authentication → Users and can be deleted).
>
> **Sign-in is now MANDATORY** — a hard gate blocks the app until an account exists.
> Two ways in: **Continue with Google** (one consent → Firebase account via
> `signInWithIdp` AND Drive connected, see `docs/DRIVE_SETUP.md`) or email/password.
> **Enable Google** under Firebase → Authentication → Sign-in method, or the Google
> button returns `OPERATION_NOT_ALLOWED` ("Google sign-in isn't switched on…").
> The steps below are kept for setting up a fresh project.

Nibble's accounts run on **Firebase Authentication (email/password)**, spoken directly
over Firebase's REST API from common Kotlin code. There is **no Firebase SDK, no Gradle
plugin, and no `google-services.json`** in this project — the same client serves
Android, iOS, and the future web target.

Everything you configure lives in **one file**:

```
composeApp/src/commonMain/kotlin/com/nibble/app/core/auth/Auth.kt
```

```kotlin
object AuthConfig {
    /** Firebase Web API key (console → Project settings → General). Blank = accounts off. */
    const val FIREBASE_API_KEY: String = ""        // ← production key goes here

    /** Origin of a local Firebase AUTH EMULATOR for development. null = production. */
    val EMULATOR_ORIGIN: String? = null            // ← e.g. "http://127.0.0.1:9099" in dev
}
```

---

## 1. Going live (production Firebase)

1. **Create a Firebase project** at <https://console.firebase.google.com>
   (any name; you do *not* need to register an Android/iOS app in it).
2. **Enable the sign-in method:** Build → **Authentication** → *Get started* →
   **Sign-in method** → enable **Email/Password** (the first toggle only; "Email link"
   is not used).
3. **Copy the Web API key:** ⚙️ **Project settings → General** → *Web API Key*.
4. **Paste it** into `AuthConfig.FIREBASE_API_KEY` in `Auth.kt`.
5. Rebuild. Done — the Account section in **You** goes live (create account, sign in,
   password reset, sign out, silent token refresh).

Created users appear in **Authentication → Users** in the console.

### Is the API key a secret? (short answer: no)

The Web API key only *identifies* your Firebase project; security comes from Firebase's
server-side rules, not key secrecy. It ships inside every Firebase app ever built and is
**fine to commit**. Optional hardening in Google Cloud console → *APIs & Services →
Credentials*: restrict the key to the **Identity Toolkit API**.

What you must **never** commit, should you ever create them: service-account JSON files
(`*-firebase-adminsdk-*.json`) — those are admin credentials. Nibble doesn't use one.

---

## 2. Local development (Firebase Auth emulator)

You can exercise the full flow against Google's real auth implementation without
touching the production project:

```bash
# one-time: create firebase.json next to where you run it
printf '{"emulators":{"auth":{"port":9099,"host":"0.0.0.0"},"ui":{"enabled":false}}}' > firebase.json

npx -y firebase-tools emulators:start --only auth --project demo-nibble
```

(`ui.enabled=false` matters on the office network — the emulator UI download is blocked
and would abort startup. Any `--project demo-*` name works without logging in.)

Then in `Auth.kt`:

```kotlin
val EMULATOR_ORIGIN: String? = "http://127.0.0.1:9099"
```

And forward the port into the Android emulator/device:

```bash
adb reverse tcp:9099 tcp:9099
```

> **Why `127.0.0.1` + `adb reverse`, not `10.0.2.2`?** AVDs launched on our machines
> inherit the corporate proxy (`http_proxy=127.0.0.1:3128`) and route guest traffic
> through it, which silently blackholes `10.0.2.2`. `adb reverse` tunnels through adb
> and bypasses guest networking entirely. Cleartext HTTP is already whitelisted for
> `127.0.0.1` and `10.0.2.2` (only) in
> `composeApp/src/androidMain/res/xml/network_security_config.xml`.

**Never ship a build with `EMULATOR_ORIGIN` set** — it is dev-only by design. The
emulator accepts any API key, so `FIREBASE_API_KEY` can stay blank in this mode.

---

## 3. What works once the key is in

| Feature | Where | Notes |
|---|---|---|
| Create account / Sign in | You → Account | email + password (min 6 chars) |
| Password reset email | Auth screen → "Forgot password?" | real email from Firebase |
| Sign out | You → Account card | local data is kept (local-first) |
| Session persistence | automatic | account + tokens stored in the Room DB |
| Silent token refresh | automatic at launch | when the ID token is <5 min from expiry |

Not implemented (yet): Google/social sign-in, email verification, account deletion.
Nothing consumes the tokens until the web app + sync layer land — the account is the
identity foundation for those.

## 4. Troubleshooting

| Symptom | Meaning |
|---|---|
| "Accounts aren't set up in this build." | `FIREBASE_API_KEY` is blank and no emulator origin set — step 1 above. |
| "Couldn't reach the server…" | Transport failure. On an AVD: see the `adb reverse` note above. Check logcat tag `NibbleAuth`. |
| "That email already has an account." | `EMAIL_EXISTS` — switch to Sign in. |
| "Email or password didn't match." | Wrong credentials (Firebase deliberately doesn't say which). |
| "Too many attempts…" | Firebase rate limiting; wait a few minutes. |
| Error texts live in | `FirebaseAuth.friendlyError()` in `Auth.kt` — all errors map to plain sentences there. |

## 5. How it's wired (for the curious)

```
AuthScreen (feature/auth) ─ Event.SignIn/SignUp/… ─▶ NibbleStore.credentialFlow()
        ▲ PLAIN errors / busy state                        │
        └────────── AppState.account ◀─────────────────────┘
                                 │ persisted (Room: prefs.accountJson)
FirebaseAuth (core/auth/Auth.kt) ─▶ identitytoolkit.googleapis.com  (signUp / signIn / reset)
                                 ─▶ securetoken.googleapis.com      (token refresh)
HTTP = ~30-line expect/actual: HttpURLConnection (Android) · NSURLSession (iOS) · fetch (web, future)
```

Verified end-to-end against the real Firebase Auth emulator (2026-10-28): account
created from the app UI, confirmed server-side, session survives process death.
