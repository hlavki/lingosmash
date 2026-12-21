# The app as a client of the LingoSmash server: design

Status: decided by the owner on 20 December 2026 ("Decisions", before the questions). All four steps are built
and on `main` (#12, #13, #14, #15), with a warning for a server older than its contract (#16), and released the
same day as app 0.7.0 and server 0.5.0. The window's settings for a server's address and
key (question 5) came on 21 December 2026 ("The window's settings"). Still open: the native executables with
grpc-java.
Written against `main` at 30c8e30, where `./mvnw -pl app -am verify`, in a checkout without llama.cpp's
libraries and without models, reports `Tests run: 80` for `core/` and `Tests run: 245, Skipped: 34` for `app/`,
and makes a command line's jar of 2,758,356 bytes and a window's of 38,739,162.

The owner decided on 20 December 2026 that this note comes next (`server-sync.md`, "Not here" and "Decisions",
point 5). Today the app (`app/`, the command line and the window) reaches a llama-server itself (`--server URL`,
core's `LlamaServer`). The LingoSmash server (`server/`, its contract in `proto/lingosmash/v1/translator.proto`)
stands in front of llama-servers with API keys, a rate limit, several slots and several llama-servers, and its
only clients so far are its own tests and grpcurl.

The short answer: for the app, a LingoSmash server is not a second kind of llama-server. A llama-server
continues a prompt, and everything above that is the app's: the prompt, the paragraphs, the second language. A
LingoSmash server takes a text with its wishes and gives back the translation, made there with the same
`core/`. So three things are needed, and they are the plan's steps: the rule of the second language moves below
the window's engine, because the server follows it too and it must not be followed twice; the app gets a
client of the contract, which is gRPC and therefore a new dependency, grpc-java; and `--server` learns a second
kind of address.

## What the user sees

- **`--server` takes a LingoSmash server**, told by its address: `grpc://host:8070`, or `grpcs://host` for one
  behind a proxy that does TLS. The command line and the window alike:

  ```console
  other$ docker compose up        # server/README.md: a llama-server, and the LingoSmash server in front of it
  here$  ./lingosmash --server grpc://other:8070 --to sk "Good morning"
  here$  ./lingosmash-ui --server grpc://other:8070
  ```

  `LINGOSMASH_SERVER=grpc://other:8070` does the same for every start, and `LINGOSMASH_SERVER_KEY` carries the
  key (one of the server's `LINGOSMASH_AUTH_API_KEYS`), as it carries a llama-server's `--api-key` today.
- **A llama-server stays what it is.** `--server http://host:8080` works as today, with the same code and the
  same words.
- **The window looks and behaves as with a model here**: translating while typing, text already in the target
  going into the second language, the detected language, the form of address, swap, the popup of Ctrl+C+C.
  The status line says `Hy-MT3-7B-Q4_K_M.gguf  ·  LingoSmash server other:8070`, and the settings' *Models*
  page says that the model is the server's and offers none, as with a llama-server.
- **What a LingoSmash server does otherwise**, each told where it shows:
  - A text of more than 20,000 characters is refused, with the server's sentence
    (`TranslationGrpcService.MAX_TEXT_LENGTH`). Here and through a llama-server a text has no limit.
  - The server counts requests, 60 a minute for each caller (its key, else its address) unless it is set
    otherwise. A run of the command line is two (what the server runs, then the translation); the window makes
    one at every pause in typing. A text that goes into the second language and a detected language cost no
    further request.
  - `--profile` is refused (exit code 2): the server knows its model. `--ctx`, `--threads` and `--cpu` say
    nothing to a server, as with a llama-server today.
  - `--stats` has no prompt tokens: the server does not tell them.
  - The detected language arrives with the translation's note, a moment after the last word, not after the
    note.
- **The programs grow.** The command line's jar goes from 2.8 MB to about 8.5 MB, the window's from 38.7 MB to
  about 44.5 MB (sums of the jars' sizes, not built). `app/README.md`, "What it proves", says "one 2.6 MB jar"
  today: that sentence changes.
- **No place in the window's settings in these steps.** It came after them ("The window's settings").

Not in scope: anything in `proto/` or in the server's code. The contract has every field the app needs.

## How the app reaches a server today

- **The address.** `Options.server` and `UiOptions.server` (`--server URL`), else `$LINGOSMASH_SERVER` when no
  `--model` is given: `LlamaServer.urlOf`, which also refuses `--server` together with `--model`;
  `LlamaServer.parse` wants `http` or `https`. The key is `LlamaServer.keyOf`, `$LINGOSMASH_SERVER_KEY`, sent
  as a bearer token and never an option.
- **The command line** (`Main.kt`). For a translation, for `--info` (`printServerInfo` in `Info.kt`) and for
  `--list-languages` it opens a `LlamaServer` and takes its profile (`serverProfile`, or `--profile`). A
  translation then runs the same `translate(generator, profile, ...)` as with a model here: core's `Translator`
  over a `Generator`.
- **The window.** `serverOf` in `UiMain.kt` checks the address before there is a window. `TranslationEngine`
  gets it as `server` and `serverKey`, and its `connect` makes a `LlamaServer` the engine's `generator` where
  `load` makes a `LocalGenerator`. From there the two are one path, on the engine's one thread:
  `translateOnEngine` builds a `Translator`, `languageOf` a `LanguageQuestion`, and `Generator.abort` closes a
  server's answer when the text changes. `TranslationEngine.local` is false, and the settings offer no models.
- **Above the engine**, `TranslatorModel.perform` decides where a text goes that already is in the target
  (core's `SecondLanguage`), watches the first words for a copy (`translateNoticingCopies`, core's
  `SameLanguage`), starts again into the second language, and asks for the detected language afterwards.

So a llama-server is one of two `Generator`s under one `Translator`, and the window's `Engine` is that one
path with a rule on top. A LingoSmash server fits neither place: it is no `Generator`, and it follows the rule
itself (`second_language`, `detect_source_language`).

## The decision

### 1. The address tells which server it is

`--server` and `$LINGOSMASH_SERVER` keep being one address, and its scheme says what answers there:

| Address | What is there | The client |
|---|---|---|
| `http://host:8080`, `https://host` | llama.cpp's llama-server | core's `LlamaServer`, as today |
| `grpc://host:8070` | a LingoSmash server, over plain HTTP/2 | `LingoSmashServer` (section 3) |
| `grpcs://host` | a LingoSmash server behind a proxy that does TLS; the server does none (`server/README.md`) | the same, with the JDK's TLS and its certificates |

- A `grpc://` address without a port means 8070, the server's own (`quarkus.http.port`); `grpcs://` means 443.
  A path in it is a usage error: gRPC's methods have paths of their own, and a client cannot put one in front.
- `LingoSmashServer.isNamedBy(url)` reads the scheme. The four places that open a server ask it first:
  `translate`, `--info` and `listLanguages` in `Main.kt`, and `connect` in `TranslationEngine`; `serverOf` in
  `UiMain.kt` checks an address of either kind. `LlamaServer.urlOf` and `LlamaServer.keyOf` stay as they are:
  the variable, the exclusion with `--model` and the key are the same for both.
- Over `grpc://` the text and the key travel unencrypted, as over `http://` to a llama-server; the README says
  so in the same words.
- The requests go to that address and nowhere else. A call carries the text, the wishes of section 6, the key
  and gRPC's own headers (its user agent names grpc-java and its version): nothing of the computer or its user.

### 2. The client is grpc-java, with its OkHttp transport and protobuf's lite runtime

The contract is gRPC: protobuf messages over HTTP/2, the call's outcome in HTTP trailers. What was weighed,
with the sizes of the jars on Maven Central on 20 December 2026:

| A client made of | New in the app | Why, or why not |
|---|---|---|
| **grpc-java 1.81.0: `grpc-okhttp`, `grpc-protobuf-lite`, `grpc-stub`**, and `protobuf-javalite` 3.25.8 | 5.7 MB in 13 jars | **Proposed.** The reference client: deadlines, cancellation, statuses and reconnecting are its own, tested code. Pure Java. Its jar also holds a server (`OkHttpServerBuilder`), so the tests' fake speaks real gRPC without a test dependency |
| grpc-java with its shaded Netty (`grpc-netty-shaded`) | 15.9 MB | The transport alone is 10.7 MB: its jar holds native libraries for five platforms (BoringSSL for TLS, Linux's epoll), which it unpacks and loads at run time. One more thing loaded and run, for a client that makes one call at a time. In its favour: it carries Netty's native-image configuration |
| grpc-java with the full protobuf runtime (`grpc-protobuf`, `protobuf-java`) | 9.8 MB | 4 MB more, for descriptors and reflection that a client of three calls does not use |
| gRPC written by hand on OkHttp, messages by `protobuf-javalite` | 2.1 MB | A third of the size, and some 200 lines of protocol that are then ours: framing, trailers into statuses, deadlines, cancelling. Its fake needs OkHttp's MockWebServer, a test dependency, and would be a server of our own making. The next best, if 5.7 MB is too much |
| Wire's or Connect's Kotlin client, on OkHttp | about 2 MB, and coroutines | Both need kotlinx-coroutines, and the command line must not have them (`architecture-review`: nothing outside `ui/` imports coroutines). Connect's is at 0.10.0 |
| The Vert.x gRPC client, which Quarkus's own client is made of | Vert.x core (2.1 MB), Netty and the full protobuf runtime | An event loop and a framework's runtime in a desktop program. Quarkus's client itself needs Quarkus's build |
| The JDK's HTTP client, gRPC by hand | nothing | Not possible: `jdk.internal.net.http.Stream` logs an HTTP/2 response's trailing headers and drops them (read in the sources of JDK 25 and 27), and `grpc-status` is a trailer |
| The JDK's HTTP client, gRPC-Web by hand | nothing, or `protobuf-javalite` | gRPC-Web puts the trailers into the body. Vert.x's gRPC server answers it by default (`GrpcServerOptions.DEFAULT_ENABLED_PROTOCOLS` of vertx-grpc-server 5.2.3), but Quarkus 4.0.2 hands it only requests over HTTP/2 (`GrpcServerRecorder.isGrpc`), and the JDK's client reaches HTTP/2 without TLS only through the `Upgrade: h2c` handshake, which RFC 9113 deprecates. It would stand on a default of the server's framework and on a handshake on its way out. Read from the sources, not run |
| A JSON door in the server, beside gRPC | nothing: the JDK's client and org.json, as `LlamaServer` | The contract in two forms to keep in step, and the key's check and the rate limit a second time (`ApiKeyInterceptor` and `RateLimitInterceptor` are gRPC's). The owner chose gRPC and one contract |

What the proposal means for the build:

- **`app/pom.xml`** names `io.grpc:grpc-okhttp`, `grpc-protobuf-lite` and `grpc-stub` in one version
  (`grpc.version`, 1.81.0: what the server's Quarkus platform 4.0.2 brings, so that the repository reads one
  grpc-java; Maven Central's newest is 1.86.0), and `com.google.protobuf:protobuf-javalite` 3.25.8, the one
  grpc-protobuf-lite 1.81.0 names. With them come grpc-api, grpc-core, grpc-util, grpc-context, Guava
  (33.5.0-android) with failureaccess, Gson, Okio (okio-jvm 3.4.0) and perfmark-api: 5,743,349 bytes in thirteen
  jars that are needed at run time, of which Guava is 2.9 MB, grpc-java's seven 1.4 MB and protobuf 0.7 MB.
  Eight more jars are annotations and empty shells (95,029 bytes) that nothing loads, and okio-jvm names
  Kotlin's `kotlin-stdlib-jdk8` and `kotlin-stdlib-common` of 1.8.0, which the app's own kotlin-stdlib should
  stand in for: to be excluded, and tried. Despite its name, grpc-okhttp brings Okio and not OkHttp: its
  HTTP/2 is its own.
- **The classes of the contract are generated at build time** from `../proto`, as the server's are: the
  messages and the stub `TranslationServiceGrpc`, in the lite form, into `target/generated-sources`, never into
  git. Proposed plugin: `io.github.ascopes:protobuf-maven-plugin` (5.1.13, released in November 2026; the older
  `org.xolstice` plugin had its last release in 2018). It fetches two executables for the building platform from
  Maven Central and runs them, `com.google.protobuf:protoc` 3.25.8 and `io.grpc:protoc-gen-grpc-java` 1.81.0;
  both exist for linux-x86_64, windows-x86_64 and osx-aarch_64. The server's build does the same today through
  Quarkus. The app's build keeps needing only a JDK.
- **The command line's jar** must name each of the thirteen in the `cli` shade's `artifactSet`, and that
  execution needs a `ServicesResourceTransformer`, as the `ui` execution has: grpc-java finds its transport,
  its name resolver and its load balancers through `META-INF/services`, and grpc-core and grpc-util each bring
  a file `io.grpc.LoadBalancerProvider`. Missing, it compiles, passes the tests and fails only in the packaged
  jar, as org.json once did; so the plan tries the packaged jar (step 2).
- **The distributions' runtime should gain no module.** `jdeps` finds `java.logging`, `java.naming` and
  `jdk.unsupported` for grpc-java's jars and Guava (tried here with the jars of the local repository, an older
  Guava among them; not for protobuf-javalite and Okio). The window's jar already needs `jdk.unsupported` and
  `jdk.security.auth`, and that one requires `java.naming`, which brings `java.logging`.
- **The native executables** (`build-native.sh`, `build-native-ui.sh`; experimental and not released,
  `app/README.md`) are not tried. Expected to be needed: the fields of the generated messages, because
  protobuf's lite runtime finds a message's fields by name (`MessageSchema.reflectField`, read in the
  protobuf-java the server has), and whatever a recording with GraalVM's tracing agent shows for grpc-java,
  whose jars carry no native-image configuration. For the command line that goes into the jar's
  `reachability-metadata.json`, for the window into `native-ui/`. See question 4.
- **Licences.** grpc-java, Guava, Gson, Okio, perfmark-api and the annotations are under Apache-2.0, protobuf
  under BSD-3-Clause, animal-sniffer-annotations under MIT (read from their POMs). All may be part of a program
  under the AGPL, version 3 or later, and they travel as the Apache-2.0 libraries the jars already hold (Kotlin,
  Compose, picocli).
- **Not tried for this note:** no build with grpc-java was made and no server was started. The sizes are the
  jars' on Maven Central and their sums; how the client and Quarkus's server meet is first seen in step 2.

### 3. Where the code goes

| What | Where | Why there |
|---|---|---|
| The contract's classes (`eu.hlavki.lingosmash.api.v1`, the proto's `java_package`) | generated into `app/target`, in both jars | One contract, in `proto/`; generated code is not edited and not checked in |
| `LingoSmashServer`, the client | `app/src/main/kotlin/eu/hlavki/lingosmash/LingoSmashServer.kt`: the command line's package, which both programs use | `core/` must not gain grpc-java: "A dependency there is everybody's", the server included, which has Quarkus's own. And only the app is this client |
| The contract's types turned into core's (`Language`, `Formality`, `Profile`) and back | inside `LingoSmashServer`, nowhere else | The rule the server follows at its own edge (`TranslationGrpcService`), on the other side of the wire |
| A translation that follows `SecondLanguage` over one `Generator` | `core/`: `RoutedTranslator` (section 4) | How a model is asked; decided on 20 December (`server-sync.md`, "Decisions", point 3) |
| The engine's two ways to translate | `app/.../ui/` (section 5) | Coroutines and the engine's thread are the window's |

`LingoSmashServer` is to a LingoSmash server what `LlamaServer` is to a llama-server, and is used the same way:
made with an address and a key, it asks at once what the server runs (`GetServerInfo`, 30 seconds for the
answer, as `/props` has); its calls block, on whichever thread calls them; `abort()` ends the call under way
from another thread; `close()` gives the connection up.

```kotlin
/** A LingoSmash server: it holds the llama-servers and translates itself, with the code this program has. */
class LingoSmashServer(url: String, private val apiKey: String? = null) : AutoCloseable {
    val url: URI
    val version: String        // GetServerInfoResponse.version
    val modelName: String      // ... .model
    val profile: Profile       // ... .profile; one this program does not know is a Failure that says to update

    /** What TranslationDone said. [source]: what the model took the text for, when [translate] asked. */
    class Done(val complete: Boolean, val generatedTokens: Int, val language: Language, val source: Language?)

    /** Translates [text]. [onPiece] gets each piece as it arrives; an exception from it ends the call. */
    fun translate(
        text: String, source: Language?, target: Language,
        second: Language? = null, formality: Formality? = null, context: Boolean = true, maxTokens: Int? = null,
        detectSource: Boolean = false, onPiece: (String) -> Unit,
    ): Done

    fun abort()
    override fun close()

    companion object {
        /** Whether [url] names a LingoSmash server: grpc://host:8070, or grpcs://host. */
        fun isNamedBy(url: String): Boolean

        /** The address with its port; anything else than a host and a port in it is a usage error. */
        fun parse(url: String): URI
    }
}
```

- The languages and what the model can do come from `GetServerInfoResponse.profile`, through `Profile.byId`:
  the app has the tables (`Languages`), the names in eight languages and the rules for that profile already.
  `ListLanguages` is not called.
- A call that brings nothing is given up as a llama-server's answer is (`LlamaServer`, `IDLE_SECONDS`): ten
  minutes for the first message, 120 seconds between two.
- Nothing logs the text or the key; `-v` reports lengths and counts, as with a llama-server. What grpc-java
  writes by itself through `java.util.logging` is looked at in step 2: none of it may carry either.

### 4. The second language goes below the window's engine

`server-sync.md`, "Not here", says what this day asks for: "the rule of the second language has to sit below
`Engine` (the server applies it itself, and the window must not apply it again), and core gets the `translate`
for one `Generator`"; its decision 3 put that move here. As it would be built:

```kotlin
interface Engine {
    /**
     * Translates [text] into [target], or into [second] when the text already is in the target. [onText] gets
     * the translation so far, on the engine's thread; of a copy of the text it gets nothing.
     */
    suspend fun translate(
        text: String, source: Language?, target: Language, second: Language? = null, onText: (String) -> Unit,
    ): Translated

    suspend fun languageOf(text: String): Language? = null   // as today
}

class Translated(
    val text: String, val complete: Boolean, val generatedTokens: Int, val seconds: Double,
    /** The language the translation is in: the target, or the second language. */
    val language: Language,
    /**
     * What the text was in, where the translation told: the target, for one that went into the second language;
     * from a LingoSmash server also what its model named. Null: [Engine.languageOf] may know.
     */
    val textWasIn: Language? = null,
)
```

- **`core/`** gets `RoutedTranslator`: one text over one `Generator`, where `SecondLanguage` sends it. It
  translates into `route.first` with a `Translator`; when the route is watched, it holds the written words back
  until `SameLanguage.copies` tells, and on a copy ends that generation (an exception from the stream ends it,
  which is `Generator.generate`'s own rule) and translates once more into `route.afterCopy`. It answers with
  `Routed`: complete or cut, the tokens and the start of the pass it wrote, the language, and
  `route.textWasIn`. It has no thread and no coroutine. The server keeps its own way (`LlamaServerBackend.Pass`:
  paragraphs at the same time, pieces held back); the rule both follow stays `SecondLanguage`.
- **`TranslationEngine.translateOnEngine`** calls `RoutedTranslator` where it calls `Translator` today.
- **`TranslatorModel.perform`** becomes one call, `engine.translate(request, from, to, secondFor(to), show)`,
  and reads `result.language` for `redirected` and the note. `translateNoticingCopies` goes. The detected
  language is `result.textWasIn ?: languageOf(request)`, asked once the translation stands, as today.
- For the user nothing changes: the same prompts in the same order, nothing of a copy shown, the note timing
  the pass that is shown. It is no refactor all the same: `FakeEngine` and the tests of `TranslatorModelTest`
  that drive the rule through it change (the plan, step 1).

### 5. The engine's third side

`TranslationEngine` keeps its shape: one thread, a queue, `EngineState`. Its two sides of today, a model here
and a llama-server, are both a `Generator` under one path; the third is none. So `connect` asks
`LingoSmashServer.isNamedBy(server)`, and the engine gets two ways to translate, behind a private interface
(`architecture-review`: "An interface has two sides or a test's fake"):

| Side | Its model is | `translate` | `languageOf` |
|---|---|---|---|
| `OverGenerator` | here (`LocalGenerator`) or a llama-server's (`LlamaServer`) | core's `RoutedTranslator` | core's `LanguageQuestion` |
| `ByLingoSmashServer` | a LingoSmash server's | `LingoSmashServer.translate`, with `second` and `detectSource = (source == null)`; `Translated.language` and `Translated.textWasIn` are `TranslationDone.language` and `source_language` | nothing: the server asked already |

- The call blocks on the engine's thread, as a llama-server's does today; a new text cancels the coroutine,
  which calls the side's `abort`, and the server stops its llama-servers ("A caller that goes away closes all
  of them", `server/README.md`).
- `EngineState.Ready` gets the profile from `LingoSmashServer.profile`, the server's `model` as its name and
  `LingoSmash server other:8070` as its device. `TranslationEngine.local` is false; `check()` and the settings
  behave as with a llama-server.
- The form of address (`TranslationEngine.formality`) travels as `formality` with every request.
- `Translated.seconds` is the window's own clock from the request to the last piece, and the tokens are
  `generated_tokens`: the note times what the reader waited for.
- Two texts of the window say "llama-server" and become "server", in the eight languages: `Texts.serversModel`
  ("The server's model") and `Texts.serverRunsModel` ("The model runs on the server: this computer only sends it
  the text."). `Texts.elsewhere`, the advice of "Check this computer", keeps naming llama-server: it is the
  shortest way to a model on another computer.

### 6. What a request carries

| The app's | `TranslateRequest` | Sent by |
|---|---|---|
| The text; of the window's copied text (Ctrl+C+C, `--clipboard`, Paste) the joined lines | `text` | both |
| `--to`, the window's target; the system's language when none is given | `target_language`, as its code | both; resolved here (`Languages.resolve`, `defaultFor`) |
| `--from`, the window's source | `source_language`, or empty | both. A model that needs one and gets none is a usage error here, before any call |
| `--formal`, `--informal`; the settings | `formality` | both |
| The window's second language (`TranslatorModel.secondFor`) | `second_language` | the window |
| "Detect language" in the window | `detect_source_language` | the window, when no source is chosen |
| `--no-context` | `no_context` | the command line |
| `--max-tokens N` | `max_tokens` | the command line |
| (nothing) | `join_wrapped_lines` | never: the window joins the lines before it shows the text (`TranslatorWindows`, the screen's Paste), so the text that travels is joined already |

The command line (`Main.kt`) gets a second `translate`, beside the one over a `Generator`: it writes each piece
to standard output as UTF-8 when it arrives, then the line end, and warns when `TranslationDone.complete` is
false. `--info` prints the server's address, its version, its model and the prompt profile; `--list-languages`
the profile's table, as with a llama-server. `--stats` prints the generated tokens, the time of the first
piece and the whole time.

### 7. The server's answers as failures

The client turns a call that failed into a `Failure`, so that the command line prints one line and the window
shows it under the panes, in English, as it shows a llama-server's (`interface-languages.md`: errors from
below stay English). What the server wrote is its own sentence, at most 200 characters of it, and since pull
request #7 and commit 30c8e30 it holds neither the user's text nor an address behind the server.

| The call ended with | When | What the user reads | Exit code |
|---|---|---|---|
| no answer (gRPC's UNAVAILABLE with a cause) | nothing listens there; the connection broke | `cannot reach the LingoSmash server at grpc://other:8070: connection refused` | 1 |
| UNAVAILABLE, with the server's sentence | its llama-servers cannot translate now | `the LingoSmash server at grpc://other:8070: no llama-server behind this server can translate now` | 1 |
| INVALID_ARGUMENT | a paragraph too long for the model's context; a text of more than 20,000 characters | `the LingoSmash server at grpc://other:8070 refuses the request: paragraph 3 makes a prompt of 5012 tokens, too long for the model's context of 4096: shorten it` | 1 |
| UNAUTHENTICATED | no key, or a wrong one | `the LingoSmash server at grpc://other:8070 wants an API key: give it in $LINGOSMASH_SERVER_KEY`, or `... does not take the API key in $LINGOSMASH_SERVER_KEY` | 1 |
| RESOURCE_EXHAUSTED | the rate limit | `the LingoSmash server at grpc://other:8070: too many requests: try again in a minute` | 1 |
| DEADLINE_EXCEEDED, or the client's own giving up | no answer in time; nothing for 120 seconds | `the LingoSmash server at grpc://other:8070 did not answer in time`; `... sent nothing for 120 s; gave it up` | 1 |
| UNIMPLEMENTED | another gRPC server, or a LingoSmash server too old for the call | `the server at grpc://other:8070 is no LingoSmash server this version can talk to` | 1 |
| anything else | | `the LingoSmash server at grpc://other:8070 failed (INTERNAL): ...` | 1 |
| CANCELLED, by the app itself | a new text in the window; a reader of the command line that has gone | no failure | as today |

- INVALID_ARGUMENT is 1 and not 2: the command line was understood, the text does not fit. `app/README.md`,
  "Usage", gives 1 to "a paragraph too long" already.
- What the app can know before it calls stays a usage error (2), in the words it has: no text, an unknown
  language, a model that needs `--from`, `--formal` with `--informal`, `--profile` with a LingoSmash server.
- No new exit code and no new type of `Failure`: nothing in the app acts on the difference.

## What "the same features" means

Whoever translates, it is `core/` that does it. With a LingoSmash server the app sends its wishes and the
server's `core/` follows them; with a model here or a llama-server the app's `core/` does.

| | A model here, or a llama-server | A LingoSmash server |
|---|---|---|
| The prompt, the paragraphs, the context, the form of address, the kept formatting, the limits | `Translator`, in the app | `Translator`, in the server; the same sentence gets the same prompt |
| Text already in the target | `RoutedTranslator`, in the app | `second_language`: the server holds the first words back and starts again |
| The detected language | `LanguageQuestion`, after the translation | `detect_source_language`: with `TranslationDone` |
| Copied text's joined lines | the window, before it shows the text | the same; nothing for the server to join |
| A translation nobody waits for | `Generator.abort` | the call is cancelled, and the server stops its llama-servers |
| `--profile`, a model whose template tells none | followed | refused: the server has no such key (`server-sync.md`, "Refused") |
| A text of any length | yes; a paragraph must fit the context | 20,000 characters a request |
| How many may ask | whoever reaches it | the server's keys and its rate limit |
| A paragraph too long | refused before anything is written | refused when its turn comes: the paragraphs before it are there already (`server-sync.md`, decision 2) |
| `--stats` | prompt tokens, first token, tokens a second | generated tokens, first piece, the whole time |
| Paragraphs at the same time | no | yes, on the server's slots |

## Refused

- **Asking the address which server it is** (`GET /props` first, gRPC when that is a 404), so that
  `http://host:8070` would do for both. Every start would speak two protocols to one address, a failure would
  have to be told in two voices ("neither a llama-server nor a LingoSmash server"), and a fake cannot stand in
  for it: grpc-java's server answers no HTTP/1.1, so the tests would prove something else than Quarkus does. The
  scheme costs the user one thing to know, and says it in the address.
- **A second option** (`--lingosmash-server URL`) with a variable of its own. Two options that exclude each
  other and `--model`, two variables, and later two fields in the settings, for what one address says.
- **The client in `core/`**, or in a module of its own (`client/`). Core stays on Kotlin's standard library and
  org.json; a module with one user is a module too many. When someone wants the client outside the app, it can
  move then.
- **The generated classes checked in**, as jextract's bindings are. Those are checked in because jextract is a
  63 MB download that needs the libc headers; protoc comes with the build, and the server generates at build
  time too. One contract, one place.
- **Leaving the rule in `TranslatorModel` and skipping it for a LingoSmash server** (a flag on `Engine`). Two
  paths through `perform`, and the decision of 20 December says otherwise.
- **`RoutedTranslator` used by the server as well.** The server translates a text's paragraphs at the same
  time, each over a `Generator` of its own (`server-sync.md`, "Refused"); one generator does not fit it.
- **The server's own lists in place of the app's tables** (`ListLanguages`, and `needs_source_language`,
  `takes_formality`, `detects_source_language` in place of `Profile`). Right for a client that does not know the
  models. The app does: its language names in eight languages and its window's rules hang on `Profile`, and a
  model the app does not know needs a new app anyway (`KnownModel`). A server with such a model gets a sentence
  that says to update.
- **Splitting a text over 20,000 characters into several requests.** The limit is how the server protects
  itself; a client that goes around it also loses the context between the pieces.
- **Trying again by itself** after RESOURCE_EXHAUSTED or UNAVAILABLE. The window tries again at the next key;
  a script decides for itself. See "Not here".
- **An exit code of its own for "try again later".** `app/README.md` documents four; a fifth is a new
  behaviour nobody asked for.
- **A field for the prompt tokens** in `TranslationDone`, for `--stats`. Refused in `server-sync.md` until a
  client needs it; `--stats` is for looking, and says what it has.
- **HTTP/2's keepalive pings** in place of the 120 seconds. They tell a dead connection sooner, and a proxy in
  between may count them as a flood; the rule the llama-server's client has is known and tested.
- **A user agent of the app's own** (`lingosmash/0.3.0`). Useful in a server's log, and one more thing that
  leaves the computer; gRPC's own stays.

## Names

| What | Name |
|---|---|
| The address | `grpc://host:8070`, `grpcs://host`; in `--server` and `$LINGOSMASH_SERVER`. The key: `$LINGOSMASH_SERVER_KEY` |
| The option's help | "translate with the model of a server, not here: a llama-server (llama.cpp's) at http://host:8080, or a LingoSmash server at grpc://host:8070" |
| The client | `LingoSmashServer` in `app/src/main/kotlin/eu/hlavki/lingosmash/LingoSmashServer.kt`: `translate`, `abort`, `close`, `Done`, `isNamedBy`, `parse` |
| The generated classes | package `eu.hlavki.lingosmash.api.v1`; the stub `TranslationServiceGrpc` |
| The POM's properties | `grpc.version` (1.86.0), `protobuf.version` (3.25.9): built, the newest grpc-java and the protobuf it is built with; the note was first written with 1.81.0 and 3.25.8 |
| In core | `RoutedTranslator` and its `Routed`, in `core/src/main/kotlin/eu/hlavki/lingosmash/RoutedTranslator.kt`; its test `RoutedTranslatorTest` |
| The engine | `Engine.translate(text, source, target, second, onText)`; `Translated.language`, `Translated.textWasIn` |
| The engine's sides | `TranslationSide` in `app/.../ui/TranslationSide.kt`, with `OverGenerator` and `ByLingoSmashServer` |
| The status line | `LingoSmash server other:8070`, where a llama-server has `llama-server other:8080` |
| The window's texts | `Texts.serversModel`: "The server's model"; `Texts.serverRunsModel`: "The model runs on the server: this computer only sends it the text." |
| The tests | `FakeLingoSmashServer`, `LingoSmashServerTest`, `LingoSmashServerCliTest` in `app/src/test/kotlin/eu/hlavki/lingosmash/`; `LingoSmashEngineTest` in its `ui/` |
| `app/README.md` | a section "A LingoSmash server", after "A llama-server" |
| Commit subjects | `window: the second language below the engine`, `app: --server takes a LingoSmash server`, `window: translates through a LingoSmash server`, `site: the apps use the LingoSmash server` |

## Plan

Four steps, a pull request each, in this order. The first brings no dependency and waits only for the owner's
word on this note. A GitHub issue, titled like a commit subject, links the note by its path once the owner has
answered (`develop`, phase 2).

**1. The second language below the engine** (section 4). Touches `core/` and `app/`; a change of `core/` runs
the server's workflow as well.

- Tests, new in core: `RoutedTranslatorTest`, with a generator of its own that gives back text already in a
  language: a text already in the target is translated once more, into the second language, and nothing of the
  copy is written; a short text decides when it ends; a source that is the target goes at once; with a source
  given to a model that detects it a copy is the model's answer, and a model that needs its source is watched
  all the same; without a second language the bytes are `Translator`'s.
- Tests that change, and why: `FakeEngine` takes `second` and answers as an engine does, by `SecondLanguage`.
  In `TranslatorModelTest`, the tests that count the engine's calls for a copy (two requests, the first
  stopped) count one, and keep what the window shows: `redirected`, the note "Already Slovak, so English",
  `detected` without a question, swap. The rule itself is proved where it lives now. `TranslationPopupTest`'s
  engine passes `second` on. The calls of `TranslationEngineTest`, `ServerEngineTest` and `SmokeTest.kt` stay
  as they are (`second` has a default). One new test in `ServerEngineTest`: a source that is the target comes
  back in the second language, and `Translated` says so.
- Verified with `./mvnw verify`, the counts compared with the run before, and the window by hand as the
  `verify` skill says: a Slovak text with Slovak as the target goes into English, with the note, as before.
- Documents: `core/README.md` (the file and the count), `app/README.md` ("How translations are made", the
  sources' paragraph under "Desktop window", "Tests"), the KDoc of `Engine`, `TranslatorModel` and
  `SecondLanguage`.
- Reviews: `architecture-review`, `kotlin-code-review`, `concurrency-review` (the engine, `TranslatorModel`),
  `test-quality`, `clean-code`.

**2. The client and the command line** (sections 1, 2, 3, 6, 7). The new dependency: the owner's word first.
Touches `app/` and `.github/workflows/app.yml`. A commit for the build, one for the client, one for the
command line, one for the workflow.

- Tests, against `FakeLingoSmashServer`: a gRPC server on `127.0.0.1` and a free port, made with grpc-okhttp's
  own `OkHttpServerBuilder` and the generated service, which answers in the server's words (read from
  `ApiKeyInterceptor`, `RateLimitInterceptor` and `TranslationGrpcService`) and keeps what it was asked, each
  request's fields and its `authorization`.
  - `LingoSmashServerTest`: it asks what the server runs and translates in pieces; every wish reaches its
    field; the key travels as a bearer token and is in no message; a server that is not there is a failure,
    not an exception; no key, a wrong key, too many requests and a refused text each read as section 7 says;
    an answer that stops coming is given up; `abort` ends the call, and the server sees it go; a profile the
    app does not know is refused with the way out; an address names a LingoSmash server by its scheme, with
    its ports, and a path is a usage error.
  - `LingoSmashServerCliTest`, as `ServerCliTest` is for a llama-server: standard output carries only the
    translation and its line end; `--from`, `--formal`, `--no-context` and `--max-tokens` travel as fields;
    `--profile` is exit code 2; a text the server refuses is exit code 1 with the server's sentence; a cut
    translation gets its warning; `--info` and `--list-languages`.
  - `NativeImageMetadataTest`: every generated message is in the metadata, if the lite runtime needs it there.
- The packaged jar, in `app.yml`: `proto/**` joins both `paths` lists, the app compiles the contract now. In
  `linux-smoke`, after the step "llama-server", the server is built from the same commit by a job of its own
  and started in front of that llama-server; the distribution's `lingosmash --server grpc://127.0.0.1:8070`
  must give one sentence word for word as through the llama-server directly, and `--info` must name the model.
  That run is what proves the shaded jar.
- The native executable: `./build-native.sh`, and `target/lingosmash --server grpc://...` against a server
  started for it; what it needed goes into `reachability-metadata.json`. Not run on GitHub unless the owner
  asks for the native builds.
- Documents: `app/README.md` (the options table, the new section, "What it proves", "Measured" with the jars
  measured again, "How it works" for the build, "Tests", "Not done"), `Options.kt`'s and `UiOptions.kt`'s help,
  the root `README.md` ("How it works", the picture of the repository: `proto` now leads to `app` too),
  `server/README.md` ("Not done yet"; what a window costs of the rate limit, see "Seen on the way"), the
  READMEs that `make-dist.sh`, `make-dist-macos.sh` and `make-dist-windows.sh` write ("a llama-server with
  --server"), `CLAUDE.md` ("Layout", and the sentence on what leaves the computer), and the skills:
  `architecture-review` (the parts' picture, the contract's edge in the app, the `artifactSet`),
  `security-audit` (the second client and its key), `kotlin-code-review` (the `artifactSet`), `test-quality`
  (the second fake), `verify` (how to start a LingoSmash server for a try).
- Reviews: `security-audit` (a dependency, executables the build fetches, what leaves the computer, the key),
  `architecture-review`, `kotlin-code-review`, `test-quality`, `clean-code`.

**3. The window** (section 5). Touches `app/`.

- Tests: `LingoSmashEngineTest`, as `ServerEngineTest`: it connects and is ready with the server's model, and
  the device says which server; a new text cancels the translation under way, and the server sees the call go;
  the second language and the detected language are the server's, one call and nothing asked twice; the form of
  address travels; a server that is not there is a state with a message. `WindowMenuTest` and `ScreenshotTest`:
  the *Models* page with a LingoSmash server. `TextsTest` holds the two reworded texts in every language.
- `app.yml`, `linux-smoke`: the window's `--smoke-test` once more, with `--server grpc://127.0.0.1:8070`.
- The native window: `TRACE_MODEL=... ./build-native-ui.sh` records `native-ui/reachability-metadata.json`
  again, and one more recorded run goes through a server.
- Documents: `app/README.md` ("Desktop window": Settings, the sources' paragraph; "Tests"; "Not done" for what
  the native window could not), the KDoc of `TranslationEngine`.
- Reviews: `concurrency-review` (the engine's thread, `abort` from the window's), `kotlin-code-review`,
  `architecture-review`, `test-quality`, `clean-code` (the texts, `branding/README.md`'s voice).

**4. The website** (`site/`). The server page says "the app does not use the translation API of step 3 yet"
(`server.callout` in `site/src/i18n/en.ts`) and offers the API "for your own programs" (`server.api`): both
change, `en.ts` first and the seven languages after it. It is merged when a release carries steps 2 and 3,
which is the owner's: the website describes what can be downloaded.

No step tags or releases anything.

## The window's settings

What question 5 asked for. The *Models* page begins with *Translate with*: this computer, or a server. This
computer shows the models as before; a server shows its address, its key and Connect.

- **One form for both kinds of server**, since the address tells them apart (section 1).
- **The server is asked before anything is given up** (`TranslationEngine.useServer`): a mistyped address leaves
  the loaded model as it is. Choosing "A server" alone therefore changes nothing; choosing "This computer" counts
  at once, as every other setting.
- **The key is kept with the other settings, in clear text**, as proposed. Measured on Linux: Java writes the file
  with mode 0644, not 0600 as question 5 says; what keeps others out is its folder, `~/.java/.userPrefs`, 0700.
- **`--server`, `--model` and their variables decide for their start**, over what is remembered.

Refused: a third page for the server (the two choices exclude each other, so they belong to one question), and
guessing `http://` or `grpc://` from a bare `host:port` (it could try the wrong protocol).

## Not here

- **Trying again by itself.** The server's bucket refills by one request a second at the default; a window
  whose last request was refused shows the server's sentence until the next key. If teams meet that, the
  window can wait two seconds and ask once more while the text is still the one shown.
- **`--second LANG` and a detected source on the command line.** Still the owner's to want (`server-sync.md`,
  decision 5). With `RoutedTranslator` in core it is a few lines for a model here and a llama-server, and two
  fields for a LingoSmash server.
- **A smaller jar by the shade plugin's `minimizeJar`.** Guava is half of the 5.7 MB and mostly unused;
  grpc-java finds its parts by name, so every one of them would need a filter, and a mistake shows only in the
  packaged jar. A measurement of its own, after step 2.
- **The app's workflow on a change of `server/` alone.** The contract is what the two share, and `proto/`
  starts both workflows; the server's own tests hold its side.
- **Finding a server in the network by itself**, accounts in place of keys, TLS in the server.

## Seen on the way

- `app/README.md` says the command line's jar has 2,483,508 bytes ("Measured") and 2.6 MB ("What it proves"),
  and the window's 37 MB. Built at 30c8e30 they have 2,758,356 and 38,739,162.
- The rate limit counts a caller by its key (`RateLimitInterceptor`): computers that share a key share its 60
  requests a minute. A team of typing windows wants a key each, or a higher limit; `server/README.md` does not
  say so yet.
- The server's gRPC door also answers gRPC-Web, over HTTP/2: Vert.x's default, which Quarkus does not narrow
  (section 2's table; read, not run). The key's check and the rate limit are on the service and hold there too.
  Nothing wrong, and nowhere said.
- `LlamaServer`'s sentence for a 404 ("the server at ... has no /props: is it a llama-server of llama.cpp?") is
  what someone reads who gives a LingoSmash server's address with `http://`. A hint at `grpc://` would help
  them, and would read oddly in the server's log, which gets the same sentence. Left as it is.

## Decisions

The owner answered on 20 December 2026:

1. grpc-java with its OkHttp transport and protobuf's lite runtime, as proposed (question 1).
2. `--server grpc://host:8070` and `grpcs://host` (question 2).
3. The command line as well as the window, the command line first; a step is merged even if the native
   executables cannot carry grpc-java, and "Not done" says so (questions 3 and 4).
4. The four steps in the plan's order, built now, each merged when its checks are green; the website's waits
   for the release that carries steps 2 and 3 (questions 6 and 7, with `RoutedTranslator` in `core/`).
5. The window's settings for an address and a key: asked for on 21 December 2026 (question 5). Not yet answered:
   the two sentences for
   `server/README.md` (question 8); the jar sizes are measured again in step 2, as the plan has it.

## Questions for the owner, as they were asked

1. **The dependency.** grpc-java (`grpc-okhttp`, `grpc-protobuf-lite`, `grpc-stub` 1.81.0) with
   `protobuf-javalite`, 5.7 MB of jars under Apache-2.0 and BSD-3-Clause, and a Maven plugin that fetches protoc
   and grpc-java's generator from Maven Central at build time? The command line's jar goes from 2.8 to about
   8.5 MB, and "one 2.6 MB jar" leaves the README. Proposed: yes. It is the client that is known to be right,
   and its jar gives the tests a real server. If the size decides otherwise: gRPC by hand on OkHttp, 2.1 MB and
   200 lines of protocol to keep.
2. **The address.** `--server grpc://host:8070` and `grpcs://host`, in the option and the variables there are?
   Proposed: yes. The other ways are the program asking the address which server it is, or a second option
   ("Refused").
3. **The command line as well as the window?** Proposed: yes, and first. A distribution's command line runs
   from the window's jar anyway, and the command line is where the client is tested without a display.
4. **The native executables.** If they cannot carry grpc-java within steps 2 and 3, may the steps be merged
   all the same, with "Not done" saying so and the native program answering `--server grpc://...` with a
   sentence? Proposed: yes. They are experimental and not released; the jpackage distributions are what people
   download.
5. **The window's settings.** A place there for a server's address and its key, as a step after these four?
   Proposed: yes, with a section added to this note first. The key would be kept with the other settings
   (Java's preferences: on Linux a file only the user can read, mode 0600; on Windows the user's registry; on
   macOS the user's preferences), in clear text, and the README would say so; the systems' keyrings are three
   pieces of platform code, for later. Until then a server is named with `--server` or `$LINGOSMASH_SERVER`,
   as a llama-server is.
6. **`RoutedTranslator` in `core/`**, though the server will not call it? Proposed: yes, as decided on 20
   December. It is how a model is asked, core's tests prove it without llama.cpp, and `--second` would be its
   next caller. The other place is the command line's package in `app/`.
7. **Pull requests.** Four, in the plan's order, the website's merged with the release that carries the rest?
   Proposed: yes. Step 1 needs only the answer to question 6, step 2 the answers to questions 1 to 4.
8. **Seen on the way.** Proposed: the README's jar sizes are measured again in step 2, which changes them
   anyway; the sentence about keys that share a limit goes into `server/README.md` in step 2; gRPC-Web is left
   as it is and named in `server/README.md` at the same time; the 404's sentence stays.
