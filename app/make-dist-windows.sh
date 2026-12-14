#!/usr/bin/env bash
# Puts together a directory that runs the command-line translator on Windows x64, without Java
# installed there and without this project:
#
#   lingosmash-windows-x64/
#     lingosmash.cmd               the launcher: lingosmash --to sk "Good morning"
#     runtime\                     a Java runtime of only the modules the program needs (jdeps tells), made by
#                                  jlink from Eclipse Temurin's Windows modules
#     lib\lingosmash.jar           the program (./mvnw package)
#     native\lib\                  llama.cpp's Windows libraries: CPU backends, Vulkan backend, LLVM OpenMP
#     README.txt
#     ui-build\                    the window, when the window's jar has the Windows renderer
#                                  (./mvnw package -Dskiko.target=windows-x64): its jar and its Java runtime.
#                                  jpackage, which runs only on Windows, makes ui\ of it and the zip:
#                                  scripts/package-ui-windows.ps1, as the build on GitHub does.
#
# and next to it lingosmash-windows-x64.zip of all but ui-build\. No model: lingosmash downloads it on first use.
#
#   ./make-dist-windows.sh [DIR]   default DIR: dist/lingosmash-windows-x64
#
# Everything is made here, on Linux: jlink links a runtime for another platform from that platform's modules
# (jmods) of exactly its own version. They are taken from Eclipse Temurin for the version of the JDK in
# JAVA_HOME (else the java on the PATH); downloads are kept in .tools/windows.
set -euo pipefail

HERE="$(dirname "$(readlink -f "${BASH_SOURCE[0]}")")"
DIST="${1:-$HERE/dist/lingosmash-windows-x64}"
ARCHIVE="$DIST.zip"
CACHE="$HERE/.tools/windows"
JAR="$HERE/target/lingosmash.jar"
UI_JAR="$HERE/target/lingosmash-ui.jar"

# llama.cpp, the same release as get-llama.sh: b12977 == v1.1.1, Windows x64 with Vulkan (it has the CPU backends too)
LLAMA_ZIP=llama-b12977-bin-win-vulkan-x64.zip
LLAMA_URL="https://github.com/ggml-org/llama.cpp/releases/download/b12977/$LLAMA_ZIP"
LLAMA_SHA256=7eb25d19b6279242eadcd6bca45a1ffb2660b7de7fe074014ae6e2dc739c511f

die() { echo "make-dist-windows: $*" >&2; exit 1; }

BIN="${JAVA_HOME:+$JAVA_HOME/bin/}"
for tool in java jlink jdeps; do command -v "$BIN$tool" >/dev/null || die "no $tool; set JAVA_HOME to a JDK 25 or newer"; done
for tool in curl unzip python3 sha256sum; do command -v "$tool" >/dev/null || die "$tool is needed"; done
[ -f "$JAR" ] || die "$JAR is missing; build it with ./mvnw package"
[ -f "$HERE/native/lib/LICENSE" ] || die "native/lib/LICENSE is missing (llama.cpp's licence); fetch it with ./get-llama.sh"
[ ! -e "$DIST" ] || die "$DIST exists already; remove it first"

fetch() { # file url sha256
    mkdir -p "$CACHE"
    if [ ! -f "$CACHE/$1" ] || ! echo "$3  $CACHE/$1" | sha256sum -c --quiet - 2>/dev/null; then
        echo "make-dist-windows: downloading $2"
        curl -fsSL --retry 3 -o "$CACHE/$1.part" "$2"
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
trap 'rm -rf -- "$WORK"; [ -n "$complete" ] || rm -rf -- "$DIST" "$ARCHIVE"' EXIT

mkdir -p "$DIST/lib" "$DIST/native/lib"

# The runtime: the modules the jar needs, as jdeps finds them (java.base, java.net.http for the download).
# --strip-debug would also strip native debug symbols, with objcopy: there are none in the Windows DLLs.
MODULES="$("${BIN}jdeps" --multi-release 25 --ignore-missing-deps --print-module-deps "$JAR")"
"${BIN}jlink" --module-path "$JMODS" --add-modules "$MODULES" \
    --strip-java-debug-attributes --no-header-files --no-man-pages --compress zip-6 --output "$DIST/runtime"

cp "$JAR" "$DIST/lib/lingosmash.jar"
sed 's/$/\r/' "$HERE/../LICENSE" > "$DIST/LICENSE.txt" # Notepad and Explorer know .txt

# The window's jar and runtime, for scripts/package-ui-windows.ps1 on Windows. The jar carries the renderer of
# one platform; with the Linux one it would not start on Windows.
if [ -f "$UI_JAR" ] && unzip -l "$UI_JAR" skiko-windows-x64.dll >/dev/null 2>&1; then
    mkdir -p "$DIST/ui-build/input"
    cp "$UI_JAR" "$DIST/ui-build/input/lingosmash-ui.jar"
    # for jpackage's --app-version: the numbers of the build's version (1.2.0 of 1.2.0-rc.1)
    VERSION="$(unzip -p "$UI_JAR" META-INF/MANIFEST.MF | sed -n 's/^Implementation-Version: *//p' | tr -d '\r')"
    [ -n "$VERSION" ] || die "$UI_JAR has no Implementation-Version"
    printf '%s\n' "${VERSION%%-*}" > "$DIST/ui-build/app-version"
    "${BIN}jlink" --module-path "$JMODS" \
        --add-modules "$("${BIN}jdeps" --multi-release 25 --ignore-missing-deps --print-module-deps "$UI_JAR")" \
        --strip-native-commands --strip-java-debug-attributes --no-man-pages --no-header-files --compress zip-6 \
        --output "$DIST/ui-build/runtime"
    UI=1
else
    echo "make-dist-windows: no window: the window's jar has no Windows renderer (./mvnw package -Dskiko.target=windows-x64)"
    UI=
fi

# llama.cpp: the libraries only, none of its programs
unzip -q -j "$CACHE/$LLAMA_ZIP" -d "$WORK/llama" \
    'libomp.dll' 'ggml-base.dll' 'ggml.dll' 'llama.dll' 'ggml-cpu-*.dll' 'ggml-vulkan.dll' 'LICENSE-LLVM-OpenMP'
cp "$WORK"/llama/* "$DIST/native/lib/"
cp "$HERE/native/lib/LICENSE" "$DIST/native/lib/LICENSE"   # the release zip for Windows has none

# Windows reads .cmd files in the console's code page and wants CRLF line ends.
sed 's/$/\r/' > "$DIST/lingosmash.cmd" <<'EOF'
@echo off
rem lingosmash: an offline translator. See lingosmash --help and README.txt.
setlocal
set "HERE=%~dp0"
rem The translation is written as UTF-8: switch the console to it, and back afterwards.
for /f "tokens=2 delims=:." %%c in ('"%SystemRoot%\System32\chcp.com"') do set "CODEPAGE=%%c"
"%SystemRoot%\System32\chcp.com" 65001 >nul
rem "%HERE%." because a path ending in a backslash before a quote would escape the quote
"%HERE%runtime\bin\java.exe" -Dlingosmash.home="%HERE%." -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -jar "%HERE%lib\lingosmash.jar" %*
set "STATUS=%ERRORLEVEL%"
if defined CODEPAGE "%SystemRoot%\System32\chcp.com" %CODEPAGE% >nul
exit /b %STATUS%
EOF

sed "s/\$/\r/; s/@JAVA_VERSION@/$RUNTIME/; s/@MODULES@/$MODULES/" > "$DIST/README.txt" <<'EOF'
LingoSmash: desktop translation, without the friction (Windows x64): lingosmash on the command line,
ui\lingosmash-ui.exe as a window

    lingosmash --to sk "Good morning, how are you?"
    lingosmash --to German < letter.txt > brief.txt      blank lines separate paragraphs and are kept
    lingosmash --help                                    all options; --list-languages: the 102 languages

The first translation downloads the model, Tencent Hy-MT3 7B (3.9 GB, Apache-2.0 licence), into
%LOCALAPPDATA%\lingosmash\models (set LINGOSMASH_MODELS to put it elsewhere); every later run uses it from
there. An interrupted download continues on the next run. --model hymt3-1.8b (1.3 GB, faster, weaker) and
--model translategemma-4b (2.5 GB, needs --from LANG) are the other models it knows; --model also takes the
path of a GGUF file.

The window: ui\lingosmash-ui.exe. The text on the left, its translation on the right, translated while you type.
Closing it leaves an icon in the notification area, and the model stays loaded.

Run lingosmash from this directory, or add the directory to the PATH; it finds its parts next to lingosmash.cmd.
The model runs on this computer; the text goes elsewhere only when you name a llama-server with --server (or
LINGOSMASH_SERVER), and over plain http unencrypted. A GPU is used through Vulkan when its driver is
installed, otherwise the CPU; --cpu uses the CPU in any case. lingosmash --check tells whether the models fit
this computer.

Things to know
    The translation is printed as UTF-8: lingosmash.cmd switches the console to code page 65001 and back.
    Characters that cmd.exe treats specially (& | < > ^ %) must be inside quotes. Text from somewhere else
    (another program, the clipboard) belongs on standard input, not in the arguments: a " in it would let
    cmd.exe read the rest as commands.
    It was tried on Windows Server 2025 (the build on GitHub) and under Wine; other Windows versions may work.
    It needs about 5 GB of free memory and 4 GB of disk for the model.

LingoSmash is free software under the GNU Affero General Public License, version 3 or later: LICENSE.txt.
Its source code: https://github.com/hlavki/lingosmash

Contents
    LICENSE.txt                  LingoSmash's licence, the GNU AGPL v3
    lingosmash.cmd               the launcher
    runtime\                     Java (Eclipse Temurin @JAVA_VERSION@), only the modules @MODULES@,
                                 made with jlink; GPLv2 with the Classpath Exception: runtime\legal
    lib\lingosmash.jar           the command line, in Kotlin
    ui\                          the window (Kotlin, Compose Multiplatform), packaged with jpackage together with
                                 a Java runtime of only the modules it needs: ui\runtime\legal
    native\lib\                  llama.cpp v1.1.1 (build b12977), MIT licence: native\lib\LICENSE;
                                 libomp.dll is LLVM's OpenMP runtime: native\lib\LICENSE-LLVM-OpenMP
EOF

# The zip. Python's zipfile writes it: neither zip nor 7z is everywhere.
python3 -I - "$DIST" "$ARCHIVE" <<'EOF'
import os, sys, zipfile
dist, out = sys.argv[1:3]
top = os.path.basename(dist)
with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as z:
    for root, dirs, files in os.walk(dist):
        dirs.sort()
        rel = os.path.relpath(root, dist)
        if rel == "ui-build" or rel.startswith("ui-build" + os.sep):
            continue  # for scripts/package-ui-windows.ps1 on Windows, which writes the zip again with ui\
        name = top if rel == "." else top + "/" + rel.replace(os.sep, "/")
        for f in sorted(files):
            z.write(os.path.join(root, f), name + "/" + f)
EOF

complete=1
echo "make-dist-windows: $DIST ($(du -sh "$DIST" | cut -f1)), $ARCHIVE ($(du -h "$ARCHIVE" | cut -f1))"
[ -z "$UI" ] || echo "make-dist-windows: the window is prepared in ui-build; on Windows: scripts/package-ui-windows.ps1 makes ui and the zip"
