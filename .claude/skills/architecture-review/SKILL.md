---
name: architecture-review
description: Review where lingosmash code lives and what may depend on what: the parts (core, app, server, proto, site, branding) and their direction, the command line kept free of the window, generated bindings, the window as state classes and small composables, one door for requests to the window, and where new code belongs. Use when a change adds a file to another package, an edge between core, app and server, a dependency, a new part of the window, or when a main function or a composable grows; and when the user asks "where should this go".
---

# Architecture review

The shape here is small and deliberate, and it is held by convention more than by tools: only the command
line's jar (which drops the window) and Maven's modules enforce anything. A finding is a dependency that
points the wrong way, code in the part that should not know about it, or a function that became the home of
everything. The root `README.md`, "What is in this repository", has the picture; this is the checklist.

## The parts and their direction

```
branding ──> app, site          artwork, colours and the guide for texts: one place, taken from there
core     ──> app, server        how a model is asked: prompts, languages, the translator, the llama-server client
ee       ──> app                LingoSmash Enterprise, a source folder of the app's build: takes from it, and one line of
                                it (`ManagedSettings.ofThisComputer`) names it; not under the AGPL
proto    ──> server, app        the gRPC contract; the server's API types and the app's client are generated from it
```

- `core/` depends on Kotlin's standard library and org.json, and on nothing else: no picocli, no Compose, no
  coroutines, no AWT, no FFM. It is why a sentence gets the same translation wherever the model runs, and it
  is tested without llama.cpp (`FakeLlamaServer`).
- `app/` and `server/` never depend on each other. What both need moves to `core/` when the second one needs
  it, not before.
- `server/` has no llama.cpp of its own: its model is a llama-server's, reached through core's `LlamaServer`.
- There is no parent POM: Compose and Quarkus do not share a build. The root `pom.xml` only lists the
  modules. Each part has its own README, its own workflow and its own tags.

Inside `app/`, four packages:

- `eu.hlavki.lingosmash`: the command line, and what both programs use: `Locations` (every path),
  `KnownModel` (the catalog), `ManagedSettings` (what an organisation has set), `ModelDownload`, `ModelStore`, `SystemCheck`, `Updates` and `Installer`,
  `Llama.kt` and `NativeLibs` (llama.cpp).
- `eu.hlavki.lingosmash.document`: reading and writing `.docx` and `.odt`, and reading `.pdf`, around a translation. It knows no model:
  what translates a paragraph is given to it (`TextDocument.translate`).
- `eu.hlavki.lingosmash.ui`: the window; its texts in `eu.hlavki.lingosmash.ui.i18n`.
- `eu.hlavki.lingosmash.ffi`: jextract's output.

## Checks

### Between the parts

- [ ] `core/` gained no dependency and no import beyond the JDK, Kotlin and org.json. A dependency there is
      everybody's: the command line's jar, both native images, the server.
- [ ] A dependency the command line uses is in the `cli` shade's `artifactSet` (`app/pom.xml`): missing
      there, it compiles, passes the tests and fails only in the packaged jar (`NoClassDefFoundError`).
- [ ] How a model is asked did not move out of `core/`: a prompt, a marker, a language table or a rule about
      paragraphs in `app/` or `server/` is a second place for a fact (`Profile`, `Languages`, `Translator`,
      `SecondLanguage`).
- [ ] The contract changes in `proto/`, never in generated code, and each side maps its types to core's at
      its edge, not through the code: the server in `TranslationGrpcService`, the app in `LingoSmashServer`.
- [ ] Artwork and colours come from `branding/`; the app and the website carry no copy.

### Inside the app

- [ ] **The command line knows nothing of the window.** Nothing outside `ui/` imports `ui`, Compose, AWT,
      Swing, Skia or coroutines: the command line's jar drops `eu/hlavki/lingosmash/ui/**`, and
      `build-native.sh` compiles that jar.
- [ ] `ffi/` is not edited by hand: a new C function goes through `app/jextract/llama.includes` and
      `app/scripts/gen-bindings.sh`.
- [ ] llama.cpp is called from `Llama.kt` and `NativeLibs`, on the one llama thread (`concurrency-review`).
      FFM for a platform (the Windows tray, the clipboard's change number, a window's corners) stays in the
      file of the thing it serves.
- [ ] Paths come from `Locations`, a model's facts from `KnownModel`, calibration from `SystemCheck`: new
      code asks them, and does not build the path or repeat the number.
- [ ] An interface has two sides or a test's fake: `Generator` (here, a llama-server), `Engine` (the real
      one, `FakeEngine`), `TranslationSide` (a generator, a LingoSmash server), `NativeTray` (Linux, Windows). Not one for a class with a single implementation.

### The window's shape

- [ ] **State without drawing, and composables that draw it.** What the window shows and what can be done
      with it is a class of snapshot state and actions (`TranslatorModel`, `WindowMenu`, `UpdateNotice`,
      `FreeSpace`, `TranslatorWindows`), which a test can drive without a display; a composable takes it and
      draws (`TranslatorScreen`, `SettingsDialog`, `TranslationPopup`, `TranslatorWindow`, `PopupWindow`).
      Logic inside a composable, or drawing inside a state class, is a finding.
- [ ] **`main` reads as a list.** `UiMain.kt` says which starts end before there is a window; `runWindow`
      starts what the window is made of; `TranslatorApp` is the tree. A new concern is a new named composable
      or state class with named parameters, not more local variables in those three.
- [ ] **One door from outside.** Later starts of the program, the tray, the clipboard watcher and an update
      ask the window through a `Request` on the channel; none of them touches the window's state from its own
      thread.
- [ ] What a smoke test remembers (nothing) is the nullable `memory` and `isSmokeTest`, not a new check of
      the option; what only a smoke test needs lives in `SmokeTest.kt`.
- [ ] The steps of an update stay in `Installer` (what each hop does) and `SelfUpdate` (the window's part),
      and a platform's own code in its file (`LinuxTray`, `WindowsTray`, `DoubleCopy`, `DesktopScale`).

### The dumping grounds

- [ ] No `Util`, `Helper` or `Manager`: a function about one thing lives with it (`clean-code`).
- [ ] `Main.kt` and `UiMain.kt` are starts, not homes: a feature that arrives there as fifty lines wants a
      file of its own.
- [ ] A file of the window past some 500 lines, or a function past a screen, is asked what second thing it
      does.

## Inspecting

```bash
# core beyond the JDK, Kotlin and org.json (want: none)
grep -rhn '^import ' core/src/main/kotlin | sed 's/.*import //' \
    | grep -v -E '^(java\.|kotlin\.|org\.json\.|eu\.hlavki\.lingosmash\.)' | sort -u

# the command line reaching the window, Compose, AWT or coroutines (want: none)
grep -rln -E '^import (eu\.hlavki\.lingosmash\.ui\.|androidx\.|java\.awt\.|javax\.swing\.|kotlinx\.coroutines\.|org\.jetbrains\.skia)' \
    app/src/main/kotlin | grep -v '/ui/'

# what the parts take from each other (want: each POM's own name and lingosmash-core, nothing else of ours)
grep -n '<artifactId>lingosmash' app/pom.xml server/pom.xml

# where the window's code is, by size: the files to ask about
wc -l app/src/main/kotlin/eu/hlavki/lingosmash/ui/*.kt | sort -n | tail -6
```

## Reporting

Severities are `kotlin-code-review`'s. A wrong direction between the parts, or the window reached from the
command line, is High: it breaks a distribution, and only the packaged jar or the native image shows it.
Code in the wrong file, a function that grew, an interface with one side are Medium or Low. Say where the
code should live and why that part owns it, in the README's words; "move this" without a home is not a
finding anyone can act on.
