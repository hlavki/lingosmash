---
name: verify
description: Build, run and drive lingosmash locally to verify a change: the command line on the JVM and as a native executable, the window and its smoke test, the distributions (jpackage, native window, Windows), a llama-server for --server, the website. Use before saying a change works.
---

# Verifying lingosmash locally

## Build

The app is in `app/`; its commands below run there (`cd app`). The website is `site/`, the brand kit `branding/`.

- JDK 25 (also builds on 27). In the repository root, `./mvnw -pl app -am package` makes
  `app/target/lingosmash.jar` (command line) and `...-ui.jar` (window) with `core/`; `-DskipTests` for a
  quick build, `./mvnw verify` for the whole suite of core, app and server.
- `./get-llama.sh` fetches llama.cpp b13368 into `native/lib` (Vulkan and CPU; `LLAMA_BACKEND=cpu` for CPU
  only). Models: `models/` in the checkout is preferred, else the user's models folder.
- Native executables need GraalVM (`GRAALVM_HOME`, default `~/.jdks/graalvm-jdk-25`). Without gcc and the zlib
  headers on the host the scripts run native-image in a container (`lingosmash-native-image`,
  `lingosmash-native-ui`, built on first use).

## Run

- Command line: `./lingosmash [options] TEXT` (the jar) or `target/lingosmash` (native, after
  `./build-native.sh`). `--info`, `--check`, `--stats`, `-v`.
- Window: `./lingosmash-ui`. **A second start hands over to a running window** through the socket in
  `$XDG_RUNTIME_DIR`, so a test start gets its own: `XDG_RUNTIME_DIR=$(mktemp -d)` (mode 0700), and stop it
  with `--quit` and the same variable.
- Smoke test of any window build: `lingosmash-ui --smoke-test FILE -m MODEL` starts a window of its own,
  translates once, writes `ok: ...` or `failed: ...` and exits 0 or 1. On a headless machine:
  `SKIKO_RENDER_API=SOFTWARE xvfb-run -a ...`.
- `--server`: the llama.cpp release archive in `native/.dl/` has `llama-server`; unpack it to a scratch
  folder and run `LD_LIBRARY_PATH=DIR DIR/llama-server -m MODEL --port 18931 -c 4096 -np 1` (`-t 4 --device none`
  for the CPU). Translations through it must equal the local ones on the same device and threads.
- `--server grpc://`: a LingoSmash server in front of that llama-server, built with `./mvnw -pl server -am
  package -DskipTests` and started with `QUARKUS_HTTP_PORT=18970 LINGOSMASH_LLAMA_SERVER_URL=http://127.0.0.1:18931
  java -jar server/target/quarkus-app/quarkus-run.jar`. Through it the text must equal the llama-server's.
- Distributions: `./make-dist.sh` (Linux, jpackage window), `NATIVE_UI=1 ./make-dist.sh` after
  `./build-native-ui.sh` (native window), `./make-dist-windows.sh` (command line; the window needs
  `-Dskiko.target=windows-x64` and jpackage on Windows, `app/scripts/package-ui-windows.ps1`). Each refuses an
  existing output folder: remove it first.
- Website: `cd site && npm ci && npm run build`, look with `npx astro preview`; headless screenshots with
  Firefox and a throwaway profile (`firefox --headless --no-remote --profile DIR --screenshot ...`), light and
  dark through `ui.systemUsesDarkTheme` in the profile's `user.js`.

## Gotchas

- **Give distributions an explicit model path.** A catalog name (`-m hymt3-1.8b`) outside the checkout
  downloads into the user's models folder (`~/.local/share/lingosmash/models`), 1.3 to 7.3 GB.
- **Crash probes under `ulimit -c 0`.** systemd-coredump keeps multi-GB root-owned cores of the JVM.
- **`pgrep -f PATTERN` and `pkill -f` match your own shell** when the pattern is in the command: it has
  killed the shell running the probe. Find processes with `ps -eo pid,args | grep '[x]yz'` or by port
  (`ss -ltnp`), and kill by PID.
- `GGML_NO_BACKTRACE=1` (the launchers set it): a failed assertion in ggml would otherwise fork gdb.
- A native-image build peaks near 9 GB of memory; the window's takes about 1.5 minutes on 16 cores.
- Tear down: windows you started (`--quit`), llama-servers, preview servers, scratch folders.
