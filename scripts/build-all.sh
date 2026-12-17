#!/usr/bin/env bash
# Build every module and run unit, ArchUnit, contract and Testcontainers integration tests.
# Usage: scripts/build-all.sh [extra Maven arguments]
set -euo pipefail
. "$(dirname "${BASH_SOURCE[0]}")/lib.sh"

"$MVNW" -B -ntp clean verify "$@"
