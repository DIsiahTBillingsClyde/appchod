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
| D3 | Finding friends | Usernames, expiring invite links and QR codes | No address-book upload, no Google account |
| D4 | AI remix | On-device open-weight model (Apache-2.0 licensed) run with llama.cpp, downloaded on first use; preset templates when the phone can't run it | Free for users and for the project; nothing the user types leaves the phone |
| D5 | Licence | GPL-3.0-or-later | Improvements stay open |
| D6 | Encryption | End-to-end encrypted by default (Matrix Olm/Megolm) | Strongest privacy; moderation works on user reports |
| D7 | Age | 18+ only | Swearing, plus several laws treat under-18s as children |
| D8 | Launch region | Worldwide | See [COMPLIANCE.md](governance/COMPLIANCE.md) |
| D9 | Push notifications | UnifiedPush (no Google Firebase) | Required for F-Droid |
| D10 | Media uploads | **None in v1**. GIFs come from a GIF provider; there is no photo, video or file upload | Removes the largest abuse risk (illegal imagery) |
| D11 | Google services | None | F-Droid and privacy |

## 3. Features by milestone

### M1: Foundation (this milestone)
- Repository, licence, governance, security and legal drafts, CI with security scanning.
- Android app skeleton: theme, age gate, chat UI with the message drawer, content packs, spicy mode, on-device safety filter, preset remix engine.
- Chats are local and simulated (no server yet) so the UI can be tested.

### M2: Real messaging
- Matrix login and registration (username and password; recovery email optional).
- Invite links and QR codes; friend requests by username.
- 1:1 and small group chats, end-to-end encrypted.
- Spicy mode synced per chat (see section 5).
- Block, mute, report (report includes the messages the reporter chooses to share).
- Account deletion in the app (Matrix deactivation with erase).

### M3: GIFs, push and remix
- GIF search through our server's proxy, so the GIF provider never sees users' IP addresses.
- UnifiedPush notifications.
- On-device AI remix with a verified model download.

### M4: Launch readiness
- Homeserver hardening and deployment guide.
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

- **Event format.** Each message is a Matrix event of type `app.appchod.message` with `kind`, the content fields for that kind, a `spicy` flag and a plain `body` fallback for other Matrix clients.
- **Plain text from other clients.** Someone could send a normal `m.text` message from another Matrix app. Appchod doesn't show it; it shows "📵 Someone tried to talk normally".
- **Interfaces first.** `ChatRepository` and `RemixEngine` are interfaces, so the M1 in-memory versions can be swapped for Matrix and llama.cpp without touching the UI.

## 5. Guardrails

| Guardrail | How it works |
|---|---|
| Adults only | Self-declared date of birth at signup. Only "is 18+" and the date it was confirmed are stored, never the birth date. |
| No strangers | You can only chat with someone after an accepted invite link, QR scan or username request. Invite links expire after 7 days or one use. |
| Spicy mode | Off by default. In a chat it is on only while **every** member has switched it on. Spicy messages sent to someone with it off show blurred, tap to reveal. Real swears are hidden from the drawer while it's off. |
| Curated content | Every pack entry is reviewed before merge ([MODERATION_POLICY.md](governance/MODERATION_POLICY.md)). Hate against protected groups, slurs, threats and sexual content are never accepted. |
| AI remix safety | Fixed style prompts; the model output passes the on-device safety filter (slurs, hate, threats, length limit) before it can be sent; remixes are always labelled "AI remix"; per-minute rate limit. |
| Block, mute, report | On every chat and every message. |
| Anti-spam | Server limits on registrations, invites, friend requests and messages per minute. Registration is invite-only at launch. |
| No uploads | v1 has no user media upload at all. |

## 6. Open questions

1. Homeserver hosting provider and region (affects data-transfer terms in the privacy policy).
2. Legal operator: individual or company (affects terms, liability and the named contacts).
3. GIF provider: GIPHY or Tenor, after checking their current API terms for a privacy-preserving proxy.
4. UK Online Safety Act age-assurance requirements for an 18+ service (see COMPLIANCE.md).
