#!/usr/bin/env bash
# The server for real: starts it (the packaged application, or its container image) in front of a llama-server
# that already runs on 127.0.0.1:8080 with a Hy-MT3 model, and translates through it over gRPC as a client
# does (grpcurl, in a container). Used by .github/workflows/server.yml (the jar) and server-release.yml (the
# image, before it is pushed).
#
#   end-to-end.sh jar server/target/quarkus-app
#   end-to-end.sh image lingosmash-server:test
set -euo pipefail

die() { echo "end-to-end.sh: $*" >&2; exit 1; }
[ $# -eq 2 ] || die "usage: end-to-end.sh jar QUARKUS_APP_DIR | image IMAGE"
kind="$1"
what="$2"
repository="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
log="$(mktemp)"
container=""
pid=""
cleanup() {
    [ -n "$container" ] && docker rm -f "$container" > /dev/null 2>&1 || true
    [ -n "$pid" ] && kill "$pid" 2> /dev/null || true
}
trap cleanup EXIT
trap 'echo "end-to-end.sh: failed; the server said:" >&2; tail -n 40 "$log" >&2' ERR

case "$kind" in
    jar)
        LINGOSMASH_LLAMA_SERVER_URL=http://127.0.0.1:8080 java -jar "$what/quarkus-run.jar" > "$log" 2>&1 &
        pid=$!
        ;;
    image)
        container="lingosmash-e2e-$$"
        docker run -d --name "$container" --network host -e LINGOSMASH_LLAMA_SERVER_URL=http://127.0.0.1:8080 \
            ${LINGOSMASH_LLAMA_SERVER_PARALLEL_PARAGRAPHS:+-e LINGOSMASH_LLAMA_SERVER_PARALLEL_PARAGRAPHS} "$what" > /dev/null
        (docker logs -f "$container" > "$log" 2>&1 &)
        ;;
    *) die "jar or image, not $kind" ;;
esac
for _ in $(seq 90); do curl -fs http://127.0.0.1:8070/q/health/ready > /dev/null && break; sleep 1; done
curl -fs http://127.0.0.1:8070/q/health/ready
echo

grpcurl() {
    # label=disable: on an SELinux host the container may otherwise not read the mounted folder
    docker run --rm --network host --security-opt label=disable -v "$repository/proto:/proto:ro" fullstorydev/grpcurl:latest \
        -plaintext -import-path /proto -proto lingosmash/v1/translator.proto "$@"
}
grpcurl 127.0.0.1:8070 lingosmash.v1.TranslationService/GetServerInfo
answer="$(grpcurl -d '{"text":"Dobrý deň, ako sa máte?\n\nZajtra ráno mám stretnutie s lekárom.","target_language":"de"}' \
    127.0.0.1:8070 lingosmash.v1.TranslationService/Translate)"
translation="$(jq -rs 'map(.text // "") | join("")' <<< "$answer")"
echo "translation: $translation"
jq -e -s 'last | .done.complete' <<< "$answer" > /dev/null || die "the translation was not complete"
grep -q -i 'tag\|morgen' <<< "$translation" || die "not the German expected"
[ "$(grep -c . <<< "$translation")" -eq 2 ] || die "two paragraphs were expected"
# a request's token limit: of its three wishes the one whose effect a real model shows for certain
answer="$(grpcurl -d '{"text":"Dobrý deň, ako sa máte?","target_language":"de","max_tokens":2}' \
    127.0.0.1:8070 lingosmash.v1.TranslationService/Translate)"
jq -e -s 'last | .done.complete != true' <<< "$answer" > /dev/null || die "max_tokens 2 did not cut the translation"
# a document's texts, one of them with a bold word and a picture's place
answer="$(grpcurl -d '{"texts":[{"pieces":[{"text":"Dobrý deň, vážení susedia."}]},{"pieces":[{"text":"Schôdza bude "},{"text":"zajtra ráno","format":4},{"text":" v kancelárii."},{"format":9}]}],"target_language":"de"}' \
    127.0.0.1:8070 lingosmash.v1.TranslationService/TranslateDocument)"
jq -c '.text // empty' <<< "$answer"
[ "$(jq -s '[.[] | select(.text.complete)] | length' <<< "$answer")" -eq 2 ] || die "two texts of the document were expected"
jq -e -s '[.[].text // empty][1].translation.pieces | any(.format == 9)' <<< "$answer" > /dev/null || die "the picture's place got lost"
curl -fs http://127.0.0.1:8070/q/metrics | grep '^lingosmash_translations_total'
echo "end-to-end.sh: ok ($kind)"
