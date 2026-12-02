#!/usr/bin/env bash

get_protection_state() {
  local metrics
  metrics=$(curl -fsS http://localhost:9080/actuator/prometheus) || return 1
  for state in closed open half_open; do
    if echo "$metrics" | grep -Eq "^rideshare_audit_breaker_state\{[^}]*state=\"${state}\"[^}]*\}[[:space:]]+1(\.0)?$"; then
      echo "$state"
      return 0
    fi
  done
  echo "unknown"
  return 1
}

get_bulkhead_available() {
  curl -fsS http://localhost:9080/actuator/prometheus \
    | awk '/^rideshare_audit_bulkhead_available/ {print $2; exit}'
}

get_journey_attempts() {
  local req_id="$1"
  local log_file="./runtime-logs/rideshare-service.log"
  if [[ ! -f "$log_file" ]]; then
    echo 0
    return
  fi
  grep "$req_id" "$log_file" | grep -c '"event":"audit.attempt"' || true
}

set_diagnostic_mode() {
  local mode="$1"
  local seconds="${2:-60}"
  curl -fsS -X POST "http://localhost:8081/api/audit/diagnostic/mode?mode=${mode}&seconds=${seconds}" >/dev/null
}

set_network_latency() {
  local action="$1" # ON или OFF
  curl -fsS -X DELETE -A "sop-lab09" "http://localhost:8474/proxies/audit/toxics/audit-latency" >/dev/null 2>&1 || true
  if [[ "$action" == "ON" ]]; then
    curl -fsS -X POST -A "sop-lab09" "http://localhost:8474/proxies/audit/toxics" \
      -H "Content-Type: application/json" \
      -d '{"name":"audit-latency","type":"latency","stream":"downstream","toxicity":1.0,"attributes":{"latency":1300,"jitter":100}}' >/dev/null
  fi
}