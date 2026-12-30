#!/usr/bin/env bash

set -euo pipefail

source ../config/config.sh

bash ../scripts/buildAndPushImage.sh \
    "$DOCKERHUB_USER/luanti-mineclonia" \
    ./Dockerfile \
    . \
    --pull \
    --no-cache
