# LingoSmash Enterprise

The paid part of LingoSmash. **This folder is not under the AGPL**: its own [`LICENSE`](LICENSE) lets you read and change it
for a contribution, and asks for a paid subscription to use it in production. MoresApp s.r.o. sells the subscription.
Everything else in the repository stays under the AGPL. Why it is a folder here, and what was weighed against it, is in
[`docs/design/enterprise.md`](../docs/design/enterprise.md).

It holds what lets an organisation set how LingoSmash translates on its computers
([what can be set, and where](../app/README.md#settings-an-organisation-sets)):

| File | What |
|---|---|
| `OrganisationPolicy.kt` | Reads the settings where the system keeps them, asks the server for its licence, and gives the app its `ManagedSettings` |
| `WindowsRegistry.kt`, `MacPreferences.kt`, `PolicyFile.kt` | The places: the registry, managed preferences, `/etc/lingosmash/policy.json` |
| `PolicyCalls.kt` | The native functions the first two call, as FFM sees them |
| `Licence.kt` | A licence: its form, its signature, its day; and the public keys that count |
| `issue-licence.sh` | Makes the key pair, and signs licences |

What a setting then forbids, and where, is the app's (`ManagedSettings` in `../app`), under the AGPL.

Every download has this code in it. It does nothing until an administrator sets something: without settings the program
does not look for a licence.

## The licence

A line of text, on the organisation's LingoSmash server and nowhere else: its administrator gives it to the server as
`LINGOSMASH_LICENCE` ([`../server`](../server/README.md#configuration)), and renews it there. The server passes it on
unchecked. A computer for which something is set asks the server of the setting `Server` and checks the answer against the
public keys in `Licence.kt`; it asks nobody else.

| Settings | The organisation's server | The program |
|---|---|---|
| none | any | is as it always was, and asks for no licence |
| some, without `Server` or with one that is no LingoSmash server | | stops, and says what the settings need and where to get it; `--help` and `--version` answer |
| some | without a licence, or with one that is damaged or signed by nobody known | stops, in the same words |
| some | with a valid one | obeys them; `--info` and the window's settings name the organisation and the last day |
| some | with one that ran out | obeys them, and says when it ran out |
| some | does not answer | obeys them, and says that the licence could not be checked; the window asks again |

**No key is pinned yet**, so today no licence is valid, and a LingoSmash server that answers stops the program.

## Issuing one

On the owner's computer, never in CI. Once, the key pair:

```bash
ee/issue-licence.sh --new-key ~/keys/lingosmash-licences.pem    # prints the public key
```

The line it prints goes into `Licence.KEYS`. The private key stays with the owner, with a copy offline; the script refuses to
write it into the repository. Then for each organisation:

```bash
ee/issue-licence.sh "Example s.r.o." 2027-12-31 --key ~/keys/lingosmash-licences.pem    # prints the licence
```

The organisation starts its server with it: `LINGOSMASH_LICENCE=eyJpZCI6...`.

A trial is a licence of thirty days. A licence that was issued cannot be taken back before its last day, except by
taking its key out of `Licence.KEYS`, which ends every licence that key signed.

## Building

`../app/pom.xml` takes the sources and the tests of this folder into the app's build: `./mvnw -pl app -am verify` runs
them. The native functions' shapes for GraalVM are in the app's `reachability-metadata.json`, checked by its
`NativeImageMetadataTest`.

**The AGPL alone**, without this folder:

1. Delete `ee/`, and its two `sourceDir` lines in `app/pom.xml`.
2. In `ManagedSettings.kt`, let `ofThisComputer()` give `NONE`: the one line of the app that names this code, which
   `OrganisationPolicyTest` holds.
3. Take `PolicyCalls` out of `NativeImageMetadataTest`, with the lines of `reachability-metadata.json` it then reports, and the
   lines that copy `ee/LICENSE` out of `app/make-dist*.sh`.

That build is not tried by anybody here.
