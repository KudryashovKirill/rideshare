#!/usr/bin/env bash
set -euo pipefail

COUNT="${1:-30}"
INTERVAL_MS="${2:-200}"
SERVICE_URL="${3:-http://localhost:8081}"
ISSUER="${4:-http://localhost:8085/realms/rideshare}"

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
TOKEN=$("$SCRIPT_DIR/get-service-token.sh" "$ISSUER")

# Принудительная локаль C гарантирует точку вместо запятой
INTERVAL_SEC=$(LC_ALL=C awk -v ms="$INTERVAL_MS" 'BEGIN {printf "%.3f", ms/1000}' | tr ',' '.')

for ((i=1; i<=COUNT; i++)); do
  RIDE_ID=$(uuidgen | tr '[:upper:]' '[:lower:]')
  REQ_ID=$(uuidgen | tr '[:upper:]' '[:lower:]')

  STATUS=$(curl -s -o /dev/null -w "%{http_code}" \
    -H "Authorization: Bearer $TOKEN" \
    -H "X-Request-ID: $REQ_ID" \
    "$SERVICE_URL/api/audit/rides/$RIDE_ID")

  if [ "$INTERVAL_MS" -gt 0 ] 2>/dev/null; then
    sleep "$INTERVAL_SEC"
  fi
done

echo "Трафик сгенерирован: $COUNT запросов."