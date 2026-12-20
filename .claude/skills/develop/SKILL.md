---
name: develop
description: The way a non-trivial lingosmash change goes from an idea to main (a feature, a bug fix, a refactor, a new model or a llama.cpp bump), routed by the kind of work through the READMEs, a design note where they are silent, the owner's word, a branch, implementation with tests and documents, verification, the review skills, the pull request, the merge on the owner's word and the pass after it. Use it when starting real work such as "add X", "fix this bug" or "refactor Y", and before committing.
---

# Development workflow

Phases in order, each with a gate. Each gate marks a place where skipping ahead costs rework: a decision the
README already made taken again in code, a README that now says something false, a green build that never ran
the new test, a pull request that folds two ideas into one. CLAUDE.md says how the code is built and what
always holds; this skill is how a change moves.

## 0. Route by the kind of work

The phases describe the longest path; most work enters partway.

- **Trivial** (a typo, a comment, a local rename): skip this skill.
- **A bug fix**: branch, **a test that fails with the bug**, the fix, phases 5 to 8. A bug that cannot be
  reproduced in a test (a desktop's tray, a display's scale) is said so in the pull request, with what was
  tried by hand instead.
- **A refactor** (no change of behaviour): branch, the change, phases 5 to 8. The existing tests are the net,
  so "no test changed" is the claim to defend, and whatever does behave differently, however small, is named
  in the commit. Moving code between `core/`, `app/` and `server/`, or between the command line and the
  window, is architecture (`architecture-review`), not a refactor in passing.
- **Behaviour the READMEs describe already**, missing or wrong in the code: phases 1, 4 onward. The README is
  the approval.
- **New behaviour**: a new option, a new screen, a new platform, something the READMEs do not decide: the full
  path, with the owner's word before the code (phase 3).
- **A model, a prompt or llama.cpp itself**: the full path, and measurements decide (phase 5): the golden
  texts, and `docs/research/` for what was tried. A llama.cpp bump follows `app/README.md`, "Bumping
  llama.cpp", which names every place the pin lives.

When the route is unclear, ask: one question now beats a reworked pull request.

## 1. Read

- **The README of the part** (`app/README.md` for the app: "How it works", "Things to know" and "Not done"
  every time), and the root `README.md` when the change shows from outside.
- `docs/design/` for a note that covers the area (`auto-update.md`): extend it rather than write a rival.
  `docs/research/` for what was measured before (`desktop-translators.md`).
- CLAUDE.md, and the KDoc of the classes the change touches: they say what each owns and on which thread.

## 2. Design note and issue

- **A note only for what is big and undecided**: a new part of the program, as the update was. The file is
  `docs/design/<topic>.md`, with a `Status:` line, what the user sees, the decision, and **the alternatives
  weighed and refused, with the reason**. Names are decided here: the option, the file, the text of a button.
  It cites real classes and scripts, and they are checked to exist.
- **What was read or measured** before a decision goes to `docs/research/`, with its date, its sources and the
  numbers, so that the next decision starts there and not from memory.
- **A GitHub issue** for a feature (`gh issue create`), titled like a commit subject: the problem in a
  paragraph, what is out of scope, and the note **linked by its path, never pasted**. The repository is
  public: nothing of the user's own machine, texts or keys goes into an issue or a pull request.

## 3. Gate: the owner

Present the summary, then **stop** until the owner says go, for:

- a design note, or anything the READMEs decide otherwise;
- **a new dependency**: the window's jar and the native images take every transitive dependency along, and
  the command line's jar names each one it may contain;
- anything that changes **what leaves the computer, what is downloaded and run, or how a download is
  checked**;
- a new option or a changed default, a new model in the catalog, a new platform.

Work the READMEs decide needs no gate. Feedback lands in the note, not in a chat message that evaporates.

## 4. Branch

`git fetch`, then a branch from `origin/main`, named after the change (`refactor/ui-main`,
`popup-size`). Code is never committed on `main`: it goes there through a pull request, built and tried on
three platforms first. A change of the documents or the skills alone goes straight to `main` when the owner
says so; no workflow runs for it. What is already in the working tree and is not the change's (the owner's
own edits, untracked folders) stays out of the commits and stays where it is.

## 5. Implement, with tests and documents in the same motion

- CLAUDE.md governs, `clean-code` is the taste, `architecture-review` says where code lives.
- New behaviour and its test land **together**: a test written after the pull request is a test that never
  failed.
- **Prove a guard load-bearing**: run its test against the code without the guard (the base version of the
  file, or `git stash`) and watch it fail. The weakened version is never committed. A check whose removal
  fails no test is decoration; `test-quality` says which ones matter here.
- **Measure, do not expect**: a change to a prompt, a model, a sampler or a limit is shown with the texts it
  was tried on and the numbers, before and after, on the same device and threads.

**Keep the documents true as you go**, in the commit that changes the code:

| The code gains | The documents gain |
|---|---|
| an option of the command line or the window | its row in the options table of `app/README.md`, and its `--help` text |
| a model in `KnownModel` | its size and checksum there, its row in "Models", and the sizes the README adds up |
| a C function it calls | `app/jextract/llama.includes`, the bindings generated again, and its downcall in `reachability-metadata.json` (`NativeImageMetadataTest`) |
| a class, a script or a test that moved or changed its name | the sources lists of `app/README.md`, and every skill that names it |
| a test | the counts in `app/README.md`, "Tests" |
| a measured number that changed (a size, a speed, a time) | "Measured" and wherever else the README repeats it |
| something that is now done, or deliberately not | "Not done" |
| a text users read | `branding/README.md`'s voice; on the website, `site/src/i18n/en.ts` first and every language after it; in the window, a member of `Texts`, `English.kt` first and every language after it (`app/.../ui/i18n/`) |
| a decision the READMEs did not make | the design note, and the README section that should now say it |

## 6. Verify: all of it, on the final code

- **`./mvnw verify`** in the repository root, or `./mvnw -pl app -am verify` for the app with core: never
  `-pl app` alone (CLAUDE.md). Green **on the code as it stands**: a fix made after the run resets it.
- **Confirm the new tests ran**: find the class in the output, and compare `Tests run:` and `Skipped:` with
  the run before the change. Without llama.cpp's libraries and the models, the tests that matter most are
  skipped and the run is green all the same.
- **Run the program** with the `verify` skill when the change shows from outside: the command line on a real
  text, the window's `--smoke-test` (with `--smoke-test-double-copy` and `--smoke-test-tray` for the popup and
  the tray), a second start for the requests of the running window. For a refactor: the same output before
  and after.
- **Check the commit, not the working tree**, when the commit leaves part of the tree out: the committed tree
  alone must build (`git archive <branch> | tar -x -C <scratch>`, and the build there).
- **Say what was not run**: Windows, macOS, the native executables, an update's hops. CI tries the first two;
  the rest is named in the commit.

## 7. Review before the pull request

Run the review skills the change implicates, and fix what they find.

- `clean-code`: every change.
- `kotlin-code-review`: any change in Kotlin, the bindings, the native-image setup or the build scripts.
- `architecture-review`: a new file in another package, a new edge between `core/`, `app/` and `server/`, a
  new dependency, a `main` or a composable that grows.
- `security-audit`: downloads, the network, the socket, the clipboard, library loading, scripts, workflows.
- `concurrency-review`: the engine, the window's model and windows, the single instance, the clipboard
  watcher, the download lock, the system check.
- `test-quality`: when tests are added or changed, or the change's value is its guarantees.

## 8. Commit, push, pull request

- Commits per CLAUDE.md: `area: what changed`, a body that says why and how it was verified, **no trailers**.
  One idea per commit: a fix of the build and the refactor it was found in are two commits.
- Push the branch, then `gh pr create --base main --title "<a subject>" --body-file <file>`, **ready, not
  draft**. The body: the problem, what changed, what now behaves differently, what was verified with its
  numbers and what was not run. It ends with the Claude Code line (CLAUDE.md). Every `@name` in it is in
  backticks.
- **CI**: the `app` workflow tests, then builds the distributions for Linux, Windows and macOS and tries each
  with a real model and the window's smoke test; `review` is the automatic first review. Green means the
  whole run, not its first job: `gh run watch <id> --exit-status`. Read the review's comment. A failure the
  change caused is fixed on the branch; one it did not cause is reported with the evidence, not rerun blindly.
- **The owner merges, or says so.** Then, with every check green:
  `gh pr merge <number> --rebase --match-head-commit <sha>`. A rebase merge keeps each commit and its message
  and adds no merge commit; a squash would fold two ideas into one and take the pull request's text for a
  commit message. Never a force-push to a branch someone else made.

## 9. After the merge

- `git switch main && git pull --ff-only`. The owner's uncommitted work comes along untouched.
- The branch: GitHub removes it on the remote. Locally, check that all of it is in `main`
  (`git diff --quiet <branch> main`), then `git branch -D <branch>` (a rebase merge gives the commits new
  hashes, so `-d` refuses), and `git fetch --prune`.
- Flip the design note's `Status:` and say what was built; close the issue with what shipped and what did
  not.
- **A release is the owner's**: an `app/vX.Y.Z` tag or the release workflow, never pushed or started unasked.
  A merged pull request is where the change's work ends.
