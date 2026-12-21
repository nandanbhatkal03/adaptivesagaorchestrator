#!/usr/bin/env bash
# Stops the local Jenkins CI. --purge also deletes Jenkins data and the Maven cache volume.
set -euo pipefail
. "$(dirname "${BASH_SOURCE[0]}")/lib.sh"

if [[ "${1:-}" == "--purge" ]]; then
    ci_compose down --volumes
else
    ci_compose down
fi
