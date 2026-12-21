# Threat model

Version 0.1. Review at every milestone and whenever a feature adds data, media or a new network connection.

## Assets (what we protect)
1. Message content and who talks to whom.
2. Account credentials and encryption keys.
3. The app-signing key and the release pipeline.
4. The homeserver and its database.
5. Users' safety from harassment and harmful content.

## Who might attack
| Actor | Goal |
|---|---|
| Outsider on the network | Read or tamper with traffic |
| Malicious user | Harass, spam, send illegal content, get around spicy mode or blocks |
| Attacker of the server | Steal data, take over accounts |
| Supply-chain attacker | Ship malicious code through a dependency, CI or a fake release |
| Someone with the victim's unlocked phone | Read chats |
| The server operator (us) | We design so that even we can't read messages |

## Threats and mitigations (STRIDE)

| # | Threat | Mitigation | Milestone |
|---|---|---|---|
| T1 | **Spoofing:** account takeover through password guessing | Strong-password rules, server rate limits on login, optional recovery email; device verification in Matrix | M2 |
| T2 | **Spoofing:** fake Appchod APK | Releases signed with an offline key; checksums published; F-Droid builds from source; signing fingerprint published in README | M4 |
| T3 | **Tampering:** traffic changed in transit | TLS 1.2+ only, no cleartext traffic (network security config), E2EE with message authentication | M1 (config), M2 |
| T4 | **Tampering:** malicious AI model file | Model SHA-256 checked against a value in the app before loading | M3 |
| T5 | **Repudiation:** moderator abuse | Moderator actions written to an audit log | M4 (moved from M2: Synapse keeps no admin audit log) |
| T6 | **Information disclosure:** server breach | E2EE means the server holds only ciphertext; short retention (DATA_MAP.md); encrypted disks; minimal personal data | M2 |
| T7 | **Information disclosure:** data left on a lost phone | Encrypted local storage via the Matrix SDK's encrypted store; Android backup disabled for app data; optional app lock (M3) | M1 (backup), M2 |
| T8 | **Information disclosure:** GIF provider learns user IPs and searches | GIF search goes through our no-log proxy | M3 |
| T9 | **Information disclosure:** secrets in the repo or APK | No API keys in the app; secret scanning in CI and on GitHub | M1 |
| T10 | **Denial of service:** spam and flooding | Invite-only registration at launch; per-user rate limits for messages, invites and friend requests | M2 |
| T11 | **Elevation of privilege:** server admin panel exposed | Admin API never forwarded by the reverse proxy (`server/Caddyfile`); used only inside the server. 2FA for admins in M4 | M2 (proxy), M4 (2FA) |
| T12 | **Abuse:** harassment by a known contact | Block (Matrix ignore: the server stops delivering their messages and invites) and report on every chat. Mute in M3 | M2 |
| T13 | **Abuse:** explicit content to someone who didn't opt in | Spicy needs every member's consent; spicy messages blur for others; filter blocks profanity in non-spicy AI remixes | M1 |
| T14 | **Abuse:** illegal imagery | No user media uploads in v1; GIF provider's content rating filter | M1, M3 |
| T15 | **Abuse:** AI remix used to produce hate or threats | Fixed prompts, on-device output filter, labelling, reporting (AI_POLICY.md) | M1 filter, M3 model |
| T16 | **Supply chain:** compromised dependency or GitHub Action | Pinned versions, Dependabot, dependency review on pull requests, CodeQL, read-only default CI token; Gradle checksum verification at M4 | M1, M4 |
| T17 | **Supply chain:** another Matrix client bypasses "no plain text" rules | Accepted risk: it's a fun rule, not a security boundary. Plain `m.text` events are hidden in Appchod | M2 |
| T18 | **Spoofing:** a chat member switches spicy mode on for someone else | Matrix lets any member with power write any state key, so the app counts a spicy event only when its sender is its own state key (`SpicyWire.consent`, unit-tested) | M2 |
| T19 | **Tampering:** a modified client sends malformed or hateful payloads | Every incoming `app.appchod.message` is parsed as untrusted: lengths capped, unknown kinds rejected, newer versions shown as unsupported, hate and threats hidden, swears forced behind spicy consent (`AppchodWire.decode`) | M2 |
| T20 | **Abuse:** friend-request spam through a leaked invite link | Every add is a request the other person must accept; nothing of the sender's shows until then; per-user invite rate limits on the server; block stops further invites. Links can't be revoked (no server component) | M2 |
| T21 | **Information disclosure:** username enumeration | `/register/available` reveals whether a name exists (needed for sign-up and adding friends). No user directory; profiles visible only to people who share a room; registration and lookup rate-limited | Accepted, M2 |
| T22 | **Information disclosure:** stolen session token on a rooted or backed-up phone | Session and SDK database passphrase encrypted with a non-exportable Android Keystore key, stored in `noBackupFilesDir`; backups disabled; sign-out wipes keys and stores | M2 |
| T23 | **Information disclosure:** credentials sent to the wrong server | HTTPS only (plain HTTP only to this phone for development); redirects not followed for authenticated calls; homeserver URL can't contain credentials | M2 |
| T24 | **Denial of service:** hostile server sends huge replies | Account API reads at most 256 KB per reply, with 20-second timeouts | M2 |

## Accepted risks
- A recipient can screenshot or copy messages. No app can prevent this.
- Self-declared age can be lied about. See the open question on age assurance in COMPLIANCE.md.
- Metadata (who talks to whom, when) is visible to the homeserver for routing. It is kept for 90 days.
- Spicy-mode switches are room state, which Matrix doesn't encrypt, so the server operator can see who turned spicy on in which chat.
- Reported messages are copied into the report in readable form. That is the point of a report on an encrypted service; the reporter chooses which messages.
