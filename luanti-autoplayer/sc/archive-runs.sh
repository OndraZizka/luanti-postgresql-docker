#!/usr/bin/env bash
# usage: sc/archive-runs.sh LOG...   Gzips the given run logs into docs/runs/, then rebuilds docs/runs/stats.csv and summary.md
set -u
here="$(cd "$(dirname "$0")/.." && pwd)"
dest="$here/docs/runs"
mkdir -p "$dest"
for log in "$@"; do
  [ -s "$log" ] || continue
  gzip -c "$log" > "$dest/$(basename "$log").gz"
done
python3 -I "$here/sc/run-stats.py" $(ls "$dest"/run-*.log.gz | sort -V) > "$dest/stats.csv"
python3 -I "$here/sc/run-summary.py" "$dest/stats.csv" > "$dest/summary.md"
