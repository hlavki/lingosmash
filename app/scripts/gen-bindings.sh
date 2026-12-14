#!/usr/bin/env bash
#
# gen-bindings.sh - regenerate the jextract FFM bindings for the llama.cpp C API.
#
#   scripts/gen-bindings.sh [SOURCE_ROOT]      default SOURCE_ROOT: src/main/java
#
# Writes SOURCE_ROOT/eu/hlavki/lingosmash/ffi from the headers in native/include (fetched by ./get-llama.sh)
# and the filter jextract/llama.includes. The result is checked in and is NOT part of the normal
# build: run this only after bumping llama.cpp or editing the filter, then review the diff.
# With another SOURCE_ROOT nothing in the project changes, which allows comparing a fresh run with
# the checked-in files (diff -r).
#
# jextract needs the libc headers (<stdio.h>), which a host without a C toolchain does not have,
# so it runs in a container that has them. jextract brings its own Java runtime and libclang.
#
# JEXTRACT_HOME in the environment names an unpacked jextract 25; without it jextract is downloaded
# into .tools/ (63 MB, sha256-verified).
#
# Needs bash, docker, curl, tar, sha256sum, coreutils.

set -euo pipefail

case "${1:-}" in
    -*)
        echo "usage: gen-bindings.sh [SOURCE_ROOT]      (default: src/main/java)" >&2
        exit 2
        ;;
esac

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
INCLUDE_DIR="$HERE/native/include"
FILTER="$HERE/jextract/llama.includes"
PROPERTIES="$HERE/jextract/bindings.properties"
IMAGE=registry.opensuse.org/opensuse/bci/gcc:15
PACKAGE=eu.hlavki.lingosmash.ffi
SOURCE_ROOT="${1:-$HERE/src/main/java}"
mkdir -p "$SOURCE_ROOT"
SOURCE_ROOT="$(cd "$SOURCE_ROOT" && pwd)"
TARGET="$SOURCE_ROOT/${PACKAGE//.//}"

JEXTRACT_URL=https://download.java.net/java/early_access/jextract/25/2/openjdk-25-jextract+2-4_linux-x64_bin.tar.gz
JEXTRACT_SHA256=d0cc481abc1adb16fb9514e1c5e0bfc08d38c29228bece667fb5054ceaffaa42

die() { printf 'gen-bindings: ERROR: %s\n' "$*" >&2; exit 1; }

for tool in docker curl tar sha256sum; do
    command -v "$tool" >/dev/null 2>&1 || die "required tool not found: $tool"
done

# llama.h and every header it includes, transitively; all must be there.
HEADERS=(llama.h ggml.h ggml-cpu.h ggml-backend.h ggml-opt.h gguf.h ggml-alloc.h)
for h in "${HEADERS[@]}"; do
    [ -f "$INCLUDE_DIR/$h" ] || die "missing header $INCLUDE_DIR/$h (run ./get-llama.sh first)"
done

if [ -z "${JEXTRACT_HOME:-}" ]; then
    JEXTRACT_HOME="$HERE/.tools/jextract-25"
    if [ ! -x "$JEXTRACT_HOME/bin/jextract" ]; then
        mkdir -p "$HERE/.tools"
        echo "gen-bindings: downloading $JEXTRACT_URL" >&2
        curl --fail --location --silent --show-error --proto '=https' --tlsv1.2 \
            -o "$HERE/.tools/jextract.tar.gz" "$JEXTRACT_URL" || die "download failed: $JEXTRACT_URL"
        echo "$JEXTRACT_SHA256  $HERE/.tools/jextract.tar.gz" | sha256sum --check --status - \
            || die "sha256 mismatch for $JEXTRACT_URL"
        tar -xzf "$HERE/.tools/jextract.tar.gz" -C "$HERE/.tools"
        rm "$HERE/.tools/jextract.tar.gz"
    fi
fi
[ -x "$JEXTRACT_HOME/bin/jextract" ] || die "no bin/jextract in JEXTRACT_HOME=$JEXTRACT_HOME"
JEXTRACT_HOME="$(cd "$JEXTRACT_HOME" && pwd)"
JEXTRACT_VERSION="$("$JEXTRACT_HOME/bin/jextract" --version 2>&1 | tr '\n' ' ' | sed 's/ *$//')"

WORK="$HERE/target/jextract"
rm -rf "$WORK"
mkdir -p "$WORK"

# No --library option: the generated code then looks symbols up in the libraries the application
# has loaded with System.load() (SymbolLookup.loaderLookup()), from a directory chosen at run time.
docker run --rm --network host --security-opt label=disable \
    -u "$(id -u):$(id -g)" \
    -v "$JEXTRACT_HOME:/opt/jextract:ro" \
    -v "$INCLUDE_DIR:/include:ro" \
    -v "$FILTER:/cfg/llama.includes:ro" \
    -v "$WORK:/out" \
    "$IMAGE" \
    /opt/jextract/bin/jextract \
        -I /include \
        --target-package "$PACKAGE" \
        --output /out/src \
        @/cfg/llama.includes \
        /include/llama.h

GENERATED="$WORK/src/${PACKAGE//.//}"
[ -f "$GENERATED/llama_h.java" ] || die "jextract produced no llama_h.java"

# jextract silently ignores filter names it does not find (a typo, or a symbol renamed upstream).
# `|| [ -n "$kind" ]`: a last line without a line end is checked too.
missing=0
while read -r kind name _ || [ -n "$kind" ]; do
    case "$kind" in
        --include-function) grep -q "public static [A-Za-z]* $name(" "$GENERATED/llama_h.java" ;;
        --include-constant) grep -q "public static [A-Za-z]* $name()" "$GENERATED/llama_h.java" ;;
        --include-struct | --include-typedef)
            [ -f "$GENERATED/$name.java" ] || grep -q "public static final [A-Za-z.]* $name = " "$GENERATED/llama_h.java" ;;
        *) continue ;;
    esac || { echo "gen-bindings: not generated: $kind $name" >&2; missing=1; }
done < "$FILTER"
[ "$missing" -eq 0 ] || die "fix jextract/llama.includes; nothing was copied"

# One edit, so that the same bindings work on Windows. jextract writes C_LONG as the platform's C `long`:
# 64 bits on Linux, 32 on Windows. It uses C_LONG for size_t and int64_t, because on Linux they are `long`;
# both are 64 bits on Windows as well. A fixed 64-bit layout is right on both, as long as the headers
# have no plain `long` of their own; the check below fails generation the day one appears.
if grep -h -v '^ *//' "$INCLUDE_DIR"/*.h | grep -E '\blong\b' | grep -q -v -E 'long long|long double'; then
    die "the headers use a plain C long: C_LONG can no longer be fixed to 64 bits (see this script)"
fi
sed -i 's/public static final ValueLayout.OfLong C_LONG = (ValueLayout.OfLong) Linker.nativeLinker().canonicalLayouts().get("long");/public static final ValueLayout.OfLong C_LONG = ValueLayout.JAVA_LONG; \/\/ scripts\/gen-bindings.sh: size_t and int64_t, 64 bits on Linux and Windows/' \
    "$GENERATED/llama_h\$shared.java"
grep -q 'C_LONG = ValueLayout.JAVA_LONG;' "$GENERATED/llama_h\$shared.java" || die "C_LONG not found in llama_h\$shared.java: jextract has changed"

rm -rf "$TARGET"
mkdir -p "$TARGET"
cp "$GENERATED"/*.java "$TARGET/"

# Provenance of the checked-in copy, so a bump of llama.cpp or of the filter shows up in review.
if [ "$SOURCE_ROOT" = "$HERE/src/main/java" ]; then
    {
        echo "# Written by scripts/gen-bindings.sh: what src/main/java/${PACKAGE//.//} was generated from."
        for f in "${HEADERS[@]/#/$INCLUDE_DIR/}" "$FILTER"; do
            sum="$(sha256sum "$f")"
            echo "$(basename "$f").sha256=${sum%% *}"
        done
        echo "jextract=$JEXTRACT_VERSION"
        echo "image=$IMAGE"
    } > "$PROPERTIES.tmp"
    mv -f "$PROPERTIES.tmp" "$PROPERTIES"
fi

files=("$TARGET"/*.java)
echo "gen-bindings: ${#files[@]} files, $(cat "${files[@]}" | wc -l) lines in $TARGET" >&2
