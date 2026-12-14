#!/usr/bin/env bash
#
# get-llama.sh - fetch the pinned prebuilt llama.cpp runtime libraries and C headers.
#
#   ./get-llama.sh [LIB_DIR]                 into LIB_DIR (default: <script dir>/native/lib): the CPU backends
#                                            and the Vulkan backend, which uses an Intel, AMD or NVIDIA GPU
#                                            when the computer has one with a driver; without, the CPU is used
#   LLAMA_BACKEND=cpu ./get-llama.sh         the CPU backends only
#
# Pinned: llama.cpp release b12977 == tag v1.1.1, official "ubuntu-x64" assets, verified by sha256.
#
# Result:
#   LIB_DIR/                  only the runtime files an embedding application needs:
#       libllama.so.1 -> libllama.so.1.1.1
#       libggml.so.1 -> libggml.so.1.2.0
#       libggml-base.so.1 -> libggml-base.so.1.2.0
#       libggml-cpu-<microarch>.so   (all CPU variants; ggml picks the best one at run time)
#       libggml-vulkan.so            (not with LLAMA_BACKEND=cpu)
#       LICENSE
#   LIB_DIR/../include/       llama.h and the ggml headers it includes, in one flat directory
#                             (input of scripts/gen-bindings.sh)
#   LIB_DIR/../.dl/           the downloaded release tarball
#
# Every run installs the libraries again from the verified tarball, so running the script repairs a
# damaged or mixed-up LIB_DIR. Only the first run downloads.
#
# Needs only bash, curl, GNU tar, sha256sum, coreutils.

set -euo pipefail

case "${1:-}" in
    -*)
        echo "usage: get-llama.sh [LIB_DIR]      (LLAMA_BACKEND=vulkan|cpu, default vulkan)" >&2
        exit 2
        ;;
esac

BUILD=b12977
TAG=v1.1.1
BASE_URL="https://github.com/ggml-org/llama.cpp/releases/download/${BUILD}"
RAW_URL="https://raw.githubusercontent.com/ggml-org/llama.cpp/${TAG}"

BACKEND="${LLAMA_BACKEND:-vulkan}"
case "$BACKEND" in
    cpu)
        ASSET="llama-${BUILD}-bin-ubuntu-x64.tar.gz"
        ASSET_SHA256="59087e9af2e630a53bc41949c297b69a34d8c2b5aa6b60e1aa1fe11804d0a76b"
        ;;
    vulkan)
        ASSET="llama-${BUILD}-bin-ubuntu-vulkan-x64.tar.gz"
        ASSET_SHA256="0c594d3959fc30b3bec61f7a6a488552bc78d97f3793ebd9e96400a4c168381a"
        ;;
    *)
        echo "get-llama: unsupported LLAMA_BACKEND='${BACKEND}' (use cpu or vulkan)" >&2
        exit 2
        ;;
esac

# include/llama.h and everything it #includes, transitively
# (llama.h -> ggml.h ggml-cpu.h ggml-backend.h ggml-opt.h gguf.h; ggml-backend.h -> ggml-alloc.h).
# Format: "<sha256>  <path in the repository>"
HEADERS="\
c959c06ffe64453f92101420bcd152dae5874a7751232b84679bb637322580a0  include/llama.h
b9d78326a718c78caadb2d64663026853f3995587bbce6faf1a35baf1057cbc1  ggml/include/ggml.h
316279e004cdeb8e6ef78599acb602bf79a8abdf897fed9fd1914808c1518c6e  ggml/include/ggml-cpu.h
31879e16308b7894f2156d34d0fb4fbf62e919c11799ebe656e5f9b2d2415052  ggml/include/ggml-backend.h
3586de1bc8a934b5c72339e2b6937b0641e8f149b512231e666f67de0736eea2  ggml/include/ggml-opt.h
108cb431b4e2c04e1ff1f1f21a8588a019da7d1f24ceca610d0d1ff0e24769fa  ggml/include/gguf.h
d114067f9099c4a0e2bbc0625c676d4894d9cf0ea27168ee072c7de0e71bb51d  ggml/include/ggml-alloc.h"

log() { printf 'get-llama: %s\n' "$*" >&2; }
die() { printf 'get-llama: ERROR: %s\n' "$*" >&2; exit 1; }

for tool in curl tar sha256sum mktemp; do
    command -v "$tool" >/dev/null 2>&1 || die "required tool not found: $tool"
done

case "$(uname -s)-$(uname -m)" in
    Linux-x86_64) ;;
    *) die "only Linux x86_64 is supported (found $(uname -s)-$(uname -m))" ;;
esac

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
LIB_DIR="${1:-${SCRIPT_DIR}/native/lib}"
mkdir -p "$LIB_DIR"
LIB_DIR="$(cd "$LIB_DIR" && pwd)"
PARENT_DIR="$(dirname "$LIB_DIR")"
INC_DIR="${PARENT_DIR}/include"
CACHE_DIR="${PARENT_DIR}/.dl"
mkdir -p "$INC_DIR" "$CACHE_DIR"

fetch() { # fetch <url> <dest> <sha256>: nothing to do when <dest> is there and has the checksum
    local url="$1" dest="$2" sha="$3" got
    if [ -f "$dest" ] && printf '%s  %s\n' "$sha" "$dest" | sha256sum --check --status -; then
        return 0
    fi
    log "downloading ${url}"
    curl --fail --location --silent --show-error --retry 3 --proto '=https' --tlsv1.2 -o "${dest}.part" "$url" \
        || die "download failed: ${url}"
    if ! printf '%s  %s\n' "$sha" "${dest}.part" | sha256sum --check --status -; then
        got="$(sha256sum "${dest}.part" | cut -d' ' -f1)"
        rm -f "${dest}.part"
        die "sha256 mismatch for ${url}: expected ${sha}, got ${got}"
    fi
    mv -f "${dest}.part" "$dest"
}

# ---------------------------------------------------------------------------------------------------------------------
# 1. runtime libraries
# ---------------------------------------------------------------------------------------------------------------------
TARBALL="${CACHE_DIR}/${ASSET}"
fetch "${BASE_URL}/${ASSET}" "$TARBALL" "$ASSET_SHA256"

STAGE="$(mktemp -d "${PARENT_DIR}/.llama-stage.XXXXXX")"
trap 'rm -rf "$STAGE"' EXIT

# Only the runtime set: libllama, libggml, libggml-base (real file + SONAME symlink), every CPU variant, the
# Vulkan backend when asked for. NOT extracted: the tools, lib*-impl.so, libllama-common, libmtmd, the
# unversioned lib*.so development symlinks, and libggml-rpc.so (it would register an "RPC" backend without
# devices and make llama_supports_gpu_offload() report true on a CPU-only install).
patterns=(
    "llama-${BUILD}/libllama.so.*"
    "llama-${BUILD}/libggml.so.*"
    "llama-${BUILD}/libggml-base.so.*"
    "llama-${BUILD}/libggml-cpu-*.so"
    "llama-${BUILD}/LICENSE"
)
if [ "$BACKEND" = vulkan ]; then
    patterns+=("llama-${BUILD}/libggml-vulkan.so")
fi
tar -xzf "$TARBALL" -C "$STAGE" --strip-components=1 --no-same-owner --wildcards "${patterns[@]}"

for f in libllama.so.1 libggml.so.1 libggml-base.so.1 libggml-cpu-x64.so LICENSE; do
    [ -e "${STAGE}/${f}" ] || die "archive layout changed: ${f} missing after extraction"
done

# Remove what an earlier run left behind (possibly the other backend), then move the new files in. A move
# puts each file in place whole: an interrupted run leaves libraries missing, never half-written ones.
rm -f "$LIB_DIR"/libllama.so* "$LIB_DIR"/libggml.so* "$LIB_DIR"/libggml-base.so* "$LIB_DIR"/libggml-*.so "$LIB_DIR"/LICENSE
mv -f "$STAGE"/* "$LIB_DIR"/
log "installed ${BUILD} (${BACKEND}) into ${LIB_DIR}"

# ---------------------------------------------------------------------------------------------------------------------
# 2. C headers for binding generation (one flat directory: llama.h says #include "ggml.h")
# ---------------------------------------------------------------------------------------------------------------------
while read -r sha path; do
    fetch "${RAW_URL}/${path}" "${INC_DIR}/$(basename "$path")" "$sha"
done <<EOF
$HEADERS
EOF
log "headers up to date (${TAG}) in ${INC_DIR}"
