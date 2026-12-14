#!/usr/bin/env bash
# Puts together a directory that runs on another Linux x86_64 computer, without this project, Java or Docker:
#
#   lingosmash-linux-x86_64/
#     translate                    the native executable            (./build-native.sh)
#     native/lib/                  llama.cpp's libraries            (./get-llama.sh)
#                                  and libgomp.so.1 of Ubuntu 22.04 (fetched here, with Docker)
#     models/Hy-MT3-7B-IQ2.gguf    the default model                (./get-model.sh)
#     README.txt
#
#   ./make-dist.sh [DIR]           default DIR: dist/lingosmash-linux-x86_64
#
# The executable looks for native/lib and models/ next to itself, so the directory can be copied anywhere.
set -euo pipefail

HERE="$(dirname "$(readlink -f "${BASH_SOURCE[0]}")")"
DIST="${1:-$HERE/dist/lingosmash-linux-x86_64}"
MODEL=Hy-MT3-7B-IQ2.gguf

die() { echo "make-dist: $*" >&2; exit 1; }

[ -x "$HERE/target/lingosmash" ] || die "target/lingosmash is missing; build it with ./mvnw package && ./build-native.sh"
[ -e "$HERE/native/lib/libllama.so.1" ] || die "native/lib is missing; fetch it with ./get-llama.sh"
[ -f "$HERE/models/$MODEL" ] || die "models/$MODEL is missing; fetch it with ./get-model.sh"
command -v docker >/dev/null || die "docker is needed to fetch libgomp.so.1 from Ubuntu 22.04"
[ ! -e "$DIST" ] || die "$DIST exists already; remove it first"

# a run that fails leaves nothing behind
complete=
trap '[ -n "$complete" ] || rm -rf -- "$DIST"' EXIT

mkdir -p "$DIST/native" "$DIST/models"
cp "$HERE/target/lingosmash" "$DIST/lingosmash"
cp -a "$HERE/native/lib" "$DIST/native/lib"            # -a keeps the libfoo.so.1 symlinks
# The model is 3.9 GB: a hard link where the file system allows it, a copy otherwise.
cp -l "$HERE/models/$MODEL" "$DIST/models/$MODEL" 2>/dev/null || cp "$HERE/models/$MODEL" "$DIST/models/$MODEL"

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

It runs from any directory and through a symlink: it looks for native/lib and models/ next to the executable.
Nothing is sent anywhere; the model runs on this computer. A GPU from Intel, AMD or NVIDIA is used through
Vulkan when the system has one with a driver, otherwise the CPU; --cpu uses the CPU in any case. Translations
by the GPU and by the CPU can differ in single words.

Needs
    Linux on x86-64 with glibc 2.34 or newer (Ubuntu 22.04, Debian 12, Fedora 35, RHEL 9 and later)
    libstdc++.so.6 and libz.so.1, which every such system has
    5 GB of free memory; no Java; for a GPU, libvulkan.so.1 and the vendor's Vulkan driver

Contents
    translate                    the program: Kotlin, compiled to a native executable with GraalVM native-image
    native/lib/                  llama.cpp v1.1.1 (build b12977) with its CPU and Vulkan backends,
                                 MIT licence: native/lib/LICENSE
                                 https://github.com/ggml-org/llama.cpp
    native/lib/libgomp.so.1      GCC's OpenMP runtime from Ubuntu 22.04, GPL-3 with the GCC Runtime Library
                                 Exception: native/lib/LICENSE.libgomp
    models/Hy-MT3-7B-IQ2.gguf    Tencent Hy-MT3 7B, Apache-2.0 licence
                                 https://huggingface.co/tencent/Hy-MT3-7B-GGUF

Other models: --model FILE with a GGUF file of Hy-MT3-1.8B or TranslateGemma (that one needs --from LANG).
EOF

complete=1
echo "make-dist: $DIST ($(du -sh "$DIST" | cut -f1))"
