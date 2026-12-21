#!/usr/bin/env bash
set -euo pipefail

GATEWAY_URL="${GATEWAY_URL:-http://localhost:8088}"
USERNAME="${1:-editor}"
PASSWORD="${2:-${EDITOR_PASSWORD:?Set EDITOR_PASSWORD}}"

COOKIE_JAR=$(mktemp)
trap 'rm -f "$COOKIE_JAR"' EXIT

LOGIN_HTML=$(curl -fsSL -c "$COOKIE_JAR" -b "$COOKIE_JAR" "${GATEWAY_URL}/oauth2/authorization/keycloak")
ACTION_URL=$(echo "$LOGIN_HTML" | grep -oE 'action="[^"]+"' | head -n1 | sed -E 's/^action="|"$//g; s/&amp;/\&/g')

if [[ -z "$ACTION_URL" ]]; then
  echo "Ошибка: не удалось получить форму логина Keycloak." >&2
  exit 1
fi

curl -sSL -c "$COOKIE_JAR" -b "$COOKIE_JAR" \
  -X POST "$ACTION_URL" \
  --data-urlencode "username=${USERNAME}" \
  --data-urlencode "password=${PASSWORD}" >/dev/null

SESSION_VAL=$(awk '$6 == "SESSION" {print $7}' "$COOKIE_JAR" | tail -n1)

if [[ -z "$SESSION_VAL" ]]; then
  echo "Ошибка: кука SESSION не получена (проверь логин и пароль)." >&2
  exit 1
fi

echo "$SESSION_VAL"
