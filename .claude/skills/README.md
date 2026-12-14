# Project skills

Skills Claude Code loads automatically from context, or that you can invoke by name. They cover the app in
`app/` (the website in `site/` follows the brand's rules in `branding/README.md`).

| Skill | Use for |
|---|---|
| `verify` | Building, running and driving lingosmash: the command line, the window and its smoke test, native executables, distributions, a llama-server, the website |
| `clean-code` | Every change: names in the README's words, `Failure` messages, comments that say why, no speculative generality, README in the same commit, commits without trailers |
| `kotlin-code-review` | Reviewing a change: the one llama thread, the command line kept free of the window, FFM arenas and generated bindings, native-image metadata, prompts as tokens, exit codes |
| `security-audit` | Download integrity, what leaves the computer, the llama-server key, the single-instance socket and the clipboard, library loading, untrusted GGUF files, the public repository's workflows |
| `concurrency-review` | The llama thread and its queue, cancellation at the token boundary, Compose state from other threads, the socket thread, the clipboard process, the download lock |
| `test-quality` | Writing and reviewing tests: kotlin-test, skipping without libraries or models, golden texts, fakes instead of the network, Compose without a display |

## Provenance

`kotlin-code-review`, `security-audit`, `concurrency-review` and `test-quality` take their structure and
checklist framing from [decebals/claude-code-java](https://github.com/decebals/claude-code-java) (MIT,
Copyright (c) 2026 Decebal Suiu), by way of the owner's adaptations for fadebox and Fillbot. `verify` comes
from fadebox, `clean-code` from Fillbot. All six were rewritten for this codebase rather than copied: the
Quarkus, Spring, database and tenancy traps gave way to lingosmash's own, which are a C library reached
through FFM from one thread with a big stack, a command line compiled by native-image that must stay free
of the window, downloads that run as the user, a translation cancelled at the next token, and three
platforms built from one Linux checkout.

Not carried over: `develop` (it routes work through a spec, design notes and issue gates this repository
does not have), `architecture-review` (three packages; its one rule here, the command line never depending
on the window, is a check in `kotlin-code-review`), fadebox's `domain-cycles.py`.

The skills follow the code and the README: they name classes, scripts and tests that exist. When the code
they cite changes, the skill changes in the same commit.
