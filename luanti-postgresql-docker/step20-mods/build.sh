#!/usr/bin/env bash

set -euo pipefail

source ../config/config.sh

bash ../scripts/buildAndPushImage.sh \
    "$DOCKERHUB_USER/luanti-mineclonia-mods" \
    ./Dockerfile \
    . \
    --target luanti-mineclonia-mods

bash ../scripts/buildAndPushImage.sh \
    "$DOCKERHUB_USER/luanti-mineclonia-easy" \
    ./Dockerfile \
    . \
    --target luanti-mineclonia-easy
