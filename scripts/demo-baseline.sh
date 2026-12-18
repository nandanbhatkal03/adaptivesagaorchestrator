#!/usr/bin/env bash
# M4 baseline demo (B0, saga.recovery.mode=FIXED). Needs the local infrastructure (scripts/start-local.sh)
# and built jars (scripts/build-all.sh). Starts all services, runs four orders through the gateway and
# prints each Saga's state sequence, then stops the services:
#   T01 success | T02 transient payment failure (payment runs with the "fault" profile)
#   T04 insufficient stock | T04 payment above the simulated limit
set -euo pipefail
PAYMENT_PROFILES="SPRING_PROFILES_ACTIVE=fault"
. "$(dirname "${BASH_SOURCE[0]}")/lib.sh"

GATEWAY="http://127.0.0.1:8080"
TERMINAL='COMPLETED|FAILED_COMPENSATED|FAILED_UNRECOVERABLE|MANUAL_INTERVENTION_REQUIRED'

trap stop_services EXIT
start_services

# run_order <label> <customerId> <sku> <quantity> <amount>
run_order() {
    local label="$1" body response saga_url saga status=""
    body="{\"customerId\":\"$2\",\"lines\":[{\"sku\":\"$3\",\"quantity\":$4}],\"total\":{\"amount\":$5,\"currency\":\"EUR\"}}"
    response="$(curl -fsS -X POST "$GATEWAY/api/orders" -H 'Content-Type: application/json' -d "$body")"
    saga_url="$(sed -n 's/.*"sagaUrl":"\([^"]*\)".*/\1/p' <<<"$response")"
    for _ in $(seq 1 120); do
        saga="$(curl -fsS "$GATEWAY$saga_url")"
        status="$(grep -o '"status":"[A-Z_]*"' <<<"$saga" | head -1 | cut -d'"' -f4)"
        [[ "$status" =~ ^($TERMINAL)$ ]] && break
        sleep 0.5
    done
    local states
    states="$(grep -o '"scope":"SAGA","stepName":null,"from":[^,]*,"to":"[A-Z_]*"' <<<"$saga" \
        | sed 's/.*"to":"\([A-Z_]*\)"/\1/' | paste -sd'>' - | sed 's/>/ -> /g')"
    printf '\n%s\n  saga   %s\n  result %s\n  states %s\n' "$label" "$saga_url" "$status" "$states"
}

echo
echo "== B0 baseline demo through $GATEWAY =="
run_order "T01 success"                       "demo-t01"            SKU-APPLE 2 59.90
run_order "T02 transient payment failure"     "fault-transient-t02" SKU-APPLE 1 12.50
run_order "T04 insufficient stock"            "demo-t04-stock"      SKU-RARE  5 30.00
run_order "T04 payment above simulated limit" "demo-t04-pay"        SKU-PEAR  3 20000.00
echo
echo "Full step and transition history: GET $GATEWAY/api/sagas/{sagaId}; order state: GET $GATEWAY/api/orders/{orderId}"
