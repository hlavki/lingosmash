# The server in step with the app: design

Status: built, all three steps of the plan, decided by the owner on 20 December 2026 (the last section): pull
requests #7, #8 and #9, and the words of UNAVAILABLE ("Seen on the way") in #11, all merged that day. The note
for the app as a client of the server comes next. Written the same day against `main` at 55ab626, where
`./mvnw -pl server -am verify` reports `Tests run: 75` for `core/` and `Tests run: 25` for `server/`, none failed,
none skipped.

The owner's words: "update server to use same features as app. As far I remember there were some features not
implemented yet. Just sync it with app. Maybe question if it won't be better to use more parts as core."

The short answer: the server is nearer to the app than remembered. Since 17 December it has the source
language, the form of address, the second language, the detected source, the context and the kept formatting,
all through `core/`. Three things the app can say are missing in a request, one failure is answered wrongly,
and one rule about the models is written twice, in the window and in the server, where `core/` should have it
once.

## What a client of the server sees

- **A request can say three more things**, each as the app has it: translate every paragraph on its own
  (`--no-context`), limit the tokens of a paragraph's translation (`--max-tokens`), and join the lines of
  copied text that a PDF or a terminal wrapped (what the window does with Ctrl+C+C and Paste).
- **A paragraph too long for the model's context is the request's fault**: the call ends with
  INVALID_ARGUMENT and a sentence that names the paragraph by its number. Today it ends with UNAVAILABLE, as if
  the llama-server were down, and the sentence quotes the paragraph's first 40 characters.
- **Nothing else changes.** A request without the new fields is translated as today, so a client written
  against today's `translator.proto` keeps working; a new client that meets an old server gets its translation
  without the three new wishes (`GetServerInfoResponse.version` tells which server it is).

## Where the server stands

Every feature of how a translation is made in the app, read from `Main.kt` and `Options.kt` (the command
line), `ui/TranslatorModel.kt`, `ui/TranslationEngine.kt` and `ui/TranslatorWindows.kt` (the window), and
`LlamaServerBackend.kt`, `TranslationGrpcService.kt` and `translator.proto` (the server).

| How a translation is made | In the app | Its logic lives in | The server |
|---|---|---|---|
| The model's prompt: three profiles, told from the chat template; the text as plain tokens between the program's own parts | both programs | core: `Profile`, `Translator` | yes (`LlamaServer.profile`, from `/props`) |
| `--profile NAME`: a profile for a model whose template tells none | command line | app: `Main.kt` | no; such a model is UNAVAILABLE |
| Target language, by code or English name | `--to`, the window's list | core: `Languages.find` | yes: `target_language`, `ListLanguages` |
| ... the system's language when none is given | both programs | app (`Languages.defaultFor` of the user's locale) | no: a request names its target. Stays the client's |
| Source language: TranslateGemma needs it, Hy-MT3 is told it as background, English not at all | `--from`, the window's list | core: `Profile.sourceNote`, `Profile.prefixParts` | yes: `source_language`, `needs_source_language` |
| Paragraphs: cut at blank lines, which are kept; a prompt each | both programs | core: `splitParagraphs`, `Translator.translateParagraphs` | yes, and several at the same time (`Translator.translateParagraph`) |
| Context: the paragraphs before as background, back to some 1,000 characters | both; `--no-context` turns it off | core: `Translator`, `Translator.backgroundOf` | on, always. **It cannot be turned off** |
| Form of address | `--formal`, `--informal`; the settings | core: `Formality`, `Profile.prefixParts` | yes: `formality`, `takes_formality` |
| Token limit of a paragraph: 8 times its tokens, at least 128, at most what the context has left | both; `--max-tokens N` sets it | core: `Translator.prompt` | the default only. **A request cannot set it**; `TranslationDone.complete` tells a cut |
| Kept formatting: a fenced code block copied, a quote's markers put back | both programs | core: `CodeBlocks`, `Quote`, inside `Translator` | yes |
| Text already in the target goes into the second language | window only | the detector in core (`SameLanguage`); the rule of when to watch and where to go **twice**: `TranslatorModel.perform` and `LlamaServerBackend.translate` | yes: `second_language`, `TranslationDone.language` |
| ... which language is the second when none was chosen | window (`TranslatorModel.secondFor`: English, else the system's) | app | no: a request names it. Stays the client's |
| Detected source: the model is asked in a second, short prompt after the translation stands (Hy-MT3 7B) | window only | core: `LanguageQuestion`; when it is asked **twice**, in the same two places | yes: `detect_source_language`, `TranslationDone.source_language`, `detects_source_language` |
| Copied text: wrapped lines joined, hyphenated words put together | window (Ctrl+C+C, `--clipboard`, Paste) | core: `WrappedLines` | **no** |
| Greedy decoding, no cached prompt | both programs | core: `LlamaServer.generate`; app: `Llama.kt` | yes |
| A paragraph too long is refused before anything is written | both programs (exit code 1, the window's note) | core: `Translator.prompt` | **wrongly**: UNAVAILABLE, after the paragraphs before it were sent, in the command line's words |
| A text of any length | both programs | core limits a paragraph, not a text | 20,000 characters (`TranslationGrpcService.MAX_TEXT_LENGTH`), INVALID_ARGUMENT beyond. Stays: the server protects itself |
| A translation nobody waits for is given up | the window's next text, a reader that has gone | core: `Generator.abort`; app: `TranslationEngine` | yes: a client that goes away closes every answer |
| What is told afterwards | the warning of a cut, `--stats`; the window's note | core: `Translator`'s totals | `complete`, `generated_tokens`, `seconds`; no prompt tokens, no time of the first token |
| What the model is and can do | `--info`, `--list-languages`; the status line | core: `Profile`, `LlamaServer` | yes: `GetServerInfo`, `ListLanguages` |
| Which model: the catalog, its download, the system check, llama.cpp in the process | both programs | app: `KnownModel`, `ModelDownload`, `SystemCheck`, `Llama.kt` | none: its model is a llama-server's. Stays the app's |
| The window's way: translating while typing, swap, the languages remembered, a new model taking over | window | app: `TranslatorModel`, `WindowSettings` | none. Stays the window's |
| The command line's way: standard input as UTF-8 without its byte order mark, the warning about characters the locale lost, the line end after the translation, exit codes | command line | app: `Main.kt` | none. Stays the command line's |

So the server lacks three wishes (context off, a token limit, joined lines) and answers one failure wrongly.
In one respect it is ahead: the second language and the detected source are in the server and in the window,
not on the command line.

## The decision

### 1. A request gains three fields

`TranslateRequest` of `proto/lingosmash/v1/translator.proto`, with new numbers, as its header demands:

```proto
  // Whether every paragraph is translated on its own. Without it, a paragraph is read with the text before it
  // as background by a model that takes background (the models that take formality); the others translate
  // each paragraph on its own anyway.
  bool no_context = 7;
  // The most tokens the translation of one paragraph may have. 0: from the length of the paragraph (8 times
  // its tokens, at least 128). Never more than the model's context has left; TranslationDone.complete tells
  // a translation that was cut.
  int32 max_tokens = 8;
  // Whether the text was copied from a layout that wraps its lines (a PDF, a terminal, an e-mail): the lines
  // of prose are joined before the text is translated, and a word hyphenated at a line end is put together.
  // Short lines, lists and code stay as they are.
  bool join_wrapped_lines = 9;
```

- Each default (false, 0, false) is today's behaviour: that is what keeps old clients working, and why the
  first field is `no_context` and not `context`.
- `TranslationGrpcService.translate` maps them at the server's edge, as it maps the others. A negative
  `max_tokens` is INVALID_ARGUMENT (the command line refuses 0 and below; here 0 is "not given"). With
  `join_wrapped_lines` the text is `WrappedLines.join(text)` before anything else reads it: the length check,
  the paragraphs, the watch for a copy (`SameLanguage`) and the sample of `LanguageQuestion` all see the joined
  text.
- `LlamaServerBackend.translate` gets two more named parameters with defaults, `context: Boolean = true` and
  `maxTokens: Int? = null`, which `Pass.translateParagraph` gives to `Translator`. The existing calls in
  `ScalingTest` and `SecondLanguageTest` stay as they are.
- The response and `GetServerInfoResponse` gain nothing: no field there has a reader yet (see "Refused").
- What a client can take with a high `max_tokens` has an end: `Translator.prompt` cuts the limit to what the
  context of a slot has left, whatever was asked, and the limit counts only for a model that does not end its
  answer by itself.

### 2. A paragraph too long is the request's fault

Today (read from the code, not run): `Translator.prompt` throws a `Failure` for a paragraph whose prompt leaves
no room for an answer; `LlamaServerBackend.translate` turns every `Failure` into a `BackendException`, and the
service answers UNAVAILABLE with the message as its description: "the paragraph starting with "(its first 40
characters)" makes a prompt of N tokens, too long for the context of M tokens: shorten it or raise --ctx (of
the llama-server: its -c divided by its -np)". Three things are wrong with that for a client of the server:
UNAVAILABLE says "try again", and this text will never fit; the advice is for whoever runs the command line;
and the user's text travels in a status description, which proxies and clients' logs keep ("The text is the
user's", CLAUDE.md). A long text can meet it: the compose file in `server/README.md` gives each slot 2048
tokens (`-c 8192 -np 4`), and the 20,000 characters a request may have, as one paragraph, are well over that
(an estimate at three to four characters a token; not measured).

- `core/`: `Failure` becomes `open`, and `Translator.prompt` throws `ParagraphTooLong`, a `Failure` with the
  same message as today and two numbers, `promptTokens` and `contextSize`. For the app nothing changes: the
  command line prints the same line and exits with 1, the window shows the same note. The other refusal, more
  than a million characters, stays a plain `Failure`: the server's 20,000 characters end a request long before.
- `server/`: `LlamaServerBackend.deliver` knows which paragraph it is, and turns a `ParagraphTooLong` into a
  `RequestException("paragraph 3 makes a prompt of 5012 tokens, too long for the model's context of 4096:
  shorten it")`: the paragraph's number, the two numbers, none of the text. `TranslationGrpcService` answers it
  with INVALID_ARGUMENT, beside the `BackendException` it answers with UNAVAILABLE.
- The paragraphs before the long one are sent before the call fails, as today. The app refuses before it
  writes anything; the server does not check first (see "Refused").

### 3. The rule of the second language is in core, once

What `TranslatorModel.perform` and `LlamaServerBackend.translate` both decide, in the same words down to the
comment:

- a second language counts only when it is not the target;
- a source known to be the target sends the text into the second language at once;
- otherwise the first translation is watched for a copy of the text, unless the source was given to a model
  that would detect it (a copy is then the model's mistake; what a model that needs a source was given may be
  only the client's default);
- a watched translation that is a copy starts again, into the second language;
- a text that went into the second language as a copy was in the target, and nobody needs to be asked; any
  other text with no source given is the model's to name (`LanguageQuestion`).

These are facts about the models, measured in `docs/research/desktop-translators.md` ("Text already in the
target, measured"), not about a program. They move into a class of core that has no thread and calls no
model:

```kotlin
/** Where a text goes that may already be in the target language: into the target, or into the second. */
class SecondLanguage(source: Language?, target: Language, second: Language?, needsSource: Boolean) {
    /** The language the first translation goes into: the second at once, when the source is the target. */
    val first: Language

    /** Whether the first translation is watched for a copy of the text ([SameLanguage]). */
    val watched: Boolean

    /** Where the text goes once its watched translation was a copy: the second language. */
    val afterCopy: Language

    /** The target, for a text that went [into] another language: it was in the target. Null: ask the model. */
    fun textWasIn(into: Language): Language?
}
```

What the two then call:

- `TranslatorModel.perform`: `val route = SecondLanguage(from, to, secondFor(to), needsSource)`; the first
  translation is `translateNoticingCopies(request, from, route.first, watch = route.watched, show)`, which
  already calls the engine plainly when it does not watch; on a copy `engine.translate(request, from,
  route.afterCopy, show)`; and with no source `route.textWasIn(into) ?: languageOf(request)` is what was
  detected.
- `LlamaServerBackend.translate`: the same `SecondLanguage(source, target, second, profile.needsSource)` in
  place of its `other`, its first `into` and the condition of `watched`; `Delivered.Copied` goes on with
  `route.afterCopy`, and `Piece.Done.source` is `route.textWasIn(into) ?: languageOf(text, profile)` when it
  was asked for and no source was given.

It is a refactor, with no change of behaviour for the app or the server: the engine gets the same calls in the
same order. The claim to defend is that no test changed: `TranslatorModelTest` (its tests of the second
language and of the detected source drive exactly these branches through `FakeEngine`), the server's
`SecondLanguageTest` and `TranslationServiceTest`.

## What belongs in core, and what does not

The owner's question, whether more parts should be core. Measured by `architecture-review` ("The parts and
their direction"): core holds how a model is asked, on Kotlin's standard library and org.json alone, and "what
both need moves to `core/` when the second one needs it, not before."

**Already there**, and used by both: the prompts and profiles, the languages, the paragraphs, the context, the
form of address, the limits, the kept formatting, the copy detector, the language question, the joined lines,
the llama-server client. The server translates through `Translator` as `lingosmash --server` does. That is why
the list of gaps above is short.

**Moves** (section 3): the rule of the second language. It is the one piece of "how a model is asked" that
lives outside core today, and it lives there twice.

**Gains a type** (section 2): `ParagraphTooLong`, so that a caller can tell the text's fault from a model's or
a server's.

**Must not move:**

| What | Where it is | Why it stays |
|---|---|---|
| How a translation runs, stops and starts again | `TranslationEngine` (one llama thread, coroutines, cancelling at a token), `LlamaServerBackend.Pass` and `deliver` (a connection per paragraph, virtual threads, pieces held back, Mutiny) | Two ways of working, each its program's. Core has no coroutines and no framework, and would need a scheduler of its own to hold both |
| Where the wishes come from | `Options` (picocli), `WindowSettings` (preferences), `TranslationGrpcService` (the proto's types) | Each program's edge. The server maps the contract's types to core's there, and nowhere else |
| The defaults of a person's computer | `Languages.defaultFor(Locale.getDefault())` in `Main.kt`, `TranslatorModel.secondFor` | The server's computer is not the reader's: a request names its languages |
| The window's behaviour | `TranslatorModel` (typing pause, swap, what is shown and when it empties) | The window's state, tested as such |
| The catalog, the downloads, the system check, llama.cpp | `KnownModel`, `ModelDownload`, `SystemCheck`, `Llama.kt` | The server has no model of its own; `server/` has no llama.cpp, and core no FFM |
| Slots, several llama-servers, keys, the rate limit, metrics | `Backends`, `ApiKeyInterceptor`, `RateLimit.kt` | Only the server serves many |

## Refused

- **One `translate` in core that does it all** (second language, detection, paragraphs) for the command line,
  the window and the server. The server translates a text's paragraphs at the same time, each over a `Generator`
  of its own, and holds pieces back; the window cancels and starts again between two calls of its `Engine`. One
  function over one `Generator` fits neither as they are, and putting the rule below the window's `Engine`
  changes `FakeEngine` and every test of `TranslatorModelTest` that drives the rule through it: that is no
  refactor. Its day comes with "The app as a client of this server" (see "Not here").
- **A class in core for holding pieces back until the first words tell.** Only the server sends pieces; the
  window is given the translation so far and simply does not show it. A class with one user stays with its
  user.
- **`Translator` handing out text instead of writing bytes**, so that the window and the server need not turn
  its `OutputStream` back into strings. Standard output is bytes, and the two adapters are a dozen lines each:
  no fact is written twice.
- **Checking every paragraph before the first piece is sent**, as the app does. The server would tokenize the
  whole text over one connection first, some four requests to the llama-server per paragraph, and every caller
  would wait for that to spare a rare failure its first paragraphs. A client must cope with a call that fails
  midway in any case: a llama-server can fall over.
- **Telling the long paragraph by an exit code.** `usageError` (2) would do for the server, but the command
  line documents 1 for "a paragraph too long" (`app/README.md`, "Usage").
- **`optional bool context`** in place of `no_context`. It reads better, and it needs a client to know field
  presence; `no_context` is the command line's own word and a plain default.
- **Leaving `join_wrapped_lines` to the clients.** A client on the JVM can call `WrappedLines.join` itself;
  the website offers the server "for your own programs", and those would have to write it again.
- **Fields no one reads yet**: `prompt_tokens` and the time of the first token in `TranslationDone` (the
  command line's `--stats`; a client can time the first piece itself), the text limit or `takes_context` in
  `GetServerInfoResponse`. A field can be added on the day a client needs it.
- **A profile forced for an unknown model** (`--profile`), as a key of the server's configuration. The window
  does without it too; a key when someone runs such a model.
- **Moving out of core what only the app uses** (`LlamaServer.urlOf` and `keyOf`, the "(see --list-languages)"
  of `Languages.resolve`). They harm nothing there, and a move changes `LlamaServerTest` and `LanguagesTest`.
- **One fake llama-server for core and the server.** The server's (`server/src/test/.../FakeLlamaServer.kt`)
  starts with Quarkus and writes its JSON by hand because of it; core's reads org.json. They answer different
  questions.

## Names

| What | Name |
|---|---|
| The request's fields | `no_context = 7`, `max_tokens = 8`, `join_wrapped_lines = 9` |
| The backend's parameters | `context: Boolean = true`, `maxTokens: Int? = null` of `LlamaServerBackend.translate` |
| The rule, in core | `SecondLanguage` in `core/src/main/kotlin/eu/hlavki/lingosmash/SecondLanguage.kt`: `first`, `watched`, `afterCopy`, `textWasIn(into)`; its test `SecondLanguageTest` beside `SameLanguageTest` |
| The long paragraph, in core | `ParagraphTooLong(message, promptTokens, contextSize)`, a `Failure`, in `Translator.kt` |
| The long paragraph, in the server | `RequestException` beside `BackendException` in `LlamaServerBackend.kt`: what a request asked that the model cannot do |
| Commit subjects | `server: a paragraph too long is the request's fault`, `server: no context, a token limit, joined lines`, `core: where a text already in the target goes` |

The server keeps its own `SecondLanguageTest`: the feature through the backend, where core's is the rule alone.

## Plan

Three steps, a pull request each. None needs another; the order is by when each can start.

**1. A paragraph too long** (a bug fix; section 2). Touches `core/` and `server/`; a change of `core/` runs
the app's workflow as well as the server's.

- Tests: in `TranslationServiceTest`, `` `a paragraph too long for the model's context is the request's
  fault, told without its text` ``: a short paragraph, then one of 5,000 letters (the fake's context is 4096
  tokens, a letter each); INVALID_ARGUMENT, a description with "paragraph 2" and both numbers and without the
  letters. Run against the code before the fix it must fail with UNAVAILABLE. In core's `LlamaServerTest`, the
  failure is a `ParagraphTooLong` with its numbers; `` `a context too small for the text is reported with the
  server's options` `` stays as it is, and so do `CliTest`'s two refusals.
- Documents: `server/README.md` ("How it translates", "Tests"), a sentence at `text` in `translator.proto`,
  the test counts in `core/README.md` and `app/README.md`.
- Reviews: `kotlin-code-review`, `security-audit` (what an error tells), `test-quality`.

**2. Three fields** (new behaviour: the owner's word first; section 1). Touches `proto/` and `server/`, so
only the server's workflow runs. A commit per field.

- Tests, over gRPC in `TranslationServiceTest`: `` `a request can turn the context off, and every paragraph is
  then translated on its own` ``; `` `the request's token limit cuts a paragraph short, and the summary says
  so` ``, with a negative limit refused; `` `copied text has its wrapped lines joined when the request says
  so` ``, and in it a text of the target whose first line ends in a hyphenated word, among its first six: it
  goes into the second language only if the watch for a copy read the joined text. A request with none of the
  fields is every test that exists.
- The server's `FakeLlamaServer` learns two things without changing what it answers to the texts of the 25
  tests there are: to stop at `n_predict` with `"stop_type":"limit"`, and to show whether a paragraph came with
  a background.
- `server/scripts/end-to-end.sh` asks the real model once more, with `"max_tokens": 2`, and wants `complete`
  false: the one new field whose effect a real model shows for certain.
- Documents: the comments in `translator.proto`, three more entries under "A request can say more" in
  `server/README.md`, its "Tests".
- Reviews: `kotlin-code-review`, `architecture-review` (the contract, the edge), `security-audit` (a limit a
  client sets), `test-quality`.

**3. The rule into core** (a refactor; section 3). Touches `core/`, `app/` and `server/`. It starts once the
pull request of the window's interface languages is merged: that one changes `TranslatorModel.perform` too,
its note, a few lines from the lines this moves.

- Tests: none changed. New, in core: `SecondLanguageTest`, the rules of section 3 as its tests (a source that
  is the target goes at once and is not watched; a detected source is watched, a chosen one is not, unless the
  model needs one; no second language, or the target as the second, is none; a copy says the text was in the
  target, and any other way says nothing).
- Verified with `./mvnw verify` (all three modules), the counts compared with the run before, and the window
  tried by hand as the `verify` skill says: a Slovak text with Slovak as the target goes into English as before.
- Documents: `core/README.md` gets `SecondLanguage.kt` in its list, and with it `SameLanguage.kt` and
  `WrappedLines.kt`, which are in core and missing from the list today; `app/README.md` ("How translations are
  made", "Tests"), `server/README.md` ("How it translates"), the KDoc of `TranslatorModel` and
  `LlamaServerBackend`, and `architecture-review` where it names core's classes.
- Reviews: `architecture-review`, `kotlin-code-review`, `concurrency-review` (`TranslatorModel`), `clean-code`.

No step tags or releases anything. Clients can use the new fields once a server is released with them, which
is the owner's.

## Not here

- **The app as a client of this server** (`server/README.md`, "Not done yet"). It is what "the same features"
  is for in the end, and it needs a note of its own: gRPC in the app is a new dependency in the window's jar
  and both native images, and the window's `Engine` gets a third side. On that day the rule of the second
  language has to sit below `Engine` (the server applies it itself, and the window must not apply it again),
  and core gets the `translate` for one `Generator` that is refused above. `SecondLanguage` is the piece it
  will be built from.
- **A second language and a detected source on the command line** (`--second LANG`): the server and the window
  have them, the command line does not. A new option, the owner's to want.
- **Context a client supplies itself** (the text before a selection), a glossary (the research: "later, with
  more testing"), paragraphs at the same time in the app.
- **The window's interface languages** (`app/.../ui/i18n/`): another pull request.

## Seen on the way

Not part of this, and each small:

- `app/README.md`, "Things to know": "A blank line splits paragraphs, also inside a fenced code block, which
  then loses its fences." `splitParagraphs` keeps a code block whole (`ParagraphsTest`, `` `a code block is one
  paragraph whatever is in it, and set off from the text it touches` ``): the sentence is from before.
- The words of UNAVAILABLE are core's, written for the command line: a client reads the address of the
  llama-server behind the server ("cannot reach the llama-server at http://llama-server:8080/") and, on a
  wrong key there, "give its API key in $LINGOSMASH_SERVER_KEY". A sentence of the server's own, with the
  detail in its log, wants a `security-audit` first: some of those messages quote the llama-server's answer.
- `LlamaServerBackend.translate` counts in `TranslationDone.generated_tokens` only the pass that was sent, not
  the copy that was stopped before it nor the language question. That is what a client was given; the metric
  `lingosmash_generated_tokens_total` therefore counts less than the GPU did.

## Decisions

The owner answered the questions below on 20 December 2026, each as proposed:

1. All three fields, with these names.
2. A paragraph too long is refused when its turn comes.
3. The small move into core now; the big one with the app as a client of the server.
4. Three pull requests in the order of the plan, the third after the interface languages.
5. The note for the app as a client of the server next; `--second` when someone asks for it.
6. The README's sentence corrected with step 3's documents, and the words of UNAVAILABLE as a pull request of
   its own after a `security-audit`; the token count left as it is.

## Questions for the owner, as they were asked

1. **The contract.** Three fields, `no_context`, `max_tokens` and `join_wrapped_lines`, with these names?
   Proposed: all three. The first two are the command line's options, the third the window's treatment of
   copied text, and each is a line at the server's edge over code core has. If one is to go, `max_tokens`: only
   the command line has it, and the context limits a translation anyway.
2. **A paragraph too long.** INVALID_ARGUMENT when its turn comes, the paragraphs before it already sent, or
   checked before the first piece, as the app does? Proposed: when its turn comes; a check first makes every
   caller wait for the whole text to be tokenized.
3. **Core.** The small move now (the rule, `SecondLanguage`), and the big one (one `translate` in core, below
   the window's `Engine`) with the app as a client of the server? Proposed: yes. More in core today would be
   a framework for two programs that work differently; the rule is the fact they share.
4. **Pull requests.** Three, in this order, the third after the interface languages are merged? Proposed: yes.
   Steps 1 and 2 change no file of `app/` and can start at once.
5. **What comes after.** A note for the app as a client of the server, with gRPC as a new dependency of the
   app? And `--second` for the command line? Proposed: the note next, the option when someone asks for it.
6. **The three things seen on the way.** Proposed: the README's sentence corrected with step 3's documents;
   the words of UNAVAILABLE as a pull request of its own after the three; the token count left as it is.
