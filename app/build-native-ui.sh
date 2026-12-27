#!/usr/bin/env bash
#
# build-native-ui.sh - experimental: the window (Compose, AWT, Skia) as a GraalVM native executable.
#
#   ./build-native-ui.sh                       target/native-ui/lingosmash-ui, from target/lingosmash-ui.jar
#   TRACE_MODEL=FILE.gguf ./build-native-ui.sh record native-ui/reachability-metadata.json again first
#
# What the window reaches by reflection and JNI (Skia's library, AWT, fontconfig) native-image cannot see in
# the code; native-ui/reachability-metadata.json lists it. It was recorded by GraalVM's tracing agent while the
# window ran its --smoke-test (start, the model, a translation, AWT's fonts for the tray menu), on a KDE Plasma
# desktop (OpenGL) and on a virtual display (Xvfb, software rendering); a newer Compose or Skia may need it
# recorded again: TRACE_MODEL names a model file for those runs (Hy-MT3-1.8B is enough).
# native-ui/by-hand/ adds what a recording would only catch for the options of that run: picocli reads every
# field of UiOptions, so all of them are registered, the options a new version adds included; the tables of the
# languages' names, which a window reads only in a language other than English; and the JDK's normalization
# data, which the language list reads only when it is opened (its search ignores accents, its order is a
# Collator's); and String as something to serialize, as AWT hands the window a text that it copied itself.
#
# The result is target/native-ui: the executable, the JDK libraries native-image puts beside it (libawt*.so,
# libfontmanager.so, ...), and lib/libjawt.so from the GraalVM, which Skia loads from java.home/lib and
# native-image does not copy. NATIVE=1 ./make-dist.sh puts it into the distribution in place of the
# jpackage window. The window sets java.home to its own folder when it runs as a native image.
#
# GRAALVM_HOME: a GraalVM for JDK 25 (default ~/.jdks/graalvm-jdk-25). Without gcc and the zlib headers here,
# native-image runs in a container (docker), which also has the virtual display for TRACE_MODEL.
set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
GRAALVM_HOME="${GRAALVM_HOME:-$HOME/.jdks/graalvm-jdk-25}"
JAR="$HERE/target/lingosmash-ui.jar"
CONFIG="$HERE/native-ui"
OUT="$HERE/target/native-ui"
IMAGE=lingosmash-native-ui

die() { echo "build-native-ui: $*" >&2; exit 1; }

[ -x "$GRAALVM_HOME/bin/native-image" ] || die "no native-image in $GRAALVM_HOME (set GRAALVM_HOME)"
[ -f "$JAR" ] || die "$JAR is missing: build it in the repository root with ./mvnw -pl app -am package"

# The container: gcc and zlib for native-image, Xvfb and the libraries AWT and Skia load for the traced runs.
image() {
    command -v docker >/dev/null || die "native-image needs gcc and the zlib headers, or docker"
    docker image inspect "$IMAGE" >/dev/null 2>&1 && return
    echo "build-native-ui: building the container image $IMAGE"
    docker build --network host -q -t "$IMAGE" - >/dev/null <<'EOF'
FROM registry.opensuse.org/opensuse/bci/gcc:15
RUN zypper -n install zlib-devel xorg-x11-server-Xvfb xvfb-run libX11-6 libXext6 libXrender1 libXtst6 libXi6 \
        libXrandr2 libfreetype6 fontconfig dejavu-fonts libgomp1 && zypper -n clean -a
EOF
}

in_container() {
    docker run --rm --network none --security-opt label=disable -u "$(id -u):$(id -g)" -e HOME=/tmp \
        -v "$GRAALVM_HOME:$GRAALVM_HOME:ro" -v "$HERE:$HERE" -w "$HERE" "$@"
}

if [ -n "${TRACE_MODEL:-}" ]; then
    [ -f "$TRACE_MODEL" ] || die "TRACE_MODEL: no file $TRACE_MODEL"
    MODEL="$(readlink -f "$TRACE_MODEL")"
    RUN="$(mktemp -d)"
    trap 'rm -rf -- "$RUN"' EXIT
    rm -f "$CONFIG/reachability-metadata.json"
    mkdir -p "$CONFIG"
    AGENT="-agentlib:native-image-agent=config-merge-dir=$CONFIG"
    # its own socket folder: the smoke test must not reach a window that is running
    smoke() { "$@" --enable-native-access=ALL-UNNAMED -Dlingosmash.home="$HERE" -jar "$JAR" --smoke-test "$RUN/result" -m "$MODEL"; }
    if [ -n "${WAYLAND_DISPLAY:-}${DISPLAY:-}" ]; then
        echo "build-native-ui: tracing the window on this desktop (it shows for a few seconds)"
        mkdir -m 700 "$RUN/socket"
        XDG_RUNTIME_DIR="$RUN/socket" smoke "$GRAALVM_HOME/bin/java" "$AGENT" || die "the traced window failed: $(cat "$RUN/result" 2>/dev/null)"
    fi
    echo "build-native-ui: tracing the window on a virtual display"
    image
    in_container -v "$MODEL:$MODEL:ro" -v "$RUN:$RUN" -e SKIKO_RENDER_API=SOFTWARE -e XDG_RUNTIME_DIR="$RUN" "$IMAGE" \
        xvfb-run -a "$GRAALVM_HOME/bin/java" "$AGENT" --enable-native-access=ALL-UNNAMED -Dlingosmash.home="$HERE" \
        -jar "$JAR" --smoke-test "$RUN/result" -m "$MODEL" --cpu || die "the traced window failed: $(cat "$RUN/result" 2>/dev/null)"
fi
[ -f "$CONFIG/reachability-metadata.json" ] || die "no $CONFIG/reachability-metadata.json: record it with TRACE_MODEL=FILE.gguf"

ARGS=(--no-fallback --enable-native-access=ALL-UNNAMED -march=compatibility
      -H:+UnlockExperimentalVMOptions "-H:ConfigurationFileDirectories=$CONFIG,$CONFIG/by-hand"
      -jar "$JAR" -o "$OUT/lingosmash-ui")
rm -rf "$OUT"
mkdir -p "$OUT/lib"
if command -v gcc >/dev/null && echo '#include <zlib.h>' | gcc -E - >/dev/null 2>&1; then
    (cd "$OUT" && "$GRAALVM_HOME/bin/native-image" "${ARGS[@]}")
else
    image
    in_container -w "$OUT" "$IMAGE" "$GRAALVM_HOME/bin/native-image" "${ARGS[@]}"
fi
cp "$GRAALVM_HOME/lib/libjawt.so" "$OUT/lib/"
echo "build-native-ui: $OUT ($(du -sh "$OUT" | cut -f1))"
