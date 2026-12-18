#!/usr/bin/env bash
# Run the test suites.
#   scripts/run-tests.sh            unit, ArchUnit, contract, Testcontainers integration and end-to-end tests
#                                   (mvnw verify; add -DskipE2E to skip the end-to-end module)
#   scripts/run-tests.sh --smoke    start all five services as real processes against the local
#                                   infrastructure (scripts/start-local.sh first), check readiness, stop them
set -euo pipefail
. "$(dirname "${BASH_SOURCE[0]}")/lib.sh"

if [[ "${1:-}" != "--smoke" ]]; then
    "$MVNW" -B -ntp verify "$@"
    exit 0
fi

trap stop_services EXIT
start_services
