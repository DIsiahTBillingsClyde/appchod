#!/bin/sh
# One-time setup on the server host. Run from the server/ directory after
# creating .env. Generates secrets with the system CSPRNG; they never leave
# this machine. Safe to re-run: existing secrets are kept.
set -eu
cd "$(dirname "$0")"
[ -f .env ] || { echo "Create .env from .env.example first." >&2; exit 1; }
. ./.env
umask 077
mkdir -p secrets
gen() { [ -s "secrets/$1" ] || openssl rand -hex 32 > "secrets/$1"; }
gen postgres_password
gen macaroon_secret
gen form_secret
gen registration_shared_secret

DOMAIN=$APPCHOD_DOMAIN BIND=0.0.0.0 \
DATABASE="  name: psycopg2
  args:
    user: synapse
    password: \"$(cat secrets/postgres_password)\"
    dbname: synapse
    host: postgres
    cp_min: 2
    cp_max: 10" \
MACAROON_SECRET=$(cat secrets/macaroon_secret) \
FORM_SECRET=$(cat secrets/form_secret) \
REGISTRATION_SHARED_SECRET=$(cat secrets/registration_shared_secret) \
	./render-config.sh > synapse/homeserver.yaml
chmod 600 synapse/homeserver.yaml

# Synapse runs as uid 991 inside its image.
docker compose run --rm --no-deps --entrypoint python synapse \
	-m synapse.app.homeserver --config-path /data/homeserver.yaml --generate-keys
docker compose run --rm --no-deps --entrypoint chown synapse -R 991:991 /data
echo "Done. Start with: docker compose up -d"
