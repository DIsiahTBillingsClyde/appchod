#!/bin/sh
# Starts a throwaway Synapse on http://127.0.0.1:8008 with SQLite, using the
# same configuration template as production. Used by the client integration
# tests (app/src/test/.../AccountApiIntegrationTest.kt) locally and in CI.
#
# Usage: server/dev/run-local-synapse.sh <work-dir> [python]
# Needs: pip install matrix-synapse==1.166.0 (in the python you pass).
# Prints the admin access token file path when ready.
set -eu
here=$(cd "$(dirname "$0")/.." && pwd)
work=${1:?work dir}
py=${2:-python3}
mkdir -p "$work"
work=$(cd "$work" && pwd)
rnd() { "$py" -c 'import secrets; print(secrets.token_hex(32))'; }

DOMAIN=localhost BIND=127.0.0.1 \
DATABASE="  name: sqlite3
  args:
    database: $work/homeserver.db" \
MACAROON_SECRET=$(rnd) FORM_SECRET=$(rnd) REGISTRATION_SHARED_SECRET=$(rnd) \
	"$here/render-config.sh" \
	| sed -e "s#/data/#$work/#g" -e 's#"https://localhost/"#"http://127.0.0.1:8008/"#' \
	> "$work/homeserver.yaml"
# Tests register several accounts quickly; relax only the limits they hit.
cat >> "$work/homeserver.yaml" <<YAML
rc_registration: {per_second: 100, burst_count: 100}
rc_registration_token_validity: {per_second: 100, burst_count: 100}
rc_login: {address: {per_second: 100, burst_count: 100}, account: {per_second: 100, burst_count: 100}, failed_attempts: {per_second: 100, burst_count: 100}}
rc_message: {per_second: 100, burst_count: 100}
rc_invites: {per_room: {per_second: 100, burst_count: 100}, per_user: {per_second: 100, burst_count: 100}, per_issuer: {per_second: 100, burst_count: 100}}
YAML
cp "$here/synapse/log.config" "$work/log.config"
sed -i 's/level: INFO/level: WARNING/' "$work/log.config"

"$py" -m synapse.app.homeserver --config-path "$work/homeserver.yaml" --generate-keys >/dev/null
"$py" -m synapse.app.homeserver --config-path "$work/homeserver.yaml" --daemonize

for _ in $(seq 1 60); do
	curl -sf http://127.0.0.1:8008/_matrix/client/versions >/dev/null && break
	sleep 1
done
curl -sf http://127.0.0.1:8008/_matrix/client/versions >/dev/null || { echo "Synapse did not start" >&2; exit 1; }

# Create an admin, then a registration token for the tests.
secret=$(sed -n 's/^registration_shared_secret: "\(.*\)"/\1/p' "$work/homeserver.yaml")
"$py" - "$work" "$secret" <<'PY'
import hashlib, hmac, json, secrets, sys, urllib.request
work, secret = sys.argv[1], sys.argv[2]
base = "http://127.0.0.1:8008/_synapse/admin/v1/register"
nonce = json.load(urllib.request.urlopen(base))["nonce"]
user, pw = "appchod-ops", secrets.token_hex(16)
mac = hmac.new(secret.encode(), b"\x00".join([nonce.encode(), user.encode(), pw.encode(), b"admin"]), hashlib.sha1).hexdigest()
req = urllib.request.Request(base, json.dumps({"nonce": nonce, "username": user, "password": pw, "admin": True, "mac": mac}).encode(), {"Content-Type": "application/json"})
token = json.load(urllib.request.urlopen(req))["access_token"]
open(f"{work}/admin_token", "w").write(token)
req = urllib.request.Request("http://127.0.0.1:8008/_synapse/admin/v1/registration_tokens/new",
    json.dumps({"uses_allowed": None}).encode(), {"Content-Type": "application/json", "Authorization": f"Bearer {token}"})
open(f"{work}/registration_token", "w").write(json.load(urllib.request.urlopen(req))["token"])
PY
echo "$work"
