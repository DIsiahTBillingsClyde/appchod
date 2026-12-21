# Changelog

## Unreleased (0.1.0-dev)

### Added (M2: real messaging)
- `server/`: hardened Synapse + Postgres + Caddy setup with invite-only sign-up, no federation, no user
  directory, 90-day retention, tight rate limits, and a deployment guide.
- Sign-up with an invite code, sign-in, sign-out and account deletion with erase.
- Friend requests by username or invite link; `appchod://add/` links.
- End-to-end encrypted 1:1 chats through matrix-rust-sdk, with the `app.appchod.message` wire format.
- Spicy consent synced as room state; block (ignore) and report to the server's moderators.
- Session vault encrypted with an Android Keystore key; encrypted SDK database.
- Messages typed in other Matrix apps show as "📵 Tried to talk normally".
- One APK per CPU type.
- CI: account API integration tests against a real Synapse.

### Added (M1)
- Project governance, security, compliance and legal foundation.
- Android app skeleton (Kotlin, Jetpack Compose): age gate, simulated chats, message drawer with
  stickers, quotes, insults, swears, emoji riddles, mad libs and preset remixes.
- Spicy mode with mutual consent.
- On-device safety filter with content-pack validation in CI.
- CI: unit tests, lint, debug and release builds, CodeQL, dependency review, Dependabot.
