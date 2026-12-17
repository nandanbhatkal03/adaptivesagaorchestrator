#!/usr/bin/env bash
# Run the test suites.
#   scripts/run-tests.sh            unit + ArchUnit + contract + Testcontainers integration tests (mvn verify)
#   scripts/run-tests.sh --smoke    start each service as a real process against the local infrastructure
#                                   (scripts/start-local.sh first), wait for readiness, then stop it
set -euo pipefail
. "$(dirname "${BASH_SOURCE[0]}")/lib.sh"

if [[ "${1:-}" != "--smoke" ]]; then
    "$MVNW" -B -ntp verify "$@"
    exit 0
fi

load_env
JAVA="${JAVA_HOME:+$JAVA_HOME/bin/}java"
LOG_DIR=".local-run"
mkdir -p "$LOG_DIR"

# service:port:database-password-variable
SERVICES=(
    "order-service:8081:ORDER_DB_PASSWORD:order"
    "inventory-service:8082:INVENTORY_DB_PASSWORD:inventory"
    "payment-service:8083:PAYMENT_DB_PASSWORD:payment"
)

for entry in "${SERVICES[@]}"; do
    IFS=: read -r name port _ _ <<<"$entry"
    if [[ ! -f "$name/target/$name-0.1.0-SNAPSHOT.jar" ]]; then
        echo "Missing $name jar; run scripts/build-all.sh first." >&2
        exit 1
    fi
done

PIDS=()
cleanup() {
    for pid in "${PIDS[@]}"; do kill "$pid" 2>/dev/null || true; done
    wait 2>/dev/null || true
}
trap cleanup EXIT

for entry in "${SERVICES[@]}"; do
    IFS=: read -r name port pwvar db <<<"$entry"
    SERVER_PORT="$port" \
        DB_URL="jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:-5432}/${db}_db" \
        DB_USER="${db}_svc" \
        DB_PASSWORD="${!pwvar}" \
        "$JAVA" -jar "$name/target/$name-0.1.0-SNAPSHOT.jar" >"$LOG_DIR/$name.log" 2>&1 &
    PIDS+=("$!")
done

failed=0
for entry in "${SERVICES[@]}"; do
    IFS=: read -r name port _ _ <<<"$entry"
    url="http://127.0.0.1:$port/actuator/health/readiness"
    status=""
    for _ in $(seq 1 60); do
        status="$(curl -fsS "$url" 2>/dev/null || true)"
        [[ "$status" == *'"status":"UP"'* ]] && break
        sleep 2
    done
    if [[ "$status" == *'"status":"UP"'* ]]; then
        echo "PASS $name readiness UP on :$port"
    else
        echo "FAIL $name not ready on :$port (see $LOG_DIR/$name.log)"
        failed=1
    fi
done
exit "$failed"
