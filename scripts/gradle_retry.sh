#!/usr/bin/env bash
set -euo pipefail

if [[ $# -eq 0 ]]; then
  echo "Usage: gradle_retry.sh <command> [arguments...]" >&2
  exit 2
fi

max_attempts="${GRADLE_RETRY_MAX_ATTEMPTS:-5}"
delay_seconds="${GRADLE_RETRY_BASE_DELAY_SECONDS:-15}"
attempt=1

while (( attempt <= max_attempts )); do
  log_file="$(mktemp)"
  echo "Gradle attempt ${attempt}/${max_attempts}: $*"

  set +e
  "$@" 2>&1 | tee "$log_file"
  command_status=${PIPESTATUS[0]}
  set -e

  if (( command_status == 0 )); then
    rm -f "$log_file"
    exit 0
  fi

  if ! grep -Eiq 'Too Many Requests|status code 429|HTTP 429' "$log_file"; then
    echo "Gradle failed for a non-rate-limit reason; not retrying." >&2
    rm -f "$log_file"
    exit "$command_status"
  fi

  rm -f "$log_file"
  if (( attempt == max_attempts )); then
    echo "Dependency repository rate limiting persisted after ${max_attempts} attempts." >&2
    exit "$command_status"
  fi

  echo "Detected HTTP 429 from a dependency repository; retrying in ${delay_seconds}s." >&2
  sleep "$delay_seconds"
  delay_seconds=$((delay_seconds * 2))
  attempt=$((attempt + 1))
done
