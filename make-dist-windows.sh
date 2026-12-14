#!/usr/bin/env bash
# Puts together a directory that runs the command-line translator on Windows 10 or 11 (x64), without Java
# installed there and without this project:
#
#   lingosmash-windows-x64/
#     lingosmash.cmd                the launcher: lingosmash.cmd --to sk "Good morning"
#     get-model.cmd, get-model.ps1 download a model into models\ (windows/ of the project)
#     runtime\                     a Java runtime of only the modules the program needs (java.base), made by
#                                  jlink from Eclipse Temurin 25's Windows modules
#     lib\lingosmash.jar            the program (./mvnw package)
#     native\lib\                  llama.cpp's Windows libraries: CPU backends, Vulkan backend, LLVM OpenMP
#     models\Hy-MT3-7B-IQ2.gguf    the default model (./get-model.sh)
#     README.txt
#
#   ./make-dist-windows.sh [DIR]   default DIR: dist/lingosmash-windows-x64
#
# Next to DIR it writes DIR-without-model.zip (about 50 MB), the easier thing to carry to Windows; its
# README.txt says how to download the model there.
#
# Everything is made here, on Linux: jlink can link a runtime for another platform from that platform's
# modules, as long as they have its own version. Downloads are kept in .tools/windows.
set -euo pipefail

HERE="$(dirname "$(readlink -f "${BASH_SOURCE[0]}")")"
DIST="${1:-$HERE/dist/lingosmash-windows-x64}"
CACHE="$HERE/.tools/windows"
JAR="$HERE/target/lingosmash-0.1.0-SNAPSHOT.jar"
MODEL=Hy-MT3-7B-IQ2.gguf

# llama.cpp, the same release as get-llama.sh: b12977 == v1.1.1, Windows x64 with Vulkan (it has the CPU backends too)
LLAMA_ZIP=llama-b12977-bin-win-vulkan-x64.zip
LLAMA_URL="https://github.com/ggml-org/llama.cpp/releases/download/b12977/$LLAMA_ZIP"
LLAMA_SHA256=7eb25d19b6279242eadcd6bca45a1ffb2660b7de7fe074014ae6e2dc739c511f
# the Windows modules of Eclipse Temurin; their version must be that of the jlink below
JDK_VERSION=25.0.5.1
JMODS_ZIP=OpenJDK25U-jmods_x64_windows_hotspot_25.0.5.1_2.zip
JMODS_URL="https://github.com/adoptium/temurin25-binaries/releases/download/jdk-25.0.5.1%2B2/$JMODS_ZIP"
JMODS_SHA256=27262773630249d4173336a35dd8c10636f18a167a648b1dede6380c07d0f39e

die() { echo "make-dist-windows: $*" >&2; exit 1; }

JLINK="${JAVA_HOME:+$JAVA_HOME/bin/}jlink"
command -v "$JLINK" >/dev/null || die "no jlink; set JAVA_HOME to a JDK $JDK_VERSION"
[ "$("$JLINK" --version)" = "$JDK_VERSION" ] || die "jlink is $("$JLINK" --version); the Windows modules need jlink $JDK_VERSION (set JAVA_HOME)"
[ -f "$JAR" ] || die "$JAR is missing; build it with ./mvnw package"
[ -f "$HERE/models/$MODEL" ] || die "models/$MODEL is missing; fetch it with ./get-model.sh"
[ -f "$HERE/native/lib/LICENSE" ] || die "native/lib/LICENSE is missing (llama.cpp's licence); fetch it with ./get-llama.sh"
[ ! -e "$DIST" ] || die "$DIST exists already; remove it first"

fetch() { # file url sha256
    mkdir -p "$CACHE"
    if [ ! -f "$CACHE/$1" ] || ! echo "$3  $CACHE/$1" | sha256sum -c --quiet - 2>/dev/null; then
        echo "make-dist-windows: downloading $2"
        curl -fL --retry 3 -o "$CACHE/$1.part" "$2"
        echo "$3  $CACHE/$1.part" | sha256sum -c --quiet - || die "$1: wrong sha256"
        mv "$CACHE/$1.part" "$CACHE/$1"
    fi
}
fetch "$LLAMA_ZIP" "$LLAMA_URL" "$LLAMA_SHA256"
fetch "$JMODS_ZIP" "$JMODS_URL" "$JMODS_SHA256"

# a run that fails leaves nothing behind
complete=
WORK="$(mktemp -d "$CACHE/work.XXXXXX")"
trap 'rm -rf -- "$WORK"; [ -n "$complete" ] || rm -rf -- "$DIST"' EXIT

mkdir -p "$DIST/lib" "$DIST/native/lib" "$DIST/models"

# The runtime: java.base is all the program needs (jdeps --print-module-deps on the jar says so).
# --strip-debug would also strip native debug symbols, with objcopy: there are none in the Windows DLLs.
unzip -q "$CACHE/$JMODS_ZIP" -d "$WORK/jmods"
"$JLINK" --module-path "$(dirname "$(find "$WORK/jmods" -name java.base.jmod)")" --add-modules java.base \
    --strip-java-debug-attributes --no-header-files --no-man-pages --compress zip-6 --output "$DIST/runtime"

cp "$JAR" "$DIST/lib/lingosmash.jar"

# llama.cpp: the libraries only, none of its programs
unzip -q -j "$CACHE/$LLAMA_ZIP" -d "$WORK/llama" \
    'libomp.dll' 'ggml-base.dll' 'ggml.dll' 'llama.dll' 'ggml-cpu-*.dll' 'ggml-vulkan.dll' 'LICENSE-LLVM-OpenMP'
cp "$WORK"/llama/* "$DIST/native/lib/"
cp "$HERE/native/lib/LICENSE" "$DIST/native/lib/LICENSE"   # the release zip for Windows has none

# The model is 3.9 GB: a hard link where the file system allows it, a copy otherwise.
cp -l "$HERE/models/$MODEL" "$DIST/models/$MODEL" 2>/dev/null || cp "$HERE/models/$MODEL" "$DIST/models/$MODEL"

# Windows reads .cmd files in the console's code page and wants CRLF line ends.
sed 's/$/\r/' > "$DIST/lingosmash.cmd" <<'EOF'
@echo off
rem lingosmash: an offline translator. See lingosmash --help and README.txt.
setlocal
set "HERE=%~dp0"
rem The translation is written as UTF-8: switch the console to it, and back afterwards.
for /f "tokens=2 delims=:." %%c in ('chcp') do set "CODEPAGE=%%c"
chcp 65001 >nul
rem "%HERE%." because a path ending in a backslash before a quote would escape the quote
"%HERE%runtime\bin\java.exe" -Dlingosmash.home="%HERE%." -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -jar "%HERE%lib\lingosmash.jar" %*
set "STATUS=%ERRORLEVEL%"
if defined CODEPAGE chcp %CODEPAGE% >nul
exit /b %STATUS%
EOF

# The model download for Windows, kept in windows/ of the project.
for f in get-model.ps1 get-model.cmd; do
    sed 's/$/\r/' "$HERE/windows/$f" > "$DIST/$f"
done

sed 's/$/\r/' > "$DIST/README.txt" <<'EOF'
lingosmash: an offline translator for the command line (Windows 10 and 11, x64)

    lingosmash --to sk "Good morning, how are you?"
    lingosmash --to German < letter.txt > brief.txt      blank lines separate paragraphs and are kept
    lingosmash --help                                    all options; --list-languages: the 102 languages

Run it from this directory, or add the directory to the PATH; it finds its parts next to lingosmash.cmd.
Nothing is sent anywhere; the model runs on this computer. A GPU (Intel, AMD, NVIDIA) is used through
Vulkan when its driver is installed, otherwise the CPU; --cpu uses the CPU in any case.

Things to know
    The translation is printed as UTF-8: lingosmash.cmd switches the console to code page 65001 and back.
    Text with characters outside the Windows code page (for example Slovak letters on an English Windows)
    may arrive damaged as arguments: put it in a UTF-8 file and use  translate < file.txt  instead.
    Characters that cmd.exe treats specially (& | < > ^ %) must be inside quotes.
    It needs about 5 GB of free memory.

The model
    models\Hy-MT3-7B-IQ2.gguf (3.9 GB) is not in the zip without the model. Download it with
        get-model.cmd                   in cmd.exe or by double-click
        .\get-model.cmd                 in PowerShell
    which runs get-model.ps1: it continues an interrupted download and checks size and SHA-256.
    get-model.cmd hymt3-1.8b and get-model.cmd translategemma-4b fetch the two other models.
    By hand, in PowerShell ("curl.exe", since there "curl" means Invoke-WebRequest):
        curl.exe -L -o models\Hy-MT3-7B-IQ2.gguf https://huggingface.co/tencent/Hy-MT3-7B-GGUF/resolve/main/Hy-MT3-7B-IQ2.gguf
        Get-FileHash models\Hy-MT3-7B-IQ2.gguf
    The hash must be 78A1AEA29301D7AAB917CE9FE29ED22F37713EA4C2A61BD0459D307930977E50.

Contents
    lingosmash.cmd                the launcher
    get-model.cmd, get-model.ps1 the model download
    runtime\                     Java 25 (Eclipse Temurin 25.0.5.1), only the module java.base, made with jlink;
                                 GPLv2 with the Classpath Exception: runtime\legal
    lib\lingosmash.jar            the program, in Kotlin
    native\lib\                  llama.cpp v1.1.1 (build b12977), MIT licence: native\lib\LICENSE;
                                 libomp.dll is LLVM's OpenMP runtime: native\lib\LICENSE-LLVM-OpenMP
    models\Hy-MT3-7B-IQ2.gguf    Tencent Hy-MT3 7B, Apache-2.0 licence
                                 https://huggingface.co/tencent/Hy-MT3-7B-GGUF
EOF

# The same without the model, as a zip. Python's zipfile writes it: neither zip nor 7z is everywhere.
ZIP="$DIST-without-model.zip"
rm -f "$ZIP"
python3 -I - "$DIST" "$ZIP" <<'EOF'
import os, sys, zipfile
dist, out = sys.argv[1:3]
top = os.path.basename(dist)
with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as z:
    for root, dirs, files in os.walk(dist):
        dirs.sort()
        rel = os.path.relpath(root, dist)
        name = top if rel == "." else top + "/" + rel.replace(os.sep, "/")
        z.write(root, name + "/")                       # also the empty models/
        for f in sorted(files):
            if not f.endswith(".gguf"):
                z.write(os.path.join(root, f), name + "/" + f)
EOF

complete=1
echo "make-dist-windows: $ZIP ($(du -h "$ZIP" | cut -f1))"
echo "make-dist-windows: $DIST ($(du -sh "$DIST" | cut -f1); without the model $(du -sh --exclude="*.gguf" "$DIST" | cut -f1))"
