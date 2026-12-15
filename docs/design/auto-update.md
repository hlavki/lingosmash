# Auto update of the app: design

Status: for [issue #2](https://github.com/hlavki/lingosmash/issues/2). Steps 1 and 2 of the plan (section 8) are
built: releases publish a signed `update.json`, and the window and `--check-update` say when there is a newer
version. Steps 3 to 5 (downloading and installing it) are not.

## What the user sees

The window notices a new release, says so in the status line and in the menu ("LingoSmash 0.3.0 is available:
restart to update"), and on a click restarts as the new version. Nothing to download by hand, unpack or
allow in Gatekeeper; the models, the remembered settings and the folder the app lives in stay as they were.
An update that fails leaves the old version running, as it was. The command line updates only when asked
(`lingosmash --update`), so that scripts never change under their feet.

Not in scope: updates of the server (it is deployed, not installed), installers (deb, rpm, MSI, DMG; when
they come, their package manager updates and the app's own updater stays off), delta updates (the archives
are 70 to 100 MB; a whole one is simpler and checks as one), and a background install without the user's
click.

## How JetBrains Toolbox does it

Toolbox is not open source; its log shows the flow (see issue #2). It downloads the new build into a
temporary folder, waits until it is not in use, starts the **new** build from there with `--install
--wait-for-pid <old pid>`, and exits; the new build waits for the old process to end, copies itself over the
installation, and starts the installed copy with `--wait-for-pid <its pid> --update-successful`. Two hops,
because a running program cannot replace its own files (on Windows they are locked), and because the new
version, not the old one, knows how it wants to be installed. LingoSmash takes the same shape.

```mermaid
sequenceDiagram
    participant Old as LingoSmash 0.2 (installed)
    participant GH as GitHub release
    participant New as LingoSmash 0.3 (staged)
    participant Inst as LingoSmash 0.3 (installed)
    Old->>GH: update.json, update.json.sig (once a day)
    GH-->>Old: 0.3.0, asset, SHA-256
    Old->>GH: lingosmash-<platform> archive
    Old->>Old: verify signature and SHA-256, unpack next to the installation
    Note over Old: the user clicks "Restart to update"
    Old->>New: start with --install-update TARGET --wait-for-pid OLD
    Old->>Old: exit (tray icon gone, model freed)
    New->>New: wait for OLD, move TARGET aside, move itself in
    New->>Inst: start with --update-done --wait-for-pid NEW
    Inst->>Inst: wait for NEW, check itself, delete the old version
    Note over Inst: "Updated to 0.3.0"
```

## 1. What a release publishes

Next to the three archives and `SHA256SUMS`, `app-release.yml` publishes:

- **`update.json`**, what the app reads:
  ```json
  {
    "version": "0.3.0",
    "released": "2027-01-20T10:00:00Z",
    "notes": "https://github.com/hlavki/lingosmash/releases/tag/app/v0.3.0",
    "assets": {
      "linux-x86_64": { "file": "lingosmash-linux-x86_64.tar.gz", "size": 98765432, "sha256": "…" },
      "windows-x64":  { "file": "lingosmash-windows-x64.zip",     "size": 94765432, "sha256": "…" },
      "macos-arm64":  { "file": "lingosmash-macos-arm64.tar.gz",  "size": 71765432, "sha256": "…" }
    }
  }
  ```
- **`update.json.sig`**: an Ed25519 signature of `update.json`, made in the release job with
  `openssl pkeyutl -sign -rawin` and a private key from a repository secret (`UPDATE_SIGNING_KEY`). The app
  carries the public key and checks with the JDK's own `Signature.getInstance("Ed25519")`: no library.
  The signature is what makes the update safe even if the release itself were tampered with (a stolen
  GitHub token can replace assets and `SHA256SUMS`; it cannot sign). The app keeps a list of public keys, so
  that a key can be replaced by a release signed with the old one.

The app fetches `https://github.com/hlavki/lingosmash/releases/latest/download/update.json`: GitHub redirects
it to the latest release that is no pre-release, which is always an app release (`app-release.yml` marks only
those latest; a server release must stay `--latest=false`). No GitHub API, so no rate limit of 60 calls an
hour.

**Where it runs.** Only in a distribution: jpackage's launchers set the system property `jpackage.app-path`,
which a source checkout and a native-image build do not have (`-Dlingosmash.updates.url=URL` turns it on
against a test's own server). The platform key (`linux-x86_64`, …) comes from `os.name` and `os.arch`. A later
package of a package manager will need a way to say "managed": a marker file then, when there is one.

## 2. Finding an update

- **When:** a minute after the window starts, then once a day while it runs; and when the user chooses "Check
  for updates…" in the menu. Never during a translation, a download of a model, or in a smoke test.
- **What:** one GET of `update.json` and one of its signature, with `User-Agent: lingosmash/0.2.1`. Nothing
  else: no identifier, no text, no model. GitHub sees the computer's address, as it does at a model download.
- **Newer:** semantic versions; pre-releases are offered only to a user who asked for them (a setting, later).
  The same or an older version is no update.
- **Remembered:** the last check and the version found (Java preferences, as the model choice), so that a
  restart does not check again at once, and "not now" on 0.3.0 is not asked again for 0.3.0.

## 3. Download and verification

- **Where:** a cache of the app (`~/.cache/lingosmash/updates`, `%LOCALAPPDATA%\lingosmash\updates`,
  `~/Library/Caches/lingosmash/updates`), into `<file>.part`, continued after an interruption. The code is
  `ModelDownload.kt`'s, made general (it already resumes with ranges, checks the size and the SHA-256,
  retries, and uses `HTTPS_PROXY`).
- **Order of checks:** the signature of `update.json` first (nothing is downloaded on an unsigned answer),
  then the archive's size and SHA-256 from the signed `update.json`.
- **Unpacking:** into a staging folder **beside the installation** (`.lingosmash-update-0.3.0` in the same
  parent folder), so that installing is a rename on one file system, not a copy. Where that parent cannot be
  written (Windows `Program Files`, a read-only `/opt`), the updater offers only the download: it opens the
  folder with the archive, and says why.
- The archive's paths are checked while unpacking (no `..`, no absolute paths, no links out of the folder).

## 4. Installing: two hops

**Hop 1, the old version** (on "Restart to update", when no translation runs): starts the staged launcher
(`lingosmash-ui`, `lingosmash-ui.exe`, or `LingoSmash.app/Contents/MacOS/lingosmash-ui`) with
`--install-update <installation> --wait-for-pid <its pid>`, closes its tray icon and the model, and exits.

**Hop 2, the new version, from the staging folder:**

1. Waits up to 60 s for the old process to end (`ProcessHandle.of(pid).onExit()`).
2. Renames the installation to `.lingosmash-old-0.2.1`, then the staging folder to the installation's name.
   Two renames; if the second fails, the first is undone.
3. Starts the installed copy with `--update-done --wait-for-pid <its pid>` and exits.

**Hop 3, the new version, installed:** waits for hop 2's process, starts as usual, and once its window is up
deletes `.lingosmash-old-*` and says "Updated to 0.3.0" with a link to the release notes. If it does not come
up within 60 s (hop 2 watches it), hop 2 renames the old version back, starts it, and the old version says
that the update failed and keeps the staged version for a later try only if the user asks.

The models (in the user's data folder), the settings (Java preferences) and the single-instance socket are
outside the installation, so nothing moves with them.

### Per platform

- **Linux:** the installation is the unpacked folder (`lingosmash-linux-x86_64`, with `bin/`, `lib/` and the
  links). Renaming folders under a running program works, but the old process is gone by then anyway. A
  desktop entry or link pointing into the folder keeps working, because the folder keeps its name.
- **Windows:** the folder of the zip. Files of a running program are locked, which hop 1's exit releases;
  hop 2 runs from the staging folder, whose files nobody else holds. A shortcut to `lingosmash-ui.exe` keeps
  working (same path). SmartScreen does not look at files the app writes itself (no Mark of the Web), so the
  new version starts without the warning a browser download gets.
- **macOS:** the installation is `LingoSmash.app` (wherever the user put it, in the unpacked folder or in
  `/Applications`), replaced as a whole. A file the app downloads itself carries no quarantine attribute, so
  Gatekeeper does not stop the new bundle; the bundle stays ad-hoc signed. The `lingosmash` script beside the
  bundle, when it is there, is replaced with the folder it lives in only if the whole folder is the
  installation; otherwise it keeps pointing at the bundle, which keeps its name.

## 5. In the window and on the command line

- **Status line:** "LingoSmash 0.3.0 is available · Restart to update" (a link); during the download a
  percentage; after an update "Updated to 0.3.0 · What's new" (opens the release notes).
- **Menu:** "Check for updates…" (with the result: up to date, available, failed and why), and "Check for
  updates automatically" (a check mark, remembered).
- **Command line:** `lingosmash --check-update` prints whether there is one (exit 0 either way);
  `lingosmash --update` downloads and installs it, after asking a running window to quit (its socket's
  `quit` request), and prints what it did. Neither runs by itself.

## 6. When something goes wrong

| Case | What happens |
|---|---|
| No network, GitHub down, HTTP 429 | The check says nothing in the status line; the menu's "Check for updates…" says it could not reach GitHub. Next try in a day. |
| Bad or missing signature | Nothing is downloaded; the menu says the update could not be verified. Logged with `-v`. |
| Archive with a wrong size or SHA-256 | Deleted; downloaded again on the next try. |
| Installation folder not writable | Only the download is offered, with the folder opened. |
| Old process does not end in 60 s | Hop 2 gives up, deletes nothing, starts nothing; the old version keeps running. |
| New version does not come up | Hop 2 restores the old version and starts it, which says so. |
| Power cut between the two renames | On the next start, the app finds `.lingosmash-old-*` without an installation beside it and renames it back. |

## 7. Tests

- **Unit:** version comparison, reading `update.json`, the signature (a test key, a changed byte), the
  choice of the asset per platform, the unpacking's path checks, the planner (which folder is the
  installation, for each layout of section 4).
- **Integration:** a web server on localhost with made-up releases (newer, older, pre-release, wrong
  checksum, bad signature, broken download), and hops 2 and 3 against folders in a temporary directory,
  with the rollback cases.
- **End to end on the three runners:** build the app twice from one commit (`-Drevision=0.0.1` and
  `0.0.2`), serve the second's `update.json` and archive from a local web server, start the first with
  `--update` pointed at it, and check that `--version` then says 0.0.2 and a model in the models folder is
  still there.

## 8. Plan

1. **Release side** (built): the signing key (Ed25519, generated once; the private half is the secret
   `UPDATE_SIGNING_KEY` and a copy offline with the owner, the public half in `Updates.KEYS`); `update.json`
   and `update.json.sig` in `app-release.yml`, which checks the signature against `Updates.KEYS` before it
   publishes.
2. **Check and notice** (built): `Updates.kt` (fetch, verify, compare), `ui/UpdateNotice.kt` (the question at
   the first start, the daily check, the menu's "Check for updates…" and "Look for new versions daily", the
   notice in the status line, remembered across restarts); `lingosmash --check-update`. The user then
   downloads by hand from the release's page.
3. **Download and stage:** the general downloader, the cache, the unpacking.
4. **Install:** `--install-update` and `--update-done`, the rollback, the platform cases; `--update` on the
   command line.
5. **End-to-end test** in `app.yml` on the three runners.

Steps 1 and 2 are a release on their own and already useful; 3 to 5 come together.

## 9. Decisions

1. **Check automatically, or ask first?** Decided: the window asks once, at its first start once the
   translator is ready ("Look for new versions?", Check daily / No), changeable in the menu; the command line
   never checks by itself.
2. **The signing key:** decided: generated for the project, the private half only in the repository secret
   and in an offline copy with the owner. Open: whether to document checking `update.json.sig` by hand.
3. **Pre-releases:** not offered for now (GitHub's `releases/latest` skips them).
