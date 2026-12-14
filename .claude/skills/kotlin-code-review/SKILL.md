---
name: kotlin-code-review
description: Systematic review of lingosmash changes in Kotlin, the llama.cpp FFM layer, the native-image setup and the build scripts: one llama thread, the command line kept free of the window, FFM arenas and bindings, native-image metadata, Failure and exit codes, prompts as tokens. Use when the user says "review this code", "check this PR", "code review", or before merging a change.
---

# Code review

Review the change, not the file. Start from `git diff main...` (or the stated scope) and read enough
around it to judge whether it fits. app/README.md says what the program does and why; a change that
contradicts it, or changes behaviour without changing it, is a finding.

## Strategy

1. **Intent**: what is the change for, and which part does it touch: the command line (`eu.hlavki.lingosmash`),
   the window (`...ui`), the generated bindings (`...ffi`), the scripts, CI.
2. **lingosmash checks**: the section below, the traps that have cost time here.
3. **General Kotlin pass**: the table further down, at a glance.
4. **Report** by severity, most severe first.

## lingosmash checks

- **One thread calls llama.cpp.** `run()` in `Main.kt` and `TranslationEngine` make every call on one
  thread with a 512 MB stack: the Hy-MT3-1.8B tokenizer recurses once per character, and libgomp keeps a
  worker team per calling thread. A llama/ggml call from a coroutine, the AWT thread or a test's own
  thread is a finding (High: a stack overflow kills the JVM, no exception).
- **The command line knows nothing of the window.** Nothing outside `ui/` imports `ui`, Compose, AWT or
  coroutines: the `cli` shade execution drops `eu/hlavki/lingosmash/ui/**`, and `build-native.sh` compiles
  that jar. A new dependency used by core code must be added to the `cli` execution's `artifactSet`
  (org.json was missed once: `NoClassDefFoundError` only in the shaded jar).
- **Libraries before backends.** `NativeLibs.load` loads by SONAME in order and calls
  `ggml_backend_load_all_from_path` before `llama_backend_init`; Windows loads `libomp.dll` first and
  skips `setenv`. A change to the list must keep both orders.
- **FFM memory.** Native memory comes from a confined `Arena` in `use { }`, scoped to the call. A shared
  arena cannot be closed in the native image without `-H:+SharedArenaSupport`, and a `MemorySegment`
  read in a loop runs at 1 GB/s there: hot loops over data belong in Java arrays (`SystemCheck`).
- **Bindings are generated.** `app/src/main/java/eu/hlavki/lingosmash/ffi` is jextract's output: never
  edited by hand. A new C function goes into `app/jextract/llama.includes`, then `app/scripts/gen-bindings.sh`;
  the plain-`long` guard (LLP64 on Windows) must stay.
- **Native-image metadata moves with the code.** A new downcall shape needs its line in
  `reachability-metadata.json` (`NativeImageMetadataTest` checks it); a new reflective access (picocli
  options are fields of `Options`) or resource likewise. A window change that reaches new JNI or
  reflection needs `app/native-ui/reachability-metadata.json` recorded again (`TRACE_MODEL=... ./build-native-ui.sh`).
- **The prompt is three tokenized parts.** `Translator` tokenizes prefix (add_special, parse_special),
  text (neither) and suffix (parse_special only) and joins the ids, here and through `LlamaServer`.
  Text the user typed must never be tokenized with `parseSpecial = true`: "<|extra_0|>" in it would
  become a control token.
- **Errors the user reads are `Failure`.** Exit 1 for a run that failed, 2 (`usageError`) for a command
  line that makes no sense; an `IOException` writing stdout ends the run with 0 (a closed pipe). Any other
  exception reaching `main` is a bug: a stack trace instead of a message.
- **Downloads are verified.** A known model, a llama.cpp archive, jextract or jmods: size and SHA-256
  before the file gets its name. A new download without a checksum is a finding.
- **Paths come from `Locations`.** Home, library dir, models dir, the project `models/` preference:
  code that builds one of these paths itself breaks the distribution layouts (dist root, `ui/` of the
  native window, jpackage's `$APPDIR`).

## General Kotlin pass

Flag when present; no need to explain the classic ones at length.

| Area | Look for |
|---|---|
| Null safety | `!!` on a value that can be null in a real run (the window's first-frame NPE was one) |
| Exceptions | Empty or over-broad `catch` (`Throwable`, `Exception`) outside a boundary, the cause dropped when rewrapping |
| Resources | `AutoCloseable` outside `use { }`: arenas, models, contexts, HTTP bodies, sockets, processes |
| Coroutines | Blocking calls on `Dispatchers.Main`, `runBlocking` inside a coroutine, cancellation swallowed (see `concurrency-review`) |
| Collections | Copies in a loop (`+` on arrays per token), a stream or sequence where a loop reads better |
| Platform | `File.separator`, `/` in paths built by hand, default charsets (always UTF-8, also for stdin and stdout) |

## Imports and comments

Types by simple name, in code and KDoc; a qualified name only for a real clash, or a one-off use the
file deliberately keeps local. Import order is not a topic. Comments follow `clean-code`: a comment
that no longer matches its code, or tells history, is a finding (Low; Medium when it contradicts the code).

## Severity

| Severity | Criteria |
|---|---|
| **Critical** | Crash of the JVM or the native image in normal use, a download that runs unverified code, text sent anywhere the user did not choose |
| **High** | Wrong translation or lost text, a broken distribution (Linux, Windows, native window), a bug likely in normal use |
| **Medium** | Maintainability, a missing test for new behaviour, docs that now say something false |
| **Low** | Style, naming, optional simplification |

## Reporting

Group similar findings. Reference `File.kt:123`, not whole blocks. Say what breaks and with what input
or on what platform; a finding nobody can reproduce from its description is not actionable. Say what
the change got right where it is worth keeping. New behaviour without a test, or a fix without a test
that fails before it, is a finding on its own (`test-quality`).
