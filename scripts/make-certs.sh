#!/usr/bin/env bash
# Creates a locally trusted HTTPS certificate for https://localhost with mkcert (https://github.com/FiloSottile/mkcert).
set -euo pipefail
command -v mkcert >/dev/null || { echo "Install mkcert first (see README)."; exit 1; }
cd "$(dirname "$0")/.."
mkcert -install
mkdir -p nginx/certs
mkcert -cert-file nginx/certs/localhost.pem -key-file nginx/certs/localhost-key.pem localhost 127.0.0.1 ::1
echo "Done. Certificate files are in nginx/certs (they are git-ignored; never commit them)."
