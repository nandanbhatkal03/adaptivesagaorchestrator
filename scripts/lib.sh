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
