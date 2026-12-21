#!/usr/bin/env bash
# Runs the Jenkins pipeline for a committed local branch (default: the current one) and waits for the result.
#   scripts/ci-build.sh [branch]
set -euo pipefail
. "$(dirname "${BASH_SOURCE[0]}")/lib.sh"

branch="${1:-$(git rev-parse --abbrev-ref HEAD)}"
job="/job/adaptivesagaorchestrator"
# Relative path in the git-ignored run folder: Windows curl.exe cannot see Git Bash's /tmp (MSYS_NO_PATHCONV).
mkdir -p "$LOG_DIR"
cookies="$(mktemp "$LOG_DIR/ci-cookies.XXXXXX")"
trap 'rm -f "$cookies"' EXIT

crumb="$(ci_curl "/crumbIssuer/api/json" -c "$cookies" | sed -n 's/.*"crumbRequestField":"\([^"]*\)","crumb":"\([^"]*\)".*/\1:\2/p;s/.*"crumb":"\([^"]*\)".*"crumbRequestField":"\([^"]*\)".*/\2:\1/p' | head -1)"
next="$(ci_curl "$job/api/json?tree=nextBuildNumber" | sed 's/.*"nextBuildNumber":\([0-9]*\).*/\1/')"
ci_curl "$job/buildWithParameters" -b "$cookies" -H "$crumb" -X POST --data-urlencode "BRANCH=$branch" >/dev/null
echo "Started build #$next of branch $branch (log: Jenkins UI $job/$next/console)"

result=""
for _ in $(seq 1 450); do
    result="$(ci_curl "$job/$next/api/json?tree=result,building" 2>/dev/null | sed -n 's/.*"result":"\([A-Z]*\)".*/\1/p' || true)"
    [[ -n "$result" ]] && break
    sleep 4
done
ci_curl "$job/$next/consoleText" | tail -25
ci_curl "$job/$next/testReport/api/json?tree=passCount,failCount,skipCount" 2>/dev/null && echo
echo "RESULT build #$next: ${result:-TIMED OUT}"
[[ "$result" == "SUCCESS" ]]
