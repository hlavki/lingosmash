#!/usr/bin/env bash
# Issues a licence of LingoSmash Enterprise: the text for the organisation's LingoSmash server (LINGOSMASH_LICENCE), on
# standard output.
#
#   issue-licence.sh ORGANISATION EXPIRES                 signs a licence for ORGANISATION, good through the day
#                                                         EXPIRES (2027-12-31), with the private key in the environment
#                                                         variable LINGOSMASH_LICENCE_PRIVATE_KEY
#   issue-licence.sh ORGANISATION EXPIRES --key FILE      the same with the private key in FILE (PEM), whatever the
#                                                         variable holds
#   issue-licence.sh --new-key FILE                       makes a key pair for a test or a trial of these scripts: the
#                                                         private key into FILE (mode 0600, as openssl makes it), the
#                                                         public one on standard output, in the form of Licence.KEYS
#
# The variable holds the key as PKCS#8 DER in base64, on one line: openssl pkey -in FILE -outform DER | base64 -w0.
# The owner's key is made by the owner's ceremony, kept outside this repository, which stores it encrypted and hands it
# over in that variable. It goes to openssl on standard input: a file would leave it on the disk, and an argument would
# show it to every process of the computer.
#
# A licence is BASE64URL(payload).BASE64URL(signature): the payload is JSON with an id, the organisation and the last
# day, the signature Ed25519 over its bytes. A trial is a licence of thirty days.
#
# The private key belongs to the owner alone: not in the repository (FILE is refused inside it), not in a secret of it,
# not in CI. Whoever has it can issue licences; without it no more can be issued, so it needs a copy offline.
# Needs bash, openssl 3 and GNU date.
set -euo pipefail

# Only this shell holds the key from here on: a program it starts would otherwise get it in its environment.
signing_key="${LINGOSMASH_LICENCE_PRIVATE_KEY:-}"
unset LINGOSMASH_LICENCE_PRIVATE_KEY

die() { echo "issue-licence: $*" >&2; exit 1; }
usage="usage: issue-licence.sh ORGANISATION EXPIRES [--key FILE] | --new-key FILE"
base64url() { base64 -w0 | tr '+/' '-_' | tr -d '='; }
public_key() { openssl pkey -in "$1" -pubout -outform DER | base64 -w0; }

if [ "${1:-}" = --new-key ]; then
    [ $# -eq 2 ] || die "$usage"
    key="$2"
    [ ! -e "$key" ] || die "$key exists already and is not replaced"
    folder="$(cd "$(dirname "$key")" 2> /dev/null && pwd -P)" || die "there is no folder for $key"
    repository="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd -P)"
    case "$folder/" in "$repository"/*) die "$key would be in the repository: a private key has no place there" ;; esac
    openssl genpkey -algorithm ed25519 -out "$key"
    public_key "$key"
    echo
    echo "issue-licence: the private key is in $key, for a test or a trial; the line above is its public key" >&2
    exit
fi

[ $# -eq 2 ] || { [ $# -eq 4 ] && [ "$3" = --key ]; } || die "$usage"
organisation="$1"
expires="$2"
if [ $# -eq 4 ]; then
    key="$4"
    [ -r "$key" ] || die "cannot read the key $key"
else
    [ -n "$signing_key" ] || die "no key to sign with: set LINGOSMASH_LICENCE_PRIVATE_KEY, or give --key FILE"
fi
[ -n "${organisation//[[:space:]]/}" ] || die "the licence needs the name of an organisation"
[[ "$organisation" != *[[:cntrl:]]* ]] || die "the organisation's name has a control character"
[[ "$expires" =~ ^[0-9]{4}-[0-9]{2}-[0-9]{2}$ ]] && date -d "$expires" > /dev/null 2>&1 || die "\"$expires\" is no day such as 2027-12-31"

# in JSON a backslash and a quote have a backslash before them
name="${organisation//\\/\\\\}"
name="${name//\"/\\\"}"
work="$(mktemp -d)"
trap 'rm -rf -- "$work"' EXIT
printf '{"id":"%s","organisation":"%s","expires":"%s"}' "$(openssl rand -hex 8)" "$name" "$expires" > "$work/payload"
if [ $# -eq 4 ]; then
    openssl pkeyutl -sign -inkey "$key" -rawin -in "$work/payload" -out "$work/signature"
else
    # printf is bash's own, so the key is on no command line
    printf '%s' "$signing_key" | base64 -d 2> /dev/null |
        openssl pkeyutl -sign -inkey /dev/stdin -keyform DER -rawin -in "$work/payload" -out "$work/signature" 2> /dev/null ||
        die "cannot sign with LINGOSMASH_LICENCE_PRIVATE_KEY: it is no private key as PKCS#8 DER in base64"
fi
echo "$(base64url < "$work/payload").$(base64url < "$work/signature")"
