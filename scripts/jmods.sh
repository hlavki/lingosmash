#!/usr/bin/env bash
# Prints the directory with Eclipse Temurin's jmods for OS (linux or windows, x64) of exactly the release of
# the JDK in JAVA_HOME (else the java on the PATH): jlink, and jpackage through it, links a runtime for any
# platform from those. Downloads them once into .tools/jmods/<release>-<os>, checked against the SHA-256
# that Adoptium's API gives. Temurin publishes jmods as a download of their own since JDK 24.
#
#   scripts/jmods.sh linux|windows
set -euo pipefail

OS="${1:?usage: scripts/jmods.sh linux|windows}"
HERE="$(dirname "$(dirname "$(readlink -f "${BASH_SOURCE[0]}")")")"
BIN="${JAVA_HOME:+$JAVA_HOME/bin/}"

die() { echo "jmods: $*" >&2; exit 1; }

# "25.0.5.1+2" of a java.runtime.version such as "25.0.5.1+2-LTS" or "25.0.5.1+2-suse-01699-x8664"
RUNTIME="$("${BIN}java" -XshowSettings:properties -version 2>&1 | sed -n 's/^ *java\.runtime\.version = \([0-9.]*+[0-9]*\).*/\1/p')"
[ -n "$RUNTIME" ] || die "cannot tell the version of ${BIN}java"
RELEASE="jdk-$RUNTIME"
DIR="$HERE/.tools/jmods/$RELEASE-$OS"

if [ ! -f "$DIR/java.base.jmod" ]; then
    read -r NAME URL SHA256 < <(
        curl -fsSL "https://api.adoptium.net/v3/assets/release_name/eclipse/${RELEASE//+/%2B}?architecture=x64&image_type=jmods&os=$OS" |
        python3 -I -c 'import json, sys
p = json.load(sys.stdin)["binaries"][0]["package"]
print(p["name"], p["link"], p["checksum"])'
    ) || die "Eclipse Temurin has no $OS jmods for $RELEASE; use a Temurin JDK of a released version (JAVA_HOME)"
    mkdir -p "$HERE/.tools/jmods"
    WORK="$(mktemp -d "$HERE/.tools/jmods/work.XXXXXX")"
    trap 'rm -rf -- "$WORK"' EXIT
    echo "jmods: downloading $URL" >&2
    curl -fsSL --retry 3 -o "$WORK/$NAME" "$URL"
    echo "$SHA256  $WORK/$NAME" | sha256sum -c --quiet - || die "$NAME: wrong sha256"
    mkdir "$WORK/x"
    case "$NAME" in
        *.zip) unzip -q "$WORK/$NAME" -d "$WORK/x" ;;
        *) tar -xzf "$WORK/$NAME" -C "$WORK/x" ;;
    esac
    BASE="$(find "$WORK/x" -name java.base.jmod)"
    [ -n "$BASE" ] || die "no java.base.jmod in $NAME"
    rm -rf "$DIR"
    mv "$(dirname "$BASE")" "$DIR"
fi
echo "$DIR"
