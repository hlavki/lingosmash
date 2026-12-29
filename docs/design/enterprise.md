# LingoSmash Enterprise: the paid part, its folder and its licence

Status: built, with the licence on the organisation's server as the owner decided on 2026-12-27. The key that signs licences was
pinned on 2026-12-29 (`l01`). Open, and his: no lawyer has read `ee/LICENSE`; there is no `CONTRIBUTING.md`. The settings an organisation sets
(`managed-settings.md`, issue #35) were built first as a part of the app under the AGPL, in pull request #40, which the
owner closed: they become the first thing this part holds.

## What the owner decided

- **What an organisation sets for its computers is paid**, and works with a licence only. Using it without one is
  against its licence, and that is enough: the program does not try to be unbreakable.
- **One repository.** The paid part is a folder of this one, `ee/`, readable by everyone.
- **The licence is on the organisation's server only**; a computer asks the server and shows what it learned.
- **Settings without a valid licence stop the program**, in words that say what is missing. Ignoring them would let a
  computer that an administrator closed run a model of its own, and nobody would be told.
- **A licence that ran out keeps the settings in force**; `--info` and the window's settings say that it ran out, and
  when. A late invoice does not stop every computer of a company on one morning.
- **One download.** The distributions of a release contain `ee/`, asleep until an administrator sets something. A
  build from the sources without it is the AGPL alone.

## Why a folder with another licence

Under the AGPL anyone may take a check out and pass the result on; "against the rules" holds only for code the AGPL
does not cover. So the code that reads an organisation's settings and checks the licence is under a commercial licence
of its own, `ee/LICENSE`: the source may be read and changed for a contribution, and running it needs a paid
subscription. The owner can combine the two because every line of `core/`, `app/` and `proto/` is his (one author in
`git shortlog`); a contribution from somebody else needs a contributor agreement before it is merged, which
`CONTRIBUTING.md` must then say.

What stays under the AGPL is the app's side: what a setting forbids, and where (`ManagedSettings`, its refusals in
`Main`, `UiMain`, `SettingsDialog`, `Updates`, `Installer`), switched on only when something supplies settings. Whoever
writes a supplier of their own breaks no licence. That is accepted: it is a few hundred lines, and what is sold is the
subscription (the settings now, the server's parts later, and support), not those lines.

MoresApp s.r.o. sells the subscription, and `ee/LICENSE` names it. The copyright stays the
owner's: whether it should move to the company is a question for the lawyer who reads the licence.

## Where it lives

As simple as it can be: a folder of sources that the app's build takes in, and no machinery around it.

- `ee/`: `LICENSE`, `README.md`, `src/main/kotlin` and `src/test/kotlin`, package `eu.hlavki.lingosmash.ee`. It holds
  `WindowsRegistry`, `MacPreferences`, `PolicyFile` (the three `PolicySource`s) with their hand-written FFM calls,
  `Licence`, and `OrganisationPolicy`, which reads the settings where the computer keeps them, asks the server for the licence
  and gives the app a `ManagedSettings`. Their tests are there too.
- `app/pom.xml` names `../ee/src/main/kotlin` and `../ee/src/test/kotlin` as further source folders. No module, no
  profile, no second build in CI: there is one build, and it has the folder in it.
- `app/`: `ManagedSettings` (what a setting forbids), the `PolicySource` interface and every refusal stay, under the
  AGPL. One line of `app/` names `ee/`: where `ManagedSettings` are read at the start. Whoever wants the AGPL alone
  deletes the folder and has that line give `ManagedSettings.NONE`; the README of `ee/` says so, and nobody maintains
  that build.
- The native-image metadata of the FFM calls stays where the app's is; `NativeImageMetadataTest` covers both.
- `.github/workflows/app.yml` runs for `ee/**` as it does for `app/**`, also in the rule of its `changes` job.
- The root `README.md`, `app/README.md` and `CLAUDE.md` say in one sentence which folder is not under the AGPL, and
  that the licence is checked on the computer and nobody but the organisation's server is asked.

## The licence

**The licence is on the organisation's server, and nowhere else** (the owner, 2026-12-27, after the first shape was
built with a setting `Licence` on every computer). An administrator installs and renews it in one place; a computer
holds no licence and shows what the server told it.

It is a text:

```
BASE64URL(payload) "." BASE64URL(signature)
```

- The payload is JSON: `{"id": "…", "organisation": "Example s.r.o.", "expires": "2027-12-31"}`. Nothing else: no
  count of computers, which could be kept only by asking somebody or by trust, and the licence is trust already.
- The signature is Ed25519 over the payload's bytes, checked as `Updates.verified` checks `update.json`, against
  public keys pinned in `ee/`. The key pair is another than the update's, and its private half is never in the
  repository, in a secret of it or in CI: licences are signed on the owner's computer, with `ee/issue-licence.sh`.
  The pair is made by the owner's ceremony, kept outside this repository, which stores the private half encrypted and hands
  it to the script in its environment.
- **The server** takes it from its configuration, `lingosmash.licence` (`LINGOSMASH_LICENCE`), and gives it to whoever
  asks what the server is: a new field `licence` of `GetServerInfoResponse` in `proto/`. The server does not check it;
  it is a text anybody may read, worth something only with its signature. Its paid parts, when they come, check the
  same licence.
- **The computer**, where an organisation has set something, asks the server of the setting `Server` and checks what
  it gets, in `ee/`, against the pinned keys and the computer's clock. Nothing is sent that was not sent before: the
  question is the one the app asks every LingoSmash server it translates with.

So what an organisation sets needs a LingoSmash server: `Server` must be there and name one (`grpc://`, `grpcs://`). A
llama-server carries no licence, and settings without a server (updates off and nothing else) have nobody to ask.

| The organisation's settings | The server | Result |
|---|---|---|
| none | any | nothing changes; nobody is asked for a licence |
| some, without `Server`, or with one that is no LingoSmash server | | stops: "the settings of your organisation need a LingoSmash server with a licence of LingoSmash Enterprise", with where to get one; `--help` and `--version` still answer |
| some | answers without a licence, or with one that is damaged or signed by nobody known | stops, in the same words |
| some | answers with a valid licence | in force; `--info` and the window's settings: "Set by your organisation (Example s.r.o., licence until 2027-12-31)" |
| some | answers with one that ran out | in force; `--info` and the settings say "the licence ran out on 2027-12-31" |
| some | does not answer | in force; `--info` and the settings say that the licence could not be checked. The window asks again when it next reaches the server |

Nothing is logged but the organisation's name and the day. A licence is not kept on the computer between starts.

What this does not prevent, and the licence forbids: one organisation's licence put on another's server (it names the
first), and settings that point at a server that never answers, to have updates switched off for nothing.

## Weighed and refused

- **The licence as a setting on every computer.** Built first: a text `Licence` beside `Server`. Refused by the owner
  for one place to install and renew it. What it had over this: settings without a LingoSmash server could be licensed.
- **The settings free, the server paid.** The designer's first advice: the settings as the door to a paid server. The
  owner wants what an organisation sets to be paid from the start; the server's parts join the same licence later.
- **A second, private repository.** Two histories, two CIs and a release that takes from both, for one person. A
  readable folder protects as well where it matters: by its licence.
- **All of it under the AGPL with a key check.** The check could be removed lawfully.
- **A module of its own, found at run time, and a second build without it.** The first sketch: a Maven module, a
  `ServiceLoader`, a profile and CI building both. Machinery for a build nobody asked for.
- **A separate enterprise download.** A cleaner licence for the free download, twice the releases, and an
  administrator who must replace the program before trying a key.
- **Asking a server of the owner's whether the licence holds.** It would send something from every computer to somebody the
  user did not choose; the program promises that it does not.
- **Counting computers.** See the payload.

## Decided when it was built

- **What counts as settings** is what is in force: a value that changes something, or a name this version does not know, which
  was meant to. `Updates` `1` is the same as not set. `Licence` is a name like any other now.
- **To read the settings asks nobody; the licence is a question of its own** (`ManagedSettings.askForLicence`), which both programs
  ask at the start, before they do anything, and with the user's API key. That `Server` is missing or names no LingoSmash
  server is known without asking. So the app's side knows that settings have a holder, and nothing of how it is checked.
- **A connection of its own, for 5 s at most.** The question comes before a translation connects, and also where a model
  here translates. A server that takes longer counts as one that does not answer; `--info` then waits those seconds.
- **"Does not answer" is every answer without the server's words on itself**: nobody there, a wrong or missing API key, too many
  requests, a server whose llama-server is away. The user cannot mend those, and must not be stopped by them.
- **What was answered is not asked again.** A window asks only while it does not know, when its engine reaches the server and
  once an hour. A renewed licence, or one taken away, counts at the next start: a server started without its variable by mistake must
  not end every window of a company within the hour.
- **The message says why as well**, and the address, https://lingosmash.app.
- **The day is the last one**: a licence until 2027-12-31 runs out on the first of January, by the computer's clock, also in a
  window that has run since before.
- **The window's settings have a line over their pages**: whom the licence is for, that it ran out, or that it could not be checked.
- **A window follows what is set** (`OrganisationWatch`): it reads the settings again once an hour, when a later start asks for
  the window and when its icon is clicked. When they are not the ones it started with, it starts itself again, over the
  launcher an update uses, with `--wait-for-pid` so that the new one finds the old one gone. A build without a launcher
  says so and ends. A document under way is finished first. The text in the window is lost, as with an update.
- **`LINGOSMASH_MODEL` chooses a model here as `--model` does**, where models may run here. That is what `Server` without
  `LocalModels` means: the organisation's server unless a model is named. The licence is asked for all the same.
- **The one line of the app** is `ManagedSettings.ofThisComputer()`, which both programs call; `OrganisationPolicyTest` counts it.
- **The signature is checked with `Updates.verified`**, the one place of the app that does it.
- **`ee/issue-licence.sh`** signs with the key in `LINGOSMASH_LICENCE_PRIVATE_KEY`, which openssl gets on standard input, so that the
  owner's key is never in a plain file. `--key FILE` signs with a key in a file, and `--new-key FILE` makes a pair and prints the
  public key: both are for a test or a trial. `--new-key` refuses to write into the repository or over a key. The tests run the
  script with a key of their own.
- **A distribution carries `ee/LICENSE`** as `LICENSE-enterprise.txt`, and its `README.txt` says what it covers.
- **CI** has no key. It proves that settings without a server stop the programs on the three systems, that a server without a
  licence or with a bad one does on Linux, where a LingoSmash server runs, and that they obey where the server does not answer. A good
  licence is tried there only when the owner stores one in the secret `LINGOSMASH_CI_LICENCE`, else the step says that it was
  left out.

## Limits

- The pull request #40 was public under the AGPL for a day, and GitHub keeps its commits. Whoever took that version
  may use it under the AGPL.
- `ee/LICENSE` is adapted from the licences of the kind GitLab and PostHog use for such a folder; a lawyer reads it
  before the first licence is sold. Terms of sale, prices and invoices are outside the repository.
- Before the first release with `ee/` in it, the dependencies that end up in a distribution are checked for a licence
  of the GPL family, which a commercial part could not be joined with.

## Questions for the owner

1. The name: **LingoSmash Enterprise**, and the folder `ee/`?
2. Where does the stopped program send an administrator: an address, or a page of the website?
3. The trial: thirty days, issued by hand?
