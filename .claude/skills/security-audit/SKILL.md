---
name: security-audit
description: Security review for lingosmash, a desktop translator that downloads models and native libraries and runs them: download integrity, the llama-server client and its API key, the single-instance socket, the clipboard, what leaves the computer, native code loading, untrusted GGUF files, the build scripts and the GitHub workflows of a public repository. Use when the user asks for a security review, mentions vulnerabilities, or a change touches downloads, the network, the socket, the clipboard, library loading, scripts or workflows.
---

# Security audit

## Threat model first

lingosmash runs on the user's computer with the user's rights. There is no server and no account; what
matters is what it **runs**, what it **sends**, and what **other local users or programs** can make it do.

1. **Code it runs.** llama.cpp's libraries, the model files (parsed by llama.cpp's C++ GGUF reader), the
   jlink'ed runtimes and the scripts' downloads. A file that is not the one we pinned, running as the
   user, is critical.
2. **The text.** What the user translates and copies. It must stay on the computer unless the user chose
   a `--server`, and then go only there.
3. **The window's controls.** The single-instance socket and the clipboard watcher: another local user
   or program should not be able to drive the window or read through it.
4. **The repository.** Public: the workflows run on pull requests from forks, and releases are what
   people download.

## Checks

### Downloads (the highest-yield area)
- [ ] Every download is pinned and verified before use: `ModelDownload` (size, SHA-256, then the atomic
      move), `get-llama.sh`, `app/scripts/jmods.sh` (Adoptium's checksum), jextract in `gen-bindings.sh`,
      the llama.cpp zip in `make-dist-windows.sh`. A new download without a checksum is High.
- [ ] HTTPS only; a redirect to `http:` or another host is followed only by HttpClient's policy
      (`Redirect.NORMAL` never downgrades). The `.part` file is never used as a model.
- [ ] File names come from the catalog (`KnownModel.file`), never from the server's answer: no path
      traversal through a `Content-Disposition` or a URL.
- [ ] `--model FILE` loads any GGUF the user names. That is the user's choice, but llama.cpp's GGUF
      parser has had CVEs: the README should not suggest models from unknown sources, and the catalog
      stays checksum-pinned.

### Documents from strangers
- [ ] A `.docx` or `.odt` is XML in an archive: read without a `DOCTYPE` and with a limit on its depth (`Xml.parse`).
      A `.pdf` is read by PDFBox, whose messages can hold characters of the text: it has a logger that writes nothing,
      and a `Failure` names the kind of an exception, not its message (`PdfLines`).
- [ ] A link from a PDF gets into the translation only when it opens a web page or a letter (`http`, `https`, `mailto`).

### What leaves the computer
- [ ] Without `--server`, the only network traffic is the model download (Hugging Face) and the
      `--check`/download of nothing else. A new network call is Critical unless the user asked for it.
- [ ] With `--server`, text goes only to that URL. Plain `http://` is allowed (a LAN server); the README
      says the text travels unencrypted then. The API key comes from `LINGOSMASH_SERVER_KEY` (not an
      option: it would show in the process list) or from the window's settings, which keep it in clear text
      (`WindowSettings`; the README says so and names the folder's mode). It is sent only as
      `Authorization: Bearer` (to a LingoSmash server, `grpc://`, in the call's metadata: `LingoSmashServer`),
      and appears in no message, log line or `toString()`. grpc-java's own logging (`java.util.logging`) carries neither the text nor the key.
- [ ] Nothing logs the text itself: `-v` reports lengths and counts (`TranslatorModel`,
      `TranslatorWindows`), never content. An error message that quotes a server answer is cut short and
      comes from the server, not from the user's text.

### What an organisation sets
- [ ] Every way to choose a server, run or download a model, look for a version or install one asks `ManagedSettings`:
      a new option, variable or button that does not is Medium. What cannot be read or understood ends the program.
- [ ] A licence (`ee/`, `Licence`) counts only with a signature of a key pinned in the code: no option, variable or
      property adds one, a private key is nowhere in the repository, its secrets or its tests, and nobody but the organisation's own server is asked.
- [ ] They come only from a place a user cannot write (`PolicySource`), never from a variable, an option or a system
      property, a test's included.

### Local controls
- [ ] The single-instance socket (`SingleInstance`) lives in `$XDG_RUNTIME_DIR` (per user, mode 0700).
      Its fallback is `java.io.tmpdir`: on Linux a shared `/tmp`, where another user could bind the name
      first or connect to it. Commands are only "show", "clipboard", "quit"; check nothing more powerful
      is added there, and that the fallback is safe.
- [ ] The clipboard watcher (`DoubleCopy`) runs `wl-paste` from the PATH with a fixed argument list, no
      shell built from data. The clipboard content is used only to compare and translate.
- [ ] No user string reaches a shell anywhere: `ProcessBuilder` with argument lists only.

### Native code loading
- [ ] Libraries load from `--lib-dir`, `LLAMA_LIB_DIR`, or `native/lib` beside the program: the user's
      choice or the program's own folder, never the current directory or a downloads folder.
- [ ] `System.load` with absolute paths, in the documented order. On Windows, a DLL found by the default
      search order (the current directory) instead of ours would be a hijack: names stay absolute.

### Scripts and workflows (public repository)
- [ ] Workflows run with `permissions: contents: read`; only `release` (tags) gets `contents: write`, and
      Pages its `pages`/`id-token`. No `pull_request_target`, no secrets on fork pull requests.
- [ ] Caches (Maven, the smoke model) are keyed so that a pull request cannot poison what `main` or a
      release uses; a cached model is still checked by its SHA-256 on use.
- [ ] Actions are from GitHub (`actions/*`), GraalVM and Astro; new third-party actions are pinned to a
      version and justified.
- [ ] Scripts quote their variables, use `set -euo pipefail`, and `rm -rf` only paths they created
      (`site/build.sh`-style guards, `make-dist.sh`'s own `dist/`).

### Dependencies
- [ ] A new Maven or npm dependency is warranted and from a known source; the native image and the
      window's jar take every transitive dependency along.
- [ ] llama.cpp is pinned to one build; a bump follows README "Bumping llama.cpp" and checks its
      release notes for GGUF parser fixes.

## Reporting

Rank by what an attacker gets in this app's terms: "a local user on a shared machine can make the window
translate and display the victim's clipboard" beats a generic "missing authentication". Give the path:
who, doing what, with what input, on which platform. If another check already blocks a finding, say so
and rank it lower instead of dropping it.
