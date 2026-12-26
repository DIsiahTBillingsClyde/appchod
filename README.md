# Appchod

A chat app for friends where **talking normally is banned**. Say it with a GIF, a fake quote, a roast, a swear, an emoji riddle, a mad lib, or an AI remix that runs entirely on your phone.

- 🔒 End-to-end encrypted (built on [Matrix](https://matrix.org))
- 📵 No plain text, no address-book upload, no Google services, no ads, no tracking
- 🌶 Spicy mode: real swearing only when everyone in the chat opts in
- 🔞 Adults only (18+)
- 🆓 Free and open source (GPL-3.0-or-later); distributed on GitHub Releases and F-Droid

> **Status: early development (milestone M2).** Not ready for real use yet. The Matrix code has not yet been run on a real phone. See the [roadmap](docs/SPEC.md#3-features-by-milestone).

## What works today (milestone M2)

- 18+ age gate (stores only that you passed, never your birth date)
- Accounts on an Appchod server: sign up with an invite code, username and password. No email or phone number
- Friend requests by username or invite link, shared through Android's share sheet
- End-to-end encrypted 1:1 chats over Matrix
- The full message drawer: stickers, quotes, insults, swears, emoji riddles, mad libs and preset remixes
- 🌶 Spicy mode with mutual consent, synced between phones; spicy messages blur until tapped when it's off
- On-device safety filter on what you send, and again on what you receive
- Block, and report to your server's moderators (you choose which messages to share)
- Sign out (wipes the phone) and delete your account (erases what you sent from the server)
- A demo with pretend friends, no account needed
- The only permission is internet access

To run your own server, see [server/DEPLOY.md](server/DEPLOY.md).

## Try it

Every push to `main` builds test APKs. Open the repository's **Actions** tab, pick the latest **Android** run, and download **appchod-debug-apks** at the bottom of the page (you need to be signed in to GitHub). Unzip it and install `app-arm64-v8a-debug.apk` on your phone; Android will ask you to allow installing from your browser or file manager. These test builds are kept for 14 days.

## Build it

You need JDK 21 and the Android SDK with platform `android-37.2`.

```bash
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

To also run the account integration tests against a throwaway local Synapse (needs Python 3):

```bash
python3 -m venv /tmp/syn && /tmp/syn/bin/pip install matrix-synapse==1.166.0
server/dev/run-local-synapse.sh /tmp/syn-data /tmp/syn/bin/python
APPCHOD_TEST_HOMESERVER=http://127.0.0.1:8008 APPCHOD_TEST_INVITE_TOKEN=$(cat /tmp/syn-data/registration_token) ./gradlew :app:testDebugUnitTest
```

There is one APK per CPU type in `app/build/outputs/apk/debug/`; most phones need `app-arm64-v8a-debug.apk`. Install it with `adb install` or by copying it to your phone.

## Documentation

| Topic | Document |
|---|---|
| Product spec, decisions and roadmap | [docs/SPEC.md](docs/SPEC.md) |
| Threat model | [docs/security/THREAT_MODEL.md](docs/security/THREAT_MODEL.md) |
| Compliance register | [docs/governance/COMPLIANCE.md](docs/governance/COMPLIANCE.md) |
| Data map and retention | [docs/governance/DATA_MAP.md](docs/governance/DATA_MAP.md) |
| Moderation policy | [docs/governance/MODERATION_POLICY.md](docs/governance/MODERATION_POLICY.md) |
| AI remix policy | [docs/governance/AI_POLICY.md](docs/governance/AI_POLICY.md) |
| Incident response | [docs/governance/INCIDENT_RESPONSE.md](docs/governance/INCIDENT_RESPONSE.md) |
| Project governance | [docs/governance/GOVERNANCE.md](docs/governance/GOVERNANCE.md) |
| Privacy policy, terms, community guidelines (drafts) | [legal/](legal/) |
| Reporting a vulnerability | [SECURITY.md](SECURITY.md) |
| Contributing | [CONTRIBUTING.md](CONTRIBUTING.md) |

## Licence

Copyright © 2026 the Appchod contributors. Licensed under the [GNU General Public License v3.0 or later](LICENSE).
