#!/usr/bin/env bash
# How much the server translates for several clients at once: for each number of slots it starts a llama-server
# and the packaged server in front of it, on ports of their own, and puts LoadGenerator (in the tests' sources) on
# them. The texts are a public corpus, WMT24++ (Apache-2.0), downloaded into OUT_DIR and checked, never committed.
#
#   ./mvnw -pl server -am package                      # the server, and the load generator
#   server/scripts/load-test.sh LLAMA_DIR MODEL OUT_DIR
#
# LLAMA_DIR holds llama-server and its libraries (the release archive in app/native/.dl, unpacked).
# SLOTS="4 8 16"            the llama-server's -np, one run each, with 2048 tokens of context for a slot
# CLIENTS=1,4,8,16,32       clients at once, one after another in each run
# TEXTS=48                  texts that every number of clients translates
# LLAMA_ARGS=               more options for the llama-server
set -euo pipefail

die() { echo "load-test.sh: $*" >&2; exit 1; }
[ $# -eq 3 ] || die "usage: load-test.sh LLAMA_DIR MODEL OUT_DIR"
llama="$(cd "$1" && pwd)"
model="$(realpath "$2")"
mkdir -p "$3"
out="$(cd "$3" && pwd)"
server="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
[ -d "$server/target/test-classes" ] || die "build it first: ./mvnw -pl server -am package"

corpus="https://huggingface.co/datasets/google/wmt24pp/resolve/fd7405c06494bc66a57b25f55d217a72f96e60dc"
files=()
while read -r sha256 file; do
    [ -f "$out/$file" ] || curl -fsSL -o "$out/$file" "$corpus/$file"
    echo "$sha256  $out/$file" | sha256sum -c --quiet || die "$out/$file is not the file expected: remove it"
    files+=("$out/$file")
done << 'EOF'
dc4b5e84e7bbb3a0ddd31846c83be2214456f5f3637a3301b1d762396a9bb98f en-sk_SK.jsonl
5f9e403833ccb3cbab90c9247cd9617ab6744060dc72cfcc7b470ea82d19bd05 en-de_DE.jsonl
b2250c0f88a53a08abf017cae2ca7df51be47496b36f1270ae554d1db38029e1 en-cs_CZ.jsonl
af9722b702087c0d3dfbd51bf6fd61b5bb89bce5bfc981615c68260253d1e676 en-fr_FR.jsonl
EOF

pids=()
stop() {
    for pid in "${pids[@]}"; do kill "$pid" 2> /dev/null || true; done
    for pid in "${pids[@]}"; do wait "$pid" 2> /dev/null || true; done
    pids=()
}
trap stop EXIT
# a server that is there already would be measured in place of the one started here
for port in 18931 18970; do
    if (exec 3<> "/dev/tcp/127.0.0.1/$port") 2> /dev/null; then die "port $port is in use"; fi
done
wait_for() { # URL LOG
    for _ in $(seq 120); do curl -fs "$1" > /dev/null && return; sleep 0.5; done
    tail -n 20 "$2" >&2
    die "$1 did not answer"
}

# the server's own libraries have everything the load generator needs
classpath="$server/target/test-classes:$server/target/classes:$server/target/quarkus-app/lib/main/*:$server/target/quarkus-app/lib/boot/*"
for slots in ${SLOTS:-4 8 16}; do
    # shellcheck disable=SC2086 # LLAMA_ARGS is a list of options
    LD_LIBRARY_PATH="$llama" "$llama/llama-server" -m "$model" --host 127.0.0.1 --port 18931 -ngl all \
        -np "$slots" -c $((slots * 2048)) --metrics ${LLAMA_ARGS:-} > "$out/llama-server-$slots.log" 2>&1 &
    pids+=($!)
    wait_for http://127.0.0.1:18931/health "$out/llama-server-$slots.log"
    # no limits: every request is measured, however long it waits
    QUARKUS_HTTP_PORT=18970 LINGOSMASH_LLAMA_SERVER_URL=http://127.0.0.1:18931 LINGOSMASH_RATE_LIMIT_PER_MINUTE=0 \
        LINGOSMASH_QUEUE_MAX_WAIT_SECONDS=0 java -jar "$server/target/quarkus-app/quarkus-run.jar" > "$out/server-$slots.log" 2>&1 &
    pids+=($!)
    wait_for http://127.0.0.1:18970/q/health/ready "$out/server-$slots.log"
    echo "== $(basename "$model"), -np $slots"
    java -cp "$classpath" eu.hlavki.lingosmash.server.LoadGeneratorKt 127.0.0.1:18970 "${CLIENTS:-1,4,8,16,32}" "${TEXTS:-48}" \
        "$out/result-$slots.jsonl" "${files[@]}" | tee "$out/result-$slots.txt"
    stop
done
