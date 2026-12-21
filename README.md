# Appchod

A chat app for friends where **talking normally is banned**. Say it with a GIF, a fake quote, a roast, a swear, an emoji riddle, a mad lib, or an AI remix that runs entirely on your phone.

- 🔒 End-to-end encrypted (built on [Matrix](https://matrix.org))
- 📵 No plain text, no address-book upload, no Google services, no ads, no tracking
- 🌶 Spicy mode: real swearing only when everyone in the chat opts in
- 🔞 Adults only (18+)
- 🆓 Free and open source (GPL-3.0-or-later); distributed on GitHub Releases and F-Droid

> **Status: early development (milestone M1).** Not ready for real use yet. See the [roadmap](docs/SPEC.md#3-features-by-milestone).

## What works today (milestone M1)

- 18+ age gate (stores only that you passed, never your birth date)
- Simulated friends who reply with stickers, roasts, quotes and swears
- The full message drawer: stickers, quotes, insults, swears, emoji riddles, mad libs and preset remixes
- 🌶 Spicy mode with mutual consent; spicy messages blur until tapped when it's off
- On-device safety filter for remixes and mad libs (blocks hate, threats and, outside spicy mode, swearing)
- Long-press to report, block from the chat menu (recorded on the phone for now)
- No internet permission at all yet: nothing leaves your phone

Real accounts and end-to-end encrypted chat over Matrix come in M2.

## Build it

You need JDK 21 and the Android SDK with platform `android-37.2`.

```bash
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Install it with `adb install` or by copying it to your phone.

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
