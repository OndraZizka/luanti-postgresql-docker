#!/bin/bash
## Mavenizes and deploys every package listed in a file (author/name/releaseId per line, '#' comments allowed),
## in the order of the file. Dependencies not in the list are mavenized first (--with-dependencies).
## Usage: deploy-from-list.sh <list-file> [--local]      (the list is made by publish-order.py)
## Output goes to <list-file>.log.
set -euo pipefail

LIST="${1:?Usage: deploy-from-list.sh <list-file> [--local]}"; shift
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

mapfile -t TARGETS < <(grep -v '^\s*#' "$LIST" | grep -v '^\s*$')
echo "${#TARGETS[@]} packages from $LIST"

"$HERE/mavenize.sh" --with-dependencies "$@" "${TARGETS[@]}" 2>&1 | tee "$LIST.log"
echo "Failures: grep -E '^(Failed|Could not|No |Skipping)' $LIST.log"
