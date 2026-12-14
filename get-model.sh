#!/usr/bin/env bash
#
# get-model.sh - fetch a GGUF translation model from Hugging Face into models/.
#
#   ./get-model.sh [hymt3-7b|hymt3-1.8b|translategemma-4b]      default: hymt3-7b
#
#   hymt3-7b           Hy-MT3-7B-IQ2.gguf                 3.9 GB   the translator's default model
#   hymt3-1.8b         Hy-MT3-1.8B-Q4_K_M.gguf            1.3 GB
#   translategemma-4b  translategemma-4b-it.Q4_K_M.gguf   2.5 GB
#
# The download is resumable: an interrupted run leaves models/<file>.part and the next run continues it.
# Size and sha256 are verified before the file gets its final name; a present, valid file is not
# downloaded again.
#
# Needs only bash, curl, sha256sum, coreutils.

set -euo pipefail

case "${1:-hymt3-7b}" in
    hymt3-7b)
        FILE=Hy-MT3-7B-IQ2.gguf
        URL=https://huggingface.co/tencent/Hy-MT3-7B-GGUF/resolve/main/Hy-MT3-7B-IQ2.gguf
        BYTES=3868365664
        SHA256=78a1aea29301d7aab917ce9fe29ed22f37713ea4c2a61bd0459d307930977e50
        LICENSE="Apache-2.0"
        ;;
    hymt3-1.8b)
        FILE=Hy-MT3-1.8B-Q4_K_M.gguf
        URL=https://huggingface.co/tencent/Hy-MT3-1.8B-GGUF/resolve/main/Hy-MT3-1.8B-Q4_K_M.gguf
        BYTES=1348432160
        SHA256=bae6e591103654ff43ef0de7d1492f6e6df1f955505f6bb2cc52e86fc399a942
        LICENSE="Apache-2.0"
        ;;
    translategemma-4b)
        FILE=translategemma-4b-it.Q4_K_M.gguf
        URL=https://huggingface.co/mradermacher/translategemma-4b-it-GGUF/resolve/main/translategemma-4b-it.Q4_K_M.gguf
        BYTES=2489909760
        SHA256=81200d03e843d2ec1ece6eeafe7d13cb6e5211e1fcd336ade55790b683a08330
        LICENSE="Gemma Terms of Use"
        ;;
    *)
        echo "usage: get-model.sh [hymt3-7b|hymt3-1.8b|translategemma-4b]" >&2
        exit 2
        ;;
esac

log() { printf 'get-model: %s\n' "$*" >&2; }
die() { printf 'get-model: ERROR: %s\n' "$*" >&2; exit 1; }

for tool in curl sha256sum; do
    command -v "$tool" >/dev/null 2>&1 || die "required tool not found: $tool"
done

DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/models"
DEST="$DIR/$FILE"
PART="$DEST.part"

valid() { # valid <file>: expected size and sha256
    [ "$(stat -c %s "$1")" = "$BYTES" ] && printf '%s  %s\n' "$SHA256" "$1" | sha256sum --check --status -
}

if [ -f "$DEST" ]; then
    log "verifying $DEST"
    valid "$DEST" || die "$DEST is not the expected file (size or sha256 differs); remove it and run again"
    log "$FILE is up to date (licence: $LICENSE)"
    exit 0
fi

mkdir -p "$DIR"
have=0
[ -f "$PART" ] && have="$(stat -c %s "$PART")"
if [ "$have" -gt "$BYTES" ]; then
    rm -f "$PART"
    have=0
fi
if [ "$have" -lt "$BYTES" ]; then
    if [ "$have" -gt 0 ]; then
        log "resuming $FILE at byte $have of $BYTES"
    else
        log "downloading $URL ($BYTES bytes)"
    fi
    curl --fail --location --continue-at - --retry 3 --proto '=https' --tlsv1.2 -o "$PART" "$URL" \
        || die "download failed or was interrupted; run the same command again to resume"
fi

log "verifying $FILE"
if ! valid "$PART"; then
    rm -f "$PART"
    die "downloaded file has the wrong size or sha256 (expected $BYTES bytes, sha256 $SHA256); removed it, run again"
fi
mv -f "$PART" "$DEST"
log "$DEST ready (licence: $LICENSE)"
