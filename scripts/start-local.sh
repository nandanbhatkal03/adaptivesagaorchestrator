#!/usr/bin/env bash
# Start local infrastructure (PostgreSQL, RabbitMQ), wait until healthy, and apply the RabbitMQ topology.
# Usage: scripts/start-local.sh
set -euo pipefail
. "$(dirname "${BASH_SOURCE[0]}")/lib.sh"

require_env_file
compose up -d --wait --wait-timeout 180

# Idempotent: re-importing unchanged definitions is a no-op. See infrastructure/rabbitmq/README.md.
compose exec -T rabbitmq rabbitmqctl -q import_definitions /etc/rabbitmq/definitions.json

echo "Infrastructure is up:"
compose ps --format '{{.Service}}: {{.Status}}'
