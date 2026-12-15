#!/usr/bin/env bash
# The update, end to end: a distribution installs a newer version over itself and runs it. ARCHIVE is unpacked
# as a user would; the newer version (NEW_ARCHIVE, by default ARCHIVE itself offered as 99.0.0) is offered by a
# web server on localhost with an update.json made by update-json.py and signed with a key made for the test.
# The old version stages it (--smoke-test-update), the new one installs itself (hop 2), starts installed (hop 3)
# and writes "ok: ..." once the old one and the download are gone. Runs on Linux, macOS and Windows (Git Bash);
# on Linux without a display it starts Xvfb.
#
#   update-smoke.sh ARCHIVE [NEW_ARCHIVE [NEW_VERSION]]
set -euo pipefail

die() { echo "update-smoke.sh: $*" >&2; exit 1; }
trap 'echo "update-smoke.sh: failed at line $LINENO" >&2' ERR
[ $# -ge 1 ] || die "usage: update-smoke.sh ARCHIVE [NEW_ARCHIVE [NEW_VERSION]]"
here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
absolute() { echo "$(cd "$(dirname "$1")" && pwd)/$(basename "$1")"; }
archive="$(absolute "$1")"
new_archive="$(absolute "${2:-$1}")"
new_version="${3:-99.0.0}"
# a path for the programs, which on Windows want C:/... and not Git Bash's /c/...
native() { if command -v cygpath > /dev/null; then cygpath -m "$1"; else echo "$1"; fi; }
python="$(command -v python3 || command -v python)" || die "no Python"
# Java 15 or later (Ed25519) to sign: the newest a build server offers (JAVA_HOME_21_X64, ...; its JAVA_HOME
# may be Java 8), else JAVA_HOME, else java; on Windows the paths have backslashes, which Git Bash cannot run
home=""
best=0
for var in $(env | sed -n 's/^\(JAVA_HOME_[0-9][0-9]*_[A-Za-z0-9]*\)=.*/\1/p'); do
    n="${var#JAVA_HOME_}"
    n="${n%%_*}"
    if [ "$n" -gt "$best" ]; then
        best="$n"
        home="${!var}"
    fi
done
home="${home:-${JAVA_HOME:-}}"
java=java
if [ -n "$home" ]; then
    java="$(if command -v cygpath > /dev/null; then cygpath -u "$home"; else echo "$home"; fi)/bin/java"
fi

name="$(basename "$archive")"
case "$name" in
    lingosmash-linux-x86_64.tar.gz) program=lingosmash-linux-x86_64/bin/lingosmash-ui ;;
    lingosmash-windows-x64.zip) program=lingosmash-windows-x64/lingosmash-ui.exe ;;
    lingosmash-macos-arm64.tar.gz) program=lingosmash-macos-arm64/LingoSmash.app/Contents/MacOS/lingosmash-ui ;;
    *) die "not a distribution's archive: $name" ;;
esac
top="${program%%/*}"

work="$(mktemp -d)"
server=""
xvfb=""
cleanup() {
    [ -n "$server" ] && kill "$server" 2> /dev/null || true
    [ -n "$xvfb" ] && kill "$xvfb" 2> /dev/null || true
}
trap cleanup EXIT
mkdir -p "$work/install" "$work/serve" "$work/prefs" "$work/models" "$work/local" "$work/cache"

# the installed old version, with a file of its own that the update must take away
case "$name" in
    *.zip) "$python" -m zipfile -e "$archive" "$work/install" ;;
    *) tar -C "$work/install" -xzf "$archive" ;;
esac
touch "$work/install/$top/sentinel-of-the-old-version"

# the new version on offer, signed
cp "$new_archive" "$work/serve/$name"
"$python" "$here/update-json.py" --version "$new_version" "$work/serve"
cat > "$work/Sign.java" << 'JAVA'
import java.nio.file.*;
import java.security.*;
import java.util.Base64;

public class Sign {
    public static void main(String[] args) throws Exception {
        KeyPair keys = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        Signature signature = Signature.getInstance("Ed25519");
        signature.initSign(keys.getPrivate());
        signature.update(Files.readAllBytes(Path.of(args[0])));
        Files.writeString(Path.of(args[0] + ".sig"), Base64.getEncoder().encodeToString(signature.sign()));
        System.out.println(Base64.getEncoder().encodeToString(keys.getPublic().getEncoded()));
    }
}
JAVA
key="$("$java" "$(native "$work/Sign.java")" "$(native "$work/serve/update.json")")"
port=$((18000 + RANDOM % 2000))
(cd "$work/serve" && exec "$python" -m http.server "$port" --bind 127.0.0.1 > "$work/http.log" 2>&1) &
server=$!
for _ in $(seq 1 50); do
    "$python" -c "import urllib.request; urllib.request.urlopen('http://127.0.0.1:$port/update.json')" 2> /dev/null && break
    sleep 0.2
done

case "$(uname -s)" in
    Linux)
        if [ -z "${DISPLAY:-}" ]; then
            command -v Xvfb > /dev/null || die "no display and no Xvfb"
            Xvfb :77 -screen 0 1600x1000x24 -nolisten tcp > "$work/xvfb.log" 2>&1 &
            xvfb=$!
            export DISPLAY=:77
            sleep 1
        fi
        mkdir -m 700 "$work/run"
        export SKIKO_RENDER_API=SOFTWARE XDG_CACHE_HOME="$work/cache" XDG_RUNTIME_DIR="$work/run"
        unset WAYLAND_DISPLAY DBUS_SESSION_BUS_ADDRESS
        updates="$work/cache/lingosmash/updates"
        ;;
    Darwin)
        updates="$HOME/Library/Caches/lingosmash/updates"
        rm -rf "$updates"
        ;;
    *)
        export LOCALAPPDATA="$(native "$work/local")"
        updates="$work/local/lingosmash/updates"
        ;;
esac
export LINGOSMASH_MODELS="$(native "$work/models")"
export JAVA_TOOL_OPTIONS="-Dlingosmash.updates.url=http://127.0.0.1:$port/ -Dlingosmash.updates.key=$key -Djava.util.prefs.userRoot=$(native "$work/prefs")"
result="$work/result.txt"

echo "update-smoke.sh: installed $name, offering $new_version"
"$work/install/$program" --smoke-test-update "$(native "$result")" -v || true
for _ in $(seq 1 150); do
    [ -s "$result" ] && break
    sleep 2
done
show() {
    echo "--- result: $(cat "$result" 2> /dev/null || echo none)"
    echo "--- install.log"
    grep -v 'Picked up JAVA_TOOL_OPTIONS' "$updates/install.log" 2> /dev/null || true
    echo "--- requests"
    grep -o '"GET [^"]*" [0-9]*' "$work/http.log" || true
}
grep -q '^ok: ' "$result" 2> /dev/null || { show; die "the update did not finish"; }
# the new version cleared up after itself
sleep 2
[ ! -e "$work/install/$top/sentinel-of-the-old-version" ] || { show; die "the old version's files are still there"; }
ls -A "$work/install" | grep -q 'lingosmash-old' && { show; die "the old version was not removed"; }
find "$updates" -mindepth 1 -maxdepth 1 -type d | grep -q . && { show; die "the download was not removed"; }
show
# the web server first: Windows does not delete the folder a program runs in
cleanup
server=""
xvfb=""
sleep 1
rm -rf "$work" 2> /dev/null || echo "update-smoke.sh: $work stays (still in use)"
echo "update-smoke.sh: ok"
