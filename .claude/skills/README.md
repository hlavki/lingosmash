# Project skills

Skills Claude Code loads automatically from context, or that you can invoke by name. They cover the app in
`app/` (the website in `site/` follows the brand's rules in `branding/README.md`). `CLAUDE.md` in the
repository root holds what applies to every change: the layout, the build and its traps, the habits, and how
commits and pull requests are made.

| Skill | Use for |
|---|---|
| `develop` | Any non-trivial change, routed by its kind: the READMEs first, a design note and the owner's word where they are silent, a branch, tests and documents with the code, verification, the reviews, the pull request, the merge on the owner's word, and the pass after it |
| `verify` | Building, running and driving lingosmash: the command line, the window and its smoke test, native executables, distributions, a llama-server, the website |
| `clean-code` | Every change: names in the README's words, `Failure` messages, comments that say why, no speculative generality, README in the same commit, commits without trailers |
| `kotlin-code-review` | Reviewing a change: the one llama thread, the command line kept free of the window, FFM arenas and generated bindings, native-image metadata, prompts as tokens, exit codes |
| `architecture-review` | Where code lives: the direction between `core/`, `app/`, `server/`, `proto/` and `branding/`, the window as state classes and small composables, one door for requests, a `main` that stays short |
| `security-audit` | Download integrity, what leaves the computer, the llama-server key, the single-instance socket and the clipboard, library loading, untrusted GGUF files, the public repository's workflows |
| `concurrency-review` | The llama thread and its queue, cancellation at the token boundary, Compose state from other threads, the socket thread, the clipboard process, the download lock |
| `test-quality` | Writing and reviewing tests: kotlin-test, skipping without libraries or models, golden texts, fakes instead of the network, Compose without a display |

## Provenance

`kotlin-code-review`, `security-audit`, `concurrency-review` and `test-quality` take their structure and
checklist framing from [decebals/claude-code-java](https://github.com/decebals/claude-code-java) (MIT,
Copyright (c) 2026 Decebal Suiu), by way of the owner's adaptations for fadebox and Fillbot;
`architecture-review` has the same origin. `verify` comes from fadebox, `clean-code` from Fillbot, `develop`
and the habits in `CLAUDE.md` from both. All of them were rewritten for this codebase rather than copied: the
Quarkus, Spring, database and tenancy traps gave way to lingosmash's own, which are a C library reached
through FFM from one thread with a big stack, a command line compiled by native-image that must stay free
of the window, downloads that run as the user, a translation cancelled at the next token, and three
platforms built from one Linux checkout.

Not carried over: what the two workflows have for a product spec and its milestones, for evals against paid
providers and for patch lines of a released version, none of which this repository has; a sign-off on
commits; pull requests the owner alone may merge (here the owner may say so); and fadebox's
`domain-cycles.py`, since three packages and three Maven modules have no cycles to search for: the `grep`s
in `architecture-review` do.

The skills follow the code and the README: they name classes, scripts and tests that exist. When the code
they cite changes, the skill changes in the same commit.
