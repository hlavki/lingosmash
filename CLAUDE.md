# lingosmash

LingoSmash is a translator for the desktop that runs on the user's own computer: a command line and a window
with a tray icon, translating with a model that llama.cpp runs in the same process, on the GPU when there is
one. The text leaves the computer only when the user points the program at a server of their own, or the
organisation that manages the computer has set one.

Kotlin on JDK 25, llama.cpp's C API through Java's Foreign Function & Memory API, Compose Multiplatform for the
window, Maven. The repository is public, and the code is under the GNU AGPL, version 3 or later, except `ee/`,
which has a commercial licence of its own (`ee/LICENSE`).

The READMEs are the documentation, and they are kept true: the root `README.md` says what the program is,
`app/README.md` what the app does and why, with its measurements and the traps met on the way; `core/`,
`server/`, `site/` and `branding/` have their own. `docs/design/` holds the reasons behind a bigger part
(`auto-update.md`), `docs/research/` what was read and measured before a decision
(`desktop-translators.md`). Where the code is shaped oddly, one of these usually says why.

## Layout

- `app/`: the app. `eu.hlavki.lingosmash` is the command line and what both programs use (models, downloads,
  the system check, updates, llama.cpp, a LingoSmash server's client), `...document` the documents it translates
  (`.docx`, `.odt`), `...ui` the window, `...ffi` jextract's output, never edited by hand.
  Its scripts fetch llama.cpp (`get-llama.sh`), build the distributions (`make-dist*.sh`) and the native
  executables (`build-native*.sh`).
- `core/`: what the app and the server share: the models' prompts and languages, the translator, the client
  of a llama-server. Kotlin's standard library and org.json, nothing else.
- `server/`: the LingoSmash server, a skeleton: Quarkus and gRPC in front of a llama-server.
- `proto/`: the gRPC contract between clients and the server; the app compiles it as a client.
- `ee/`: LingoSmash Enterprise, the paid part: what an organisation sets for its computers and the licence its server has for it,
  `eu.hlavki.lingosmash.ee`, a source folder of the app's build. One line of the app names it. Never a private key
  here, in a secret or in a test (`docs/design/enterprise.md`).
- `site/`: the website, Astro, on GitHub Pages. English is the source of its texts (`site/src/i18n/en.ts`), as
  it is of the window's (`app/.../ui/i18n/English.kt`), which speaks these eight languages and three
  more (Simplified Chinese, Japanese, Korean).
- `branding/`: logo, colours and the guide for texts users read; the app and the website take their artwork
  from here.
- `.github/workflows/`: one workflow per part, each running only when its files change (`app.yml`,
  `server.yml`, `pages.yml`), the releases (`app-release.yml`, `server-release.yml`) and the automatic review
  of pull requests (`pr-agent.yml`).

## Build and test

JDK 25 (27 builds it as well). Maven runs in the repository root, always through the wrapper: `./mvnw`, never
`mvn`. The wrapper pins the Maven that IntelliJ IDEA's import can run on.

```bash
./mvnw verify                        # everything: core, app and server, with the tests
./mvnw -pl app -am package           # the app's jars with core; -DskipTests for a quick build
./mvnw -pl server -am verify         # the server with core
cd site && npm ci && npm run build   # the website
```

- **Never `-pl app` or `-pl server` without `-am`.** Alone, Maven takes `lingosmash-core` from `~/.m2`, as it
  was at the last `install`: references the sources have do not resolve, or, worse, an old core is compiled
  in and nothing says so.
- **A green run may have run less.** Tests that need llama.cpp's libraries or a model are skipped without
  them (`app/native/lib` from `./get-llama.sh`, the models in `app/models/` or the user's models folder).
  Read `Tests run:` and `Skipped:`; `app/README.md`, "Tests", has the counts.
- **Compare with the baseline before blaming a change.** The build has warnings of its own (deprecations in
  `Brand.kt` and `TranslatorScreen.kt`); a warning or a failure is the change's only when the code before it
  does not have it.
- To run and drive the programs, the window and its smoke test included, use the `verify` skill.

## Habits

- **Design with Fable, implement with Opus.** A design note, its decisions and the questions to the owner are
  worked out with Claude Fable; the code, its tests and its documents are then written with Claude Opus, from
  the note.
- **Read the part's README first**, and use its words in names, messages and comments.
- **The documents change in the same commit as the code**: an option, a size, a measurement, a test count,
  the list of sources, "Not done" in `app/README.md`; a skill that names a class or a script that moved.
- **New behaviour comes with its test, a bug fix with a test that fails without it.** A refactor changes no
  test: that no test changed is the claim to defend.
- **The text is the user's.** Nothing logs or prints the text being translated, the clipboard or a server's
  key: lengths and counts only (`-v`). Nothing is sent anywhere the user did not choose.
- **Whatever is downloaded is checked before it gets its name**: size and SHA-256, pinned in the code or the
  script.
- **One thread calls llama.cpp**, and the command line knows nothing of the window (`kotlin-code-review`,
  `architecture-review`).
- **The window is state without drawing, and small composables that draw it**, called with named parameters:
  `TranslatorApp` is the tree, a class such as `TranslatorWindows` or `WindowMenu` the state. A `main` stays
  short enough to read as the list of what the program does.
- **Texts users read follow `branding/README.md`**: brief, plain, active, and no claim about privacy, speed
  or languages that the program does not demonstrably keep.
- **Ask first** for a new dependency, a new option, anything that changes what leaves the computer or what is
  downloaded and run, and anything the READMEs decide otherwise.
- **Never unasked**: a tag, a release, a workflow started by hand, a merge, a force-push, and anything in the
  user's own models folder, settings or clipboard. A window started to try a change gets its own
  `XDG_RUNTIME_DIR`, `LINGOSMASH_MODELS` and preferences (`-Djava.util.prefs.userRoot=DIR` in `JAVA_OPTS`).

## Skills

`.claude/skills/` holds the project's skills, committed with the code; `.claude/skills/README.md` says when to
use which. `develop` is the way a change goes from an idea to `main`; `verify` builds, runs and drives the
programs; `clean-code` is the coding standard; `kotlin-code-review`, `architecture-review`, `security-audit`,
`concurrency-review` and `test-quality` are the reviews. A skill names classes, scripts and tests that exist:
when the code it cites changes, it changes in the same commit.

## Commits and pull requests

- **Subjects**: `area: what changed`, the area in lower case, such as `app:`, `window:`, `translation:`,
  `models:`, `core:`, `ee:`, `server:`, `site:`, `ci:`, `docs:`, `skills:` or `repo:`; under 50 characters and never
  past 72.
- **A body that says why, and how it was verified**, in prose, with the numbers (`Tests run:`, what was
  measured) and what was not run. No list of files: the diff shows them.
- **No trailers of any kind** in a commit message: no `Co-Authored-By`, no `Signed-off-by`, no generated-by
  line, no session link.
- **One idea per commit, one idea per pull request**; no reformatting of lines a change does not otherwise
  touch.
- **Code goes through a branch and a pull request**, so that it is built and tried on Linux, Windows and
  macOS before it is on `main`. A change of the documents or the skills alone, for which no workflow runs,
  goes straight to `main` when the owner says so.
- **A pull request's description** says what was decided and what to check, with what was verified; it ends
  with the line `🤖 Generated with [Claude Code](https://claude.com/claude-code)`. An `@name` in it is in
  backticks: GitHub would notify whoever owns the name, and `@Composable` is one.
- **The owner merges, or says so.** Then: every check green (the whole workflow, not its first job), a rebase
  merge, so that the history stays one line of commits each with its own message.
- **Releases are the owner's**: `app/vX.Y.Z` and `server/vX.Y.Z` tags, and the release workflows.
