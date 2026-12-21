# Running an Appchod homeserver

Appchod talks to a [Synapse](https://github.com/element-hq/synapse) Matrix homeserver. This folder holds a hardened setup: Synapse, Postgres and Caddy (automatic HTTPS) in Docker Compose. One server is one closed community. Federation is off.

> Synapse is licensed under AGPL-3.0. If you change Synapse's code and run it for others, you must offer them your changed source. This setup uses the unmodified image.

## What this setup does

| Area | Setting | Why |
| --- | --- | --- |
| Sign-up | Invite tokens only (`registration_requires_token`), no email or phone | Slows down spam and bots. Collects no contact details |
| Discovery | No user directory, no public rooms, profiles visible only to people who share a room | Nobody can browse or scrape members. Friends add each other by exact username or invite link |
| Encryption | On by default for every new room | Server can't read messages |
| Federation | Off (`federation_domain_whitelist: []`, no federation listener) | Smaller attack surface. Moderation stays in one place |
| Retention | Events 90 days, media 90 days, IP addresses 14 days, redacted content 7 days | Matches `docs/governance/DATA_MAP.md` |
| Logs | Access logs (with IPs) suppressed | IPs live only in the 14-day table |
| Admin API | Not exposed by Caddy | Reach it only through an SSH tunnel |
| Presence, URL previews, stats reporting, metrics | Off | Less data collected and less sent out |
| Rate limits | Tighter than defaults for messages, sign-up, login and invites | Abuse resistance |
| Containers | Pinned by digest, no new privileges, dropped capabilities, Postgres on an internal network with no internet route | Container hardening |

## Before you start

- A Linux server with Docker Engine and the Compose plugin, and a domain name pointing at it (A/AAAA records).
- Ports 80 and 443 open. Nothing else needs to be open apart from SSH.
- Check the local law for where the server runs and who uses it. See `docs/governance/COMPLIANCE.md`: you are the data controller and must name a grievance officer (India) and a contact point (EU DSA).

## Install

```bash
git clone https://github.com/DIsiahTBillingsClyde/appchod.git
cd appchod/server
cp .env.example .env    # then set APPCHOD_DOMAIN and APPCHOD_ADMIN_EMAIL
./setup.sh              # generates secrets in secrets/ and synapse/homeserver.yaml
docker compose up -d
curl https://$APPCHOD_DOMAIN/_matrix/client/versions
```

`secrets/`, `.env` and the generated `synapse/` files are in `.gitignore`. Back up `secrets/`, `synapse/*.signing.key` and the Postgres volume. Encrypt the backups. Backups must also respect the 90-day retention: keep them no longer than 30 days.

## Admin tasks

Run admin commands inside the container network, so the admin API never leaves the server:

```bash
docker compose exec synapse register_new_matrix_user -c /data/homeserver.yaml --admin http://localhost:8008
```

Give the admin access token only to people on the moderation rota. Then, with `TOKEN` set to that token:

- **Make invite tokens**: `POST /_synapse/admin/v1/registration_tokens/new` with `{"uses_allowed": 10, "expiry_time": <ms>}`.
- **Read reports**: `GET /_synapse/admin/v1/event_reports` and `GET /_synapse/admin/v1/user_reports` . Event content is encrypted, so reporters' phones attach the reported messages in clear text inside the report reason. See `docs/governance/MODERATION_POLICY.md`.
- **Suspend or deactivate an account**: `PUT /_synapse/admin/v1/suspend/{userId}` or `POST /_synapse/admin/v1/deactivate/{userId}` with `{"erase": true}`.
- **Answer a data access request (GDPR, DPDP)**: `docker compose exec synapse python -m synapse.app.admin_cmd -c /data/homeserver.yaml export-data @user:domain --output-directory /data/export-user`. Message content in the export is encrypted; only the user's phone can read it.

## Updating

Dependabot opens pull requests for new image digests. Before merging one, read the [Synapse release notes](https://github.com/element-hq/synapse/releases) for security fixes and breaking changes. Then:

```bash
git pull && docker compose pull && docker compose up -d
```

Dependabot never proposes a new **major** Postgres version: those need a dump and restore (`pg_dumpall`, then start the new version on an empty volume and load the dump). Plan that by hand.

Security releases of Synapse should be applied within 72 hours (`docs/governance/INCIDENT_RESPONSE.md`).

## Testing locally

`dev/run-local-synapse.sh <dir>` starts a throwaway Synapse on `http://127.0.0.1:8008` with SQLite and the same template. The client integration tests use it, locally and in CI.
