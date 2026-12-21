#!/bin/sh
# Renders synapse/homeserver.yaml.template to stdout.
# Required environment: DOMAIN BIND DATABASE MACAROON_SECRET FORM_SECRET REGISTRATION_SHARED_SECRET
set -eu
here=$(dirname "$0")
for v in DOMAIN BIND DATABASE MACAROON_SECRET FORM_SECRET REGISTRATION_SHARED_SECRET; do
	eval "val=\${$v:-}"
	[ -n "$val" ] || { echo "render-config.sh: $v is not set" >&2; exit 1; }
done
export DOMAIN BIND DATABASE MACAROON_SECRET FORM_SECRET REGISTRATION_SHARED_SECRET
awk '
	{
		line = $0
		n = split("DOMAIN BIND DATABASE MACAROON_SECRET FORM_SECRET REGISTRATION_SHARED_SECRET", keys, " ")
		for (i = 1; i <= n; i++) {
			token = "@@" keys[i] "@@"
			while ((p = index(line, token)) > 0)
				line = substr(line, 1, p - 1) ENVIRON[keys[i]] substr(line, p + length(token))
		}
		print line
	}
' "$here/synapse/homeserver.yaml.template"
