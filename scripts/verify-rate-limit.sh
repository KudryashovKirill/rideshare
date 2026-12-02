#!/usr/bin/env bash
set -euo pipefail

GATEWAY_URL="${GATEWAY_URL:-http://localhost:8088}"
RIDE_ID="${RIDE_ID:-a6e1edbb-91dd-4764-b7f3-60749b639794}"

if [[ -z "${SESSION_COOKIE:-}" ]]; then
  echo "Ошибка: задай переменную SESSION_COOKIE"
  exit 1
fi

echo "=== Проверка Rate Limiter (5 быстрых запросов подряд) ==="
for i in {1..5}; do
  body=$(curl -sS -H "Cookie: SESSION=${SESSION_COOKIE}" "${GATEWAY_URL}/api/rides/${RIDE_ID}/audit")
  echo "Запрос #$i -> $body"
done

echo "Ждём 31 секунду до обновления окна лимитера..."
sleep 31

recovered=$(curl -sS -H "Cookie: SESSION=${SESSION_COOKIE}" "${GATEWAY_URL}/api/rides/${RIDE_ID}/audit")
echo "После обновления периода -> $recovered"