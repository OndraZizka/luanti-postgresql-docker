#!/bin/bash
## Mavenizes and deploys (mvn deploy -P ossrh, GPG-signed) all mods listed in family-server-mods.txt.
## Run from anywhere. The passphrase is read once and passed to GPG via MAVEN_GPG_PASSPHRASE.
set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
TOOL_DIR="$HERE/.."

cd "$TOOL_DIR"
mvn -q -B compile dependency:build-classpath -Dmdep.outputFile=target/classpath.txt

export GPG_TTY=$(tty)
read -rsp "GPG passphrase: " MAVEN_GPG_PASSPHRASE; export MAVEN_GPG_PASSPHRASE; echo
trap 'unset MAVEN_GPG_PASSPHRASE' EXIT

## Note: no --local, so this really deploys.
java -cp "target/classes:$(cat target/classpath.txt)" ch.zizka.luanti.mavenizer.MainKt \
    $(grep -v '^\s*#' "$HERE/family-server-mods.txt" | grep -v '^\s*$') \
    | tee "$HERE/deploy-family-server-mods.log"

echo "Done. Check the log for 'Failed' lines: grep -E '^(Failed|Could not|No )' $HERE/deploy-family-server-mods.log"
echo "Deployments with autoPublish=false still need to be published in the Central Portal."
