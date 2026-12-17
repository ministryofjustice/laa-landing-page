#!/usr/bin/env bash
# Runs the SSO test app locally. Reads only AZURE_CLIENT_SECRET from the repo's .env (which is not valid shell
# to source as a whole) and everything else from sso-test-app/.env.local.
set -euo pipefail

root="$(cd "$(dirname "$0")/.." && pwd)"

set -a
# shellcheck disable=SC1091
source "$root/sso-test-app/.env.local"
set +a

if [ -z "${AZURE_CLIENT_SECRET:-}" ]; then
  AZURE_CLIENT_SECRET="$(grep -E '^AZURE_CLIENT_SECRET=' "$root/.env" | head -1 | cut -d= -f2- | sed -E 's/^"(.*)"$/\1/')"
  export AZURE_CLIENT_SECRET
fi

if [ -z "$AZURE_CLIENT_SECRET" ]; then
  echo "AZURE_CLIENT_SECRET is not set and was not found in $root/.env" >&2
  exit 1
fi

cd "$root"
exec ./gradlew :sso-test-app:bootRun
