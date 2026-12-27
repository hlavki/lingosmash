#!/usr/bin/env bash
# Prepares the Windows x64 distribution, without Java installed there and without this project:
#
#   lingosmash-windows-x64/        after scripts/package-windows.ps1 has run on Windows:
#     lingosmash.exe               the command line, a console program: lingosmash --to sk "Good morning"
#     lingosmash-ui.exe            the window
#     app\                         target/lingosmash-ui.jar (it holds the command line too) and the launchers'
#                                  configuration
#     runtime\                     a Java runtime of only the modules the jar needs (jdeps tells), linked from
#                                  Eclipse Temurin's Windows jmods
#     native\lib\                  llama.cpp's Windows libraries: CPU backends, Vulkan backend, LLVM OpenMP
#     README.txt, LICENSE.txt, LICENSE-enterprise.txt
#
# jpackage makes launchers only for the platform it runs on, so the work is split: this script, on Linux, puts
# README.txt, the licences and app-build\ (the jar, the runtime, llama.cpp's libraries, the version) into
# dist/lingosmash-windows-x64; scripts/package-windows.ps1, on Windows, makes the application of app-build\ and
# lingosmash-windows-x64.zip, as the build on GitHub does. No model: lingosmash downloads it on first use.
#
#   (cd .. && ./mvnw -pl app -am package -Dskiko.target=windows-x64)   the jar with the window's renderer for Windows
#   ./make-dist-windows.sh [DIR]                     default DIR: dist/lingosmash-windows-x64
#
# jlink links a runtime for another platform from that platform's modules (jmods) of exactly its own version:
# Eclipse Temurin's Windows jmods for the version of the JDK in JAVA_HOME (scripts/jmods.sh). Downloads are kept
# in .tools/windows.
set -euo pipefail

HERE="$(dirname "$(readlink -f "${BASH_SOURCE[0]}")")"
DIST="${1:-$HERE/dist/lingosmash-windows-x64}"
CACHE="$HERE/.tools/windows"
UI_JAR="$HERE/target/lingosmash-ui.jar"

# llama.cpp, the same release as get-llama.sh: b13368 == v1.2.0, Windows x64 with Vulkan (it has the CPU backends too)
LLAMA_ZIP=llama-b13368-bin-win-vulkan-x64.zip
LLAMA_URL="https://github.com/ggml-org/llama.cpp/releases/download/b13368/$LLAMA_ZIP"
LLAMA_SHA256=77549767d85ad0fa04d8c5823394baad7b24ee032e2f444b065c65d51e125a07

die() { echo "make-dist-windows: $*" >&2; exit 1; }

BIN="${JAVA_HOME:+$JAVA_HOME/bin/}"
for tool in java jlink jdeps; do command -v "$BIN$tool" >/dev/null || die "no $tool; set JAVA_HOME to a JDK 25 or newer"; done
for tool in curl unzip sha256sum; do command -v "$tool" >/dev/null || die "$tool is needed"; done
[ -f "$UI_JAR" ] || die "$UI_JAR is missing; build it in the repository root with ./mvnw -pl app -am package -Dskiko.target=windows-x64"
# the jar carries the renderer of one platform; with the Linux one the window would not start on Windows
unzip -l "$UI_JAR" skiko-windows-x64.dll >/dev/null 2>&1 \
    || die "$UI_JAR has no Windows renderer; build it in the repository root with ./mvnw -pl app -am package -Dskiko.target=windows-x64"
[ -f "$HERE/native/lib/LICENSE" ] || die "native/lib/LICENSE is missing (llama.cpp's licence); fetch it with ./get-llama.sh"
[ ! -e "$DIST" ] || die "$DIST exists already; remove it first"

fetch() { # file url sha256
    mkdir -p "$CACHE"
    if [ ! -f "$CACHE/$1" ] || ! echo "$3  $CACHE/$1" | sha256sum -c --quiet - 2>/dev/null; then
        echo "make-dist-windows: downloading $2"
        curl -fsSL --proto '=https' --retry 3 -o "$CACHE/$1.part" "$2"
        echo "$3  $CACHE/$1.part" | sha256sum -c --quiet - || die "$1: wrong sha256"
        mv "$CACHE/$1.part" "$CACHE/$1"
    fi
}

# The Windows jmods of the Temurin release whose version is that of this JDK (scripts/jmods.sh).
JMODS="$("$HERE/scripts/jmods.sh" windows)"
RUNTIME="$(basename "$JMODS" | sed 's/^jdk-//; s/-windows$//')"

fetch "$LLAMA_ZIP" "$LLAMA_URL" "$LLAMA_SHA256"

# a run that fails leaves nothing behind
complete=
WORK="$(mktemp -d "$CACHE/work.XXXXXX")"
trap 'rm -rf -- "$WORK"; [ -n "$complete" ] || rm -rf -- "$DIST"' EXIT

BUILD="$DIST/app-build"
mkdir -p "$BUILD/input" "$BUILD/content/native/lib"

# the jar and the version for jpackage's --app-version: its numbers (1.2.0 of 1.2.0-rc.1)
cp "$UI_JAR" "$BUILD/input/lingosmash-ui.jar"
VERSION="$(unzip -p "$UI_JAR" META-INF/MANIFEST.MF | sed -n 's/^Implementation-Version: *//p' | tr -d '\r')"
[ -n "$VERSION" ] || die "$UI_JAR has no Implementation-Version"
printf '%s\n' "${VERSION%%-*}" > "$BUILD/app-version"

# The runtime: the modules the jar needs, as jdeps finds them. --strip-debug would also strip native debug
# symbols, with objcopy: there are none in the Windows DLLs.
MODULES="$("${BIN}jdeps" --multi-release 25 --ignore-missing-deps --print-module-deps "$UI_JAR")"
"${BIN}jlink" --module-path "$JMODS" --add-modules "$MODULES" \
    --strip-native-commands --strip-java-debug-attributes --no-man-pages --no-header-files --compress zip-6 \
    --output "$BUILD/runtime"

# llama.cpp: the libraries only, none of its programs; jpackage puts native\ into the application as app content
unzip -q -j "$CACHE/$LLAMA_ZIP" -d "$WORK/llama" \
    'libomp.dll' 'ggml-base.dll' 'ggml.dll' 'llama.dll' 'ggml-cpu-*.dll' 'ggml-vulkan.dll' 'LICENSE-LLVM-OpenMP'
cp "$WORK"/llama/* "$BUILD/content/native/lib/"
cp "$HERE/native/lib/LICENSE" "$BUILD/content/native/lib/LICENSE"   # the release zip for Windows has none

sed 's/$/\r/' "$HERE/../LICENSE" > "$DIST/LICENSE.txt" # Notepad and Explorer know .txt
sed 's/$/\r/' "$HERE/../ee/LICENSE" > "$DIST/LICENSE-enterprise.txt"

sed "s/\$/\r/; s/@JAVA_VERSION@/$RUNTIME/; s/@MODULES@/$MODULES/" > "$DIST/README.txt" <<'EOF'
LingoSmash: desktop translation, without the friction (Windows x64): lingosmash on the command line,
lingosmash-ui.exe as a window

    lingosmash --to sk "Good morning, how are you?"
    lingosmash --to German < letter.txt > brief.txt      blank lines separate paragraphs and are kept
    lingosmash --help                                    all options; --list-languages: the 102 languages

The first translation downloads the model, after asking (--yes does not ask), Tencent Hy-MT3 7B (5.1 GB,
Apache-2.0 licence), into %LOCALAPPDATA%\lingosmash\models (set LINGOSMASH_MODELS to put it elsewhere); every
later run uses it from there. An interrupted download continues on the next run. --model hymt3-1.8b (1.3 GB,
faster, weaker), --model translategemma-4b (2.5 GB, needs --from LANG) and --model translategemma-12b (7.3 GB,
the most natural wording, needs --from LANG and a strong computer) are the other models it knows; --model also
takes the path of a GGUF file. lingosmash --models lists the downloaded models and the space they take;
lingosmash --remove-model MODEL removes one.

The window: lingosmash-ui.exe. The text on the left, its translation on the right, translated while you type.
Closing it leaves an icon in the notification area, and the model stays loaded; copying the same text twice
(Ctrl+C+C) in any program shows its translation in a small popup.

Run lingosmash from this directory, or add the directory to the PATH. The model runs on this computer; the
text goes elsewhere only when you name a server with --server (or LINGOSMASH_SERVER): a llama-server at http://,
or a LingoSmash server at grpc://, over both unencrypted. A GPU is used through Vulkan when its driver is installed, otherwise the CPU; --cpu uses the
CPU in any case. lingosmash --check tells whether the models fit this computer.

Things to know
    The translation is printed as UTF-8: lingosmash switches the console to code page 65001 while it runs.
    It was tried on Windows Server 2025 (the build on GitHub) and under Wine; other Windows versions may work.
    It needs about 5 GB of free memory and 4 GB of disk for the model.

LingoSmash is free software under the GNU Affero General Public License, version 3 or later: LICENSE.txt.
What an organisation sets for its computers is LingoSmash Enterprise, under a licence of its own: LICENSE-enterprise.txt. It does nothing
until an administrator sets something.
Its source code: https://github.com/hlavki/lingosmash

Contents
    LICENSE.txt                  LingoSmash's licence, the GNU AGPL v3
    LICENSE-enterprise.txt       the licence of LingoSmash Enterprise
    lingosmash.exe,              the command line and the window: Kotlin and Compose Multiplatform, packaged
    lingosmash-ui.exe, app\      with jpackage
    runtime\                     Java (Eclipse Temurin @JAVA_VERSION@), only the modules @MODULES@,
                                 made with jlink; GPLv2 with the Classpath Exception: runtime\legal
    native\lib\                  llama.cpp v1.2.0 (build b13368), MIT licence: native\lib\LICENSE;
                                 libomp.dll is LLVM's OpenMP runtime: native\lib\LICENSE-LLVM-OpenMP
EOF

complete=1
echo "make-dist-windows: $DIST ($(du -sh "$DIST" | cut -f1)) prepared; on Windows, scripts/package-windows.ps1 makes the application and the zip"
