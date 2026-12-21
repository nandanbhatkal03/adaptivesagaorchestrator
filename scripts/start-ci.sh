#!/usr/bin/env bash
# Builds and starts the local Jenkins controller and agent, then waits until the agent is online.
set -euo pipefail
. "$(dirname "${BASH_SOURCE[0]}")/lib.sh"

ci_compose up -d --build
echo "Waiting for the Jenkins agent to come online..."
for _ in $(seq 1 90); do
    if ci_curl "/computer/podman-jdk25/api/json?tree=offline" 2>/dev/null | grep -q '"offline":false'; then
        echo "PASS Jenkins is up on 127.0.0.1:$(sed -n 's/^JENKINS_PORT=//p' "$CI_ENV_FILE") and agent podman-jdk25 is online"
        echo "Plugins installed:"
        ci_curl "/pluginManager/api/json?tree=plugins[shortName,version]" \
            | grep -o '"shortName":"[^"]*","version":"[^"]*"' | sed 's/"shortName":"\([^"]*\)","version":"\([^"]*\)"/  \1:\2/' | sort
        exit 0
    fi
    sleep 4
done
echo "FAIL the agent did not come online; see: podman compose -f $CI_COMPOSE_FILE logs agent" >&2
exit 1
