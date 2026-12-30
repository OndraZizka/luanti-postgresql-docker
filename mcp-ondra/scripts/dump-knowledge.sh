#!/usr/bin/env bash
# Generates the game knowledge pack (recipes, fuel, mobs, item facts) from a throw-away local server.
# Usage: scripts/dump-knowledge.sh [image]   (default: ondrejzizka/luanti-mineclonia-demo:latest)
# Output: mcp-ondra/knowledge/mineclonia/*.json (gitignored; see docs/09-game-knowledge.md)
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
image="${1:-ondrejzizka/luanti-mineclonia-demo:latest}"
name="ondra-dump-$$"
out="$here/knowledge/mineclonia"
mkdir -p "$out"
# Never announce a throw-away server to the public list.
docker run -d --name "$name" "$image" >/dev/null
trap 'docker rm -f "$name" >/dev/null 2>&1 || true' EXIT
docker cp "$name:/config/.minetest/main-config/minetest.conf" "$here/knowledge/.minetest.conf"
sed -i 's/^server_announce = true/server_announce = false/' "$here/knowledge/.minetest.conf"
docker rm -f "$name" >/dev/null
docker run -d --name "$name" \
  -v "$here/knowledge/.minetest.conf:/config/.minetest/main-config/minetest.conf:ro" \
  -v "$here/server-mods/ondra_dump:/config/.minetest/worlds/DemoWorld/worldmods/ondra_dump:ro" \
  "$image" >/dev/null
for _ in $(seq 1 90); do
  if docker exec "$name" test -f /config/.minetest/worlds/DemoWorld/ondra_dump/recipes.json 2>/dev/null; then break; fi
  sleep 2
done
docker cp "$name:/config/.minetest/worlds/DemoWorld/ondra_dump/." "$out/"
rm -f "$here/knowledge/.minetest.conf"
echo "knowledge pack written to $out"
