# Settings an organisation sets for its computers: design

Status: built for the command line and the window, on Linux, Windows and macOS. The
decisions below are the designer's until the owner says otherwise; the questions at the end are his, and what was built
takes the note's own answer to each. Where the build says more than the note, or something else, "Decided when it was
built" has it.

Issue #35. The owner's words: "forced ui settings like remote server url without possibility to use local model".

## What the user sees

An administrator sets, for a computer, that LingoSmash translates with the organisation's server and nothing else. On
that computer the window's settings show the server's address and say **Set by your organisation**; this computer
cannot be chosen, no model is offered and none is downloaded. On the command line:

```console
$ lingosmash --info
Set by your organisation: the server https://translate.example.org, no model on this computer, no updates
$ lingosmash -m hymt3-7b --to sk "Good morning"
lingosmash: your organisation has set that this computer translates with its server only (no --model)
```

Where nothing is set, nothing changes.

## What it promises, and what not

It makes the organisation's way the only one **in this program**: the window, the command line, their options and
their environment variables. It does not stop a user who runs another program, or another copy of this one built
without it; the README says so, and no text of the program or the website calls it a protection.

## The settings

| Name | Value | What it does |
|---|---|---|
| `Server` | an address, `https://...` or `grpc://...` | The program translates with this server. `--server`, `LINGOSMASH_SERVER` and the window's field give way to it. |
| `LocalModels` | `0` | No model runs on this computer: `--model`, `LINGOSMASH_MODEL` and the window's choice of this computer are refused, and nothing is downloaded. Needs `Server`. |
| `ModelDownloads` | `0` | Models are not downloaded: one that is there runs, one that is not is refused with the folder it was looked for in. For organisations that give out the models themselves. |
| `Updates` | `0` | The program does not look for a new version, does not ask whether it should, and does not install one. |
| `Version` | a version, `0.9.0` | The program looks for this version and no other, and installs it when it is newer than the one that runs. Not with `Updates` `0`. |

Anything else under the key is not known to this version and is said so by `--info`, once, without its value.

A server's key is not among them: where these settings live, every user of the computer can read them. It stays the
user's, in `LINGOSMASH_SERVER_KEY` or the window's settings.

## The version an organisation wants

The owner's words: "add to enterprise feature also latest version to check and install, because enterprises maybe want
their own lifecycle".

- **The release's own `update.json`.** With `Version` the program reads `releases/download/app/v0.9.0/update.json` and its
  signature in place of `releases/latest/download/`: every release publishes its own (`auto-update.md`). A newer
  release is offered nowhere: not by the daily check, not by "Check for updates…", not by `--check-update`.
- **No question.** The organisation has decided, so the window looks once a day without asking, and the settings show the
  version with **Set by your organisation**. Installing stays the user's click: nothing restarts the program under
  someone's hands.
- **Never backwards.** A version older than the running one, or the same, is no update. Going back is a new installation.
- **The signed file must name that version.** The signature is good for every release, so a redirect could hand over
  another one; an answer for another version is refused.
- **`Updates` `0` with `Version` cannot be understood** and stops the program: one says never, the other this one.
- **A version that does not exist** is a failed check, in the words of one, with the version named. It stops nothing.

## Where they are read

| System | Place | Read with |
|---|---|---|
| Windows | `HKEY_LOCAL_MACHINE\Software\Policies\LingoSmash`, strings and DWORDs | `RegGetValueW` of advapi32 through FFM, written by hand beside `WindowsCommandLine` |
| macOS | the managed preferences of `eu.hlavki.lingosmash`, which a configuration profile sets | `CFPreferencesCopyAppValue` and `CFPreferencesAppValueIsForced` of CoreFoundation through FFM: only a value that is forced counts |
| Linux | `/etc/lingosmash/policy.json` | read as a file, with org.json; only when root owns it and nobody else may write it |

They are where each system's administrators put such settings, with the tools they have: Group Policy and Intune, a
profile from an MDM, a file from Ansible or a package. On Windows and macOS a user cannot write there; on Linux the
program checks.

**For the computer, not for a user.** One place to look, and it is the one a user cannot reach.

**A setting that cannot be understood stops the program**, with its name: an address that is no address, `LocalModels`
without `Server`. A program that went on as if nothing were set would do what the organisation forbade.

**Read once, at the start**, by both programs, before anything is downloaded or loaded.

## Where it lives

- `app/`, `eu.hlavki.lingosmash`: `ManagedSettings` (the values, and none), read by `WindowsRegistry`,
  `MacPreferences` and a file reader, each behind the same small interface so that tests give their own. `Main` and
  `Locations` ask it where they take `--server`, `--model` and the environment; `ModelDownload` and `Updates` before they
  fetch.
- The window: `ServerSettings`, `WindowMenu` and `UpdateNotice` get it as state; `SettingsDialog` draws a set value as
  text with **Set by your organisation** under it, in the eight languages (`Texts`).
- The native executables call the same functions: their downcalls go into `reachability-metadata.json`
  (`NativeImageMetadataTest`).

## Weighed and refused

- **Java's own preferences for the system** (`Preferences.systemRoot()`): they are under `JavaSoft\Prefs` on Windows,
  with names Java encodes, and in a file of Java's on macOS. No administrator's tool writes there.
- **A file in `ProgramData`**: on a Windows as installed, a user can make a folder there. One user of a computer
  could then send another's texts to a server of his own.
- **A file beside the program**: the program is unpacked by the user, into a folder of the user's.
- **Environment variables**: the user's to set.
- **`reg query` and `defaults read` as programs**: a second process at every start, their output to parse, and on macOS
  no word on whether a value is forced.
- **The settings for a user as well** (`HKEY_CURRENT_USER\Software\Policies`): a second place and an order between the
  two, for nothing an organisation has asked for.

## Not known yet, to find out while building

- **macOS**: whether a plist written as root to `/Library/Managed Preferences` on GitHub's runner counts as forced, so
  that the smoke test can try it; if not, macOS is tried by hand, on a managed Mac nobody here has. The app bundle's
  identifier is `eu.hlavki.lingosmash` already: `make-dist-macos.sh` gives it to jpackage.

## What GitHub's runners showed

- **Windows Server 2025** (`Get-Acl`, 2026-12-27): `HKLM\Software\Policies` belongs to `SYSTEM`; `SYSTEM` and
  `Administrators` have full control, `Authenticated Users` and application packages may only read. A `LingoSmash` key made
  there by an administrator inherits all of it. So a user reads these settings and cannot write them. The packaged
  programs found the key, a string, a DWORD and an unknown name in it, refused a value of another type, and saw nothing
  once it was removed.
- **Ubuntu 24.04**: the packaged programs obeyed a `policy.json` of root's in `/etc/lingosmash`, translated with the
  LingoSmash server it named, and stopped once the file belonged to another user. With `Version` `0.7.0` the check found that
  release on GitHub, not the newer 0.8.0.
- **macOS 15**: the bundle's identifier is `eu.hlavki.lingosmash`, and a value in the user's own preferences does not
  count. Whether a property list in `/Library/Managed Preferences` does was not seen yet: `sudo defaults write` left no
  file there, and the next run got no runner.

## Decided when it was built

- **Only `0` forbids.** `1` is the same as not set, so that an administrator can take a rule back without removing it;
  any other value stops the program. In `policy.json`, `false` and `true` are the same as the two numbers.
- **Names count in small letters too**, as the registry has them on Windows; not on macOS, which finds a preference only
  by its exact name. A name twice in `policy.json` stops the program.
- **`Server` alone leaves `--model` to the user**, as `LINGOSMASH_SERVER` does; `LocalModels` is what forbids a model. A
  `--server` that gives way is said on standard error, a variable is not.
- **On Linux what is not root's stops the program** instead of not counting. Only root can have made `/etc/lingosmash`, so a
  file others can write is an administrator's mistake, and the settings meant to be there. The folder is checked as well:
  who can write it can put another file in the place of this one.
- **Settings that cannot be read stop the program**, as those that cannot be understood do.
- **`--help` and `--version` do not look at them**; everything else does, before it does anything.
- **The refusals are `ManagedSettings`' own functions**, asked where a model is chosen and where an update begins
  (`Updates.check`, `Installer.stage`, `Installer.install`), not in `ModelDownload`: the question before a download comes
  earlier than the download, and nobody should be asked about one that is then refused. `Locations` still says only where
  things are.
- **An update that was begun is not installed either**, where updates are off or another version is set: a new version
  started to install itself, by an old one that knows nothing of these settings, starts the old one again with the
  reason.
- **A version found before `Version` was set is forgotten**: the window remembers the last one it found over a restart,
  and offers it only if it is the one that is set.
- **When the version that is set is not newer, the check says which it is**, and not that this is the latest version.
- **On Windows `RegOpenKeyExW` and `RegEnumValueW` as well**: `RegGetValueW` reads a value whose name is known, and
  `--info` names those that are not. On macOS it cannot: CoreFoundation lists the names of the user's preferences, not of
  the forced ones.
- **macOS reads a string, an integer and a boolean**: a profile's `<false/>` is `0`.

- **A key typed for another server does not go to the organisation's.** The window remembers one address and one key; the
  key goes with that address only.
- **With `Server` alone the window starts with the server every time.** This computer can be chosen until it is closed.
- **`Updates` is a row of the settings that says No**, instead of no row: who misses the switch finds the reason.
- **Without downloads no model can be removed in the window**, and no space is offered to be freed: both say that a model
  is downloaded again when it is chosen, and it would not be.
- **The window says why it does not start** (`StartFailure.kt`), when a setting cannot be understood: on Windows a program
  with a window has no standard error anybody sees.

## Limits of the first version

- No ADMX template for Group Policy's editor and no profile for an MDM: the README names the key and the values.
- No MSI or package: the program is still unpacked by hand or by the organisation's own tools. Where it is unpacked into
  a folder the user cannot write, it cannot update itself anyway.
- The models' folder cannot be set.
- No address of the organisation's own to fetch updates from (a mirror, for networks without GitHub). The signature would
  make one safe; it is a change of its own.

## Questions for the owner

1. **These settings**, or fewer for a start? `Server` with `LocalModels` is the one asked for first, `Version` later.
2. **macOS in the first version**, if it turns out that it can only be tried on a managed Mac?
3. **The words**: "Set by your organisation".
