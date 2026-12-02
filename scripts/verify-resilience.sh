#!/usr/bin/env bash
set -euo pipefail
source "$(dirname "$0")/protection-functions.sh"

GATEWAY_URL="${GATEWAY_URL:-http://localhost:8088}"
RIDE_ID="${RIDE_ID:-a6e1edbb-91dd-4764-b7f3-60749b639794}"

if [[ -z "${SESSION_COOKIE:-}" ]]; then
  echo "Ошибка: задай переменную SESSION_COOKIE из браузера (export SESSION_COOKIE='...')"
  exit 1
fi

cleanup() {
  set_network_latency OFF
  set_diagnostic_mode NORMAL 10 >/dev/null 2>&1 || true
}
trap cleanup EXIT

call_audit() {
  local req_id
  req_id=$(uuidgen | tr '[:upper:]' '[:lower:]')
  local tmp_body
  tmp_body=$(mktemp)
  local http_code
  http_code=$(curl -sS -o "$tmp_body" -w "%{http_code}" \
    -H "Cookie: SESSION=${SESSION_COOKIE}" \
    -H "X-Request-ID: ${req_id}" \
    "${GATEWAY_URL}/api/rides/${RIDE_ID}/audit")
  local body
  body=$(cat "$tmp_body")
  rm -f "$tmp_body"
  echo "${http_code}|${req_id}|${body}"
}

echo "=== 0. Сброс режимов и прогрев скользящего окна (10 запросов) ==="
cleanup
for i in {1..10}; do
  res=$(call_audit)
  code="${res%%|*}"
  body="${res##*|}"
  if [[ "$code" != "200" ]] || echo "$body" | grep -q '"degraded":true'; then
    echo "Ожидался штатный 200 без деградации, получено ($code): $body"
    exit 1
  fi
done
echo "State: $(get_protection_state), Bulkhead available: $(get_bulkhead_available)"

echo "=== 1. Проверка тайм-аута через Toxiproxy (DEPENDENCY_TIMEOUT + 2 попытки) ==="
set_network_latency ON
res=$(call_audit)
set_network_latency OFF
code="${res%%|*}"
rest="${res#*|}"
req_id="${rest%%|*}"
body="${rest#*|}"
attempts=$(get_journey_attempts "$req_id")
echo "HTTP: $code | Attempts: $attempts | Body: $body"

echo "=== 2. Размыкание Circuit Breaker (режим FAIL) ==="
set_diagnostic_mode FAIL 90
for i in {1..8}; do
  res=$(call_audit)
  body="${res##*|}"
  echo "Запрос #$i -> State: $(get_protection_state) | Body: $body"
  [[ "$(get_protection_state)" == "open" ]] && break
done

blocked=$(call_audit)
b_rest="${blocked#*|}"
b_req="${b_rest%%|*}"
b_body="${b_rest#*|}"
b_attempts=$(get_journey_attempts "$b_req")
echo "Проверка в OPEN -> Attempts: $b_attempts | Body: $b_body"
echo "Liveness api-gateway: $(curl -fsS http://localhost:8080/livez)"

echo "=== 3. Восстановление без перезапуска (OPEN -> HALF_OPEN -> CLOSED) ==="
set_diagnostic_mode NORMAL 10
echo "Ждём 11 секунд (open-wait = 10s)..."
sleep 11

p1=$(call_audit)
state_after_1=$(get_protection_state)
echo "Проба #1 -> State: $state_after_1 | Body: ${p1##*|}"

p2=$(call_audit)
state_after_2=$(get_protection_state)
echo "Проба #2 -> State: $state_after_2 | Body: ${p2##*|}"

echo "=== 4. Залп из 20 параллельных запросов (Bulkhead CAPACITY_LIMIT + независимый маршрут) ==="
set_diagnostic_mode SLOW 30
burst_dir=$(mktemp -d)
for i in {1..20}; do
  (
    curl -sS -H "Cookie: SESSION=${SESSION_COOKIE}" \
      "${GATEWAY_URL}/api/rides/${RIDE_ID}/audit" > "${burst_dir}/${i}.json"
  ) &
done

sleep 0.2
independent_code=$(curl -sS -o /dev/null -w "%{http_code}" \
  -H "Cookie: SESSION=${SESSION_COOKIE}" \
  "${GATEWAY_URL}/api/rides")
echo "Независимый маршрут GET /api/rides во время залпа -> HTTP $independent_code"

wait
set_diagnostic_mode NORMAL 10

echo "Итоги залпа по reason:"
grep -h -o '"reason":[^,}]*' "${burst_dir}"/*.json | sort | uniq -c
rm -rf "$burst_dir"
echo "Финальное состояние: $(get_protection_state), Bulkhead available: $(get_bulkhead_available)"