#!/usr/bin/env bash
set -euo pipefail

GATEWAY_URL="${1:-http://localhost:8088}"

URLS=(
  "$GATEWAY_URL/livez"
  "$GATEWAY_URL/readyz"
  "http://localhost:8080/livez"
  "http://localhost:8080/readyz"
  "http://localhost:8081/livez"
  "http://localhost:8081/readyz"
  "http://localhost:9088/actuator/prometheus"
  "http://localhost:9080/actuator/prometheus"
  "http://localhost:9081/actuator/prometheus"
  "http://localhost:9090/-/ready"
  "http://localhost:9093/-/ready"
  "http://localhost:3100/ready"
  "http://localhost:3200/ready"
  "http://localhost:3000/api/health"
)

echo "Запуск smoke-health проверки..."

for url in "${URLS[@]}"; do
  status=$(curl -s -o /dev/null -w "%{http_code}" --max-time 5 "$url" || echo "000")
  if [ "$status" -ne 200 ]; then
    echo "Ошибка: $url вернул HTTP $status" >&2
    exit 1
  fi
  echo "200 OK: $url"
done

echo "Все эндпоинты доступны."