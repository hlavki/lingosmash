#!/usr/bin/env bash
# Puts together a directory that runs on another Linux x86_64 computer, without this project or Java:
#
#   lingosmash-linux-x86_64/
#     lingosmash                   the native executable            (./build-native.sh)
#     native/lib/                  llama.cpp's libraries            (./get-llama.sh)
#                                  and libgomp.so.1 of Ubuntu 22.04 (fetched here, with Docker)
#     README.txt
#
# and next to it the same as lingosmash-linux-x86_64.tar.gz. No model: lingosmash downloads it on first use.
#
#   ./make-dist.sh [DIR]           default DIR: dist/lingosmash-linux-x86_64
#
# The executable looks for native/lib next to itself, so the directory can be copied anywhere.
set -euo pipefail

HERE="$(dirname "$(readlink -f "${BASH_SOURCE[0]}")")"
DIST="${1:-$HERE/dist/lingosmash-linux-x86_64}"
ARCHIVE="$DIST.tar.gz"

die() { echo "make-dist: $*" >&2; exit 1; }

[ -x "$HERE/target/lingosmash" ] || die "target/lingosmash is missing; build it with ./mvnw package && ./build-native.sh"
[ -e "$HERE/native/lib/libllama.so.1" ] || die "native/lib is missing; fetch it with ./get-llama.sh"
command -v docker >/dev/null || die "docker is needed to fetch libgomp.so.1 from Ubuntu 22.04"
[ ! -e "$DIST" ] || die "$DIST exists already; remove it first"

# a run that fails leaves nothing behind
complete=
trap '[ -n "$complete" ] || rm -rf -- "$DIST" "$ARCHIVE"' EXIT

mkdir -p "$DIST/native"
cp "$HERE/target/lingosmash" "$DIST/lingosmash"
cp -a "$HERE/native/lib" "$DIST/native/lib"            # -a keeps the libfoo.so.1 symlinks

# libgomp.so.1, GCC's OpenMP runtime, is the one library llama.cpp needs that a minimal Debian or Ubuntu does
# not have. Ubuntu 22.04's copy needs glibc 2.34, as llama.cpp's libraries do; this host's own may need a
# newer one. libggml-base.so looks next to itself first (RUNPATH $ORIGIN), so this copy is the one used.
docker run --rm --network host ubuntu:22.04 sh -c '
    apt-get -qq update >/dev/null && apt-get -qq install -y libgomp1 >/dev/null 2>&1 &&
    tar -C / -cf - usr/lib/x86_64-linux-gnu/libgomp.so.1.0.0 usr/share/doc/libgomp1/copyright' |
    tar -x -C "$DIST/native/lib" \
        --transform 's|.*/libgomp\.so\.1\.0\.0|libgomp.so.1|' --transform 's|.*/copyright|LICENSE.libgomp|'
[ -s "$DIST/native/lib/libgomp.so.1" ] || die "could not fetch libgomp.so.1"

cat > "$DIST/README.txt" <<'EOF'
lingosmash: an offline translator for the command line (Linux x86_64)

    ./lingosmash --to sk "Good morning, how are you?"
    echo "Dobrý deň, ako sa máte?" | ./lingosmash        # target: the language of the locale, else English
    ./lingosmash --to German < letter.txt > brief.txt    # blank lines separate paragraphs and are kept
    ./lingosmash --help                                  # all options; --list-languages: the 102 languages

The first translation downloads the model, Tencent Hy-MT3 7B (3.9 GB, Apache-2.0 licence), into
~/.local/share/lingosmash/models ($XDG_DATA_HOME, or $LINGOSMASH_MODELS to put it elsewhere); every later
run uses it from there. An interrupted download continues on the next run. --model hymt3-1.8b (1.3 GB,
faster, weaker) and --model translategemma-4b (2.5 GB, needs --from LANG) are the other models it knows;
--model also takes the path of a GGUF file.

It runs from any directory and through a symlink: it looks for native/lib next to the executable.
Apart from the model download, nothing is sent anywhere: the model runs on this computer. A GPU from Intel,
AMD or NVIDIA is used through Vulkan when the system has one with a driver, otherwise the CPU; --cpu uses
the CPU in any case. Translations by the GPU and by the CPU can differ in single words.

Needs
    Linux on x86-64 with glibc 2.34 or newer (Ubuntu 22.04, Debian 12, Fedora 35, RHEL 9 and later)
    libstdc++.so.6 and libz.so.1, which every such system has
    5 GB of free memory and 4 GB of disk for the model; no Java; for a GPU, libvulkan.so.1 and a driver

Contents
    lingosmash                   the program: Kotlin, compiled to a native executable with GraalVM native-image
    native/lib/                  llama.cpp v1.1.1 (build b12977) with its CPU and Vulkan backends,
                                 MIT licence: native/lib/LICENSE
                                 https://github.com/ggml-org/llama.cpp
    native/lib/libgomp.so.1      GCC's OpenMP runtime from Ubuntu 22.04, GPL-3 with the GCC Runtime Library
                                 Exception: native/lib/LICENSE.libgomp
EOF

tar -C "$(dirname "$DIST")" -czf "$ARCHIVE" "$(basename "$DIST")"

complete=1
echo "make-dist: $DIST ($(du -sh "$DIST" | cut -f1)), $ARCHIVE ($(du -h "$ARCHIVE" | cut -f1))"
