---
name: test-quality
description: Write and review lingosmash tests: JUnit 5 with kotlin-test, tests that skip without the llama.cpp libraries or a model (TestEnv), golden texts compared exactly, fakes instead of the network (FakeLlamaServer, the download test's server), Compose screens without a display, the native-image metadata test. Use when adding tests, reviewing test quality, or when a change needs coverage.
---

# Test quality

## The standard of evidence

New behaviour needs a test, and a bug fix needs one that fails before the fix. The useful question about a
test is "would it have caught the bug": the window's first-frame NPE passed an end-to-end run that kept the
window hidden. Say how you verified when a test cannot: "ran the packaged window's smoke test on Xvfb" beats
"works".

## Stack: match it

JUnit 5 through `kotlin-test` (`kotlin.test.Test`, `assertEquals`, `assertContains`, `assertFailsWith`,
`assertIs`), org.json to read test data, `com.sun.net.httpserver.HttpServer` for fake servers, Compose's
`ImageComposeScene` and `runComposeUiTest` for the window. No other assertion or mocking library.

```kotlin
@Test
fun `a server that cannot be reached is a failure, not an exception`() {
    val failure = assertFailsWith<Failure> { LlamaServer("http://127.0.0.1:$closedPort") }
    assertContains(failure.message!!, "cannot reach the llama-server")
}
```

## Conventions

- **A test name states its rule**, as a sentence in backticks; the class's method list reads as its
  guarantees, and a KDoc on the class says what it covers and relies on.
- **Skipped, not failed, without what it needs.** `TestEnv.requireNativeLibs()` and `requireModel(file)` make
  a test skip when `native/lib` or a model is absent (CI's test job has no models). A test that needs them
  and does not call these fails on a fresh checkout.
- **No network, no real downloads.** Fake the other side on `127.0.0.1:0`: `FakeLlamaServer` (the format of
  llama-server b13368, read from the real one), `FakeLingoSmashServer` (a gRPC server of grpc-okhttp's own, with
  the contract of `proto/`, answering in the LingoSmash server's words), `ModelDownloadTest`'s server (ranges,
  broken connections, wrong checksums). A test never downloads a model.
- **Native code on the CPU, 8 threads, context 4096.** `GoldenTest` compares exactly against
  `app/src/test/resources/oracle.json`, recorded by llama.cpp's own tools; GPU arithmetic differs, so tests force
  `cpuOnly`. `-Doracle.lenient=true` relaxes the texts on another CPU variant, never the token ids.
- **One llama thread in tests too.** A test that calls llama.cpp goes through `run()` or the engine, or keeps
  its texts short: the JUnit thread has a 1 MB stack.
- **The window without a display.** Screens render with `ImageComposeScene` (`ScreenshotTest` writes
  `target/ui-screens/*.png`, readable with the Read tool); behaviour is driven against `FakeEngine`, not a
  model. A real window is the smoke test's job (`verify`). A test that provides no `LocalTexts`, and a state
  class made without its `texts`, read English whatever the system's language: the tests say the same on
  every machine. `TextsTest` calls every member of `Texts` in every language by reflection, so a new text is
  covered without a new test.
- **Platform cases as data.** `Locations.modelsDir(env, os)`, `WindowsCommandLine`, `LlamaServer.urlOf(…, env)`
  take the environment and OS as parameters so that Windows and macOS cases run on Linux.
- **Metadata as a test.** `NativeImageMetadataTest` derives the downcall shapes from the bindings; a failure
  prints the lines to add.

## What to test here

High value, in rough order:

1. What the user gets: the exact text of a translation (golden), the exit code and the message of every
   failure path, stdout carrying only the translation.
2. Failure and cancellation: a broken download resumed, a wrong checksum, a server that answers 401 or dies
   mid-answer, a new text cancelling the old one.
3. The prompt: the three parts and their tokenize flags, a control token typed by the user staying text.
4. Platform edges: arguments with non-ASCII on Windows, paths with spaces, `--check` on made-up computers.

Low value: getters, data classes, the generated bindings.

## Reviewing existing tests

Flag: a test with no assertion beyond "no exception"; assertions on timing or random ports; one test proving
five unrelated rules; tests that depend on order or on another test's state (the libraries load once per
JVM: `NativeLibs` refuses a second directory); a fix whose test passes with the fix reverted (say it
explicitly). `./mvnw verify` in the repository root runs everything (core, app, server); record the counts with and without libraries and models when
they change (README "Tests").
