#!/usr/bin/env bash
# Local test (uses the model a little): can the app detect an OpenCode compaction and inject a reminder into the session?
# 1. a session is created in a throw-away database, 2. a compaction is requested, 3. GET /api/session/<id>/message must list a
# {"type":"compaction"} entry, 4. POST /api/session/<id>/prompt must add a user message (delivery "steer") that a later turn sees.
# usage: sc/test-compaction-detect.sh [model]     (default claude-agent/haiku)
set -uo pipefail
model="${1:-claude-agent/haiku}"
seed="$(cd "$(dirname "$0")/.." && pwd)/testruns/.seed/opencode/opencode.db"
dir="$(mktemp -d /tmp/opencode/compaction-test-XXXXXX)"
mkdir -p "$dir/opencode" && cp "$seed" "$dir/opencode/"
export XDG_DATA_HOME="$dir"
fail() { echo "FAIL: $*"; exit 1; }

timeout 120 opencode run --format json --model "$model" "Reply with the single word: one" > "$dir/r1.json" 2>&1
sid=$(opencode session list 2>/dev/null | awk 'NR==1{print $1}')
[ -n "$sid" ] || fail "no session created"
opencode api get "/api/session/$sid/message" | grep -q '"type":"compaction"' && fail "a compaction is listed before one was requested"

opencode api post "/api/session/$sid/compact" --data '{}' > /dev/null || fail "compact request refused"
sleep 15
timeout 120 opencode run --format json --continue --model "$model" "Reply with the single word: two" > "$dir/r2.json" 2>&1
opencode api get "/api/session/$sid/message" | grep -q '"type":"compaction"' || fail "no compaction entry in the session messages"
echo "ok: compaction is visible in GET /api/session/$sid/message (not in the run --format json stream: $(grep -ci compact "$dir/r2.json") mentions)"

opencode api post "/api/session/$sid/prompt" --data '{"text":"Reminder test: answer with the single word: three"}' | grep -q '"delivery":"steer"' || fail "prompt injection refused"
sleep 15
opencode api get "/api/session/$sid/message" | grep -q 'Reminder test' || fail "the injected message is not in the session"
echo "ok: a message injected with POST /api/session/$sid/prompt is in the session"
echo "PASS ($dir)"
