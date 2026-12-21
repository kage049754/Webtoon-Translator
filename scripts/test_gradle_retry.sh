#!/usr/bin/env bash
set -euo pipefail

script_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
tmp_dir="$(mktemp -d)"
trap 'rm -rf "$tmp_dir"' EXIT

cat > "$tmp_dir/flaky-command" <<'COMMAND'
#!/usr/bin/env bash
set -euo pipefail
count=0
[[ -f "$TEST_RETRY_COUNT_FILE" ]] && count="$(cat "$TEST_RETRY_COUNT_FILE")"
count=$((count + 1))
printf '%s' "$count" > "$TEST_RETRY_COUNT_FILE"
if (( count < 3 )); then
  echo "Received status code 429: Too Many Requests" >&2
  exit 1
fi
echo "BUILD SUCCESSFUL"
COMMAND
chmod +x "$tmp_dir/flaky-command"

export GRADLE_RETRY_BASE_DELAY_SECONDS=0
export GRADLE_RETRY_MAX_ATTEMPTS=5
export TEST_RETRY_COUNT_FILE="$tmp_dir/retry-count"
bash "$script_dir/gradle_retry.sh" "$tmp_dir/flaky-command"
[[ "$(cat "$TEST_RETRY_COUNT_FILE")" == "3" ]]

cat > "$tmp_dir/permanent-command" <<'COMMAND'
#!/usr/bin/env bash
set -euo pipefail
count=0
[[ -f "$TEST_RETRY_COUNT_FILE" ]] && count="$(cat "$TEST_RETRY_COUNT_FILE")"
count=$((count + 1))
printf '%s' "$count" > "$TEST_RETRY_COUNT_FILE"
echo "Compilation failed: unresolved reference" >&2
exit 1
COMMAND
chmod +x "$tmp_dir/permanent-command"
rm -f "$TEST_RETRY_COUNT_FILE"
if bash "$script_dir/gradle_retry.sh" "$tmp_dir/permanent-command"; then
  echo "Expected non-rate-limit failure to propagate." >&2
  exit 1
fi
[[ "$(cat "$TEST_RETRY_COUNT_FILE")" == "1" ]]

cat > "$tmp_dir/persistent-429-command" <<'COMMAND'
#!/usr/bin/env bash
set -euo pipefail
count=0
[[ -f "$TEST_RETRY_COUNT_FILE" ]] && count="$(cat "$TEST_RETRY_COUNT_FILE")"
count=$((count + 1))
printf '%s' "$count" > "$TEST_RETRY_COUNT_FILE"
echo "HTTP 429 Too Many Requests" >&2
exit 1
COMMAND
chmod +x "$tmp_dir/persistent-429-command"
rm -f "$TEST_RETRY_COUNT_FILE"
if bash "$script_dir/gradle_retry.sh" "$tmp_dir/persistent-429-command"; then
  echo "Expected persistent rate limit to fail after the configured retry budget." >&2
  exit 1
fi
[[ "$(cat "$TEST_RETRY_COUNT_FILE")" == "5" ]]

echo "Gradle retry helper tests passed."
