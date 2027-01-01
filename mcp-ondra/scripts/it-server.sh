#!/usr/bin/env bash
# Starts (or restarts, with a fresh world) a throw-away Luanti + Mineclonia server for integration tests.
# Usage: scripts/it-server.sh [start|stop|logs]    Server listens on UDP 30001. Never announced publicly.
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
image="${ONDRA_IT_IMAGE:-ondrejzizka/luanti-mineclonia-demo:latest}"
name="ondra-it-server"
cmd="${1:-start}"
case "$cmd" in
  stop) docker rm -f "$name" >/dev/null 2>&1 || true ;;
  logs) docker logs -f "$name" ;;
  start)
    docker rm -f "$name" >/dev/null 2>&1 || true
    mkdir -p "$here/knowledge"
    docker run --rm "$image" cat /config/.minetest/main-config/minetest.conf > "$here/knowledge/.it-minetest.conf" 2>/dev/null || {
      docker run -d --name "$name-tmp" "$image" >/dev/null; sleep 5
      docker cp "$name-tmp:/config/.minetest/main-config/minetest.conf" "$here/knowledge/.it-minetest.conf"; docker rm -f "$name-tmp" >/dev/null; }
    sed -i 's/^server_announce = true/server_announce = false/' "$here/knowledge/.it-minetest.conf"
    printf 'mcl_keepInventory = false\ndefault_privs = interact, shout, give, settime, teleport\n' >> "$here/knowledge/.it-minetest.conf"
    docker run -d --name "$name" -p 30001:30000/udp \
      -v "$here/knowledge/.it-minetest.conf:/config/.minetest/main-config/minetest.conf:ro" "$image" >/dev/null
    for _ in $(seq 1 60); do
      if docker logs "$name" 2>&1 | grep -q "listening on"; then echo "server ready on udp/30001"; exit 0; fi
      sleep 1
    done
    echo "server did not become ready" >&2; exit 1 ;;
esac
