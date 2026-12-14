<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="branding/logo-reverse.svg">
    <img src="branding/logo.svg" alt="LingoSmash" width="380">
  </picture>
</p>

<p align="center">
  <strong>Smash language barriers.</strong><br>
  Desktop translation, without the friction.
</p>

<p align="center">
  <a href="https://github.com/hlavki/lingosmash/actions/workflows/app.yml"><img src="https://github.com/hlavki/lingosmash/actions/workflows/app.yml/badge.svg" alt="app build"></a>
</p>

Welcome! LingoSmash is a translator for your desktop that runs on your own computer. Type or paste a text,
and its translation appears next to it while you type; copy a text twice (<kbd>Ctrl</kbd>+<kbd>C</kbd>+<kbd>C</kbd>)
anywhere, and the window comes up with the translation. The translation model runs locally through
[llama.cpp](https://github.com/ggml-org/llama.cpp), on your GPU when you have one, so the text stays with you;
it leaves your computer only if you point LingoSmash at a server of your own.

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/window-dark.png">
    <img src="docs/screenshots/window-light.png" alt="The LingoSmash window: an English text on the left, its Slovak translation on the right" width="760">
  </picture>
</p>

## What you get

- **A window that stays out of your way**: two panes, a list of over a hundred languages, translation while
  you type, an icon in the tray that keeps the model loaded.
- **A command line** for scripts and pipes: `lingosmash --to de "Dobrý deň"`, or a whole file on standard input.
- **A model that fits your computer.** `lingosmash --check` looks at memory, disk and speed before anything is
  downloaded and says which model will run well. The default is Tencent's Hy-MT3 7B; Hy-MT3 1.8B is there
  for smaller machines, TranslateGemma 4B as an alternative.
- **Your own server, when the computer is too small**: run llama.cpp's `llama-server` on a bigger one and
  start LingoSmash with `--server http://that-machine:8080`. The same model gives the same translations there.
- **No account, no installer.** Unpack and run; the model is downloaded on first use and checked.
- **Linux, Windows and macOS**: x86-64 for Linux and Windows, Apple silicon for macOS.

## Try it

Grab the archive for your system from [Releases](https://github.com/hlavki/lingosmash/releases), unpack it, and:

```console
$ ./lingosmash --check                      # will the models run well here?
$ ./lingosmash --to de "Dobrý deň, ako sa máte?"
Guten Tag, wie geht es Ihnen?
$ ./lingosmash-ui                           # the window
```

On Windows it is `lingosmash` in the unpacked folder and `ui\lingosmash-ui.exe` for the window. The first
translation downloads the model (1.3 to 3.9 GB) once.

## How it works

LingoSmash is written in Kotlin and calls llama.cpp's C API directly through Java's Foreign Function & Memory
API: no JNI, no bundled server, no native code of its own. The prompt is built here and handed to the model as
tokens, whether the model runs in the same process or in a llama-server.

```mermaid
flowchart LR
    you(["You"]) --> window["lingosmash-ui<br/>window · tray · Ctrl+C+C"]
    you --> cli["lingosmash<br/>command line"]
    window --> translator["Translator<br/>prompt as tokens"]
    cli --> translator
    translator -->|"Java FFM, in process"| llama["llama.cpp"]
    llama --> gpu["GPU<br/>Vulkan"]
    llama --> cpu["CPU"]
    translator -.->|"--server URL"| server["llama-server<br/>on another computer"]
    hf[("Hugging Face")] -.->|"first run: download,<br/>SHA-256 checked"| models[("models folder")]
    models --> llama

    classDef app fill:#0057D9,stroke:#0049BA,color:#FFFFFF
    classDef accent fill:#FF8200,stroke:#FF6500,color:#081128
    class window,cli app
    class translator accent
```

The window is Compose Multiplatform; it and the command line are packaged with jpackage as one application
with a small Java runtime of its own, so nothing needs to be installed. GraalVM native executables of both
are built on demand, as an experiment.
The details, the measurements and the traps met on the way are in [`app/README.md`](app/README.md).

## What is in this repository

```mermaid
flowchart TB
    branding["branding/<br/>logo · colours · guide"] --> app["app/<br/>command line · window"]
    branding --> site["site/<br/>website"]
    proto["proto/<br/>gRPC contract"] --> server["server/<br/>Quarkus · gRPC"]
    proto -.->|later| app

    classDef part fill:#0057D9,stroke:#0049BA,color:#FFFFFF
    classDef brand fill:#FF8200,stroke:#FF6500,color:#081128
    classDef later fill:#EEF2F7,stroke:#CDD6E2,color:#536174,stroke-dasharray:4 3
    class app,site,server,proto part
    class branding brand
```

| Folder | What |
|---|---|
| [`app/`](app/README.md) | The app: command line and window, its build scripts and tests |
| [`core/`](core/README.md) | The library the app and the server share: the models' prompts and languages, the translator, the llama-server client |
| [`server/`](server/README.md) | The server, a skeleton: translations over gRPC with the model of a llama-server, for clients in one's own network |
| [`proto/`](proto/lingosmash/v1/translator.proto) | The gRPC contract between clients and the server |
| [`site/`](site/README.md) | The website, built with Astro and published on GitHub Pages |
| [`branding/`](branding/README.md) | The brand kit: logo, symbol, app icon, colours and the guide; the app and the website take their artwork from here |
| `.github/` | The workflows, one per part, each running only when its files change |
| `.claude/skills/` | The review and working rules used with Claude Code |

## Building from source

You need JDK 25. Everything else is fetched by the scripts and checked against pinned checksums.

```console
$ ./mvnw -pl app -am package                # the app's jars with the library they share, with the tests
$ cd app
$ ./get-llama.sh                            # llama.cpp's libraries
$ ./lingosmash -m hymt3-1.8b --to sk "Good morning"
$ ./lingosmash-ui
```

`./mvnw verify` in the root builds and tests everything: `core/`, `app/` and `server/` are one Maven reactor.

The distributions (`./make-dist.sh`, `./make-dist-windows.sh`, `./make-dist-macos.sh`) and the native
executables (`./build-native.sh`, `./build-native-ui.sh`) are described in [`app/README.md`](app/README.md).

## From a commit to a release

Every push and pull request that touches the app is built and tried on real Linux, Windows and macOS machines:
the tests, then the distributions, then a translation with a real model, the window on a virtual display, and
the same text through a llama-server, which must come out word for word the same.

```mermaid
flowchart LR
    push(["push or<br/>pull request"]) --> test["tests"]
    test --> linux["Linux build<br/>jpackage"]
    test --> windows["Windows build<br/>jpackage"]
    test --> macos["macOS build<br/>jpackage"]
    linux --> lsmoke["tried on<br/>Ubuntu"]
    windows --> wsmoke["tried on<br/>Windows"]
    macos --> msmoke["tried on<br/>macOS"]
    lsmoke -.-> release["app/vX.Y.Z"]
    wsmoke -.-> release
    msmoke -.-> release
    release -.-> downloads[("GitHub release<br/>and website")]

    classDef step fill:#0057D9,stroke:#0049BA,color:#FFFFFF
    classDef rel fill:#FF8200,stroke:#FF6500,color:#081128
    class test,linux,windows,macos,lsmoke,wsmoke,msmoke step
    class release,downloads rel
```

Each part is released on its own, with tags of its own (`app/v1.2.0`, later `server/v1.0.0`). An app
release is one click: **Actions > release app > Run workflow** with the version.

## Contributing

Issues and pull requests are very welcome, small ones included. A few things that make reviews easy:

- New behaviour comes with a test named after the rule it proves; a bug fix with a test that fails without it.
- Commit subjects read `area: what changed`, for example `window: remember the last target language`.
- `app/README.md` changes together with the behaviour it describes.
- Pull requests get an automatic first review as a comment; a maintainer has the last word.

If you work with Claude Code, the skills in `.claude/skills/` hold the project's review checklists and
conventions.

## Support

LingoSmash is free. If it saves you time, you can [buy me a coffee](https://buymeacoffee.com/hlavki).

## License

LingoSmash is free software, licensed under the [GNU Affero General Public License, version 3](LICENSE) or
later. You may use, study, change and share it; if you distribute it, or offer a changed version to others as
a service, you share your changes under the same licence.

## Thanks

LingoSmash stands on [llama.cpp](https://github.com/ggml-org/llama.cpp) (MIT), the
[Hy-MT3](https://huggingface.co/tencent/Hy-MT3-7B-GGUF) models by Tencent (Apache-2.0),
[TranslateGemma](https://huggingface.co/mradermacher/translategemma-4b-it-GGUF) (Gemma Terms of Use),
[Compose Multiplatform](https://www.jetbrains.com/compose-multiplatform/), [GraalVM](https://www.graalvm.org/)
and [picocli](https://picocli.info/).
