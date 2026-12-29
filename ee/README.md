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
| `issue-licence.sh` | Signs licences, with a key from the environment or from a file; makes a key pair for a test |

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

One key is pinned, the pair `l01` of the owner's ceremony: a licence counts from the first release of the app that has it,
0.9.0. An older app takes every licence for none.

## Issuing one

On the owner's computer, never in CI. The key pair is made once, by the owner's ceremony, kept outside this repository.
It stores the private key encrypted; the public one goes into `Licence.KEYS`. Then for each organisation:

```bash
sops exec-env KEYFILE.env 'ee/issue-licence.sh "Example s.r.o." 2027-12-31'    # prints the licence
```

`KEYFILE.env` is the encrypted file, and [sops](https://github.com/getsops/sops) gives what is in it to that one command, as
`LINGOSMASH_LICENCE_PRIVATE_KEY`: the private key as PKCS#8 DER in base64, on one line. The script hands it to openssl on
standard input, so it is never in a plain file or on a command line, and does not print it.

The organisation starts its server with it: `LINGOSMASH_LICENCE=eyJpZCI6...`.

A trial is a licence of thirty days. A licence that was issued cannot be taken back before its last day, except by
taking its key out of `Licence.KEYS`, which ends every licence that key signed.

For a test or a trial of the script, a key in a plain file does:

```bash
ee/issue-licence.sh --new-key /tmp/trial.pem                                # prints the public key
ee/issue-licence.sh "Example s.r.o." 2027-12-31 --key /tmp/trial.pem        # prints a licence for that key
```

`--key` wins over the variable. `--new-key` refuses to write into the repository or over a key.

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
