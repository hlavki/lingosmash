# LingoSmash: the server

A skeleton of the LingoSmash server: translations for LingoSmash clients over gRPC, with the model of a
[llama-server](https://github.com/ggml-org/llama.cpp/tree/master/tools/server) behind it. One strong
computer in a network holds the model; the clients send it their text, and nothing leaves the network.

```mermaid
flowchart TB
    clients["🖥️ LingoSmash clients<br/><small>Linux · Windows · macOS</small>"]
    server["<b>LingoSmash server</b><br/><small>gRPC · API keys · rate limit · metrics</small>"]
    llama["<b>llama-server</b><br/><small>llama.cpp · the model loaded once</small>"]
    gpu["⚙️ <b>GPU</b><br/><small>or CPU</small>"]
    clients -->|"gRPC, lingosmash.v1"| server
    server -->|"HTTP, /completion"| llama
    llama --> gpu

    classDef box fill:#FFFFFF,stroke:#C9D2DE,stroke-width:1px,color:#081128
    classDef hw fill:#EEF2F7,stroke:#C9D2DE,stroke-width:1px,color:#081128
    class clients,server,llama box
    class gpu hw
```

Kotlin on [Quarkus](https://quarkus.io) 4.0.2 (JDK 25), gRPC with the code generated from
[`../proto/lingosmash/v1/translator.proto`](../proto/lingosmash/v1/translator.proto), the contract the
clients share.

## Run it

```bash
llama-server -m Hy-MT3-7B-IQ2.gguf --host 127.0.0.1 --port 8080   # llama.cpp's server with a model
./mvnw package                                                    # target/quarkus-app, with the tests
java -jar target/quarkus-app/quarkus-run.jar                       # the server on port 8070
```

`./mvnw quarkus:dev` runs it with live reload. On port 8070, one port for everything:

- **gRPC**: `lingosmash.v1.TranslationService` with `Translate` (the translation streamed in pieces as
  the model writes it, then a summary), `ListLanguages` and `GetServerInfo`; and gRPC's health service.
- **`/q/health/ready`**: ready when the llama-server answers and has its model loaded.
- **`/q/metrics`**: Prometheus: `lingosmash_translations_total{outcome}`, `lingosmash_generated_tokens_total`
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

## Configuration

`src/main/resources/application.properties`; every key also as an environment variable.

| Key | Environment | Default |
|---|---|---|
| `lingosmash.llama-server.url` | `LINGOSMASH_LLAMA_SERVER_URL` | `http://localhost:8080` |
| `lingosmash.llama-server.api-key` | `LINGOSMASH_LLAMA_SERVER_API_KEY` | none (the llama-server's `--api-key`) |
| `lingosmash.llama-server.max-tokens` | `LINGOSMASH_LLAMA_SERVER_MAX_TOKENS` | 2048 |
| `lingosmash.auth.api-keys` | `LINGOSMASH_AUTH_API_KEYS` | none: no check |
| `lingosmash.rate-limit.per-minute` | `LINGOSMASH_RATE_LIMIT_PER_MINUTE` | 60; 0 turns it off |
| `quarkus.http.port` | `QUARKUS_HTTP_PORT` | 8070 |

- **Authentication** (`ApiKeyInterceptor`): with keys set, every call needs `authorization: Bearer <key>`
  with one of them, else UNAUTHENTICATED. Keys are compared as SHA-256 digests in constant time. gRPC's
  health service needs none.
- **Rate limit** (`RateLimit.kt`): a token bucket per caller (its key, else its address) in the server's
  memory, RESOURCE_EXHAUSTED beyond it. A burst of the limit passes, then one request per share of the
  minute.
- **TLS** is not done here: put the server behind a proxy that does it, or keep it in one's own network.

## How it translates

As the app does with `--server`: the prompts are the app's (`Prompts.kt`, a copy of the app's
`Profile.kt` that `PromptsTest` compares word for word), sent as tokens, with the text tokenized without
special tokens, so that a text cannot pose as the model's own markers; then a greedy completion, streamed.
The model is told from the llama-server's chat template (`/props`). The language tables are the app's
(the build copies `../app/src/main/resources/eu/hlavki/lingosmash/*-languages.tsv`). Run against a real
llama-server with Hy-MT3 1.8B, the server gave the same German as `lingosmash --server`.

## Tests

`./mvnw verify`: the service over gRPC against a fake llama-server (`FakeLlamaServer`, whose answer shows
which part of the prompt came as special tokens), the API keys and the rate limit switched on, the rate
limiter's arithmetic, the prompts against the app's. `.github/workflows/server.yml` runs them on every
change of `server/`, `proto/` or what the server shares with the app, and then translates through the
packaged server for real: a llama-server of the app's llama.cpp release with the small model, and grpcurl.

## Not done yet

- **A module both sides share**: the prompts, the language tables and the paragraph handling of the app
  (`Profile.kt`, `Languages.kt`, `Paragraphs.kt`), so that the server has no copy. The skeleton translates a
  text in one prompt (up to 20,000 characters); the app translates paragraph by paragraph.
- **The app as a client of this server** (it speaks to a llama-server directly today).
- **Releases**: tags `server/vX.Y.Z`, like the app's `app/vX.Y.Z`, with a container image.
- Accounts instead of fixed keys, a limit shared by several servers, TLS of its own.
