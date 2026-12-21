#!/usr/bin/env bash
set -euo pipefail

MODE="${1:-NORMAL}"
SECONDS_DUR="${2:-90}"
SERVICE_URL="${3:-http://localhost:8081}"

response=$(curl -s -X POST "$SERVICE_URL/api/audit/diagnostic/mode?mode=$MODE&seconds=$SECONDS_DUR")
echo "$response" | jq .