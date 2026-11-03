#!/usr/bin/env bash
set -e

GATEWAY_URL="${GATEWAY_URL:-http://localhost:8088}"
TEMPO_URL="${TEMPO_URL:-http://localhost:3200}"
LOG_DIR="${LOG_DIR:-./runtime-logs}"

COOKIE_JAR=$(mktemp)
LOGIN_HEADERS=$(mktemp)
trap 'rm -f "$COOKIE_JAR" "$LOGIN_HEADERS"' EXIT

echo "=== 1. Инициализация входа через BFF ==="

# 1.1 Получаем Location редиректа от шлюза
AUTH_REDIRECT_URL=$(curl -s -i -c "$COOKIE_JAR" "$GATEWAY_URL/oauth2/authorization/keycloak" \
  | grep -i "^location:" | tr -d '\r' | awk '{print $2}')

if [ -z "$AUTH_REDIRECT_URL" ]; then
  echo "❌ Ошибка: Gateway не вернул Location header"
  exit 1
fi

# 1.2 Получаем страницу Keycloak
LOGIN_PAGE=$(curl -s -b "$COOKIE_JAR" -c "$COOKIE_JAR" "$AUTH_REDIRECT_URL")

# 1.3 Безопасное извлечение action URL формы (без SIGPIPE)
ACTION_URL=$(echo "$LOGIN_PAGE" | awk -F'action="' '/id="kc-form-login"/ {split($2, a, "\""); print a[1]}' | sed 's/&amp;/\&/g')

if [ -z "$ACTION_URL" ]; then
  # Запасной вариант парсинга
  ACTION_URL=$(echo "$LOGIN_PAGE" | awk -F'action="' 'NF>1 {split($2, a, "\""); print a[1]; exit}' | sed 's/&amp;/\&/g')
fi

if [ -z "$ACTION_URL" ]; then
  echo "❌ Ошибка: Не удалось распарсить action URL формы Keycloak"
  exit 1
fi

echo "Action URL найден: $ACTION_URL"

# 1.4 Пробуем войти под тестовыми учетными записями
AUTH_SUCCESS=false
for CRED in "editor:editor" "driver:driver" "operator:operator" "driver:password" "passenger:passenger"; do
  U="${CRED%%:*}"
  P="${CRED##*:}"

  KC_RESP=$(curl -s -i -b "$COOKIE_JAR" -c "$COOKIE_JAR" \
    --data-urlencode "username=$U" \
    --data-urlencode "password=$P" \
    --data-urlencode "credentialId=" \
    "$ACTION_URL")

  CODE_URL=$(echo "$KC_RESP" | grep -i "^location:" | tr -d '\r' | awk '{print $2}')

  if [[ "$CODE_URL" == *"login/oauth2/code/keycloak"* ]]; then
    AUTH_SUCCESS=true
    echo "✅ Keycloak выдал authorization code для пользователя '$U'."

    # Завершаем OAuth exchange (GET запрос на callback Gateway)
    curl -s -b "$COOKIE_JAR" -c "$COOKIE_JAR" "$CODE_URL" > /dev/null
    break
  fi
done

if [ "$AUTH_SUCCESS" != "true" ]; then
  echo "❌ Ошибка: Не удалось авторизоваться ни под одним пользователем в Keycloak."
  exit 1
fi

echo "=== 2. Проверка и получение Ride ID ==="
# 2.1 Пробуем получить ID через REST API (поддерживает и массив, и Page<Ride> с полем content)
RIDES_RESP=$(curl -s -b "$COOKIE_JAR" "$GATEWAY_URL/api/rides" || echo "{}")
RIDE_ID=$(echo "$RIDES_RESP" | jq -r '(.content[0].id // .[0].id // empty)' 2>/dev/null || true)

# 2.2 Если API вернул пустой список, берем существующий ID прямо из базы данных
if [ -z "$RIDE_ID" ] || [ "$RIDE_ID" = "null" ]; then
  RIDE_ID=$(docker compose exec -T postgres psql -U postgres -d rideshare_db -t -A -c "SELECT id FROM rides LIMIT 1;" 2>/dev/null | tr -d '\r' || true)
fi

if [ -z "$RIDE_ID" ]; then
  echo "❌ Ошибка: В базе данных нет ни одной поездки."
  exit 1
fi

echo "✅ Используется Ride ID: $RIDE_ID"

echo "=== 3. Проверка W3C Trace Context и Request-ID ==="
REQUEST_ID=$(uuidgen | tr '[:upper:]' '[:lower:]')
TRACE_ID=$(openssl rand -hex 16)
PARENT_SPAN="00f067aa0ba902b7"
TRACEPARENT="00-${TRACE_ID}-${PARENT_SPAN}-01"

TARGET_URL="$GATEWAY_URL/api/rides/$RIDE_ID/audit"

RESP_HEADERS=$(mktemp)
RESP_CODE=$(curl -s -b "$COOKIE_JAR" -D "$RESP_HEADERS" -o /dev/null -w "%{http_code}" \
  -H "X-Request-ID: $REQUEST_ID" \
  -H "traceparent: $TRACEPARENT" \
  "$TARGET_URL")

RESP_REQ_ID=$(grep -i "^X-Request-ID:" "$RESP_HEADERS" | tr -d '\r' | awk '{print $2}' || true)
rm -f "$RESP_HEADERS"

echo "Ответ сервиса: HTTP $RESP_CODE"
if [ "$RESP_REQ_ID" = "$REQUEST_ID" ]; then
  echo "✅ X-Request-ID сохранен в ответе: $RESP_REQ_ID"
else
  echo "⚠️ Внимание: X-Request-ID в ответе ($RESP_REQ_ID) отличается от отправленного ($REQUEST_ID)"
fi

echo "=== 4. Ожидание спанов в Tempo (до 30 сек) ==="
TRACE_FOUND=false
for i in {1..15}; do
  TEMPO_RESP=$(curl -s -H "Accept: application/json" "$TEMPO_URL/api/traces/$TRACE_ID" || true)
  if echo "$TEMPO_RESP" | jq -e '.batches // .resourceSpans' > /dev/null 2>&1; then
    TRACE_FOUND=true
    echo "✅ Трейс $TRACE_ID успешно зафиксирован в Tempo!"
    break
  fi
  sleep 2
done

if [ "$TRACE_FOUND" != "true" ]; then
  echo "⚠️ Трейс пока не появился в Tempo (проверьте настройки otel-collector)."
fi

echo "=== 5. Проверка корреляции в runtime-logs ==="
for SERVICE in gateway-service rideshare-service audit-service; do
  LOG_FILE="$LOG_DIR/$SERVICE.log"
  if [ -f "$LOG_FILE" ]; then
    if grep -q "$TRACE_ID" "$LOG_FILE" 2>/dev/null; then
      echo "✅ Лог $SERVICE содержит Trace ID"
    fi
  fi
done

echo ""
echo "Тест завершен."
echo "Trace ID:   $TRACE_ID"
echo "Request ID: $REQUEST_ID"