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
it leaves your computer only if you point LingoSmash at a server of your own, or the organisation that manages your
computer has set one.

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
- **Documents**: a `.docx` or `.odt` dropped on the window, or `lingosmash --to de --document report.docx`, becomes the
  same document in German, with bold words, links and tables in place. Of a `.pdf` the text is translated, into a `.docx`.
  With `--bilingual`, or the setting in the window, each paragraph has its original above it.
- **Your own terms**: with `--glossary lease.tsv` on the command line, or the file chosen in the window's settings, *notice
  period* is translated with the words your file has for it, in a text and in a document.
- **A model that fits your computer.** `lingosmash --check` looks at memory, disk and speed before anything is
  downloaded and says which model will run well. The default is Tencent's Hy-MT3 7B; Hy-MT3 1.8B is there
  for smaller machines, TranslateGemma 4B as an alternative.
- **Your own server, when the computer is too small**: run llama.cpp's `llama-server` on a bigger one and
  start LingoSmash with `--server http://that-machine:8080`. The same model gives the same translations there.
- **For organisations**, with a paid licence: an administrator can set the server for a computer, and that no model runs
  or is downloaded there, in the Windows registry, managed preferences on macOS or a file on Linux. It takes a
  [LingoSmash server](server/README.md) of theirs, which has the licence
  ([how](app/README.md#settings-an-organisation-sets)).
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
translation downloads the model (1.3 to 7.3 GB; 5.1 GB the default) once.

## How it works

LingoSmash is written in Kotlin and calls llama.cpp's C API directly through Java's Foreign Function & Memory
API: no JNI, no bundled server, no native code of its own. It runs in one of two ways, and both stay offline
once the model is downloaded:

```mermaid
flowchart LR
    subgraph local["On your computer"]
        direction TB
        app1("🖥️ <b>LingoSmash</b><br/><small>window · command line</small>")
        llama1("<b>llama.cpp</b><br/><small>in the same process, through Java FFM</small>")
        hw1("⚙️ <b>GPU or CPU</b><br/><small>Vulkan · Metal · the model, downloaded once</small>")
        app1 --> llama1 --> hw1
    end
    subgraph network["On your own server"]
        direction TB
        linux("🖥️ <b>Linux</b><br/><small>LingoSmash</small>")
        windows("🖥️ <b>Windows</b><br/><small>LingoSmash</small>")
        macos("🖥️ <b>macOS</b><br/><small>LingoSmash</small>")
        server("<b>LingoSmash server</b><br/><small>Kotlin · gRPC · API keys · rate limit · metrics</small>")
        llama2("<b>llama-server</b><br/><small>llama.cpp · one model for everyone</small>")
        hw2("⚙️ <b>GPU</b><br/><small>the model, loaded once</small>")
        linux & windows & macos --> server --> llama2 --> hw2
    end

    classDef box fill:#FFFFFF,stroke:#D0D7DE,stroke-width:1px,color:#1F2328
    classDef hw fill:#F3F4F6,stroke:#D0D7DE,stroke-width:1px,color:#1F2328
    class app1,llama1,linux,windows,macos,server,llama2 box
    class hw1,hw2 hw
    style local fill:#FAFBFC,stroke:#D0D7DE,color:#57606A
    style network fill:#FAFBFC,stroke:#D0D7DE,color:#57606A
    linkStyle default stroke:#8C959F,stroke-width:1.5px
```

On a computer of its own, everything is in one place: the window or the command line, llama.cpp and the
model, on the GPU when there is one. On a network, one strong computer holds the model for all of them.
The app reaches that computer's llama-server directly (`--server http://...`), or the LingoSmash server in
[`server/`](server/README.md), which stands in front of it with keys, limits and metrics (`--server grpc://...`).
Either way the text is turned into the prompt here and handed to the model as tokens, by the code both
sides share in [`core/`](core/README.md), so a sentence gets the same translation wherever the model runs.

The window is Compose Multiplatform; it and the command line are packaged with jpackage as one application
with a small Java runtime of its own, so nothing needs to be installed. GraalVM native executables of both
are built on demand, as an experiment.
The details, the measurements and the traps met on the way are in [`app/README.md`](app/README.md).

## What is in this repository

```mermaid
flowchart TB
    branding("<b>branding/</b><br/><small>logo · colours · guide</small>")
    core("<b>core/</b><br/><small>prompts · languages · translator</small>")
    proto("<b>proto/</b><br/><small>the gRPC contract</small>")
    app("🖥️ <b>app/</b><br/><small>window · command line</small>")
    server("<b>server/</b><br/><small>Quarkus · gRPC</small>")
    site("<b>site/</b><br/><small>the website</small>")
    branding --> app
    branding --> site
    core --> app
    core --> server
    proto --> server
    proto --> app

    classDef box fill:#FFFFFF,stroke:#D0D7DE,stroke-width:1px,color:#1F2328
    classDef shared fill:#F3F4F6,stroke:#D0D7DE,stroke-width:1px,color:#1F2328
    class app,server,site box
    class branding,core,proto shared
    linkStyle default stroke:#8C959F,stroke-width:1.5px
```

| Folder | What |
|---|---|
| [`app/`](app/README.md) | The app: command line and window, its build scripts and tests |
| [`core/`](core/README.md) | The library the app and the server share: the models' prompts and languages, the translator, the llama-server client |
| [`server/`](server/README.md) | The server, a skeleton: translations over gRPC with the model of a llama-server, for clients in one's own network |
| [`proto/`](proto/lingosmash/v1/translator.proto) | The gRPC contract between clients and the server; the app compiles it as a client |
| [`ee/`](ee/README.md) | LingoSmash Enterprise: what an organisation sets for its computers, and its licence; built into the app, not under the AGPL |
| [`site/`](site/README.md) | The website, built with Astro and published on GitHub Pages |
| [`branding/`](branding/README.md) | The brand kit: logo, symbol, app icon, colours and the guide; the app and the website take their artwork from here |
| `.github/` | The workflows, one per part, each running only when its files change |
| `CLAUDE.md`, `.claude/skills/` | The working rules and review checklists used with Claude Code |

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
the same text through a llama-server, which must come out word for word the same. A pull request that touches
only tests and documents runs the tests alone.

```mermaid
flowchart LR
    push("<b>push or pull request</b>")
    test("<b>tests</b><br/><small>core · app</small>")
    linux("<b>Linux</b><br/><small>jpackage</small>")
    windows("<b>Windows</b><br/><small>jpackage</small>")
    macos("<b>macOS</b><br/><small>jpackage</small>")
    tried("🖥️ <b>tried on each</b><br/><small>a real translation · the window</small>")
    release("<b>app/vX.Y.Z</b><br/><small>GitHub release · website</small>")
    push --> test --> linux & windows & macos --> tried -.-> release

    classDef box fill:#FFFFFF,stroke:#D0D7DE,stroke-width:1px,color:#1F2328
    classDef shared fill:#F3F4F6,stroke:#D0D7DE,stroke-width:1px,color:#1F2328
    class push,test,linux,windows,macos,tried box
    class release shared
    linkStyle default stroke:#8C959F,stroke-width:1.5px
```

Each part is released on its own, with tags of its own (`app/v1.2.0`, later `server/v1.0.0`). An app
release is one click: **Actions > release app > Run workflow** with the version.

## Contributing

Issues and pull requests are very welcome, small ones included. A few things that make reviews easy:

- New behaviour comes with a test named after the rule it proves; a bug fix with a test that fails without it.
- Commit subjects read `area: what changed`, for example `window: remember the last target language`.
- `app/README.md` changes together with the behaviour it describes.
- Pull requests get an automatic first review as a comment; a maintainer has the last word.

If you work with Claude Code, `CLAUDE.md` and the skills in `.claude/skills/` hold the project's conventions
and review checklists.

## Support

LingoSmash is free. If it saves you time, you can [buy me a coffee](https://buymeacoffee.com/hlavki).
Questions, ideas, a bug: write to miso@hlavki.eu, or open an issue.

## License

LingoSmash is free software, licensed under the [GNU Affero General Public License, version 3](LICENSE) or
later. You may use, study, change and share it; if you distribute it, or offer a changed version to others as
a service, you share your changes under the same licence.

One folder is not: [`ee/`](ee/README.md), LingoSmash Enterprise, has [a commercial licence of its own](ee/LICENSE). Its code
is in every download and does nothing until an administrator sets something for a computer, which needs a paid licence.
The organisation's own LingoSmash server has that licence; the computer asks it, checks the answer itself, and asks nobody
else.

## Thanks

LingoSmash stands on [llama.cpp](https://github.com/ggml-org/llama.cpp) (MIT), the
[Hy-MT3](https://huggingface.co/tencent/Hy-MT3-7B-GGUF) models by Tencent (Apache-2.0),
[TranslateGemma](https://huggingface.co/mradermacher/translategemma-4b-it-GGUF) (Gemma Terms of Use),
[Compose Multiplatform](https://www.jetbrains.com/compose-multiplatform/), [GraalVM](https://www.graalvm.org/),
[Apache PDFBox](https://pdfbox.apache.org/) (Apache-2.0) and [picocli](https://picocli.info/).
