---
name: clean-code
description: The house coding standard of lingosmash (names in the app README's words, Failure messages users read, comments that explain why in prose, no speculative generality, one place for each fact, scripts that explain themselves, README in the same commit, test names that state the rule, commit messages without trailers, the brand's voice for texts users read); use it whenever writing or changing Kotlin, shell scripts, workflows or user-facing text in this repository, and when reviewing a change for readability.
---

# Clean code

How code in this repository reads. app/README.md says what the program does and why; this page is the
taste in between. Where a file already has code, its neighbour is the model.

## Names

- **The app README's words**: a *model* (a GGUF file), a *profile* (how a model wants to be asked), a
  *paragraph*, the *prefix*, *text* and *suffix* of a prompt, the *engine* (the window's llama thread), a
  *distribution*, the *native window*. A class is named for what it is: `ModelDownload`, `LlamaServer`,
  `SystemCheck`, not `DownloadManager` or `ServerHelper`.
- **No `Util`, `Helper`, `Manager`, `Impl` by reflex.** Functions over one thing live in an `object` named
  for it, or at top level in its file.
- **Booleans read as questions** (`isTerminal`, `needsSource`, `usable`); constants say what they are
  (`MAX_PARAGRAPH_LENGTH`, `GOOD_SPEED`).

## Messages users read

- **`Failure` for everything a user should read**, with exit code 1 (the run failed) or 2 (`usageError`,
  the command line). The message says what happened and what to do: "lingosmash: cannot reach the
  llama-server at http://h:8080/: connection refused", "... (see --help)", "(--no-check downloads it
  anyway)". No stack trace, no internal class name.
- **The brand's voice** (`branding/README.md`) for the website and texts like the window's: brief,
  plain-spoken, active; no AI buzzwords, no claim about privacy, speed or languages that the program does
  not demonstrably do.
- **Numbers from their constant.** A limit in a message is the constant's value, not typed in.

## Comments and KDoc

- **Why, in prose**: an invariant, a trap and what closes it, an order the library forces, a measured
  number and where it came from. The code says what.

```kotlin
// set the stack size                                                                 bad: narrates
// llama.cpp's tokenizer for Hy-MT3-1.8B recurses once per character: on the JVM's 1 MB main stack
// 2,900 letters without a space overflow it, and that kills the process.               good
```

- **KDoc on every type and member with a contract**: what it does, returns, refuses, and on which thread.
- **No history in code** (issue numbers, "used to", the story of a fixed bug), no commented-out code. A
  stale comment is a bug; change it with its code.
- **Scripts open with a header** that says what they make, how to call them, what they need, and why the
  non-obvious steps are there (`make-dist.sh`, `build-native-ui.sh` are the model).

## No speculative generality

- **An interface where there are two sides or a test needs one**: `Generator` (here, a server), `Engine`
  (the real one, `FakeEngine`). Not for a class with one implementation.
- **No option for a value nobody needs to change.** An option exists when a user has a reason
  (`--ctx`, `--threads`, `--server`); everything else is a constant defined once.
- **No second platform, backend or provider before it is built and tried** (macOS is "later", in one
  comment, not an abstraction).

## One place for each fact

- The catalog of models with sizes and checksums (`KnownModel`), the calibration numbers (`SystemCheck`),
  the pinned llama.cpp build (`get-llama.sh`, `make-dist-windows.sh`), the library load order
  (`NativeLibs`). A test about "all of them" loops over that one place.
- **The README changes in the same commit** as the behaviour it describes: options table, sizes,
  measurements, test counts, "Not done".

## Formatting

- Four spaces in Kotlin, lines near 120 columns, trailing commas where the file uses them; no drive-by
  reformatting of lines the change does not otherwise touch.
- Imports by simple name, no wildcards; a qualified name only for a clash or a deliberate one-off.
- Shell: `set -euo pipefail`, quoted variables, `die()` with the script's name.

## Tests as documentation

A test name states the rule it proves, as a sentence in backticks:
`` `a server that cannot be reached is a failure, not an exception` ``, never `testServer2`.
`test-quality` has the rest.

## Commits

`area: what changed`, with a lower-case area (`server: translate with the model of a llama-server`,
`ci: release per part`), under 50 characters and never past 72; a body that says why and how it was
verified. **No trailers**: no `Co-Authored-By`, no generated-by lines. One idea per commit.

## Dead code

Delete it; git keeps it. A parameter, option, constant or file a change orphans goes in that change.

## When reviewing

Findings here are Low, or Medium where the rule guards something (a message with internals in it, a
swallowed exception, a README that now says something false, text logged). Severities are
`kotlin-code-review`'s. Name the rule and the line, give the better version in one line, group repeats.

## Before you finish

- [ ] Names are the app README's words; no `Util`, `Helper`, `Manager`; booleans read as questions.
- [ ] Every failure a user can meet is a `Failure` with a message that says what to do, and the right exit code.
- [ ] Comments say why; no history, no commented-out code; scripts have their header.
- [ ] No option or interface without a reason; each fact in one place.
- [ ] README updated in the same commit; test names state their rule.
- [ ] Commit message without trailers.
