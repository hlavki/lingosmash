#!/usr/bin/env bash
# Puts together a directory that runs on another Linux x86_64 computer, without this project or Java:
#
#   lingosmash-linux-x86_64/
#     lingosmash                   the native executable            (./build-native.sh)
#     lingosmash-ui                the window: a link to ui/bin/lingosmash-ui
#     ui/                          the window, packaged by jpackage with a Java runtime of only the modules it
#                                  needs (the ...-ui.jar of ./mvnw package)
#     native/lib/                  llama.cpp's libraries, for both  (./get-llama.sh)
#                                  and libgomp.so.1 of Ubuntu 22.04 (a pinned package from Launchpad)
#     README.txt
#
# and next to it the same as lingosmash-linux-x86_64.tar.gz. No model: lingosmash downloads it on first use.
#
#   ./make-dist.sh [DIR]           default DIR: dist/lingosmash-linux-x86_64
#   NATIVE_UI=1 ./make-dist.sh     the window as a native executable (experimental, ./build-native-ui.sh) in
#                                  place of jpackage's: ui/lingosmash-ui; default DIR then ...-x86_64-native
#
# The executable looks for native/lib next to itself, so the directory can be copied anywhere.
set -euo pipefail

HERE="$(dirname "$(readlink -f "${BASH_SOURCE[0]}")")"
NATIVE_UI="${NATIVE_UI:-}"
DIST="${1:-$HERE/dist/lingosmash-linux-x86_64${NATIVE_UI:+-native}}"
ARCHIVE="$DIST.tar.gz"
UI_JAR="$HERE/target/lingosmash-ui.jar"
BIN="${JAVA_HOME:+$JAVA_HOME/bin/}"

die() { echo "make-dist: $*" >&2; exit 1; }

[ -x "$HERE/target/lingosmash" ] || die "target/lingosmash is missing; build it with ./mvnw package && ./build-native.sh"
[ -e "$HERE/native/lib/libllama.so.1" ] || die "native/lib is missing; fetch it with ./get-llama.sh"
[ -f "$UI_JAR" ] || die "$UI_JAR is missing; build it with ./mvnw package"
[ -z "$NATIVE_UI" ] || [ -x "$HERE/target/native-ui/lingosmash-ui" ] || die "target/native-ui is missing; build it with ./build-native-ui.sh"

# The version of this build (./mvnw package -Drevision=...), from the jar's manifest; jpackage takes only its
# numbers: 1.2.0 of 1.2.0-rc.1, 0.1.0 of 0.1.0-SNAPSHOT.
VERSION="$(unzip -p "$UI_JAR" META-INF/MANIFEST.MF | sed -n 's/^Implementation-Version: *//p' | tr -d '\r')"
[ -n "$VERSION" ] || die "$UI_JAR has no Implementation-Version"
APP_VERSION="${VERSION%%-*}"
for tool in java jlink jpackage jdeps; do command -v "$BIN$tool" >/dev/null || die "no $tool; set JAVA_HOME to a JDK 25 or newer"; done
for tool in curl python3 zstd; do command -v "$tool" >/dev/null || die "no $tool (libgomp.so.1 comes from Ubuntu 22.04's package)"; done
[ ! -e "$DIST" ] || die "$DIST exists already; remove it first"

# a run that fails leaves nothing behind
complete=
WORK="$(mktemp -d)"
trap 'rm -rf -- "$WORK"; [ -n "$complete" ] || rm -rf -- "$DIST" "$ARCHIVE"' EXIT

mkdir -p "$DIST/native"
cp "$HERE/target/lingosmash" "$DIST/lingosmash"
cp -a "$HERE/native/lib" "$DIST/native/lib"            # -a keeps the libfoo.so.1 symlinks

# libgomp.so.1, GCC's OpenMP runtime, is the one library llama.cpp needs that a minimal Debian or Ubuntu does
# not have. Ubuntu 22.04's copy needs glibc 2.34, as llama.cpp's libraries do; this host's own may need a
# newer one. libggml-base.so looks next to itself first (RUNPATH $ORIGIN), so this copy is the one used.
# The packages are pinned: Launchpad keeps every published file at its URL, and the SHA-256 is checked.
# Its licence text is in gcc-12-base, which libgomp1's documentation folder links to.
UBUNTU_GCC=12.3.0-1ubuntu1~22.04.5
deb() { # NAME SHA256: the package's data, unpacked into $WORK/deb
    local file="$HERE/.tools/ubuntu/${1}_${UBUNTU_GCC}_amd64.deb"
    if [ ! -f "$file" ]; then
        mkdir -p "$HERE/.tools/ubuntu"
        curl -fsSL --proto '=https' --tlsv1.2 --retry 3 -o "$file.part" \
            "https://launchpad.net/ubuntu/+archive/primary/+files/${1}_${UBUNTU_GCC}_amd64.deb"
        mv "$file.part" "$file"
    fi
    echo "$2  $file" | sha256sum -c --quiet - || { rm -f "$file"; die "${1}: wrong sha256"; }
    mkdir -p "$WORK/deb"
    # a .deb is an ar archive; its data.tar.zst member holds the files
    python3 -I -c 'import sys
data = open(sys.argv[1], "rb").read()
pos = 8
while pos < len(data):
    name, size = data[pos:pos + 16].decode().strip().rstrip("/"), int(data[pos + 48:pos + 58])
    if name == "data.tar.zst":
        sys.stdout.buffer.write(data[pos + 60:pos + 60 + size])
        break
    pos += 60 + size + (size & 1)' "$file" | zstd -dcq | tar -x -C "$WORK/deb"
}
deb libgomp1 8527ebbdda9ebc63102676f8de0c7de2ec02e9fec96f8f850919826718f412fa
deb gcc-12-base 9635868a03bc5bf8bd575f0b4563ea2e1203a2e325c30cfe8abe6eef1c9dcd7a
cp "$WORK/deb/usr/lib/x86_64-linux-gnu/libgomp.so.1.0.0" "$DIST/native/lib/libgomp.so.1"
cp "$WORK/deb/usr/share/doc/gcc-12-base/copyright" "$DIST/native/lib/LICENSE.libgomp"
[ -s "$DIST/native/lib/libgomp.so.1" ] || die "could not fetch libgomp.so.1"

if [ -n "$NATIVE_UI" ]; then
    # The native window: it finds native/lib one folder up (Locations.homeOf), its JDK libraries beside it.
    cp -a "$HERE/target/native-ui" "$DIST/ui"
    ln -s ui/lingosmash-ui "$DIST/lingosmash-ui"
    UI_TEXT="the window: Kotlin and Compose Multiplatform, compiled to a native executable with GraalVM
                                 native-image (experimental), with the JDK's AWT libraries; GPLv2 with the
                                 Classpath Exception"
else
    # The window: jpackage puts the jar, a launcher and a Java runtime into ui/. The runtime holds the modules
    # jdeps finds and is linked from Eclipse Temurin's jmods (scripts/jmods.sh): an OpenJDK runtime whatever JDK
    # builds it, and some JDKs (openSUSE's, for one) have no jmods of their own. The launcher points
    # lingosmash.home at the distribution ($APPDIR is ui/lib/app), so that the window uses native/lib above it.
    "${BIN}jlink" --module-path "$("$HERE/scripts/jmods.sh" linux)" \
        --add-modules "$("${BIN}jdeps" --multi-release 25 --ignore-missing-deps --print-module-deps "$UI_JAR")" \
        --strip-native-commands --strip-java-debug-attributes --no-man-pages --no-header-files --compress zip-6 \
        --output "$WORK/runtime"
    mkdir -p "$WORK/input"
    cp "$UI_JAR" "$WORK/input/lingosmash-ui.jar"
    "${BIN}jpackage" --type app-image --dest "$WORK/app" --name lingosmash-ui --app-version "$APP_VERSION" \
        --description "LingoSmash: desktop translation, without the friction" --vendor LingoSmash --runtime-image "$WORK/runtime" \
        --input "$WORK/input" --main-jar lingosmash-ui.jar --main-class eu.hlavki.lingosmash.ui.UiMainKt \
        --java-options "--enable-native-access=ALL-UNNAMED" \
        --java-options '-Dlingosmash.home=$APPDIR/../../..'
    mv "$WORK/app/lingosmash-ui" "$DIST/ui"
    ln -s ui/bin/lingosmash-ui "$DIST/lingosmash-ui"
    UI_TEXT="the window: Kotlin and Compose Multiplatform, packaged with jpackage together
                                 with a Java runtime (Eclipse Temurin) of only the modules it needs; GPLv2 with
                                 the Classpath Exception: ui/lib/runtime/legal"
fi

README="$(cat <<'EOF'
LingoSmash: desktop translation, without the friction (Linux x86_64): lingosmash on the command line,
lingosmash-ui as a window

    ./lingosmash --to sk "Good morning, how are you?"
    echo "Dobrý deň, ako sa máte?" | ./lingosmash        # target: the language of the locale, else English
    ./lingosmash --to German < letter.txt > brief.txt    # blank lines separate paragraphs and are kept
    ./lingosmash --help                                  # all options; --list-languages: the 102 languages

The first translation downloads the model, Tencent Hy-MT3 7B (3.9 GB, Apache-2.0 licence), into
~/.local/share/lingosmash/models ($XDG_DATA_HOME, or $LINGOSMASH_MODELS to put it elsewhere); every later
run uses it from there. An interrupted download continues on the next run. --model hymt3-1.8b (1.3 GB,
faster, weaker) and --model translategemma-4b (2.5 GB, needs --from LANG) are the other models it knows;
--model also takes the path of a GGUF file.

The window: ./lingosmash-ui. The text on the left, its translation on the right, translated while you type.
Closing it leaves an icon in the system tray, and the model stays loaded; copying the same text twice
(Ctrl+C+C, on Wayland with wl-clipboard installed) brings it up with the translation. ./lingosmash-ui --help
lists its options.

Both run from any directory and through a symlink: they look for native/lib next to themselves.
The model runs on this computer; the text goes elsewhere only when you name a llama-server with --server (or
LINGOSMASH_SERVER), and over plain http unencrypted. A GPU is used through Vulkan when the system has one with
a driver, otherwise the CPU; --cpu uses the CPU in any case. Translations by the GPU and by the CPU can differ
in single words. ./lingosmash --check tells whether the models fit this computer.

Needs
    Linux on x86-64 with glibc 2.34 or newer (tried: Ubuntu 22.04 and 24.04, Debian 12, Fedora, AlmaLinux 9, Arch)
    libstdc++.so.6 and libz.so.1, which every such system has
    5 GB of free memory and 4 GB of disk for the model; no Java; for a GPU, libvulkan.so.1 and a driver

LingoSmash is free software under the GNU Affero General Public License, version 3 or later: LICENSE.
Its source code: https://github.com/hlavki/lingosmash

Contents
    LICENSE                      LingoSmash's licence, the GNU AGPL v3
    lingosmash                   the command line: Kotlin, compiled to a native executable with GraalVM native-image
    lingosmash-ui, ui/           @UI@
    native/lib/                  llama.cpp v1.1.1 (build b12977) with its CPU and Vulkan backends,
                                 MIT licence: native/lib/LICENSE
                                 https://github.com/ggml-org/llama.cpp
    native/lib/libgomp.so.1      GCC's OpenMP runtime from Ubuntu 22.04, GPL-3 with the GCC Runtime Library
                                 Exception: native/lib/LICENSE.libgomp
EOF
)"
printf '%s\n' "${README//@UI@/$UI_TEXT}" > "$DIST/README.txt"
cp "$HERE/../LICENSE" "$DIST/LICENSE"

tar -C "$(dirname "$DIST")" -czf "$ARCHIVE" "$(basename "$DIST")"

complete=1
echo "make-dist: $DIST ($(du -sh "$DIST" | cut -f1)), $ARCHIVE ($(du -h "$ARCHIVE" | cut -f1))"
