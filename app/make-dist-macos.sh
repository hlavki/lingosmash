#!/usr/bin/env bash
# Puts together the macOS distribution (Apple silicon), on macOS: jpackage makes app bundles only there.
#
#   lingosmash-macos-arm64/
#     LingoSmash.app               one jpackage application with two launchers on one Java runtime:
#                                  Contents/MacOS/lingosmash-ui, the window (what a double-click opens), and
#                                  Contents/MacOS/lingosmash, the command line; Contents/app holds the window's
#                                  jar (with the command line in it), Contents/runtime a Java runtime of only the
#                                  modules it needs (Eclipse Temurin's jmods), Contents/Frameworks llama.cpp
#                                  with its Metal backend
#     lingosmash                   a script that runs the command line in the bundle
#     README.txt, LICENSE, LICENSE-enterprise.txt, LICENSE-llama.cpp.txt
#
# and next to it lingosmash-macos-arm64.tar.gz. No model: lingosmash downloads it on first use.
#
#   ./get-llama.sh && (cd .. && ./mvnw -pl app -am package -Dskiko.target=macos-arm64) && ./make-dist-macos.sh [DIR]
#
# llama.cpp goes into the bundle as jpackage's app content, not afterwards: a bundle changed after jpackage has
# signed it (ad hoc) would not open. It goes to Contents/Frameworks, where a bundle keeps its libraries, and
# nothing but the libraries: codesign takes every file there for code. The launchers tell the program the
# folder (-Dlingosmash.libdir). The bundle is not signed by Apple, so a downloaded copy is quarantined:
# README.txt says how to open it. Written for macOS's bash 3.2 and BSD tools.
set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
DIST="${1:-$HERE/dist/lingosmash-macos-arm64}"
ARCHIVE="$DIST.tar.gz"
UI_JAR="$HERE/target/lingosmash-ui.jar"
BIN="${JAVA_HOME:+$JAVA_HOME/bin/}"

die() { echo "make-dist-macos: $*" >&2; exit 1; }

[ "$(uname -s)-$(uname -m)" = Darwin-arm64 ] || die "this runs on macOS on Apple silicon (jpackage makes app bundles only there)"
for tool in java jlink jpackage jdeps; do command -v "$BIN$tool" >/dev/null || die "no $tool; set JAVA_HOME to a JDK 25 or newer"; done
[ -e "$HERE/native/lib/libllama.1.dylib" ] || die "native/lib is missing; fetch it with ./get-llama.sh"
[ -f "$UI_JAR" ] || die "$UI_JAR is missing; build it in the repository root with ./mvnw -pl app -am package -Dskiko.target=macos-arm64"
# the jar carries the renderer of one platform
unzip -l "$UI_JAR" libskiko-macos-arm64.dylib >/dev/null 2>&1 \
    || die "$UI_JAR has no macOS renderer; build it in the repository root with ./mvnw -pl app -am package -Dskiko.target=macos-arm64"
[ ! -e "$DIST" ] || die "$DIST exists already; remove it first"

# jpackage's --app-version takes numbers only, and on macOS the first must be at least 1: a 0.x version is left
# to jpackage's default (1.0) in the bundle; lingosmash --version tells the real one.
VERSION="$(unzip -p "$UI_JAR" META-INF/MANIFEST.MF | sed -n 's/^Implementation-Version: *//p' | tr -d '\r')"
[ -n "$VERSION" ] || die "$UI_JAR has no Implementation-Version"
APP_VERSION="${VERSION%%-*}"
case "$APP_VERSION" in 0.*) VERSION_ARGS=() ;; *) VERSION_ARGS=(--app-version "$APP_VERSION") ;; esac

# a run that fails leaves nothing behind
complete=
WORK="$(mktemp -d)"
trap 'rm -rf -- "$WORK"; [ -n "$complete" ] || rm -rf -- "$DIST" "$ARCHIVE"' EXIT

mkdir -p "$WORK/input" "$WORK/Frameworks"
cp "$UI_JAR" "$WORK/input/lingosmash-ui.jar"
cp -P "$HERE"/native/lib/*.dylib "$WORK/Frameworks/"       # -P keeps the libfoo.1.dylib links

# The runtime: the modules the jar needs, as jdeps finds them, from Temurin's macOS jmods (scripts/jmods.sh).
"${BIN}jlink" --module-path "$("$HERE/scripts/jmods.sh" mac)" \
    --add-modules "$("${BIN}jdeps" --multi-release 25 --ignore-missing-deps --print-module-deps "$UI_JAR")" \
    --strip-native-commands --strip-java-debug-attributes --no-man-pages --no-header-files --compress zip-6 \
    --output "$WORK/runtime"

# The window is the main launcher, so that a double-click opens it; the command line is the second one. The
# names differ by more than case: macOS's file system does not tell "lingosmash" from "LingoSmash".
# $APPDIR is Contents/app.
printf 'main-class=eu.hlavki.lingosmash.MainKt\n' > "$WORK/lingosmash.properties"
"${BIN}jpackage" --type app-image --dest "$WORK/app" --name lingosmash-ui ${VERSION_ARGS[@]+"${VERSION_ARGS[@]}"} \
    --mac-package-name LingoSmash --mac-package-identifier eu.hlavki.lingosmash \
    --description "LingoSmash: desktop translation, without the friction" --vendor LingoSmash \
    --runtime-image "$WORK/runtime" --input "$WORK/input" \
    --main-jar lingosmash-ui.jar --main-class eu.hlavki.lingosmash.ui.UiMainKt \
    --add-launcher "lingosmash=$WORK/lingosmash.properties" --app-content "$WORK/Frameworks" \
    --java-options "--enable-native-access=ALL-UNNAMED" --java-options "--sun-misc-unsafe-memory-access=allow" \
    --java-options '-Dlingosmash.libdir=$APPDIR/../Frameworks'

APP="$WORK/app/lingosmash-ui.app"
for file in Contents/MacOS/lingosmash-ui Contents/MacOS/lingosmash Contents/app/lingosmash-ui.jar Contents/Frameworks/libllama.1.dylib; do
    [ -e "$APP/$file" ] || die "jpackage's bundle has no $file"
done
mkdir -p "$DIST"
mv "$APP" "$DIST/LingoSmash.app"
# A script, not a link: jpackage's macOS launcher, started through a relative link, looks for the bundle from
# the current folder instead of the link's. The script follows links to itself (one in ~/bin, say) first.
cat > "$DIST/lingosmash" <<'EOF'
#!/bin/sh
# lingosmash: the command line of LingoSmash.app, which is beside this script
self=$0
while [ -L "$self" ]; do
    target=$(readlink "$self")
    case $target in
        /*) self=$target ;;
        *) self=$(dirname "$self")/$target ;;
    esac
done
exec "$(dirname "$self")/LingoSmash.app/Contents/MacOS/lingosmash" "$@"
EOF
chmod 755 "$DIST/lingosmash"
cp "$HERE/../LICENSE" "$DIST/LICENSE"
cp "$HERE/../ee/LICENSE" "$DIST/LICENSE-enterprise.txt"
cp "$HERE/native/lib/LICENSE" "$DIST/LICENSE-llama.cpp.txt"

cat > "$DIST/README.txt" <<'EOF'
LingoSmash: desktop translation, without the friction (macOS, Apple silicon): LingoSmash.app as a window,
lingosmash on the command line

    ./lingosmash --to sk "Good morning, how are you?"
    ./lingosmash --to German < letter.txt > brief.txt    # blank lines separate paragraphs and are kept
    ./lingosmash --help                                  # all options; --list-languages: the 102 languages

The first translation downloads the model, after asking (--yes does not ask), Tencent Hy-MT3 7B (5.1 GB,
Apache-2.0 licence), into ~/Library/Application Support/lingosmash/models (set LINGOSMASH_MODELS to put it
elsewhere); every later run uses it from there. An interrupted download continues on the next run. --model
hymt3-1.8b (1.3 GB, faster, weaker), --model translategemma-4b (2.5 GB, needs --from LANG) and --model
translategemma-12b (7.3 GB, the most natural wording, needs --from LANG and a strong computer) are the other
models it knows; --model also takes the path of a GGUF file. lingosmash --models lists the downloaded models
and the space they take; lingosmash --remove-model MODEL removes one.

The window: open LingoSmash.app (it may go to /Applications). The text on the left, its translation on the
right, translated while you type. Closing it leaves an icon in the menu bar, and the model stays loaded;
copying the same text twice (Cmd+C+C) in any program shows its translation in a small popup.

The model runs on this computer, on the GPU through Metal; the text goes elsewhere only when you name a
server with --server (or LINGOSMASH_SERVER): a llama-server at http://, or a LingoSmash server at grpc://, over both
unencrypted. ./lingosmash --check tells
whether the models fit this computer.

Opening it the first time
    LingoSmash is not signed by Apple, so macOS stops a downloaded copy ("cannot be opened", "damaged").
    Either open LingoSmash.app with right-click > Open once, or clear the download mark in a terminal:
        xattr -dr com.apple.quarantine LingoSmash.app

LingoSmash is free software under the GNU Affero General Public License, version 3 or later: LICENSE.
What an organisation sets for its computers is LingoSmash Enterprise, under a licence of its own: LICENSE-enterprise.txt. It does nothing
until an administrator sets something.
Its source code: https://github.com/hlavki/lingosmash

Contents
    LICENSE                      LingoSmash's licence, the GNU AGPL v3
    LICENSE-enterprise.txt       the licence of LingoSmash Enterprise
    LingoSmash.app               the window and the command line: Kotlin and Compose Multiplatform, packaged
                                 with jpackage together with a Java runtime (Eclipse Temurin) of only the
                                 modules they need; GPLv2 with the Classpath Exception: Contents/runtime/legal
    LICENSE-llama.cpp.txt        llama.cpp's licence, MIT
    LingoSmash.app/Contents/Frameworks/
                                 llama.cpp v1.2.0 (build b13368) with its Metal backend;
                                 https://github.com/ggml-org/llama.cpp
    lingosmash                   runs the command line in the bundle; it may be linked into a folder
                                 on the PATH (ln -s "$PWD/lingosmash" /usr/local/bin/)
EOF

tar -C "$(dirname "$DIST")" -czf "$ARCHIVE" "$(basename "$DIST")"

complete=1
echo "make-dist-macos: $DIST ($(du -sh "$DIST" | cut -f1)), $ARCHIVE ($(du -h "$ARCHIVE" | cut -f1))"
