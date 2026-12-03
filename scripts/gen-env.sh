#!/usr/bin/env bash
# Creates .env from .env.example with fresh random secrets. Refuses to overwrite an existing .env.
set -euo pipefail
cd "$(dirname "$0")/.."
[ -e .env ] && { echo ".env already exists; leaving it alone."; exit 0; }
cp .env.example .env
rand()  { openssl rand -base64 "$1" | tr -d '\n=+/' | cut -c1-"$2"; }
setv()  { sed -i.bak "s|^$1=.*|$1=$2|" .env; }
setv APP_DB_PASSWORD        "$(rand 24 24)"
setv REGISTRAR_DB_PASSWORD  "$(rand 24 24)"
setv REGISTRAR_API_KEY      "$(rand 36 40)"
setv OTP_HMAC_SECRET        "$(rand 48 48)"
setv DATA_ENCRYPTION_KEY    "$(openssl rand -base64 32)"
setv REDIS_PASSWORD         "$(rand 24 24)"
setv DEMO_STAFF_PASSWORD    "$(rand 20 16)a1"
rm -f .env.bak
echo ".env created. The demo staff password is in it (DEMO_STAFF_PASSWORD). Keep .env private."
