# Shared helpers for scripts/*.sh. Sourced, not executed. Works in Linux bash and Git Bash on Windows.

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
COMPOSE_FILE="infrastructure/containers/podman-compose.yml"
ENV_FILE="infrastructure/containers/.env"

# Git Bash rewrites arguments that look like POSIX paths (e.g. /etc/rabbitmq/...) when calling Windows
# executables; container paths must reach podman unchanged.
export MSYS_NO_PATHCONV=1

cd "$ROOT"

if [[ "${OS:-}" == "Windows_NT" ]]; then
    MVNW="./mvnw.cmd"
else
    MVNW="./mvnw"
fi

require_env_file() {
    if [[ ! -f "$ENV_FILE" ]]; then
        echo "Missing $ENV_FILE. Copy infrastructure/containers/.env.example to it and set every value." >&2
        exit 1
    fi
}

compose() {
    podman compose --env-file "$ENV_FILE" -f "$COMPOSE_FILE" "$@"
}

load_env() {
    require_env_file
    set -a
    # shellcheck disable=SC1090
    . "$ENV_FILE"
    set +a
}

# ---- Running the packaged services against the local infrastructure (scripts/start-local.sh first) ----

VERSION="0.1.0-SNAPSHOT"
LOG_DIR=".local-run"

# name:port:database (empty database = no DB):extra environment (space-separated KEY=VALUE)
SERVICES=(
    "order-service:8081:order:"
    "inventory-service:8082:inventory:SPRING_PROFILES_ACTIVE=demo"
    "payment-service:8083:payment:${PAYMENT_PROFILES:-}"
    "saga-orchestrator:8084:orchestrator:"
    "api-gateway:8080::ORCHESTRATOR_URL=http://127.0.0.1:8084 ORDER_SERVICE_URL=http://127.0.0.1:8081"
)
SERVICE_PIDS=()

# Starts every service in the background (logs in .local-run/), then waits for readiness.
start_services() {
    load_env
    local java="${JAVA_HOME:+$JAVA_HOME/bin/}java"
    mkdir -p "$LOG_DIR"
    local entry name port db extra
    for entry in "${SERVICES[@]}"; do
        IFS=: read -r name port db extra <<<"$entry"
        if [[ ! -f "$name/target/$name-$VERSION.jar" ]]; then
            echo "Missing $name jar; run scripts/build-all.sh first." >&2
            return 1
        fi
    done
    for entry in "${SERVICES[@]}"; do
        IFS=: read -r name port db extra <<<"$entry"
        local -a env_vars=("SERVER_PORT=$port"
            "RABBITMQ_HOST=127.0.0.1" "RABBITMQ_PORT=${RABBITMQ_AMQP_PORT:-5672}"
            "RABBITMQ_USER=$RABBITMQ_USER" "RABBITMQ_PASSWORD=$RABBITMQ_PASSWORD")
        if [[ -n "$db" ]]; then
            local pwvar
            pwvar="$(echo "$db" | tr '[:lower:]' '[:upper:]')_DB_PASSWORD"
            env_vars+=("DB_URL=jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:-5432}/${db}_db"
                "DB_USER=${db}_svc" "DB_PASSWORD=${!pwvar}")
        fi
        # shellcheck disable=SC2206
        env_vars+=($extra)
        env "${env_vars[@]}" "$java" -Duser.timezone=UTC -jar "$name/target/$name-$VERSION.jar" \
            >"$LOG_DIR/$name.log" 2>&1 &
        SERVICE_PIDS+=("$!")
    done
    local failed=0 status
    for entry in "${SERVICES[@]}"; do
        IFS=: read -r name port db extra <<<"$entry"
        status=""
        for _ in $(seq 1 60); do
            status="$(curl -fsS "http://127.0.0.1:$port/actuator/health/readiness" 2>/dev/null || true)"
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
    return "$failed"
}

stop_services() {
    local pid
    for pid in "${SERVICE_PIDS[@]}"; do kill "$pid" 2>/dev/null || true; done
    wait 2>/dev/null || true
}

# ---- Local Jenkins CI (infrastructure/ci, TD-4) ----

CI_COMPOSE_FILE="infrastructure/ci/podman-compose.ci.yml"
CI_ENV_FILE="infrastructure/ci/.env"

ci_compose() {
    if [[ ! -f "$CI_ENV_FILE" ]]; then
        echo "Missing $CI_ENV_FILE. Copy infrastructure/ci/.env.example to it and set every value." >&2
        exit 1
    fi
    podman compose --env-file "$CI_ENV_FILE" -f "$CI_COMPOSE_FILE" "$@"
}

# Calls the Jenkins API as admin. The password is read from the env file and never printed.
ci_curl() {
    local password port
    password="$(sed -n 's/^JENKINS_ADMIN_PASSWORD=//p' "$CI_ENV_FILE")"
    port="$(sed -n 's/^JENKINS_PORT=//p' "$CI_ENV_FILE")"
    # Credentials go through stdin (--config -), so the password never appears in the process list.
    printf 'user = "admin:%s"\n' "$password" | curl -fsSg --config - "http://127.0.0.1:${port:-8090}$1" "${@:2}"
}
