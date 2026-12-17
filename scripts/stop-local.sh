#!/usr/bin/env bash
# Stop local infrastructure.
# Usage: scripts/stop-local.sh [--purge]   (--purge also deletes the PostgreSQL and RabbitMQ volumes)
set -euo pipefail
. "$(dirname "${BASH_SOURCE[0]}")/lib.sh"

require_env_file
if [[ "${1:-}" == "--purge" ]]; then
    compose down --volumes
else
    compose down
fi
