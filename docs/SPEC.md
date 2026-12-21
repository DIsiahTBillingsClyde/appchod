# Appchod product and technical spec

Status: **v0.1 draft**. This file is the project roadmap. Change it with a pull request when a decision changes.

## 1. What Appchod is

Appchod is an open-source Android chat app for friends where **plain text is banned**. People talk only through:

| Message kind | What it is |
|---|---|
| GIF | Picked from a GIF search (GIPHY or Tenor) |
| Quote | Real, misattributed or invented quotes from curated packs |
| Insult | Roasts from curated packs |
| Swear | Fake swears ("Son of a biscuit!") and, in spicy chats, real ones |
| Emoji riddle | Emoji combos with a hidden meaning |
| Mad lib | Templates whose blanks you fill by tapping through word lists |
| AI remix | You type what you mean; an AI model **on your phone** rewrites it in a style (Shakespearean, pirate, nature documentary...). Only the rewrite is sent. |

It is adults only (18+), invite-based (no strangers), and distributed as an APK on GitHub Releases and through F-Droid.

## 2. Decisions

| # | Decision | Choice | Why |
|---|---|---|---|
| D1 | Platform and language | Android, Kotlin, Jetpack Compose | Native, F-Droid friendly |
| D2 | Messaging backend | [Matrix](https://matrix.org) protocol, via `matrix-rust-sdk` on the client and a self-hosted homeserver | Proven end-to-end encryption and federation; we don't write our own crypto |
| D3 | Finding friends | Usernames and invite links (`https://matrix.to/#/@you:server`); every add is a friend request the other person accepts. QR codes in M3 | No address-book upload, no Google account. Links don't expire: that would need a server component; blocking stops unwanted requests |
| D4 | AI remix | On-device open-weight model (Apache-2.0 licensed) run with llama.cpp, downloaded on first use; preset templates when the phone can't run it | Free for users and for the project; nothing the user types leaves the phone |
| D5 | Licence | GPL-3.0-or-later | Improvements stay open |
| D6 | Encryption | End-to-end encrypted by default (Matrix Olm/Megolm) | Strongest privacy; moderation works on user reports |
| D7 | Age | 18+ only | Swearing, plus several laws treat under-18s as children |
| D8 | Launch region | Worldwide | See [COMPLIANCE.md](governance/COMPLIANCE.md) |
| D9 | Push notifications | UnifiedPush (no Google Firebase) | Required for F-Droid |
| D10 | Media uploads | **None in v1**. GIFs come from a GIF provider; there is no photo, video or file upload | Removes the largest abuse risk (illegal imagery) |
| D11 | Google services | None | F-Droid and privacy |

## 3. Features by milestone

### M1: Foundation (done)
- Repository, licence, governance, security and legal drafts, CI with security scanning.
- Android app skeleton: theme, age gate, chat UI with the message drawer, content packs, spicy mode, on-device safety filter, preset remix engine.
- Chats are local and simulated (no server yet) so the UI can be tested.

### M2: Real messaging (done)
- Hardened homeserver in `server/`: Synapse, Postgres and Caddy in Docker Compose, with a deployment guide ([server/DEPLOY.md](../server/DEPLOY.md)). Moved forward from M4.
- Sign-up with a server invite code, username and password. **No email or phone at all**, so there is no password reset: a forgotten password means a new account.
- Sign-in through matrix-rust-sdk; the session is kept in an Android Keystore-encrypted vault, and the SDK's database is encrypted with a random passphrase.
- Friend requests by username or invite link, shared through the Android share sheet; `appchod://add/…` links open the app.
- 1:1 chats, end-to-end encrypted.
- Spicy mode synced per chat as room state (see section 4).
- Block (Matrix ignore) and report (the reporter's phone copies the chosen messages into the report, because the server can't read them).
- Account deletion in the app (Matrix deactivation with erase), plus sign-out that wipes the phone.
- A demo mode with pretend friends stays available without an account.

Moved to M3: group chats, mute, QR codes, a "trust this device" flow for using several phones.

**Not yet run on a phone.** The Matrix SDK ships only Android native libraries, so the Matrix code is compile-checked in CI; the account API is tested against a real Synapse.

### M3: GIFs, push and remix
- GIF search through our server's proxy, so the GIF provider never sees users' IP addresses.
- UnifiedPush notifications.
- On-device AI remix with a verified model download.

### M4: Launch readiness
- Moderator audit log and two-factor sign-in for admins.
- Reproducible builds, F-Droid metadata, signed GitHub releases.
- Legal review of the policies in `legal/`, then publication.
- Independent security review.

## 4. Architecture

```
┌──────────── Android app ────────────┐          ┌──────── Appchod server ────────┐
│ Compose UI                           │          │ Matrix homeserver (Synapse)    │
│  ├─ Message drawer (packs, mad libs) │  HTTPS   │  - invite-only registration    │
│  ├─ Remix engine ── llama.cpp (JNI)  │ ───────► │  - retention policy            │
│  └─ Safety filter (on device)        │  Matrix  │  - rate limits                 │
│ ChatRepository                       │  C-S API │ GIF proxy (strips IP, no logs) │
│  └─ matrix-rust-sdk (E2EE)           │          │ UnifiedPush gateway            │
│ Content packs (bundled JSON)         │          │ Report inbox for moderators    │
└──────────────────────────────────────┘          └────────────────────────────────┘
```

- **Event format.** Each message is an ordinary encrypted `m.room.message` (`msgtype: m.text`) whose `body` is a readable fallback for other Matrix apps. The real message sits beside it under `app.appchod.message`: `{"v": 1, "kind": "quote", "text": "…", "detail": "…", "spicy": false}` (`AppchodWire.kt`). Incoming payloads are untrusted: lengths are capped, unknown kinds are rejected, and the safety filter runs again on receipt.
- **Plain text from other clients.** A message without the `app.appchod.message` key came from another Matrix app. Appchod doesn't show its text; it shows "📵 Tried to talk normally".
- **Spicy consent.** One state event per member: type `app.appchod.spicy`, state key = their user ID, content `{"on": true}`. Only an event whose sender is its own state key counts, so nobody can switch it on for someone else. State events aren't end-to-end encrypted, so the server sees these switches.
- **Friends.** A friend is a direct, encrypted room created with the `trusted_private_chat` preset and one invitee. Accepting the request is joining the room.
- **Interfaces first.** `ChatRepository` and `RemixEngine` are interfaces, so the M1 in-memory versions can be swapped for Matrix and llama.cpp without touching the UI.

## 5. Guardrails

| Guardrail | How it works |
|---|---|
| Adults only | Self-declared date of birth at signup. Only "is 18+" and the date it was confirmed are stored, never the birth date. |
| No strangers | You can only chat with someone after they accept your friend request (sent by username or invite link). Until then they can't message you and you see nothing of theirs. The server has no user directory, and profiles are visible only to people who share a chat. |
| Spicy mode | Off by default. In a chat it is on only while **every** member has switched it on. Spicy messages sent to someone with it off show blurred, tap to reveal. Real swears are hidden from the drawer while it's off. |
| Curated content | Every pack entry is reviewed before merge ([MODERATION_POLICY.md](governance/MODERATION_POLICY.md)). Hate against protected groups, slurs, threats and sexual content are never accepted. |
| AI remix safety | Fixed style prompts; the model output passes the on-device safety filter (slurs, hate, threats, length limit) before it can be sent; remixes are always labelled "AI remix"; per-minute rate limit. |
| Block, report | Block and report on every chat; report on every message (long-press). Mute arrives in M3. |
| Anti-spam | Server limits on registrations, invites, friend requests and messages per minute. Registration is invite-only at launch. |
| No uploads | v1 has no user media upload at all. |

## 6. Open questions

1. Homeserver hosting provider and region (affects data-transfer terms in the privacy policy).
2. Legal operator: individual or company (affects terms, liability and the named contacts).
3. GIF provider: GIPHY or Tenor, after checking their current API terms for a privacy-preserving proxy.
4. UK Online Safety Act age-assurance requirements for an 18+ service (see COMPLIANCE.md).
