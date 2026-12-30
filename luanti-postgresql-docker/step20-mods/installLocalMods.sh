#!/usr/bin/env bash
## Install local mod source directories after ContentDB packages, replacing any
## same-named installed mod so stale files from an older release cannot remain.
set -euo pipefail

LOCAL_MODS_DIR="${1:?Usage: installLocalMods.sh <local-mods-dir>}"

if [[ ! -d "$LOCAL_MODS_DIR" ]]; then
    echo "ERROR: Local mods directory does not exist: $LOCAL_MODS_DIR" >&2
    exit 1
fi

TARGET_MODS_DIR="/config/.minetest/mods"
mkdir -p "$TARGET_MODS_DIR"
shopt -s nullglob

for source_dir in "$LOCAL_MODS_DIR"/*/; do
    [[ -d "$source_dir" ]] || continue

    mod_name="${source_dir%/}"
    mod_name="${mod_name##*/}"
    if [[ -z "$mod_name" || "$mod_name" == "." || "$mod_name" == ".." || "$mod_name" == */* ]]; then
        echo "ERROR: Invalid local mod directory name: $source_dir" >&2
        exit 1
    fi
    if [[ ! -f "$source_dir/mod.conf" && ! -f "$source_dir/init.lua" ]]; then
        echo "ERROR: Expected mod.conf or init.lua at the root of $source_dir" >&2
        exit 1
    fi

    echo " * Installing local mod: $mod_name"
    rm -rf -- "/config/.minetest/mods/${mod_name:?}"
    mkdir -p "/config/.minetest/mods/$mod_name"
    cp -a -- "$source_dir/." "/config/.minetest/mods/$mod_name/"
done
