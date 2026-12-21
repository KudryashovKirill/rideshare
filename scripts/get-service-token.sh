#!/usr/bin/env bash
set -euo pipefail

ISSUER="${1:-http://localhost:8085/realms/rideshare}"
CLIENT_ID="${2:-rideshare-service-client}"
CLIENT_SECRET="${3:-${SERVICE_CLIENT_SECRET:?Set SERVICE_CLIENT_SECRET}}"

token=$(curl -s -X POST "$ISSUER/protocol/openid-connect/token" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=client_credentials" \
  -d "client_id=$CLIENT_ID" \
  --data-urlencode "client_secret=$CLIENT_SECRET" | jq -r '.access_token // empty')

if [ -z "$token" ]; then
  echo "Ошибка: Не удалось получить M2M токен от Keycloak" >&2
  exit 1
fi

echo "$token"
