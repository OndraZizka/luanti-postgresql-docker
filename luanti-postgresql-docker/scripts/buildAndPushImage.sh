#!/usr/bin/env bash

set -euo pipefail

if [[ $# -lt 3 ]]; then
    echo "Usage: $0 <image-name> <dockerfile> <build-context> [--target <stage>] [--pull] [--no-cache]" >&2
    exit 2
fi

image_name="$1"
dockerfile="$2"
build_context="$3"
shift 3

build_args=(--file "$dockerfile")
while (($#)); do
    case "$1" in
        --target)
            if (($# < 2)); then
                echo "Missing stage name after --target" >&2
                exit 2
            fi
            build_args+=(--target "$2")
            shift 2
            ;;
        --pull|--no-cache)
            build_args+=("$1")
            shift
            ;;
        *)
            echo "Unknown option: $1" >&2
            exit 2
            ;;
    esac
done

git_hash="$(git rev-parse --short HEAD)"
versioned_image="${image_name}:$(date +%F)-${git_hash}"
latest_image="${image_name}:latest"

docker build "${build_args[@]}" --tag "$versioned_image" "$build_context"
docker image tag "$versioned_image" "$latest_image"

echo "🖼️ Pushing image \"$versioned_image\" (also tagging :latest)"
docker image push "$versioned_image"
docker image push "$latest_image"
