# Buzz Me In

Android app that auto-answers calls from a building buzzer (enterphone) and presses the
door-open key (DTMF), so deliveries get let in while you sleep. All other calls ring normally.

## How it works
Android only lets the **default Phone app** answer calls and send keypad tones, so this app
replaces the dialer (incoming/in-call screen, dial pad, recents). When a call arrives from a
configured number, inside its active time window, while no other call is in progress, it:
silences the ringer → answers → mutes the mic → waits → presses the keys → hangs up, and
logs + notifies. If answering fails within 10 s it falls back to normal ringing.

## Modern UI (v2.0, `modern-ui` branch)
The interface is now Kotlin + Jetpack Compose / Material 3 — dark, near-black surfaces with
one amber accent — while the auto-answer engine (`CallService`, `AutoAnswerer`, `Rule`,
`Store`, notifications) is unchanged Java. As the default Phone app it provides:

- **Recents** — call history from the system call log, search, buzzer calls badged
  ("Buzzed in" for answered buzzer calls); tap to call back, long-press to call back or
  use a number as a buzzer.
- **Contacts** — from the system contacts (favorites first, alphabetical sections,
  search); tap to call. Needs the contacts permission.
- **Buzzer** — dashboard with the master auto-answer switch, setup checklist (default
  Phone app role, permissions, full-screen notifications), buzzer rules (number, DTMF
  keys, active window, answer/key/hangup delays), add-from-call-log, and the activity log.
- **Keypad** — dial pad (long-press 0 for `+`, long-press backspace to clear).
- **Incoming calls** — slide-to-answer (drag right to answer, left to decline; tap
  targets as fallback). Buzzer calls that ring through (outside their window,
  auto-answer off, or another call in progress) carry a buzzer badge and an
  **Answer & unlock** button that answers, mutes, sends the rule's keys, and hangs up.
  Auto-handled buzzes stay silent and never show this screen.
- **In-call** — timer, mute, DTMF keypad (press-and-hold tones), speaker, hold/resume,
  end call; dual-SIM account picker when needed.

Design mockups the UI was built from:

| Incoming buzzer | In-call | Recents |
|---|---|---|
| ![Incoming buzzer](docs/screenshots/01-incoming-buzzer.png) | ![In-call](docs/screenshots/02-in-call.png) | ![Recents](docs/screenshots/03-recents.png) |

| Contacts | Buzzer dashboard | Buzzer settings |
|---|---|---|
| ![Contacts](docs/screenshots/04-contacts.png) | ![Buzzer dashboard](docs/screenshots/05-buzzer-dashboard.png) | ![Buzzer settings](docs/screenshots/06-buzzer-settings.png) |

## Build
    ./gradlew assembleRelease   # needs Android SDK (local.properties sdk.dir), JDK 17
Output: `app/build/outputs/apk/release/app-release.apk`.

To sign with your own key, create `keystore.properties` in the project root (gitignored):

    storeFile=app/your.keystore
    storePassword=...
    keyAlias=...
    keyPassword=...

Without it the release APK is signed with the local debug key. Same `applicationId`
(`com.arshaq.buzzmein`) + same signing key as the installed app = in-place upgrade,
keeping your rules and log.

## Install on a phone
Sideloaded apps on Android 15+ are blocked from becoming the Phone app ("App was denied
access"). Fix: Settings → Apps → Buzz Me In → ⋮ → Allow restricted settings, then retry.
Then open Buzz Me In → Buzzer tab, tap "Make default Phone app", and grant the
permissions (call log, contacts, phone, notifications).

## Undo
Settings → Apps → Default apps → Phone app → pick your original Phone app.
