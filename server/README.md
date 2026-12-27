# LingoSmash: the server

A skeleton of the LingoSmash server: translations for LingoSmash clients over gRPC, with the model of a
[llama-server](https://github.com/ggml-org/llama.cpp/tree/master/tools/server) behind it. One strong
computer in a network holds the model; the clients send it their text, and nothing leaves the network.

```mermaid
flowchart TB
    linux("🖥️ <b>Linux client</b>")
    windows("🖥️ <b>Windows client</b>")
    macos("🖥️ <b>macOS client</b>")
    server("<b>LingoSmash server</b><br/><small>Kotlin · gRPC · API keys · rate limit · metrics</small>")
    llama("<b>llama-server</b><br/><small>llama.cpp · one model for everyone</small>")
    gpu("⚙️ <b>GPU</b><br/><small>or CPU · the model, loaded once</small>")
    linux & windows & macos -->|gRPC| server
    server -->|"HTTP: /tokenize, /completion"| llama --> gpu

    classDef box fill:#FFFFFF,stroke:#D0D7DE,stroke-width:1px,color:#1F2328
    classDef hw fill:#F3F4F6,stroke:#D0D7DE,stroke-width:1px,color:#1F2328
    class linux,windows,macos,server,llama box
    class gpu hw
    linkStyle default stroke:#8C959F,stroke-width:1.5px
```

Kotlin on [Quarkus](https://quarkus.io) 4.0.2 (JDK 25), translating with the app's code in
[`../core`](../core/README.md), gRPC with the code generated from
[`../proto/lingosmash/v1/translator.proto`](../proto/lingosmash/v1/translator.proto), the contract the
clients share.

## Run it

```bash
llama-server -m Hy-MT3-7B-Q4_K_M.gguf --host 127.0.0.1 --port 8080   # llama.cpp's server with a model
./mvnw -pl server -am package             # in the repository root: target/quarkus-app, with the tests
java -jar server/target/quarkus-app/quarkus-run.jar                # the server on port 8070
```

Live reload: `./mvnw -pl core install` once (and after a change of `core/`), then
`./mvnw -f server/pom.xml quarkus:dev` (through the reactor, Quarkus would start `core/` as well). On
port 8070, one port for everything:

- **gRPC**: `lingosmash.v1.TranslationService` with `Translate` (the translation streamed in pieces as
  the model writes it, then a summary), `TranslateDocument` (a document's texts, each with its formatting), `ListLanguages` and `GetServerInfo`; and gRPC's health service.
- **`/q/health/ready`**: ready when the llama-server answers and has its model loaded.
- **`/q/metrics`**: Prometheus: `lingosmash_translations_total{outcome}`, `lingosmash_generated_tokens_total`,
  `lingosmash_queue_length` (paragraphs that wait), `lingosmash_queue_expected_wait_seconds`
  and gRPC's own `grpc_server_*`.

With [grpcurl](https://github.com/fullstorydev/grpcurl):

```console
$ grpcurl -plaintext -import-path ../proto -proto lingosmash/v1/translator.proto \
    -d '{"text":"Dobrý deň, ako sa máte?","target_language":"de"}' \
    localhost:8070 lingosmash.v1.TranslationService/Translate
{ "text": "G" }
{ "text": "uten" }
...
{ "done": { "complete": true, "generatedTokens": 12, "seconds": 0.61 } }
```

## Container image

Every server release (`.github/workflows/server-release.yml`) publishes `ghcr.io/hlavki/lingosmash-server`, for
linux/amd64 and linux/arm64: the version (`:0.1.0`), and `:latest` unless it is a pre-release. It is the
packaged server on a Java 25 JRE (`src/main/docker/Dockerfile.jvm`), run as a user of its own, on port 8070
(gRPC, health, metrics). It needs a llama-server beside it; llama.cpp publishes one
(`ghcr.io/ggml-org/llama.cpp:server`, or `:server-vulkan` and others for GPUs):

```yaml
# compose.yaml: docker compose up
services:
  llama-server:
    image: ghcr.io/ggml-org/llama.cpp:server
    command: -m /models/Hy-MT3-7B-Q4_K_M.gguf --host 0.0.0.0 --port 8080 -c 8192 -np 4
    volumes: ["./models:/models:ro"]
  lingosmash:
    image: ghcr.io/hlavki/lingosmash-server:latest
    ports: ["8070:8070"]
    environment:
      LINGOSMASH_LLAMA_SERVER_URL: http://llama-server:8080
      LINGOSMASH_AUTH_API_KEYS: change-me
    depends_on: [llama-server]
```

The model files are those of the app (its `--models` lists them, `~/.local/share/lingosmash/models` on Linux).

A release: Actions > release server > Run workflow with the version (`1.3.0-rc.1` makes a pre-release), or
`git tag server/v1.2.0 && git push origin server/v1.2.0`. It runs all of `server.yml` with that version,
including a translation through the jar and through the image against a real llama-server, then pushes the
image and makes the tag and a GitHub release that is never the repository's "latest" (that is the app's,
which the app's update check and the website read). The package takes the repository's visibility: public,
pulled without logging in.

## Configuration

`src/main/resources/application.properties`; every key also as an environment variable.

| Key | Environment | Default |
|---|---|---|
| `lingosmash.llama-server.url` | `LINGOSMASH_LLAMA_SERVER_URL` | `http://localhost:8080`; several, comma-separated (see "Scaling") |
| `lingosmash.llama-server.parallel-paragraphs` | `LINGOSMASH_LLAMA_SERVER_PARALLEL_PARAGRAPHS` | 0: half the slots of the llama-servers that are up, at least 1 |
| `lingosmash.llama-server.api-key` | `LINGOSMASH_LLAMA_SERVER_API_KEY` | none (the llama-server's `--api-key`) |
| `lingosmash.auth.api-keys` | `LINGOSMASH_AUTH_API_KEYS` | none: no check |
| `lingosmash.rate-limit.per-minute` | `LINGOSMASH_RATE_LIMIT_PER_MINUTE` | 60; 0 turns it off |
| `lingosmash.queue.max-wait-seconds` | `LINGOSMASH_QUEUE_MAX_WAIT_SECONDS` | 30; 0: every request waits, however long (see "The line") |
| `lingosmash.licence` | `LINGOSMASH_LICENCE` | none (see below) |
| `quarkus.http.port` | `QUARKUS_HTTP_PORT` | 8070 |

- **Authentication** (`ApiKeyInterceptor`): with keys set, every call needs `authorization: Bearer <key>`
  with one of them, else UNAUTHENTICATED. Keys are compared as SHA-256 digests in constant time. gRPC's
  health service needs none.
- **Rate limit** (`RateLimit.kt`): a token bucket per caller (its key, else its address) in the server's
  memory, RESOURCE_EXHAUSTED beyond it, with the seconds until the next one in the trailer
  `lingosmash-retry-after`. A burst of the limit passes, then one request per share of the
  minute.
- **A licence** (`lingosmash.licence`) is what an organisation needs that sets for its computers how LingoSmash translates
  there ([LingoSmash Enterprise](../ee/README.md)). It is one line of text, installed and renewed in this one place. The
  server gives it to every client that asks what it is (`GetServerInfo`, the field `licence`) and does not check it: the
  client does. Anybody may read it, and it is worth something only with its signature. A new one counts after a restart
  of the server; computers see it at their next start.
- **TLS** is not done here: put the server behind a proxy that does it, or keep it in one's own network.

## How it translates

With the app's own code, [`../core`](../core/README.md): its `LlamaServer` client and `Translator`, as
`lingosmash --server` does. The text is split into paragraphs, each prompt is sent as tokens with the text
tokenized without special tokens (a text cannot pose as the model's own markers), the answer comes from a
greedy completion, streamed, and the blank lines between paragraphs are kept; a fenced code block is copied
as it is, and a quoted paragraph keeps its markers. The model is told from the
llama-server's chat template (`/props`); its languages are core's tables. Every call connects anew, so a
llama-server restarted with another model is noticed. Run against a real llama-server with Hy-MT3 1.8B, the
server gave the same German as `lingosmash --server`.

A paragraph too long for the model's context (a slot's: the llama-server's `-c` divided by its `-np`) ends the
call with INVALID_ARGUMENT, which names the paragraph by its number and gives the two token counts, none of its
words: it is the request's fault, and a second try would not mend it. The paragraphs before it have reached the
client by then; each is checked when its turn comes, so that no caller waits for the whole text to be tokenized
before its first words. What the llama-servers could not do (none reachable, an error of their own, a model
that is no translation model) is UNAVAILABLE, in the server's own words: which llama-server it was, its address
and what it answered are in the server's log, as a warning, and not in what a client reads.

A request can say more than the text and its target, each as the app has it (see "How translations are made"
in [`../app`](../app/README.md)):

- **`source_language`**: the language of the text. TranslateGemma needs it; Hy-MT3 detects it and is told one
  that is given, so that a word spelled alike in two languages ("Gift") is read in the right one.
- **`formality`**: formal or informal address, for a model that takes it (`GetServerInfo` says so: Hy-MT3);
  another model translates as without it.
- **`second_language`**: where a text goes that already is in the target. The models give such text back word
  for word, so the server holds back the first words of a translation until they tell (core's
  `SameLanguage`), and on a copy stops and translates into the second language instead; nothing of the copy
  reaches the client, and `TranslationDone.language` names the language the translation is in. A source that
  is the target goes there at once. With a source given to Hy-MT3 that is not the target, a copy is the
  model's answer. These rules are core's `SecondLanguage`, which the app's window follows as well.
- **`detect_source_language`**: `TranslationDone.source_language` then names the language the model took the
  text for. A translation does not tell, so the model is asked once more after it (core's
  `LanguageQuestion`), which a client pays for only when it asks; `GetServerInfo` says whether the model can
  tell (Hy-MT3 7B).
- **`no_context`**: every paragraph on its own. Without it a model that takes background (Hy-MT3) reads a
  paragraph with the text before it, as the app does unless `--no-context`.
- **`max_tokens`**: the most tokens of one paragraph's translation, as `--max-tokens`. 0 is the app's default
  (8 times the paragraph's tokens, at least 128), negative is INVALID_ARGUMENT, and it is never more than the
  context has left; `TranslationDone.complete` tells a translation that was cut.
- **`join_wrapped_lines`**: the lines of prose that a PDF, a terminal or an e-mail wrapped are joined, and a word
  hyphenated at a line end is put together (core's `WrappedLines`, what the window does with copied text),
  before anything else reads the text: its length, its paragraphs, the watch for a copy, the language question.

### A document

`TranslateDocument` takes the texts of a document (paragraphs, headings, table cells), up to 20,000 characters at once,
and answers each when it is whole, in their order. The client reads and writes the file; the server never sees it.

- **Formatting** travels as pieces with the client's own numbers: words with a format, or a thing between the words
  such as a picture. The server does not know what a number means. For the model they are tags, as in the app
  (core's `Translator.translateFormatted`); `formatting_kept` is false when the model lost them.
- **A text too long** for the model's context is answered with `too_long`, and the others are translated: one long
  paragraph must not cost a document.
- **`texts_before`** are the last texts of the request before, so that a document in several requests reads the same as in one.
- **`Waiting`** comes every five seconds, also while the texts are translated: the first one can take that long.
- **An answered text is the client's.** A client whose stream broke off sends the texts that have no answer yet.

Its texts take turns with the paragraphs of other requests, on half the slots at most ("The line").

## Scaling

The server schedules no inference of its own: llama-server does, with llama.cpp's continuous batching. Its
`-np N` slots share one context (`-c` is divided among them) and one model; every step computes the next
token of every slot under way in one batch. What is beyond the slots waits in this server ("The line"). On this
computer (Hy-MT3 7B Q4_K_M, Intel Arc B390 iGPU, Vulkan, 96 tokens per request):

| llama-server | Requests at once | Tokens/s in all | Tokens/s per request |
|---|---|---|---|
| `-np 1` | 4 (one after another) | 16.2 | 16.7 |
| `-np 4` | 1 | 15.6 | 16.0 |
| `-np 4` | 4 (in one batch) | 43.3 | 11.7 |

Four slots made 2.7 times the tokens of one; each request lost a third of its speed. A context pool (a
context per request on one model) would have neither: each context its own KV cache and buffers, and the GPU
computes them one after another.

On top of that the server:

- **translates a text's paragraphs at the same time** (`LlamaServerBackend`): each over a connection of its
  own, up to `parallel-paragraphs` of them, by default half the slots, so that one long text leaves room for
  other callers. Each paragraph gets the source of the ones before as its context, not their translation, so
  none waits for another. The caller gets them in order: the first as it is written, the next ones when their
  turn comes. A caller that goes away closes all of them, and the llama-servers stop.
- **spreads the work over several llama-servers** (`Backends`): `lingosmash.llama-server.url` takes a list.
  A request, or a paragraph, goes to the least busy one, its requests under way per slot (each tells its
  slots in `/props`); one that cannot be reached is left out for 10 s, one that runs another model is skipped.
  They must run the same model.

So: more slots on one llama-server (`-np`, with `-c` grown to match: each slot needs the context of a
paragraph and its answer, 2048 tokens are plenty) until its GPU is busy, then more llama-servers. Through this
server, with texts of 34 words on average and clients that ask again at once, the integrated GPU above was busy
at about eight slots:

| `-np` | Clients at once | Tokens/s in all | Tokens/s per request (median) | First word, median and 95 % |
|---|---|---|---|---|
| 4 | 1 | 15.6 | 16.2 | 0.4 s, 0.5 s |
| 4 | 4 | 44.1 | 11.9 | 0.6 s, 1.0 s |
| 8 | 8 | 57.7 | 7.7 | 0.7 s, 2.6 s |
| 8 | 32 | 57.9 | 7.7 | 21.7 s, 45.8 s |
| 16 | 16 | 58.3 | 4.0 | 1.2 s, 6.0 s |

More clients than slots add waiting and no speed. Under load, 1 to 5 of 32 translations were not word for word
the ones made alone, mostly by one synonym: llama.cpp does not promise the same numbers for another batch.
`scripts/load-test.sh` measures this on any computer; all of its runs are in
[`../docs/research/model-servers-at-scale.md`](../docs/research/model-servers-at-scale.md), "Measured on 21
December 2026". Whether vLLM or SGLang would serve many more requests at once on one GPU is read, and its
measurement planned, in the same note; neither is measured yet.

## The line

As many paragraphs are at the llama-servers as they have slots; the others wait here (`WaitingLine`), and the
requests take turns, a paragraph each, so that a long text does not hold up a sentence. While a text waits, its
client gets `Waiting` every five seconds. A request that would wait longer than `lingosmash.queue.max-wait-seconds`
for its first turn is refused at once with UNAVAILABLE and the trailer `lingosmash-retry-after`, the seconds after
which to come back; the app does so by itself. How long a wait will be is told from how long the last paragraphs
took. The line is in memory only: no text is stored.

A paragraph whose llama-server fails before its first word was read is translated once more. A server that is
stopped finishes what it has, for up to a minute (`quarkus.shutdown.timeout`). Tried on 21 December 2026 with
Hy-MT3 1.8B on two slots and the app's command line: twelve clients at once with a limit of 3 s all got their whole
translation, and so did six while the server was stopped and started again. Of six while the llama-server was
killed and started again, four did; the two whose first words were printed already ended with an error. Why it is
made so: [`../docs/design/server-queue.md`](../docs/design/server-queue.md).

## Tests

`./mvnw -pl server -am verify` (in the repository root): core's tests, then the service over gRPC against a
fake llama-server (`FakeLlamaServer`, whose answer shows which part of the prompt came as special tokens),
paragraphs, the API keys and the rate limit switched on, the rate limiter's arithmetic; `ScalingTest` runs
fake llama-servers with several slots and words that take their time: paragraphs at the same time up to the
limit and in order, half the slots by default, two llama-servers sharing the work and one that is down left
out, a caller that goes away closing every answer, more requests than slots all translated, a paragraph once more
after a llama-server's failure; `WaitingLineTest` has the turns and the limit, `BusyServiceTest` a burst over gRPC,
each request translated or told when to come back; `SecondLanguageTest` has a fake that gives back text
already in the target, as the models do; a paragraph too long for the fake's context is INVALID_ARGUMENT
without its words; `LoadGeneratorTest` has the load test's counting; a
document's texts with their formats and their background, one too long among them, at the same time and in order; a request that turns the context off, one
whose token limit the fake stops at, and one whose
wrapped lines are joined before the watch for a copy; an unavailable llama-server told without its address or
its answer (`TranslationServiceTest`, `ScalingTest`).
`.github/workflows/server.yml` runs them on every change of `server/`, `core/` or `proto/`, and then
translates through the packaged server for real (`scripts/end-to-end.sh`): a llama-server of the app's
llama.cpp release with the small model and two slots, the server as a jar and as its container image, two
paragraphs on both slots at once, a translation cut at `max_tokens`, and grpcurl.

## Not done yet

- Accounts instead of fixed keys, a limit shared by several servers, TLS of its own. (The app is a client:
  `lingosmash --server grpc://...` and the window, [`../app`](../app/README.md), "A LingoSmash server".)
