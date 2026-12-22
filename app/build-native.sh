#!/usr/bin/env bash
# Builds target/lingosmash, a native executable of the translator, from the jar with GraalVM native-image.
#
#   (cd .. && ./mvnw -pl app -am package) && ./build-native.sh
#
# GRAALVM_HOME names a GraalVM for JDK 25 or newer (default: ~/.jdks/graalvm-jdk-25).
# native-image links with gcc and needs the libc headers and zlib. On a host without them it runs in a
# container (Docker) that has them, with GraalVM and the project mounted into it.
set -euo pipefail

HERE="$(dirname "$(readlink -f "${BASH_SOURCE[0]}")")"
JAR="$HERE/target/lingosmash.jar"
OUT="$HERE/target/lingosmash"
GRAALVM_HOME="${GRAALVM_HOME:-$HOME/.jdks/graalvm-jdk-25}"
IMAGE=lingosmash-native-image

die() { echo "build-native: $*" >&2; exit 1; }

[ -x "$GRAALVM_HOME/bin/native-image" ] || die "no native-image in $GRAALVM_HOME/bin; set GRAALVM_HOME to a GraalVM JDK"
[ -f "$JAR" ] || die "$JAR is missing; build it in the repository root with ./mvnw -pl app -am package"

# What the image may do at run time is in the jar: META-INF/native-image/.../reachability-metadata.json
# (the signatures of the foreign calls, the class picocli reads by reflection, the resources).
ARGS=(
    --no-fallback                        # an executable that needs no JVM, or no executable at all
    --enable-native-access=ALL-UNNAMED   # FFM is a restricted API; the jar's manifest entry does not count here
    -march=compatibility                 # run on any x86-64 CPU; the default asks for AVX2 (the work is in llama.cpp anyway)
    -jar "$JAR"
    -o "$OUT"
)

if command -v gcc >/dev/null && [ -e /usr/include/zlib.h ]; then
    "$GRAALVM_HOME/bin/native-image" "${ARGS[@]}"
else
    command -v docker >/dev/null || die "native-image needs gcc, the libc headers and zlib; neither they nor docker are here"
    if ! docker image inspect "$IMAGE" >/dev/null 2>&1; then
        echo "build-native: no C toolchain on this host; building the container image $IMAGE"
        docker build --network host -t "$IMAGE" - <<'EOF'
FROM registry.opensuse.org/opensuse/bci/gcc:15
RUN zypper -n install zlib-devel && zypper -n clean -a
EOF
    fi
    # Same paths inside as outside; no network; SELinux labels off for the bind mounts.
    docker run --rm --network none --security-opt label=disable -u "$(id -u):$(id -g)" -e HOME=/tmp \
        -v "$GRAALVM_HOME:$GRAALVM_HOME:ro" -v "$HERE:$HERE" -w "$HERE" \
        "$IMAGE" "$GRAALVM_HOME/bin/native-image" "${ARGS[@]}"
fi

# PDFBox names AWT, so native-image puts AWT's libraries beside the executable. They are not needed, and found there they
# are loaded and fail: the image does not have the classes they look for.
rm -f "$HERE"/target/lib*.so

echo "build-native: $OUT ($(du -h "$OUT" | cut -f1)); try: target/lingosmash --to sk \"Good morning\""
