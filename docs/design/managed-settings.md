# Settings an organisation sets for its computers: design

Status: proposed, not built. The decisions below are the designer's until the owner says otherwise; the questions at the
end are his.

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

Anything else under the key is not known to this version and is said so by `--info`, once, without its value.

A server's key is not among them: where these settings live, every user of the computer can read them. It stays the
user's, in `LINGOSMASH_SERVER_KEY` or the window's settings.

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

- `app/`, `eu.hlavki.lingosmash`: `ManagedSettings` (the four values, and none), read by `WindowsRegistry`,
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
  that the smoke test can try it; if not, macOS is tried by hand, on a managed Mac nobody here has. And whether the app
  bundle's identifier is `eu.hlavki.lingosmash` today (`make-dist-macos.sh` does not name one).
- **Windows**: who may write under `HKLM\Software\Policies` on a Windows as installed is taken from Microsoft's
  description of the key, not looked at with `Get-Acl`. The runner's smoke test can write the key and read it.

## Limits of the first version

- No ADMX template for Group Policy's editor and no profile for an MDM: the README names the key and the values.
- No MSI or package: the program is still unpacked by hand or by the organisation's own tools. Where it is unpacked into
  a folder the user cannot write, it cannot update itself anyway.
- The models' folder cannot be set.

## Questions for the owner

1. **These four settings**, or fewer for a start? `Server` with `LocalModels` is the one asked for.
2. **macOS in the first version**, if it turns out that it can only be tried on a managed Mac?
3. **The words**: "Set by your organisation".
