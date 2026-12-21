#!/usr/bin/env bash
set -euo pipefail

GATEWAY_URL="${GATEWAY_URL:-http://localhost:8088}"
DRIVER_ID="${DRIVER_ID:-}"
RABBIT_AUTH="guest:${RABBIT_PASSWORD:?Set RABBIT_PASSWORD}"

if ! command -v jq >/dev/null 2>&1; then
  echo "Установите jq (brew install jq) для разбора JSON." >&2
  exit 1
fi

if [[ -z "$DRIVER_ID" ]]; then
  DRIVER_ID=$(docker compose exec -T postgres psql -U postgres -d rideshare_db -t -A -c "SELECT id FROM users LIMIT 1;" | tr -d '[:space:]')
fi

if [[ -z "$DRIVER_ID" ]]; then
  echo "Не найден ни один пользователь в таблице users. Задайте DRIVER_ID вручную." >&2
  exit 1
fi

COOKIE_JAR=$(mktemp)
cleanup() {
  rm -f "$COOKIE_JAR"
  docker compose start rabbitmq >/dev/null 2>&1 || true
}
trap cleanup EXIT

LOGIN_HTML=$(curl -s -L -c "$COOKIE_JAR" -b "$COOKIE_JAR" "$GATEWAY_URL/oauth2/authorization/keycloak")
ACTION_URL=$(printf '%s' "$LOGIN_HTML" | sed -n 's/.*action="\([^"]*\)".*/\1/p' | head -n 1 | sed 's/&amp;/\&/g')

if [[ -z "$ACTION_URL" ]]; then
  echo "Не удалось получить форму логина Keycloak." >&2
  exit 1
fi

curl -s -L -c "$COOKIE_JAR" -b "$COOKIE_JAR" \
  --data-urlencode "username=editor" \
  --data-urlencode "password=${EDITOR_PASSWORD:?Set EDITOR_PASSWORD}" \
  "$ACTION_URL" >/dev/null

CSRF_JSON=$(curl -s -b "$COOKIE_JAR" -c "$COOKIE_JAR" "$GATEWAY_URL/bff/csrf")
CSRF_HEADER=$(printf '%s' "$CSRF_JSON" | jq -r '.headerName // "X-CSRF-TOKEN"')
CSRF_TOKEN=$(printf '%s' "$CSRF_JSON" | jq -r '.token // empty')

if [[ -z "$CSRF_TOKEN" ]]; then
  echo "Не удалось получить CSRF-токен с $GATEWAY_URL/bff/csrf. Ответ: $CSRF_JSON" >&2
  exit 1
fi

new_demo_ride() {
  local dep arr payload resp_file http_code ride_id
  dep=$(date -u -v+1d +"%Y-%m-%dT%H:%M:%S")
  arr=$(date -u -v+1d -v+3H +"%Y-%m-%dT%H:%M:%S")

  payload=$(jq -n \
    --arg driverId "$DRIVER_ID" \
    --arg departureCity "Москва" \
    --arg arrivalCity "Санкт-Петербург" \
    --arg departureTime "$dep" \
    --arg arrivalTime "$arr" \
    --argjson totalSeats 4 \
    --argjson freeSeats 2 \
    --argjson price 1200 \
    '{
      driverId: $driverId,
      departureCity: $departureCity,
      arrivalCity: $arrivalCity,
      departureTime: $departureTime,
      arrivalTime: $arrivalTime,
      totalSeats: $totalSeats,
      freeSeats: $freeSeats,
      price: $price
    }')

  resp_file=$(mktemp)
  http_code=$(curl -s -o "$resp_file" -w "%{http_code}" -X POST "$GATEWAY_URL/api/rides" \
    -b "$COOKIE_JAR" -c "$COOKIE_JAR" \
    -H "Content-Type: application/json" \
    -H "Accept: application/json" \
    -H "${CSRF_HEADER}: ${CSRF_TOKEN}" \
    -d "$payload")

  if [[ "$http_code" != "201" && "$http_code" != "200" ]]; then
    echo "POST /api/rides вернул HTTP $http_code:" >&2
    cat "$resp_file" >&2
    echo "" >&2
    rm -f "$resp_file"
    exit 1
  fi

  ride_id=$(jq -r '.id // empty' "$resp_file")
  rm -f "$resp_file"

  if [[ -z "$ride_id" ]]; then
    echo "В ответе POST /api/rides отсутствует поле .id" >&2
    exit 1
  fi

  printf '%s' "$ride_id"
}

get_outbox_row() {
  local ride_id="$1"
  docker compose exec -T postgres psql -U postgres -d rideshare_db -t -A -c \
    "SELECT row_to_json(t) FROM (SELECT id, published_at, attempt_count, payload FROM outbox_events WHERE payload LIKE '%${ride_id}%' LIMIT 1) t;"
}

get_audit_count() {
  local event_id="$1"
  docker compose exec -T audit-postgres psql -U audit -d audit -t -A -c \
    "SELECT count(*) FROM audit_entries WHERE id = '${event_id}';" | tr -d '[:space:]'
}

get_duplicate_metric() {
  curl -s http://localhost:9081/actuator/prometheus \
    | awk -F' ' '/^rideshare_audit_events_total\{.*result="duplicate"/ {print int($2)}' \
    | head -n 1
}

send_raw_event() {
  local payload_json="$1"
  local body
  body=$(jq -n --arg payload "$payload_json" '{
    properties: { content_type: "application/json", delivery_mode: 2 },
    routing_key: "ride.created",
    payload: $payload,
    payload_encoding: "string"
  }')

  curl -s -u "$RABBIT_AUTH" -X POST \
    -H "Content-Type: application/json" \
    -d "$body" \
    "http://localhost:15672/api/exchanges/%2F/rideshare.events/publish" >/dev/null
}

echo "=== 1. Штатное создание поездки (Outbox -> RabbitMQ -> Inbox) ==="
NORMAL_RIDE_ID=$(new_demo_ride)
sleep 3

FIRST_ROW=$(get_outbox_row "$NORMAL_RIDE_ID")
FIRST_EVENT_ID=$(printf '%s' "$FIRST_ROW" | jq -r '.id // empty')
FIRST_PUB=$(printf '%s' "$FIRST_ROW" | jq -r '.published_at // empty')
FIRST_AUDIT_COUNT=$(get_audit_count "$FIRST_EVENT_ID")

if [[ -z "$FIRST_EVENT_ID" || -z "$FIRST_PUB" || "$FIRST_AUDIT_COUNT" -ne 1 ]]; then
  echo "Ошибка штатной доставки: eventId=$FIRST_EVENT_ID, published_at=$FIRST_PUB, audit_count=$FIRST_AUDIT_COUNT" >&2
  exit 1
fi
echo "OK: RideId=$NORMAL_RIDE_ID | EventId=$FIRST_EVENT_ID | PublishedAt=$FIRST_PUB | AuditRows=$FIRST_AUDIT_COUNT"

echo "=== 2. Остановка RabbitMQ, создание поездки в офлайне и самовосстановление ==="
docker compose stop rabbitmq >/dev/null
OFFLINE_RIDE_ID=$(new_demo_ride)
sleep 2

PENDING_ROW=$(get_outbox_row "$OFFLINE_RIDE_ID")
PENDING_EVENT_ID=$(printf '%s' "$PENDING_ROW" | jq -r '.id // empty')
PENDING_PUB=$(printf '%s' "$PENDING_ROW" | jq -r '.published_at // empty')
PENDING_ATTEMPTS=$(printf '%s' "$PENDING_ROW" | jq -r '.attempt_count // 0')

if [[ -z "$PENDING_EVENT_ID" || -n "$PENDING_PUB" ]]; then
  echo "Ожидалась pending-запись с published_at=NULL при остановленном брокере!" >&2
  exit 1
fi
echo "В офлайне: RideId=$OFFLINE_RIDE_ID | EventId=$PENDING_EVENT_ID | published_at=NULL | attempts=$PENDING_ATTEMPTS"

docker compose start rabbitmq >/dev/null

RECOVERED_PUB=""
RECOVERED_AUDIT=0
REC_ROW=""
for _ in $(seq 1 45); do
  sleep 1
  REC_ROW=$(get_outbox_row "$OFFLINE_RIDE_ID")
  RECOVERED_PUB=$(printf '%s' "$REC_ROW" | jq -r '.published_at // empty')
  RECOVERED_AUDIT=$(get_audit_count "$PENDING_EVENT_ID")
  if [[ -n "$RECOVERED_PUB" && "$RECOVERED_AUDIT" -eq 1 ]]; then
    break
  fi
done

if [[ -z "$RECOVERED_PUB" || "$RECOVERED_AUDIT" -ne 1 ]]; then
  echo "Событие $PENDING_EVENT_ID не восстановилось после запуска брокера" >&2
  exit 1
fi
echo "После старта брокера: EventId=$PENDING_EVENT_ID | PublishedAt=$RECOVERED_PUB | AuditRows=$RECOVERED_AUDIT"

echo "=== 3. Проверка дедупликации (Inbox) при двойной повторной доставке ==="
DUP_BEFORE=$(get_duplicate_metric)
DUP_BEFORE=${DUP_BEFORE:-0}
RAW_PAYLOAD=$(printf '%s' "$REC_ROW" | jq -r '.payload')

send_raw_event "$RAW_PAYLOAD"
send_raw_event "$RAW_PAYLOAD"
sleep 2

DUP_AFTER=$(get_duplicate_metric)
DUP_AFTER=${DUP_AFTER:-0}
AUDIT_AFTER_DUP=$(get_audit_count "$PENDING_EVENT_ID")

if [[ $((DUP_AFTER - DUP_BEFORE)) -lt 2 || "$AUDIT_AFTER_DUP" -ne 1 ]]; then
  echo "Дедупликация не подтверждена: dup $DUP_BEFORE -> $DUP_AFTER, audit_rows=$AUDIT_AFTER_DUP" >&2
  exit 1
fi
echo "OK: Duplicates $DUP_BEFORE -> $DUP_AFTER | AuditRows=$AUDIT_AFTER_DUP"

echo "=== 4. Отправка битого JSON и проверка DLQ (q.audit.events.dlq) ==="
DLQ_BEFORE=$(curl -s -u "$RABBIT_AUTH" "http://localhost:15672/api/queues/%2F/q.audit.events.dlq" | jq -r '.messages // 0')
send_raw_event '{"invalid":true}'

DLQ_AFTER="$DLQ_BEFORE"
for _ in $(seq 1 20); do
  sleep 1
  DLQ_AFTER=$(curl -s -u "$RABBIT_AUTH" "http://localhost:15672/api/queues/%2F/q.audit.events.dlq" | jq -r '.messages // 0')
  if [[ "$DLQ_AFTER" -gt "$DLQ_BEFORE" ]]; then
    break
  fi
done

if [[ "$DLQ_AFTER" -le "$DLQ_BEFORE" ]]; then
  echo "Битое сообщение не попало в DLQ" >&2
  exit 1
fi

jq -n \
  --arg status "OK" \
  --arg normalEvent "$FIRST_EVENT_ID" \
  --arg recoveredEvent "$PENDING_EVENT_ID" \
  --arg outageRideId "$OFFLINE_RIDE_ID" \
  --argjson auditRows "$AUDIT_AFTER_DUP" \
  --argjson duplicatesObserved "$((DUP_AFTER - DUP_BEFORE))" \
  --argjson dlqIncrease "$((DLQ_AFTER - DLQ_BEFORE))" \
  '{
    Status: $status,
    NormalEvent: $normalEvent,
    RecoveredEvent: $recoveredEvent,
    OutageRideId: $outageRideId,
    AuditRows: $auditRows,
    DuplicatesObserved: $duplicatesObserved,
    DlqIncrease: $dlqIncrease
  }'
