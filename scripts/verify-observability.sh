#!/usr/bin/env bash
set -euo pipefail

GATEWAY_URL="${1:-http://localhost:8088}"
SKIP_FAULT="${2:-false}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

query_prom() {
  local query="$1"
  curl -s -G "http://localhost:9090/api/v1/query" --data-urlencode "query=$query" | jq -r '.data.result | length'
}

is_firing() {
  curl -s "http://localhost:9090/api/v1/alerts" | \
    jq -e '.data.alerts[]? | select(.labels.alertname=="RideshareAuditHighErrorRatio" and .state=="firing")' > /dev/null
}

echo "1. Smoke test..."
"$SCRIPT_DIR/smoke-health.sh" "$GATEWAY_URL"

echo "2. Проверка targets в Prometheus..."
UP_COUNT=$(curl -s "http://localhost:9090/api/v1/targets" | jq '[.data.activeTargets[] | select(.health=="up")] | length')
if [ "$UP_COUNT" -ne 3 ]; then
  echo "Ожидалось 3 targets в состоянии UP, получено: $UP_COUNT" >&2
  exit 1
fi
echo "Все 3 target в состоянии UP."

echo "3. Сброс режима и генерация базового трафика..."
"$SCRIPT_DIR/set-diagnostic-mode.sh" NORMAL 10 > /dev/null
"$SCRIPT_DIR/generate-traffic.sh" 15 100 > /dev/null

echo "4. Проверка сбора метрик audit-service..."
METRIC_COUNT=$(query_prom 'http_server_requests_seconds_bucket{job="audit-service",uri="/api/audit/rides/{id}",le="0.5"}')
if [ "$METRIC_COUNT" -eq 0 ]; then
  echo "Метрика бакетов SLO не найдена в Prometheus" >&2
  exit 1
fi
echo "Метрики успешно регистрируются."

if [ "$SKIP_FAULT" = "false" ]; then
  echo "5. Запуск эксперимента со сбоем (FAIL 503)..."
  "$SCRIPT_DIR/set-diagnostic-mode.sh" FAIL 120 > /dev/null

  FIRING=false
  for i in {1..14}; do
    "$SCRIPT_DIR/generate-traffic.sh" 12 100 > /dev/null || true
    sleep 3
    if is_firing; then
      FIRING=true
      break
    fi
  done

  "$SCRIPT_DIR/set-diagnostic-mode.sh" NORMAL 10 > /dev/null

  if [ "$FIRING" = true ]; then
    echo "Алерт RideshareAuditHighErrorRatio перешел в FIRING"
  else
    echo "Алерт не перешел в firing при потоке 503" >&2
    exit 1
  fi

  echo "6. Ожидание восстановления (RESOLVED)..."
  RECOVERED=false
  for i in {1..18}; do
    "$SCRIPT_DIR/generate-traffic.sh" 5 100 > /dev/null || true
    sleep 4
    if ! is_firing; then
      RECOVERED=true
      break
    fi
  done

  if [ "$RECOVERED" = true ]; then
    echo "Алерт успешно закрыт (RESOLVED)!"
  else
    echo "Алерт не успел закрыться за окно ожидания."
  fi
fi

echo "Верификация наблюдаемости завершена успешно."