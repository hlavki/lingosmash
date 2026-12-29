# LingoSmash: the app

Smash language barriers. A translator that runs on your computer: `lingosmash` on the command line and
`lingosmash-ui`, a window with two panes, a tray icon and Ctrl+C+C. The prompts, the languages, the
translator and the llama-server client are in [`../core`](../core/README.md), which the server uses as well.
The model translates here; the
text goes elsewhere only to a server you name (`--server`), or one your organisation has set: a llama-server, or a
LingoSmash server. Written in
Kotlin (Maven), it calls the C API
of [llama.cpp](https://github.com/ggml-org/llama.cpp) through the Java Foreign Function & Memory API
(`java.lang.foreign`): no JNI, no HTTP server in between, no native code of its own. The command line is picocli's;
both are packaged with jpackage and a small Java runtime, and GraalVM native-image can turn them into
executables that need no JVM. Pinned to llama.cpp v1.2.0 (prebuilt release b13368), JDK 25 (also built and
tested on 27), Kotlin 2.5.0, picocli 4.7.7, Compose Multiplatform 1.13.0; Linux x86_64, Windows x64 and macOS
arm64, command line and window. Tested 2026-12-14 on an Intel
Core Ultra X9 388H under openSUSE Tumbleweed.

## What it proves

- The libraries load from a directory chosen at run time, with no `LD_LIBRARY_PATH` or `java.library.path`.
- Generated bindings are enough: jextract output for 49 functions, 3 structs that cross the boundary by value
  and 1 callback, checked in. Written by hand: libc's `setenv`, and on Windows the kernel32 and shell32 calls
  for the command line (`WindowsCommandLine.kt`) and the DLL search order (`NativeLibs.kt`), advapi32's for the
  registry and on macOS CoreFoundation's for managed preferences (`WindowsRegistry.kt` and `MacPreferences.kt` in `../ee`).
- The results are those of llama.cpp's own tools: for 30 recorded prompts (10 texts × 3 models) the token ids
  equal those of `llama-tokenize` and the translations equal the output of `llama-completion` byte for byte.
- What runs is one 12.8 MB jar (project classes, kotlin-stdlib, picocli and org.json, for a LingoSmash
  server grpc-java with protobuf's lite runtime, and for PDFs PDFBox), 41 MB of libraries and a model.
- A desktop window with two panes works on the same engine: Compose Multiplatform built with Maven,
  the model kept loaded, a tray icon, and Ctrl+C+C caught through the clipboard.
- The same jar becomes a 64 MB native executable: FFM downcalls, structs by value and the upcall all work in
  a GraalVM native image, with the same translations and a start in 5 ms instead of 139.

## Quick start

```bash
./get-llama.sh     # llama.cpp b13368, CPU and Vulkan backends: 29 MB download, 41 MB in native/lib
(cd .. && ./mvnw -pl app -am package)   # target/lingosmash.jar, with ../core: 3 min with the tests, 6 s with -DskipTests
./lingosmash --to sk "The meeting has been moved to next Tuesday because the conference room is being renovated."
                   # the first run downloads the model (5.1 GB) into ~/.local/share/lingosmash/models
./lingosmash-ui    # the window with the tray icon; see "Desktop window"
./make-dist.sh     # optional: dist/lingosmash-linux-x86_64, everything needed to run it on another computer
./make-dist-windows.sh  # optional: the same for Windows, finished by jpackage on Windows; see "Windows"
./build-native.sh  # optional: target/lingosmash, the same program as a native executable (GraalVM), 40 s
```

Needs bash, curl, GNU tar, sha256sum, JDK 25 or newer (`JAVA_HOME`, else `java` on `PATH`), `libgomp.so.1` and
`libstdc++.so.6`; a GPU is used when there is one with a Vulkan driver, see "GPU or CPU". `native/`, `models/`, `target/`, `dist/` and `.tools/` are fetched or built, not checked in.
`./lingosmash` runs the jar; `target/lingosmash` takes the same arguments and finds the libraries and the model
in the same places.

## Usage

`./lingosmash [options] [TEXT...]`. Without TEXT the text is read from standard input; TEXT that looks like an
option goes after `--`. A value may also be attached with `=` (`--to=sk`). A blank line separates paragraphs: each is translated by itself, and the blank lines are
copied unchanged. Standard output carries only the translation, as UTF-8 whatever the locale, token by token;
warnings, errors, `--stats` and llama.cpp's log go to standard error. Exit codes: 0 translated (also when the
token limit cut an answer short; a warning on standard error says so), 1 the run failed (libraries, model,
download, llama-server, a paragraph too long; the message says which and what to do), 2 usage error, 130 Ctrl+C.

| Option | Meaning |
|---|---|
| `-t`, `--to LANG` | Target language: a code (`sk`, `de`, `pt-BR`) or an English name (`Slovak`). Default: the language of the locale when the model supports it, otherwise `en` |
| `-f`, `--from LANG` | Source language. TranslateGemma needs it. Hy-MT3 detects the source itself; given one, it reads the text by it (see "How translations are made") |
| `-d`, `--document FILE` | Translate a document, `.docx`, `.odt` or `.pdf`, into a new file next to it, named after the language (`report.sk.docx`); a `.pdf` becomes a `.docx` with its text; see "Documents" |
| `--bilingual` | Keep the original in the translation of `--document`: each paragraph, then its translation on a new line, in `report.sk.bilingual.docx`; see "Documents" |
| `-o`, `--output FILE` | Where the translation of `--document` goes. An existing file is not replaced |
| `--glossary FILE` | Use the terms of FILE in the translation, of a text or a document: a term, a tab and its translation on every line. Hy-MT3 only, here or on a llama-server; see "Glossary" |
| `-m`, `--model MODEL` | `hymt3-7b` (the default), `hymt3-1.8b`, `translategemma-4b` or `translategemma-12b`, downloaded on first use (see "Models"); or a GGUF file. Default: `$LINGOSMASH_MODEL`, else `hymt3-7b` |
| `--server URL` | Translate with the model of a server, not here: a llama-server at `http://` (see "A llama-server") or a LingoSmash server at `grpc://` (see "A LingoSmash server"). Default: `$LINGOSMASH_SERVER` when no `--model` is given |
| `--lib-dir DIR` | Directory with the llama.cpp shared libraries. Default: `$LLAMA_LIB_DIR`, else `native/lib` next to the launcher or the executable |
| `--profile NAME` | Prompt profile `translategemma`, `hymt3-7b` or `hymt3-1.8b`. Default: detected from the model |
| `--threads N` | CPU threads. Default: min(8, available processors) |
| `--ctx N` | Context size in tokens. Default: 4096 |
| `--max-tokens N` | Upper limit of generated tokens per paragraph. Default: 8 times the tokens of the text, at least 128 |
| `--formal`, `--informal` | Address the reader formally (Slovak *vy*, German *Sie*) or informally (*ty*, *du*); default: as the model chooses. Hy-MT3 only |
| `--no-context` | Translate every paragraph on its own; by default Hy-MT3 gets the paragraph before as background |
| `--cpu` | Use the CPU even when a GPU backend is installed |
| `--stats` | Print timing to standard error |
| `-v`, `--verbose` | Show llama.cpp's own log, INFO and above, and with `--glossary` how many texts had a term. Default: errors only |
| `--list-languages` | Print the languages of the selected model's profile and exit |
| `--info` | Print what your organisation has set (see "Settings an organisation sets"), then library version, backends, devices and model details, and exit |
| `--check` | Check whether this computer can run the models (memory, disk, speed), recommend one and exit (see "Will it run here?") |
| `--models` | List the models, which are downloaded and the space they take, and exit (see "Models") |
| `--check-update` | Say whether there is a newer version of LingoSmash (asks GitHub, see "New versions" under the window; for the version your organisation has set, if it has) and exit |
| `--remove-model MODEL` | Remove a downloaded model to free its space (it is downloaded again when used), or `old`: the files of earlier versions; then exit |
| `-y`, `--yes` | Download a model without asking first (the question comes only in a terminal) |
| `--no-check` | Download a model even when the check before the download finds it too big or too slow here |
| `-h`, `--help`; `-V`, `--version` | Print the help or the version and exit |

The examples show what the CPU answers: they were run with `--cpu` added, because a GPU can choose other
words (see "GPU or CPU").

```console
$ ./lingosmash --to sk "The meeting has been moved to next Tuesday because the conference room is being renovated."
Zasadnutie bolo presunuté na budúci utorok, pretože sa rekonštruuje konferenčná miestnosť.

$ printf 'The library is closed on Friday.\n\nThank you for your understanding.\n' | ./lingosmash --to sk
Kníhovňa je v piatok zatvorená.

Ďakujeme za vaše pochopenie.

$ ./lingosmash --to German "Zajtra ráno mám stretnutie s lekárom."
Morgen früh habe ich ein Treffen mit dem Arzt.

$ ./lingosmash -m translategemma-4b --from sk --to en "Topánky som si kúpil minulý týždeň, ale sú mi malé."
I bought the shoes last week, but they're too small for me.
```

## Models

| Model (`--model`): file | File size | Licence | Generation, CPU (paragraph of 436 characters) | Slovak in the few texts tried |
|---|---|---|---|---|
| Hy-MT3-7B, Q4_K_M (`hymt3-7b`, the default): `Hy-MT3-7B-Q4_K_M.gguf` | 5.15 GB | Apache-2.0 | 9.3-10.1 tokens/s (another day, other programs busy) | The best of the four in five news sentences; too literal in the hardest ("trilióny" for trillions, a false friend; "vykopať" for "dig out") |
| TranslateGemma-12B, Q4_K_M (`translategemma-12b`): `translategemma-12b-it.Q4_K_M.gguf` | 7.30 GB | Gemma Terms of Use | 6.1-6.7 tokens/s (the same day) | The most natural wording ("sú uložené", "s ich ťažbou"), but it leaves things out ("trillions of dollars" became "obrovské množstvá") |
| TranslateGemma-4B, Q4_K_M (`translategemma-4b`): `translategemma-4b-it.Q4_K_M.gguf` | 2.49 GB | Gemma Terms of Use | 20.9-21.3 tokens/s | Mostly correct; a wrong or invented word now and then (`verejný doprav`, `predstíži`) |
| Hy-MT3-1.8B, Q4_K_M (`hymt3-1.8b`): `Hy-MT3-1.8B-Q4_K_M.gguf` | 1.35 GB | Apache-2.0 | 38.9-39.1 tokens/s | Weakest: wrong or invented words in most sentences (`nadchádzajúty úterý`) |

A model is downloaded the first time it is used, after a question (the window shows what it is, its size and
where it goes, with Download, Keep using the model that is already here (the one before, else another downloaded
one), and Choose another model, which opens the settings at their models; the command line asks in a terminal, and `--yes` or a script that cannot
answer does not), from Hugging Face, into the user's models directory:
`~/.local/share/lingosmash/models` (`$XDG_DATA_HOME`), `%LOCALAPPDATA%\lingosmash\models` on Windows,
`~/Library/Application Support/lingosmash/models` on macOS, or `$LINGOSMASH_MODELS`. Every later run, and every
copy of the program, uses it from there; the distributions contain no model. `ModelDownload.kt` downloads to
`<file>.part` and continues it after an interruption (HTTP range requests), checks size and SHA-256 before
the file gets its name, and lets a second process that wants the same model wait for the first. Models that are
no longer used can go: `lingosmash --models` lists them with their sizes, `--remove-model MODEL` removes one (it is
downloaded again when it is used), and the window's settings have a Remove button, with a question first, at every
downloaded model but the one in use. At its start the window looks for what it could do without (files of
earlier versions, the other models, downloads that did not finish) and offers to remove it, each with a check
box; what the user keeps is not offered again until something else could go. Only the catalog's files in that
directory are removed, never a GGUF file
of one's own there or a checkout's `models/`. Files of an earlier version of a model go by themselves once the
new one is complete (`KnownModel.replaces`): the IQ2 file of Hy-MT3-7B that LingoSmash 0.1 and 0.2 downloaded
(3.87 GB) gave way to Q4_K_M in 0.2.1, which spelled better (the IQ2 file wrote "štvrt" and "tvrdoohlavú"),
translated the hardest of five news sentences better, and ran faster on this computer's GPU (19.8 tokens/s
against 16.9), the 2-bit weights costing computation; `--remove-model old` removes such files at once. The command
line shows the progress on standard error, the window a progress bar. In a checkout of the project, a model
in `models/` is used instead (the tests look there). Hy-MT3 has 102 languages and detects the source itself,
unless `--from` names it; TranslateGemma (581 language codes; the file is a third-party conversion) needs `--from`. `--model` also
takes any GGUF file; the prompt format is then detected from the file's chat template.

## Will it run here?

`lingosmash --check` measures the computer and says, before anything is downloaded, how each model would
run on it, and which to use:

```console
$ ./lingosmash --check
CPU:                Intel(R) Core(TM) Ultra X9 388H, 16 threads, AVX2
memory:             62.3 GiB, 46.5 GiB free now
memory speed:       95 GB/s (read, measured)
GPU:                Intel(R) Arc(tm) B390 (PTL) (integrated, 46.7 GiB shared, 41.9 GiB free)
disk:               629.3 GB free in /home/USER/.local/share/lingosmash/models

hymt3-7b:           good: about 19 tokens/s, a sentence in 1.6 s
                    on the integrated GPU: Intel(R) Arc(tm) B390 (PTL)
hymt3-1.8b:         good: about 72 tokens/s, a sentence in 0.4 s
                    on the integrated GPU: Intel(R) Arc(tm) B390 (PTL)
translategemma-4b:  good: about 36 tokens/s, a sentence in 0.8 s
                    on the integrated GPU: Intel(R) Arc(tm) B390 (PTL)
translategemma-12b: good: about 13 tokens/s, a sentence in 2.3 s
                    on the integrated GPU: Intel(R) Arc(tm) B390 (PTL)

recommended:        hymt3-7b, the default: it runs well here
```

The same check runs before every download, in the command line and in the window: a model that does not fit
the memory (5.2, 2.1, 4.5 and 7.5 GiB, plus 1 GiB for the system; how they were measured is in
`SystemCheck.kt`) or the disk, or that would
make less than 3 tokens/s, is not downloaded. The message says what would do instead: the small model when
that one runs, otherwise a llama-server on another computer (see "A llama-server"). Below 8 tokens/s it
downloads with a warning; `--no-check` skips the check.

The speed is an estimate, and how it is made is in `SystemCheck.kt`: generating a token reads all of the
model's weights, so on a CPU the memory's read speed limits it. The check reads 256 MiB (more than any CPU
cache) with as many threads as a translation uses, for half a second, and takes the share of that speed
each model reached on this computer (Hy-MT3-1.8B 78 %, TranslateGemma-4B 73 %, Hy-MT3-7B 80 %,
TranslateGemma-12B 78 %; the last two measured on a busy day and corrected by TranslateGemma-4B's share). An integrated GPU counts 1.3 times the CPU, as here; a discrete GPU with room for
the model counts as fast and gets no number. A CPU without AVX2 a third. Here the estimates came within 10 %
of the measured speeds (69 and 39 tokens/s on the GPU, 52 and 27 on the CPU with `--cpu`, for Hy-MT3-1.8B and
TranslateGemma-4B; Hy-MT3-7B 19.8 on the GPU, estimated 19); on
other computers expect a factor of 1.5 either way. Memory comes from `/proc/meminfo` (`MemAvailable`) on
Linux, from the JDK elsewhere; GPUs and their memory from llama.cpp (`ggml_backend_dev_memory`).

Two things were found by trying the native executable: it cannot close a shared FFM arena (that needs
`-H:+SharedArenaSupport`), and it reads a `MemorySegment` element by element at 1 GB/s, so the measurement
reads a Java array; and its portable code (`-march=compatibility`) reads 15 % slower than the JIT's, which
the measurement makes up for.

## Measured

| What | Result (default model, with `--cpu`) |
|---|---|
| `./mvnw package` (the app alone, before `../core`) from a clean tree | 3:09-3:57 min with the 180 tests (before the server and check tests), of which `GoldenTest` takes 170-200 s; 5.4-7.0 s with `-DskipTests` |
| Jars | 8,725,310 bytes for the command line (2,758,356 before the client of a LingoSmash server); 45 MB for the window, with Compose and its renderer |
| Native executable | 64,096,616 bytes, built in 66 s (before a LingoSmash server's client, documents and PDFBox 21 MB, in 41-43 s); `--help` in 5 ms. Its memory, 18 MB against the jar's 80 MB, was measured before them |
| Model load | 0.34-0.42 s |
| First token | 1.33-1.91 s after the start of the program (one sentence, 39 prompt tokens) |
| Generation | 8.7-13.0 tokens/s for the sentence, 8.6-9.5 for a paragraph of 436 characters |
| Peak memory (RSS) | 4.8 GiB; TranslateGemma-4B 4.5 GiB, Hy-MT3-1.8B 2.1 GiB |
| The sentence on the GPU, the default here | first token after 0.87-0.94 s, 16.7 tokens/s, 3.0 s in all against 4.3 s with `--cpu` (2 runs) |

Conditions: 16 cores without SMT, 62 GB RAM, mains power, an otherwise idle desktop session, model files in
the page cache, defaults (8 threads, `--ctx 4096`), at least 3 runs each (`--stats`, `/usr/bin/time`).

## How it works

**Loading order** (`NativeLibs.kt`). `System.load()` with absolute paths of `libggml-base.so.1`,
`libggml.so.1` and `libllama.so.1`, dependencies first: the dynamic linker does not search for a library that
is already loaded, so `LD_LIBRARY_PATH` cannot bring in another build. The caller must share the bindings'
class loader: they use `SymbolLookup.loaderLookup()`. Then `setenv("GGML_NO_BACKTRACE", "1")`, else a failed
ggml assertion starts `gdb` against the JVM; `llama_log_set()`; the backends; `llama_backend_init()`.

**Backends** (`NativeLibs.kt`). The code that computes is in separate `libggml-*.so` files that ggml opens at
run time; of the 14 CPU variants it takes the best one the processor supports. By default ggml searches the
directory of the executable, which is `java`, and the current directory, so the program calls
`ggml_backend_load_all_from_path(<library directory>)` and stops if `ggml_backend_reg_count()` is still 0.

**Bindings** (`src/main/java/eu/hlavki/lingosmash/ffi`). Unedited output of jextract 25 for `llama.h`, filtered by
`jextract/llama.includes`: a static method per C function in `llama_h.java` and a class with layout and
accessors per struct; opaque types such as `llama_model *` are plain `MemorySegment` addresses. Checked in, so
that the build needs only a JDK (jextract is a 63 MB download and needs libc headers) and an API change shows
up as a diff. `scripts/gen-bindings.sh` regenerates them byte for byte, in a Docker container.

**A struct returned and passed by value** (`Model.load()` in `Llama.kt`). `llama_model_default_params()`
returns 80 bytes, not a pointer: the generated method takes an allocator and returns the segment it filled.
Passing that segment by value copies its bytes as the C calling convention prescribes. That needs the C
compiler's exact layout, which `LayoutTest` checks against gcc's numbers in `src/test/resources/layouts.tsv`.

```kotlin
val params = llama_h.llama_model_default_params(arena)   // struct returned by value, allocated in the arena
llama_model_params.devices(params, noDevices)            // generated setter (--cpu: an empty device list)
val model = llama_h.llama_model_load_from_file(arena.allocateFrom(file.toString()), params)   // by value
```

**The log callback** (`NativeLog.kt`). `ggml_log_callback.allocate(::onLog, Arena.global())` makes an upcall
stub, native code that calls the Kotlin function, and `llama_log_set()` gets its address. llama.cpp keeps the
pointer until the process ends, so the stub lives in the global arena. `onLog()` catches every `Throwable`,
because an exception that leaves an upcall terminates the JVM, and shows errors only (`-v`: INFO and above).

**Prompt profiles** (`Profile.kt`). Each model expects its own prompt format. The three are strings here,
chosen by a marker in the GGUF file's chat template (`llama_model_chat_template()`). Hy-MT3-7B gets
`<|startoftext|>Translate the following text into Slovak. Note that you should only output the translated
result without any additional explanation:\n\n`, the text, and `<|extra_0|>`. `llama_chat_apply_template()` is
not used: the research found it wrong for two of the three models.

**Tokenizing in three segments** (`Translator.kt`). `parseSpecial` turns marker strings such as `<|extra_0|>`
into the control tokens they name. The markers of the prompt must become control tokens; the same characters
in the user's text must not, or a text that mentions `<|extra_0|>` would end the turn in the middle.
`addSpecial` lets the tokenizer add its begin-of-text token. For ordinary text the ids equal those of the
whole prompt tokenized at once, which `GoldenTest` checks against `llama-tokenize`.

```kotlin
private val prefix = model.tokenize(profile.prefix(source, target), addSpecial = true, parseSpecial = true)
private val suffix = model.tokenize(profile.suffix, addSpecial = false, parseSpecial = true)
val textTokens = model.tokenize(trimmed, addSpecial = false, parseSpecial = false)   // in prompt(text)
val tokens = prefix + textTokens + suffix
```

**One batch for the prompt, then token by token** (`Llama.kt`, `Translator.kt`). The prompt is one
`llama_batch_ext` (each token with its position, output only for the last) and one `llama_process()` call;
only a prompt of more than 2048 tokens is split. Per token: `llama_sampler_sample()` with a greedy sampler
picks the most probable one; `llama_vocab_is_eog()` ends the answer; else its bytes are written and it is
evaluated as a batch of one. It all runs on one thread with a 512 MB stack (`Main.kt`): the Hy-MT3-1.8B
tokenizer recurses per character of a word. Misuse of the C API ends in an assertion that aborts the whole
JVM, so `Llama.kt` checks arguments in Kotlin (`check`, `require`) before each call.

**Incremental UTF-8 decoding** (`Utf8Decoder.kt`, `TrimmedOutput.kt`). `llama_token_to_piece()` gives the
bytes of one token, and tokens are pieces of UTF-8, not characters: the two bytes of `ň` need not arrive in
one token, and a `String` per token would print U+FFFD for each half. `Utf8Decoder` keeps one `CharsetDecoder`
for the answer and holds an unfinished end (at most 3 bytes) back until the next piece. `TrimmedOutput` holds
whitespace back until a visible character follows, which drops the line end some models append.

**Command line** (`Options.kt`, `Main.kt`). The options are fields with picocli annotations; picocli fills
them, writes the help text and reports what it does not understand (`lingosmash: Unknown option: '--bogus'
(see --help)`, exit code 2). `Main.kt` calls `parseArgs()` and decides itself what to run. `@file` expansion
is off, because `@anna` is text to translate; the converters for numbers and profiles are registered as
objects, so that picocli creates nothing by reflection but reads the fields of `Options`.

**Native executable** (`build-native.sh`). `native-image` of the GraalVM in `GRAALVM_HOME` (default
`~/.jdks/graalvm-jdk-25`) compiles the jar ahead of time, and such an image can only do what it was told when
it was built. That is in the jar, in
`META-INF/native-image/eu.hlavki.lingosmash/lingosmash/reachability-metadata.json`: the signature of every
foreign call (46 downcalls, 1 upcall, written like `struct(jint,padding(4),void*)`), `Options` for
reflection, and the resources. `NativeImageMetadataTest` derives the signatures from the bindings and fails
when the file lists other ones, printing the lines it should have. `native-image` links with gcc and needs
the libc headers and zlib, so on a host without them the script runs it in a container with GraalVM mounted.
`System.load()`, `SymbolLookup.loaderLookup()` and the code-source location of `Locations.kt` work unchanged.
It is built with `-march=compatibility`, for any x86-64 CPU; the default would require AVX2.

## How translations are made

Besides the plain prompt, Hy-MT3 was trained for templates its model card names; LingoSmash uses three of them (the third
for a glossary and for formatting, see below), chosen after reading what NextAI Translator, Pot and Easydict do around their models and trying it out
(`../docs/research/desktop-translators.md`). TranslateGemma has one prompt format and translates as before.

- **Source language.** The same written word means other things in other languages: "Gift" is a present in
  English and poison in German. Hy-MT3 takes a text for English unless it clearly is not, and its templates
  have no place for the source language; named in the instruction it is ignored. As a line of background
  information ("The source text is in German.") it is followed: `--from de --to sk Gift` is *Jed*, not
  *Darček*, and of nine such German words six came out right where none did before. `--from` and the window's
  source language do that for every language but English: told that a text is English, the model copies the
  words the target has too ("Gift" into German stayed *Gift*), so English adds nothing to the prompt. With
  context the line follows the paragraph before; ahead of it, the context lost its effect. On Hy-MT3 1.8B the
  gain is smaller and less sure.

- **Context.** Every paragraph after the first is translated with the text before it as "background
  information" (back to some 1,000 characters), so that it is read in context: after "Dr. Anna Novak has been
  our family doctor for ten years.", "Yesterday the doctor called and said the results were fine." became
  *Včera zavolala doktorka a povedala...* (alone: *zavolal lekár*, a man). A background that would not fit the
  context is left out; `--no-context` leaves it out always. Hy-MT3 1.8B at times translates the background and not
  the text, for one short text in 25 or so, a heading or a name ("Anna Novak" became the letter's first paragraphs):
  such an answer is noticed before any of it is shown, and the text is translated once more without the background
  (`BackgroundWatch.kt`, measured in `../docs/research/background-answered.md`).
- **Form of address.** `--formal` and `--informal`, and the window's settings, use the style template: "Can you
  send me the report by tomorrow?" is *Môžete mi správu zaslať do zajtra?* formally, *Môžeš mi ten report
  poslať do zajtra?* informally, and *Môžeš mi tú správu poslať...* when the model chooses.
- **Text already in the target language** goes into a second language (as in Easydict and Pot): English, or
  for a target of English the system's language, chosen in the window's settings. The models give such text back
  word for word, so the window watches the first words of the stream (`SameLanguage.kt`), stops the copy and
  translates into the second language; the status says "Already Slovak, so English". One word in four may
  differ, because the models change one now and then. A name or a number that comes back as it is does not
  count, in any language it stays what it is: "Abgesagt: ÖGD Architecture Weekly" is *Zrušené: ÖGD
  Architecture Weekly* in Slovak, a translation and not Slovak text. With TranslateGemma the
  source is given, and a source equal to the target goes into the second language at once. The window and the
  server (`second_language`); which translations are watched and where the text goes is core's
  `SecondLanguage.kt`, for both. The window's engine follows it below the window, through core's
  `RoutedTranslator.kt`: the window asks once, and learns which language the translation went into.
- **Formatting.** Written as Markdown, a text keeps its headings, bold, lists (nested, numbered, with
  check boxes), tables and links: the models carry those over, Hy-MT3 better than TranslateGemma, which
  drops italics and inline code now and then. Two things they do not keep reliably, and the program keeps
  itself. A fenced code block (three backticks or tildes) is copied as it is and never shown to the model
  (`CodeBlocks.kt`): left to it, "backup --all --target" came back as *záloha* or *--všetko --cieľ*, without
  its fence, or with an explanation after it. A quoted paragraph (`>` before every line) is translated
  without its markers and gets them back line by line (`Quote.kt`). Formatting that is not in the text as
  characters (bold or a list copied from a web page) does not arrive: the clipboard is read as plain text.
- **Lines left out.** Now and then a model ends its answer before the last lines of a paragraph: of eight
  sentences on eight lines, French into German, Hy-MT3 7B translated seven. So an answer with fewer lines than its
  paragraph is given back to the model to go on from (`Translator.kt`). It then wrote the missing sentence; for
  prose wrapped over 6 to 8 lines, which it had joined into one, it added nothing (six language pairs). That
  costs a joined paragraph one more prompt. A line left out in the middle of an answer is not found this way.
- **Copied text** (Ctrl+C+C, `--clipboard`, Paste) has its lines joined where a PDF or a terminal wrapped
  prose (`WrappedLines.kt`, as Pot's option does): paragraphs of several long lines without list markers become
  one line each, and a word hyphenated at a line end is put together; a quote wrapped by an e-mail is joined
  behind one marker. Short lines, lists, indented code and code blocks stay as they are; text typed into the
  window is left alone.

## Documents

`./lingosmash --to sk --document report.docx` writes `report.sk.docx`: the same document in Slovak, with its styles,
tables, pictures, headers and footnotes. `.docx` and `.odt`; the JDK reads and writes both, so there is no library
for it. The reasons and what is still open are in `../docs/design/documents.md`, the measurements in
`../docs/research/document-translation.md`.

- **The document is edited, not made again** (`document/TextDocument.kt`): the paragraphs' words are replaced, and
  every other file in the archive is copied. `WordFormat.kt` and `OpenDocumentFormat.kt` read and write a paragraph.
  `Xml.kt` writes the XML: the JDK's own writer fails in the native executable, which was tried with both formats.
- **Formatting inside a paragraph** is numbered tags for the model (`<1>full amount</1>`, `FormattedText` in
  `../core`). Asked for a text with tags, Hy-MT3 damages sentences, so it translates the words first and then writes
  them once more with the tags in: two answers for such a paragraph. With the 7B and the 1.8B model all of 28 test
  sentences kept their formatting; TranslateGemma 4B kept 9, and the others are translated without it. A warning
  says how many.
- **Runs that look the same are one text**: Word cuts a sentence wherever it was edited or checked for spelling
  (`Format.key`).
- **What is not sent**: numbers, web and e-mail addresses, comments, deleted text of tracked changes. A tab
  separates two texts, such as a heading and its page in a table of contents.
- **On a LingoSmash server** (`--server grpc://...`) the texts go with their formats as numbers, up to 20,000 characters in
  a request (`TranslateDocument` in `../proto`), and the server translates several at the same time. The document itself
  stays here. A server that is busy, or stops and starts again, is asked once more for the texts that have no answer yet.
- **The original with its translation** (`--bilingual`, `report.sk.bilingual.docx`): each paragraph keeps what it has, and
  the translation follows in the same paragraph after a line break (`DocumentFormat.append`). What the file can have only
  once stays with the original alone: a picture, a footnote's number, a bookmark, a comment. A field that shows something
  (a page number, a reference) is a field in both lines; one that counts (`SEQ`, the number of a figure) or belongs to a
  form or another program is plain text in the second, or the next figure would be 3 instead of 2. Tabs are repeated, so
  an entry of a table of contents is whole in both lines. Tracked changes are accepted in the original as well. A
  paragraph with nothing to translate, and one whose translation is the text itself (a name), stays single. The
  document's settings are changed in one point, only here: a line that ends in a line break is not spread over a
  justified paragraph's width. A file without settings gets them (`SettingsPart.kt`). LibreOffice follows that in both
  formats; Word was not there to try it.
- **Refused at the start**: a file with a password, the old `.doc`, a translation that exists already. The translation is written when it is whole. A `DOCTYPE` is refused too, because it could name other files.
- **Time**: a page of 21 texts, 4 of them with formatting inside, took 50 to 60 s on the integrated GPU, the model's start
  included. With Hy-MT3 1.8B it took 17 s through a llama-server and 11.5 s through a LingoSmash server with four slots in front of
  it, word for word the same.

In the window a document is dropped on it, or chosen with **Document…**: see below.

### PDF

`./lingosmash --to sk --document report.pdf` writes `report.sk.docx`: the text of the PDF in Slovak, as a document of
Word's. Its pictures, colours and layout are not in it, and the program says so. A PDF has letters at places of a page
and knows no paragraphs, so there is nothing to put a translation into.

- **Letters to lines** (`document/PdfLines.kt`): PDFBox reads the file; bold, italic, raised numbers of footnotes and
  links to pages and e-mail addresses are kept. A line of Arabic or Hebrew is put in the order it is read in.
- **Lines to paragraphs** (`document/PdfParagraphs.kt`): a line goes on in the next one when the next one's first word had
  no room in it, also over the end of a page. A bigger gap, a line further in, other letters, a list's marker begin a
  paragraph; bigger letters are a heading. Page numbers are left out, and a title on every page is kept once.
- **Paragraphs to a `.docx`** (`document/WordFile.kt`), which is then translated as any other. Rows with the same number of
  columns become a table.
- **Refused**: a scan, which is a picture without letters (it needs text recognition first), a file with a password, one that
  does not allow its text to be copied.
- **PDFBox is kept quiet**: it would log what is odd in a file, characters of the text included, look through every font
  of the system for one that is not in the file, and keep a list of them in the home folder. It gets a logger that
  writes nothing and one font for all, since only the letters are wanted.
- **Time**: reading takes 0.2 s for a page and 1.3 s for the 477 pages of Ghostscript's manual.
- **What it does not get right**: labels inside a figure are small paragraphs of their own, code loses its indent, a cell with
  two lines makes two rows, and a line that stands on the pages at the same place is taken for a running title.
  Chinese and Japanese were not tried with a real file, only how their lines are joined.

## Glossary

```console
$ cat lease.tsv
notice period	výpovedná lehota
landlord	majiteľ bytu
$ ./lingosmash --to sk --glossary lease.tsv "The tenants asked the landlord to shorten the notice period."
Nájomníci požiadali majiteľa bytu, aby skrátil výpovednú lehotu.
```

`--glossary FILE` has the model use your words for a term, in the case the sentence needs, in a text and with `--document`.
The reasons are in `../docs/design/glossary.md`, the measurements in `../docs/research/glossary.md`: with Hy-MT3 7B all of 32
uses of a term came out as the glossary has them, into Slovak and into German; with Hy-MT3 1.8B 29 and 31, not all of them
declined.

- **The file** (`GlossaryFile.kt`): two columns with a tab between them, in UTF-8, as a spreadsheet saves "text with tabs". An
  empty line and one starting with `#` are skipped. A line without a tab, without a translation, with a third column, or with
  a term that is there already is refused at the start, by its number, and so is a file of more than 10 MB. The file is
  for one direction, and the program cannot tell which.
- **Only the terms that are in a paragraph go to the model with it** (`Glossary` in `../core`). A paragraph with none has the
  prompt, and the translation, it has without a glossary.
- **A term is found whatever its endings and its case**: *repository* in "repositories", *výpovedná lehota* in "výpovednej
  lehoty", *Vertrag* in "Verträge". Its last letter may change and up to four may follow, as many as the words have in common
  at most; of *zamestnanec* the vowel before it may go too ("zamestnanca"). Accents do not count. A term inside a longer one
  (*notice* in *notice period*) goes only when it is also elsewhere in the paragraph. Chinese, Japanese and Thai, without spaces
  between words, are searched character by character.
- **What is missed**: a form that changes more than that ("indices", "otca", Russian adjectives as in "арендного договора"),
  and a term written in the plural when the text has the singular. Write the term in its basic form, and another form in a line
  of its own.
- **What is found and is another word**: *tenant* in "tenancy", *customs* in "customer", *notice* in "noticeable". The sentence
  is at times worded otherwise for it.
- **A glossary is for one subject.** A word of it meant otherwise gets the term as well: a large *deposit* of copper became
  *veľkú kauciu medi*, a bail. And a paragraph with terms is at times worded otherwise than without them.
- **Not with TranslateGemma**, which was not trained to use terms, **nor on a LingoSmash server** (`grpc://`), whose requests have no
  place for them: the command line refuses both at the start, the window says that the glossary is not used.
- **In the window** the file is chosen in the settings (`GlossarySettings.kt`), and its path is remembered. The status line names it.
  It goes with what is typed, the popup's text and documents, but not with a text that goes into the second language: the file
  is for the target. It is read again for every text and at the start of every document, so that a change in your editor counts
  from the next translation on; a text that stands already is translated again when it changes, or when the file is chosen
  again. A file that is no glossary is not taken; one that is gone or broken later fails the translation, which says why, rather than
  leave the terms out unsaid. Whether a text is in the target already shows when the model copies it, and with its terms it
  would not: so the first words of a text with a term are asked for without them first, which took 0.3 s more with Hy-MT3 1.8B
  on the GPU here. With TranslateGemma or a LingoSmash server the text is translated without it, and the status line and
  the settings say so.
- **The terms are your text**: nothing prints them, and `-v` says only how many there are and how many texts had one. They go
  where the text goes, so also to a llama-server you name.

## Desktop window

`./lingosmash-ui` opens a window with two panes: the text on the left, its translation on the right,
their languages above them (each a list of the model's 102 languages under a search field, which has the focus
as the list opens: typing narrows it, Enter takes the first language left). The text's language says "Detect
language" with Hy-MT3 until one is chosen from its list, where "Detect language" stays the first entry; the
choice lasts until the next one and is not kept between starts. While it detects, the picker names what the
model took the text for ("Slovak · detected"): a translation does not tell, so Hy-MT3 7B is asked in a second,
short prompt once the translation stands, and the name follows some 0.4 s later (asked about 24 texts it named
23; Hy-MT3 1.8B, right 13 times, is not asked). A swap then goes back into that language. A chosen language that is the target sends
the text to the second language at once, and with one that is not, a translation that copies the text is
shown as the model's answer, not taken for text already in the target. The text is
translated while it is typed, half a second after the last key; a translation that is under way for an older
text is given up at its next token. Another text (pasted, copied twice, swapped) or another language empties
the translation and its note at once, not when the first new words come a second later; typing keeps what is
shown until then. The model is loaded once and stays loaded, on the GPU if there is one, so
a sentence is there in about a second. `target/ui-screens/*.png` shows the screens: `ScreenshotTest` draws
them without a display.

- **Swap.** The arrows between the languages exchange the two sides: the translation becomes the text and goes
  into the language the text was in, and the language of the translation becomes the second language, so that a
  second click goes back. A source that is known (TranslateGemma's, or one chosen for Hy-MT3) changes places
  with the target. Hy-MT3 does not say which language it found: the text is taken to be in the second language, which is right for someone who moves
  between two, unless its translation went there because the text already was in the target. With no text the
  arrows exchange the languages alone; while a translation is under way, and after a failure, they wait.
- **Brand.** The window wears the brand kit of `../branding/`: its colour tokens (`Brand.kt`; `BrandTest` keeps
  them equal to `../branding/colors.css`), the symbol and the name above the panes, the orange accent once, on
  Copy. Light or dark follows the desktop: Compose cannot tell on Linux, so the window asks the freedesktop
  settings portal (`org.freedesktop.appearance color-scheme`, as KDE Plasma 6 and GNOME answer it); `--theme
  light|dark` decides by hand. The window's icon is the brand's app tile, the tray's the symbol in its colours
  on every system; `--tray-icon mono` puts it in one colour instead (ink on a light panel, white on a dark one).
  The icons are the SVGs of `../branding/`, copied into the jar by the build and drawn by Skia. The one-colour
  symbol is made from `symbol.svg`: both shapes in the one colour, the base cut along the outline of the L by a
  mask, so that a thin gap shows where the colours change in the full symbol (12 of its 320 units: at the 32
  pixels Plasma draws a tray icon with at a scale of 1.6, a little over one).

- **Menu.** The button at the top right, on every screen (also during a download, and when the model could
  not start), opens what can be done, one line each: **Settings…**, **Check for updates…** (in a distribution)
  and **About LingoSmash**, which shows the version, the licence and the source; a newer version leads the list
  ("Update to LingoSmash X"). What can be chosen is in the settings, not in the menu.
- **Settings.** A dialog of two pages (`SettingsDialog.kt`); a choice counts at once and is remembered (Java's
  preferences: `~/.java/.userPrefs` on Linux, the registry on Windows), and there is nothing to save. *General*
  has one row per setting: the interface language (see Languages), the form of address (Hy-MT3 only), the glossary (its
  file, see "Glossary"), the
  language for text that already is in the target, what Ctrl+C+C opens (a popup or the window), whether translated documents keep the original, and whether to look for new versions daily (in a
  distribution). *Models* begins with where translations are made, on this computer or by a server (below), and
  lists the models with how each would run on this computer ("Runs well here, about 17
  tokens/s", "Slow here", "Needs more memory than this computer has"), whether it still has to be downloaded,
  and Remove with the space it frees at every downloaded one but the one loaded. Another model is loaded in
  place of the current one at a click, downloaded first if needed; a download under way for the model it
  replaces stops (what arrived is kept), and the new model takes over the text and the languages. A model that
  cannot run here cannot be chosen. The model chosen is used at the next start, unless `--model`,
  `$LINGOSMASH_MODEL` or a llama-server decides; so is the target language chosen last, in the window or the
  popup (at the first start it is the system's language). **Check this computer**, under the models, shows the measurements of `lingosmash --check`
  and what to do: the best model that runs well here, else a faster computer in one's own network running
  llama-server (see "A llama-server").
  Of a model that does not run here it tells why in the window's language: the memory or the disk space it needs,
  or how slow it would be. The command line's longer sentence, with what to do, stays English.
  What is longer than its dialog, a page here or the check, shows a scrollbar that stays in view and fades at the
  edge where it goes on (`Scrolling.kt`).
- **A server in the settings.** *Models*, *Translate with: A server* asks for an address, as `--server` takes it,
  and the API key if the server wants one (`ServerSettings.kt`). Connect asks the server first: only one that
  answers takes the place of what translates now, and else the page says why not. *This computer* goes back to the
  model chosen last, at once. The window starts with the server again, unless `--server`, `--model` or their
  variables name something else for that start; one that does not answer then leaves the window with the reason
  and a button to the settings. Address and key are kept with the other settings, **the key in clear text**: on
  Linux in a folder only the user can open (`~/.java/.userPrefs`, mode 0700), on Windows in the user's registry,
  on macOS in the user's preferences. A key that must not be stored goes into `$LINGOSMASH_SERVER_KEY`, with
  `--server`. The command line does not read the window's settings.
- **Languages.** The window, its dialogs, the popup and the tray's menu speak the website's eleven languages:
  English, French, German, Slovak, Czech, Swedish, Danish, Norwegian (Bokmål), Simplified Chinese, Japanese and
  Korean. *Default*, the first entry of
  *Interface language* in the settings, is the system's language (on Linux from `LC_ALL`, `LC_MESSAGES` or
  `LANG`), English where the window does not speak it; another choice counts at once, also in the dialog it is
  made in and in the tray's menu, and is remembered. Numbers take the language's decimal mark, and French its
  octets (`5,1 Go`), as the website writes them; Chinese and Japanese end a sentence with
  their own full stop and no space. The texts are Kotlin (`i18n/`): each language implements
  `Texts`, so that a text missing in one does not compile, and words its sentences whole, with its own plurals
  (`1 znak`, `3 znaky`, `5 znakov`). What the window passes on from the code it shares with the command line
  stays English: a failure's message, the device a model runs on, the labels of
  the files it offers to free. So do the command line, `--help` and what `-v` logs. The languages to
  translate between have their names in the window's language too, small in a sentence ("Už je to slovenčina,
  preto angličtina") and with a capital in a list ("Nemčina"); English keeps the models' own. They are CLDR's, as
  the JDK has them, written into tables (`language-names-*.tsv`) by `scripts/LanguageNames.java`: a distribution's
  runtime is linked without the JDK's locale data and would name German "German" in Slovak. A list finds a
  language by the name shown or its English one, with or without accents ("cestina"), and sorts by Unicode's
  root collation, which keeps "Čeština" by "Cebuánčina" with or without that data; Chinese names stand in Unicode's
  order, not by pinyin.
- **Chinese, Japanese and Korean.** Chinese is taken from the system by its script: `zh-CN`, `zh-SG` and `zh-Hans-*`
  are Simplified; `zh-TW`, `zh-HK`, `zh-MO` and `zh-Hant-*` get English until the window speaks Traditional Chinese,
  not the other script unasked. The three need a font of the system's: the window brings none (it would be tens of
  megabytes), and Skia draws a box for a letter that no font has, in a translation as well. Windows and macOS come
  with such fonts; on Linux they are a package, such as Noto Sans CJK. The window asks Skia for a few letters of each
  language (`InterfaceLanguage.hasFont`): one it finds no font for is not in the list, and a system in that language
  gets English, because nobody could read the way back out of a window full of boxes. The settings name the languages
  left out, in the language the window speaks ("No font on this computer for Japanese, Korean"). A font installed
  counts from the next start.
- **Fit note.** After a known model is loaded, the engine measures the computer once (half a second, on its
  own thread) and judges the model as `--check` does. When it is slow here, too slow or too big for the
  memory, the status line under the panes says so, with a link to the check; a model that runs well gets no
  note. The note leaves out the free memory, which the loaded model itself has just taken.
- **Size.** Under KDE Plasma on Wayland, Java's window gets the screen at full resolution and the desktop's
  scale only as the X resource `Xft.dpi`, which Java ignores; OpenJDK on Linux also accepts only whole
  numbers for `sun.java2d.uiScale`. The window therefore reads `Xft.dpi` (`DesktopScale.kt`) and draws its
  content that much larger (1.6 here, from 153 dpi); `--scale` sets the factor by hand.
- **Drawing while a translation comes.** The whole text is laid out and the window drawn anew for each change, so the
  translation is shown every 60 ms (`TranslatorModel`) and not after every token, and the bar above it goes in ten steps
  a second (`BusyBar.kt`) where Material's slides, drawn for every frame. For 773 characters into Slovak at 60 tokens/s
  (Hy-MT3 1.8B on a llama-server, so that the window's process does little else; whole screen, 2880 x 1800, KDE Plasma
  through XWayland) the window took 53 % of a core for the first translation after its start and 18 % once Java had
  warmed up; with both it takes 30 % and 12 %. Neither is enough alone.
- **Errors** in the window appear in Compose's error dialog and on standard error.
- **Documents.** One or more `.docx`, `.odt` and `.pdf` files dropped anywhere on the window, or chosen with *Document…* (the
  system's own dialog), are translated into the language above the right pane, one after the other, each into a new
  file next to it: `report.sk.docx`, or `report.sk-2.docx` when there is one already. With **Keep the original in translated documents** in the settings, those given from
  then on have both languages, as with `--bilingual`, in `report.sk.bilingual.docx`. Each has a row under the panes
  with its progress and **Stop**, then **Open** and **Show in folder**, or why it failed and **Try again**; the row also
  says how many paragraphs lost their formatting or are not translated to their end, and that of a PDF it is the text only. Stopped, a document leaves no
  file. A text typed meanwhile goes first: the document's paragraph under way stops at its next token and is begun
  again after it. On a LingoSmash server neither waits: the document has a connection of its own. A document that already is in the target goes into the second language: the start of its longest
  paragraph is translated first and shows it, as a typed text does. Another model chosen before a document is finished
  ends it, and Try again starts it with the new one. Closing the window to the tray lets documents go on, and the tray
  tells of each that ends while the window is hidden (see Tray icon); Quit does not
  wait for them. There is no library for the window's part of this: Compose takes the drop, AWT opens the dialog, and
  `Desktop` or `xdg-open` the file. Tried with a real drag from another program, the dialog and both buttons on a
  virtual X display (Xvfb, icewm); not under Wayland, on Windows or macOS.
- **Tray icon.** Closing the window or Esc hides it; the icon in the system tray brings it back and has a
  menu (open, translate the clipboard, in a distribution check for updates, quit). Without a system tray, closing ends the program. The icon and
  its menu are the system's own where it has a way for that, as JetBrains Toolbox does it (its jars show it:
  dbus-java on Linux, its own Win32 tray on Windows): on Linux a StatusNotifierItem with a `com.canonical.dbusmenu`
  menu on the session bus (`LinuxTray.kt`, dbus-java, pure Java over the JDK's Unix sockets), which Plasma
  (or GNOME's AppIndicator extension) draws in its own style and scale; the middle button translates the
  clipboard. On Windows an icon in the notification area with a Win32 menu (`WindowsTray.kt`:
  Shell_NotifyIconW, TrackPopupMenu, a hidden window whose window procedure is an FFM upcall), which Windows
  draws. Compose's tray, AWT's, is what remains on macOS (a native menu there) and wherever the system's own
  cannot start (no StatusNotifierWatcher on the bus; the experimental native window): AWT draws its menu
  itself, with Java's fonts, on Linux through XEmbed and xembedsniproxy. `LinuxTrayTest` runs the Linux tray
  on a bus of its own with a stand-in watcher; on Plasma here `busctl` read its icon and menu, and its Quit
  ended the window; the build on GitHub starts the Windows tray, has it show a message and clicks its icon (`--smoke-test-tray`).
  **A document that ends while the window is hidden** is told of in a message: its name, and where the translation is or that there
  is none. Why it failed is said in the window only: the desktop keeps its messages, and an error may quote the document. On
  Linux the desktop's notifications show it (`org.freedesktop.Notifications`, on the tray's connection to the bus),
  on Windows the tray's icon (`Shell_NotifyIconW`), elsewhere Compose's tray, which is AWT's. A desktop without
  notifications shows nothing. On Windows the build on GitHub sees only that the system takes the message; on macOS, and with
  AWT's tray on Linux, it was not tried.
- **Ctrl+C+C** (Cmd+C+C on macOS). Copying the same text twice within 0.9 s shows its translation in a small
  popup (`TranslationPopup.kt`): borderless, above the other windows, a tool window without a button in the
  taskbar, with both languages (the text's as in the window), the window's arrows between them (see Swap),
  the translation as it comes ("Translating…" until its first words, never
  the translation of the text before), **Copy** (copies it and closes the popup) and
  **Open in window** (the window, with the same text and translation: both show one `TranslatorModel`). Esc,
  its close button, or a click elsewhere closes it. Its top bar moves it and the grip in its lower right corner
  resizes it; the size is remembered. It comes up by the mouse on Windows, macOS and X11 (on the
  mouse's other side at a screen's edge); under Wayland a program learns where the mouse is only over its own
  windows, so there it comes up in the upper middle of the screen. Windows 11 rounds its corners
  (`DwmSetWindowAttribute`). The settings' "Ctrl+C+C opens" switches to the whole window instead, and the
  choice is remembered. On Plasma here two `wl-copy` of a Slovak sentence brought the popup up, 701 x 430 pixels
  at a scale of 1.6, with the translation 0.2 s later; the build on GitHub checks on Linux (X11), Windows and macOS that
  two copies bring it up (`--smoke-test-double-copy`). A program cannot watch the keyboard of other windows under Wayland, and needs not to elsewhere:
  `DoubleCopy.kt` watches the clipboard. On Linux under Wayland with `wl-paste --watch` from wl-clipboard; under X11
  over a connection of its own to the X server, which tells of every new owner of the clipboard (the XFixes
  extension; the system's `libX11.so.6` and `libXfixes.so.3` by FFM); on
  Windows and macOS through the number the system gives every change of the clipboard
  (`GetClipboardSequenceNumber` of user32, `changeCount` of `NSPasteboard` through the Objective-C runtime,
  both by FFM), looked at 25 times a second, the text read when it changed. A program takes the clipboard anew
  with each Ctrl+C, also for the text it has there already: one event for each press, seen with real key presses in a
  GTK 3 and a Qt program, with Java's clipboard and with `xclip`. Reading the text took AWT 60 to 570 ms there, so the second
  press can come before the first text is read; Qt then refuses the older request, and the text is read once more.
  When other text was selected between the two (the X server tells of that too), they are no pair.
  A Wayland session without `wl-paste` is not watched through its X server (XWayland): whether that one hears of a
  copy made in a Wayland window was not tried. When the X server goes away, Xlib ends the window, with this
  connection or without it: AWT has one too. The build on GitHub checks Ctrl+C+C on
  Linux under X11 (Xvfb), Windows and macOS: the window's `--smoke-test` with the hidden `--smoke-test-double-copy` copies a text twice,
  300 ms apart, and must see it. Under Wayland it was tried by setting the clipboard twice with `wl-copy`. Under X11 (Xvfb) two
  real key presses, 100 to 500 ms apart, in KWrite and a GTK 3 program brought the popup up 9 times of 9, and
  two with other text selected in between 0 of 8. Not tried: real key
  presses under Wayland, on Windows and macOS, and X11 with a clipboard manager. `--no-double-copy` turns it off.
- **New versions.** In a distribution, the window asks once, when the translator is first ready, whether to
  look for new versions; with a yes it asks GitHub once a day (`releases/latest/download/update.json`, with
  nothing in the request but `lingosmash/VERSION` as its user agent) and says "LingoSmash 0.3.0 is
  available" in the status line, a link to the release's page; the menu and the tray's menu have "Check for
  updates…" (the tray's brings the window up to say what it found), the settings "Look for new versions daily". The answer counts only with its Ed25519 signature (`update.json.sig`) by a key the
  app carries (`Updates.KEYS`, checked by the JDK); the release workflow makes it with the secret
  `UPDATE_SIGNING_KEY`. `lingosmash --check-update` asks the same on the command line, which never asks by
  itself. **Update to LingoSmash X** (the status line, the menu, or the dialog of "Check for updates…")
  downloads the release's archive for this computer into the cache (`~/.cache/lingosmash/updates`,
  `%LOCALAPPDATA%\lingosmash\updates`, `~/Library/Caches/lingosmash/updates`), checks its size and SHA-256
  against the signed `update.json`, unpacks it there and starts the new version's own installer, the command
  `update.json` names, and the window ends. The new version waits for it to end, moves the installation aside,
  copies itself in, starts from there, and removes the old version and the download once it runs; if it does
  not come up within two minutes the old version is put back and started, and says why
  (`Installer.kt`, `Archives.kt`, `../docs/design/auto-update.md`). Models and settings are outside the
  installation and stay. A copy in a folder it cannot write, or one macOS runs from a read-only place, offers
  the download page instead. Every build tries it on Linux, Windows and macOS: `scripts/update-smoke.sh`
  installs the build over an unpacked copy of itself, offered as 99.0.0 with a test key; here 0.0.1 updated
  itself to 0.0.2 that way.
- **One window.** A second start hands its request over a Unix socket to the first and exits:
  `./lingosmash-ui --clipboard` translates the clipboard in the running window (a command to bind to a
  keyboard shortcut of the desktop), `--hidden` starts in the tray only, `--quit` ends it, `-v` reports what
  happens on standard error. Requests are taken from the start, also while the model downloads. The socket
  is in `$XDG_RUNTIME_DIR`, else in a folder of the user's own (mode 0700) in the temporary directory; an OS
  lock decides which of two starts at the same moment becomes the window.
- **`--smoke-test FILE`** starts a window of its own (without the socket and the clipboard), translates a
  Slovak sentence once the model is ready, writes `ok: <translation>` or `failed: <why>` to FILE and exits
  with 0 or 1: the check of a packaged window, which on Windows has no console to report to.

The sources are in `src/main/kotlin/eu/hlavki/lingosmash/ui`: `TranslationEngine.kt` (the loaded model on its own
thread, a translation as a cancellable coroutine), `TranslationSide.kt` (how it translates: over a generator, or
by a LingoSmash server), `TranslatorModel.kt` (what the window shows, without
drawing; `TranslatorModelTest` drives it with a fake engine), `TranslatorScreen.kt` (the Compose screen), `BusyBar.kt` (the bar of a translation under way), `Documents.kt` (the
documents given to the window, without drawing), `DocumentRows.kt` (their rows, and the drop), `DesktopFiles.kt` (the
system's dialog, and what opens a file, a folder or a page),
`WindowMenu.kt` (the menu, the check and about dialogs, and the advice they give), `SettingsDialog.kt` (the
settings), `Scrolling.kt` (a dialog longer than its room), `ServerSettings.kt` (this computer or a server, as they choose it), `GlossarySettings.kt` (the file with the user's terms), `WindowSettings.kt` (what is remembered), `UiMain.kt` (the start: what ends before there is a window, and
what the window is made of), `UiOptions.kt` (the command line), `TranslatorApp.kt` (tray, window and popup put
together, and the requests they answer), `TranslatorWindows.kt` (which of the two windows shows, and the windows
themselves), `SelfUpdate.kt` (the window's steps of an update), `SmokeTest.kt`, `OrganisationWatch.kt` (what the organisation sets, while the window runs), `LastWindow.kt` (the last words of a program that ends), `Brand.kt`, `SingleInstance.kt`,
`DoubleCopy.kt`, `DesktopScale.kt`. The words of the window, its dialogs, the popup and the tray's menu are in
`i18n/`: `Texts.kt` (every text, as a member each language implements, and how a language writes numbers),
`English.kt`, their source, a file for each other language (`French.kt`, `German.kt`, `Slovak.kt`, `Czech.kt`,
`Swedish.kt`, `Danish.kt`, `Norwegian.kt`, `ChineseSimplified.kt`, `Japanese.kt`, `Korean.kt`), `InterfaceLanguage.kt` (the eleven, and `WindowLanguage`, the
one the window speaks) and `LanguageNames.kt`, which reads the tables of the languages' names. The state classes
keep what happened and word it when it is read.

Compose is built with Maven here, which its makers do not support; what it took is in `pom.xml`: Google's
repository for the androidx artifacts, the `-desktop` artifacts named directly (through the plain names Maven
gets the Android ones), one pinned version where two artifacts demand different exact versions, and the
Compose compiler plugin given to the Kotlin compiler as a file. `./mvnw -pl app -am package` (in the
repository root) makes two jars from the same
classes: the command line's, without the window and without Compose (also what `build-native.sh` compiles),
and `...-ui.jar` with everything.

## GPU or CPU

`./get-llama.sh` installs llama.cpp's CPU backends and its Vulkan backend, and llama.cpp chooses when the
model is loaded (default device selection in `src/llama.cpp` of v1.2.0): it loads every backend library of the
directory; it uses a discrete GPU if there is one, an integrated GPU only if there is no discrete one, and
otherwise the CPU, with the best of the 14 CPU variants for the processor. Vulkan covers Intel, AMD and
NVIDIA GPUs through their drivers (`libvulkan.so.1`). `--cpu` uses the CPU in any case, `--info` shows the
devices, and `LLAMA_BACKEND=cpu ./get-llama.sh` installs no GPU backend at all (28 MB instead of 41).

On the integrated GPU here (Intel Arc B390, Mesa 26.2) the paragraph ran at 14.3-16.8 tokens/s against
8.6-9.5 on the CPU, in a process of about 0.2 GiB, as the model is in GPU memory. The choice is by what is
there, not by speed: the same GPU with the older Mesa 25.2 of Ubuntu 24.04 gave 8.0 tokens/s in one run.
Without a usable GPU the CPU is used, silently: that was run in containers without `libvulkan`, with it but
without a driver, with only Mesa's software Vulkan, and with a libstdc++ too old for the Vulkan backend.
CPU and GPU translations can differ in single words: the arithmetic is not bit-identical, and greedy
decoding turns a tiny difference into another word. The quick-start sentence begins `Schôdza bola presunutá`
on the GPU, `Zasadnutie bolo presunuté` on the CPU.

## A llama-server

For a computer too small for the model, the model can run on another one, in llama.cpp's own server:

```console
other$ llama-server -m Hy-MT3-7B-Q4_K_M.gguf --host 0.0.0.0 --port 8080 -c 4096
here$  ./lingosmash --server http://other:8080 --to sk "Good morning"
here$  ./lingosmash-ui --server http://other:8080
```

`LINGOSMASH_SERVER=http://other:8080` does the same for every start (an explicit `--model` still runs here),
and `LINGOSMASH_SERVER_KEY` carries the server's `--api-key`; it is not an option, so that it does not show in
the process list. lingosmash sends the server the prompt it would give llama.cpp here, as tokens: it has the
three parts tokenized by `POST /tokenize` (the same rules for special tokens as here), joins them and lets
`POST /completion` continue them greedily (`temperature` 0, `top_k` 1), streamed, so the text appears token by
token. The server's chat formatting plays no part, and the translation is the one the model gives here: the
Hy-MT3-1.8B examples came out word for word the same through a llama-server b13368 as from the libraries.
Paragraphs, languages, limits and the prompt profile (from the chat template in the server's `/props`) work
as here; the context is the server's per request, its `-c` divided by its `-np`. No cached prompt is reused
(`cache_prompt` false): part of a prompt evaluated in another batch can change a word. The window cancels a
translation whose text has changed by closing the connection at once, which stops the server's work on it; an
answer that sends nothing for 2 minutes (a connection a suspend left half open) is given up. Over `http://`
the text and the key travel unencrypted: use `https://` (a reverse proxy in front of llama-server) anywhere
but a trusted network.

`LlamaServer.kt` is the client, with the JDK's HTTP client and org.json; `Generator.kt` is what the translator
needs from either side. `LlamaServerTest` and `ServerEngineTest` run against `FakeLlamaServer`, which answers
in the format of the real one, read from llama-server b13368. The model's server can also be the one any
llama.cpp build or package brings (`llama-server` is in the same release archive as the libraries).

## A LingoSmash server

The LingoSmash server ([`../server`](../server/README.md)) stands in front of llama-servers with API keys, a rate
limit, several slots and several llama-servers, and translates itself, with the code this program has. The
command line takes it with the same option, its address with `grpc://`:

```console
here$  ./lingosmash --server grpc://other:8070 --to sk "Good morning"
here$  LINGOSMASH_SERVER_KEY=... ./lingosmash --server grpcs://translate.example.com --to sk "Good morning"
```

`grpc://` is plain HTTP/2 (port 8070 when none is given), `grpcs://` a TLS proxy in front of the server (443);
an address with a path is a usage error. `LINGOSMASH_SERVER` and `LINGOSMASH_SERVER_KEY` work as with a
llama-server; the key goes as a bearer token in the call's metadata. A request carries the text and the wishes
(`--from`, `--to`, `--formal`/`--informal`, `--no-context`, `--max-tokens`), not a prompt: the server's `core/`
prompts its model, so a sentence gets the same translation as from the llama-server behind it (the build on
GitHub checks that word for word). `--profile` is a usage error, since the server prompts its model itself.
What differs from a llama-server: a request has at most 20,000 characters, the server's keys and rate limit
decide who may ask, a paragraph too long is refused when its turn comes (the paragraphs before it are written
already), and `--stats` tells the generated tokens, the first piece and the whole time. A server that is busy says
when to come back, and the program does, for up to ten minutes; one that is stopped and started again gets the text
again for up to a minute. The command line says so on standard error. A translation that broke off in the middle
starts again in the window, up to three times; the command line has printed its words already and ends with exit code 1.
A refusal is the server's own sentence and exit code 1; what the command line knows before calling stays a usage error (2).
Over `grpc://` the text and the key travel unencrypted, as over `http://`.

A server older than this program (0.4.0 and before) ignores the form of address, the second language, the
question which language a text is in, `--no-context` and `--max-tokens`, without a word. The program tells it by
what the server says of its model: GetServerInfo's `takes_formality` and `detects_source_language`, which a
server of today sets for Hy-MT3 and an old one does not have (`LingoSmashServer.isOutdated`). The command line
then warns when a run asks for one of them, `--info` says so after the version, and the window adds "The server is
out of date: some settings have no effect" to its status line. With TranslateGemma, which takes neither, an old
server cannot be told.

`LingoSmashServer.kt` is the client: grpc-java with its OkHttp transport and protobuf's lite runtime, the
contract's classes generated from `../proto/lingosmash/v1/translator.proto` at build time by
`io.github.ascopes:protobuf-maven-plugin` (protoc and grpc-java's generator come from Maven Central, as the
server's build gets its protoc). protobuf reads memory through `sun.misc.Unsafe`, which Java 24 and later warn
about on standard error unless it is allowed: every launcher passes `--sun-misc-unsafe-memory-access=allow`.
`LingoSmashServerTest` and `LingoSmashServerCliTest` run against `FakeLingoSmashServer`, a gRPC server of
grpc-okhttp's own.

The window takes the same address (`./lingosmash-ui --server grpc://other:8070`). Its engine then has no model
of its own and no prompts to make: one call per translation, with the text, the form of address, the second
language and, while the source is detected, the question which language it is in, all answered by the server
(`TranslationSide.kt`: `OverGenerator` for a model here or a llama-server, `ByLingoSmashServer` for this). The
status line names the server ("LingoSmash server other:8070"), and the note's time is the window's own, from the
request to the last piece, a stopped copy and the server's question included. A new text cancels the call, and
the server stops its llama-servers. `LingoSmashEngineTest` drives the engine against the fake; the build on
GitHub runs the window's smoke test through a real server.

A document goes to the server as well ("Documents"). A server older than that call says so: "it needs an update".

## Settings an organisation sets

An administrator can set, for a whole computer, how LingoSmash translates there. The command line and the window read it
at their start, and it goes before their options, their environment variables and the window's settings. **A window that is
running** reads it again once an hour, and when LingoSmash is started or its icon clicked meanwhile. When something else is
set by then, it starts itself again, without the text in it; a document under way is finished first, and the change waits for the next look. A build of the
sources cannot start itself: it says so and ends.

This is LingoSmash Enterprise, the paid part, whose code is in [`../ee`](../ee/README.md) and not under the AGPL. **The
settings need a LingoSmash server of the organisation with a licence**: `Server` must be there and name one, `grpc://` or
`grpcs://`. The licence is on that server only (`LINGOSMASH_LICENCE`, see [`../server`](../server/README.md)); a computer has
none. The key that signs licences is in the app from 0.9.0 on; an older app takes every licence for none.

| Name | Value | What it does |
|---|---|---|
| `Server` | the address of a LingoSmash server, `grpcs://host` or `grpc://host:8070` | The program translates with this server. Needed with every other setting. It takes the place of `--server` and `LINGOSMASH_SERVER`; the command line warns when `--server` names another |
| `LocalModels` | `0` | No model runs on this computer and none is downloaded: `--model` and `LINGOSMASH_MODEL` are refused (exit code 2) |
| `ModelDownloads` | `0` | Models are not downloaded. One that is there runs; one that is not is refused, with the folder it was looked for in |
| `Updates` | `0` | The program does not look for a new version, does not ask whether it should, and does not install one |
| `Version` | a version, `0.9.0` | The only version the program looks for and installs, in place of the latest. Not together with `Updates` `0` |

`1` is the same as not set. Without `LocalModels` `0` a model that is named, with `--model` or `LINGOSMASH_MODEL`, runs on this
computer in place of the server; what is not named translates there. The licence is asked for either way.

With `Version` an organisation keeps its own pace. The window looks for that version once a day, without asking whether it
should, and offers it when it is newer than the one that runs; installing it stays the user's click. A release that is
newer still is offered nowhere. It never goes backwards: an older version is no update, and going back is a new
installation. A version that was never released is said by the check, and stops nothing.

- **Windows**: strings (`REG_SZ`) and DWORDs in the registry, under `HKEY_LOCAL_MACHINE\Software\Policies\LingoSmash`,
  with Group Policy, Intune, or as an administrator:

  ```bat
  reg add HKLM\Software\Policies\LingoSmash /v Server /t REG_SZ /d grpcs://translate.example.org
  reg add HKLM\Software\Policies\LingoSmash /v LocalModels /t REG_DWORD /d 0
  ```

- **Linux**: `/etc/lingosmash/policy.json`, a file and a folder that belong to root and that nobody else may write
  (`chown root`, `chmod go-w`); every user must be able to read them.

  ```json
  {"Server": "grpcs://translate.example.org", "LocalModels": 0, "Updates": 0}
  ```

- **macOS**: the managed preferences of `eu.hlavki.lingosmash`, which a configuration profile sets. Only a value that is
  forced counts, not one of `defaults write`. A string, an integer or a boolean (`false` is `0`). Names
  count in small letters too, as on the other systems.

`lingosmash --info` says what is set, and names what this version does not know:

```console
$ lingosmash --info
Set by your organisation (Example s.r.o., licence until 2027-12-31): the server grpcs://translate.example.org, no model on this computer, no updates
```

**The licence.** At its start the program asks the server for it, as it asks every LingoSmash server what it is, with the
user's API key and for 5 s at most, and checks its signature and its day itself:

| The server | The program |
|---|---|
| gives a valid licence | obeys the settings; `--info` and the window's settings name the organisation and the last day |
| gives one that ran out, by the computer's clock | obeys them, and says when it ran out: a late invoice stops nobody |
| gives none, a damaged one or one signed by nobody known | stops (exit code 1) |
| does not answer, or not to this API key | obeys them, and says that the licence could not be checked; the window asks again once the server answers |

`Server` missing, or naming a llama-server, stops the program in the same words:

```console
$ lingosmash --to sk "Good morning"
lingosmash: the settings of your organisation need a LingoSmash server with a licence of LingoSmash Enterprise: Server is not set (see https://lingosmash.app)
```

Nothing of the licence is kept on the computer between starts.

A setting that cannot be understood, a `policy.json` that others can write, or settings that cannot be read stop the
program with the reason (exit code 1): going on as if nothing were set would do what the organisation forbade. Only
`--help` and `--version` do not look at them.

**What it does not do.** It makes the organisation's way the only one in this program. It does not stop a user who runs
another program, or a copy of this one that was built without it, and it is no protection of the texts. Everybody who
uses the computer can read these settings, so a server's API key is not among them: each user has it in
`LINGOSMASH_SERVER_KEY` or in the window's settings.

**In the window** the settings show what is set as text, with *Set by your organisation* under it: the server's address,
beside which only the key can be typed; no choice of this computer and no models where none may run; no new versions to
look for, or the one version, also in a build that never looks. Where models are not downloaded, one that is not here
cannot be chosen, and none is offered for removal, since it could not come back. A server that is set is the one the
window starts with, whatever was chosen last, and a key that was typed for another server is not sent to it. Settings that
cannot be understood, or a server without a licence, end the start with a window that says why: started from the desktop,
nobody sees standard error.

`ManagedSettings.kt` has the settings and what they refuse. In `../ee`, `WindowsRegistry.kt`, `MacPreferences.kt` and
`PolicyFile.kt` read them, `Licence.kt` checks a licence and `OrganisationPolicy.kt` asks the server for it; the reasons are
in `../docs/design/managed-settings.md` and `../docs/design/enterprise.md`. `ManagedSettingsTest`, `PolicyFileTest` and
`MacPreferencesTest` read made-up settings. `OrganisationPolicyTest` has every row of the table above against a fake LingoSmash
server, on the command line and in the window, with licences signed by a key of its own; `ManagedCliTest` runs the command
line with settings and `ManagedWindowTest` the window's engine, its settings and `OrganisationWatch.kt`, which looks for
changes. The build on GitHub sets real ones on all three systems: without a server, with one that does not answer, and on
Linux with a LingoSmash server that has no licence or a bad one. A good one is tried only where the repository has a
licence in its secret `LINGOSMASH_CI_LICENCE`.

## Distribution

Every platform gets the same shape: one jpackage application (`--type app-image`) with two launchers on one
Java runtime, `lingosmash` (the command line) and `lingosmash-ui` (the window), both starting from the
window's jar, which holds the command line too. The runtime is linked by jlink from Eclipse Temurin's jmods
of the building JDK's version, downloaded once by `scripts/jmods.sh` (openSUSE's JDK has no jmods and cannot
link from its own runtime, and this way the runtime is the same OpenJDK whatever JDK builds it), with only
the modules `jdeps` finds in the jar (`java.desktop` for AWT, `java.net.http` for the download, ...).
llama.cpp goes in as jpackage's app content. No model: the first translation downloads it. No Java, Docker or
this project is needed where it runs.

**Linux.** `./make-dist.sh` makes `dist/lingosmash-linux-x86_64` (142 MB) and `lingosmash-linux-x86_64.tar.gz`
(88 MB): jpackage's `bin/` and `lib/` (the jar in `lib/app`, the runtime in `lib/runtime`, llama.cpp in
`lib/native/lib`), links `lingosmash` and `lingosmash-ui` at the top, `README.txt` and `LICENSE`. The
launchers set `lingosmash.home` to `$APPDIR/..`, the folder that holds `native/`. It needs Linux on x86-64 with
glibc 2.34 or newer, `libstdc++.so.6` and `libz.so.1`, and uses a GPU where `libvulkan.so.1` and a driver are
installed. The script adds `libgomp.so.1` from Ubuntu 22.04's package (a pinned file from Launchpad, its
SHA-256 checked): a minimal Debian or Ubuntu has none, and this copy needs only glibc 2.34, where a newer
distribution's needs more. In fresh containers it translated on Ubuntu 22.04 and 24.04, Debian 12, Fedora,
AlmaLinux 9 (glibc 2.34) and Arch; Ubuntu 20.04 (glibc 2.31) and Alpine (musl) cannot start it. From a copy
here: `lingosmash --version` in 0.19 s.

### Native executables (GraalVM, not released)

`./build-native.sh` compiles the command line with GraalVM native-image into `target/lingosmash` (64 MB,
`--help` in 5 ms); `./build-native-ui.sh` the window into `target/native-ui`; `NATIVE=1 ./make-dist.sh` makes
`dist/lingosmash-linux-x86_64-native` of both, beside `native/lib`. They were the Linux distribution until the
switch to jpackage, and are kept working, but built on GitHub only when asked (see "Builds on GitHub"); the
releases carry the jpackage distributions. Measured with the window's `--smoke-test` (start, Hy-MT3-1.8B on
the GPU, one translation, minus the test's 2 s pause): 0.6 s and 240 MB at the peak, against 0.9-1.2 s and
410 MB for jpackage's window.

What the window reaches through reflection and JNI (Skia's library, AWT, fontconfig) is in
`native-ui/reachability-metadata.json`, recorded by GraalVM's tracing agent during `--smoke-test` on this
KDE Plasma desktop (OpenGL) and on a virtual display in a container (software rendering);
`TRACE_MODEL=FILE.gguf ./build-native-ui.sh` records it again. `native-ui/by-hand/` adds what a recording
catches only for the options of its run: picocli reads every field of the window's options, so all of them
are registered by hand (an option added without a new recording once failed the build on GitHub this way).
The test also measures a text with AWT's fonts, which the tray menu is drawn with. Getting it to run took
three things in the code: the program sets `java.home` to its own folder when there is none (AWT's fonts
look there, Skia loads `lib/libjawt.so` from there, which the script copies from the GraalVM), takes `$HOME`
when `user.home` is "?" (a user without a passwd entry: a native image does not fall back to `$HOME` as the
JVM does, and AWT's font cache and Skia's unpacked library live there), and draws its icon's "L" as two
rectangles, not as text. `Locations.homeOf` finds `native/lib` one folder up from `ui/`.

The command line also builds as a Windows executable, `lingosmash.exe`, on a Windows runner (see "Builds on
GitHub"); the window as a native executable is Linux only.

## Windows

`./make-dist-windows.sh`, on Linux, prepares `dist/lingosmash-windows-x64` for Windows on x64: in `app-build\`
the window's jar (built with `./mvnw -pl app -am package -Dskiko.target=windows-x64`: the jar carries Skia for one
platform), a Java runtime linked here from Temurin's Windows jmods, and llama.cpp. jpackage makes launchers only
for the platform it runs on, so `scripts\package-windows.ps1` then runs it on Windows: it makes `lingosmash.exe`
(a console program) and `lingosmash-ui.exe` (the window) at the top of the distribution, with `app\`,
`runtime\` and `native\lib\` beside them, and zips it as `lingosmash-windows-x64.zip`. The build on GitHub does
that step on a Windows runner. On Windows: unpack and run `lingosmash --to sk "Good morning"` in the folder;
the first translation downloads the model into `%LOCALAPPDATA%\lingosmash\models`.

- **llama.cpp.** The Windows release of the same build, b13368, with the Vulkan backend: `llama.dll`,
  `ggml*.dll`, and LLVM's `libomp.dll`, which `NativeLibs.kt` loads first because Windows would look for it
  only next to `java.exe`. The Visual C++ runtime the DLLs need comes with the Java runtime.
- **The console.** The program switches the console to UTF-8 (`SetConsoleOutputCP`, `SetConsoleCP`) for its
  run and back afterwards, and the launcher sets `stdout.encoding` to UTF-8; without a console (output into
  a file or a pipe) it leaves the code pages alone. This replaced a `lingosmash.cmd` that ran `chcp`.
- **Arguments.** Java's launcher decodes the command line in the ANSI code page (1252 on an English Windows,
  without "ň"), so `WindowsCommandLine.kt` reads the original UTF-16 command line with `GetCommandLineW` and
  `CommandLineToArgvW`, through FFM like llama.cpp.
- **The bindings** are generated on Linux, where `size_t` and `int64_t` are C `long`; jextract writes `long`
  as the platform's, 32 bits on Windows. `scripts/gen-bindings.sh` therefore fixes `C_LONG` to 64 bits and
  fails if the headers ever use a plain `long`.

The earlier layout (a jlink'ed runtime with `lingosmash.cmd`) was run under Wine 12 (in a container):
`--info`, translations, exit codes, standard input, a path with a space, the zip as unpacked, and arguments
with Slovak letters under code pages 1252 and 1250. The build on GitHub runs the jpackage one on Windows
Server 2025 (see below). Not tried: the console's display of UTF-8, a GPU through a Vulkan driver, other
Windows versions. The Windows build computes slightly differently from the Linux one: "Zajtra ráno mám
stretnutie s lekárom." became "Morgen habe ich..." where Linux says "Morgen früh habe ich...".

## macOS

`./make-dist-macos.sh` runs on macOS on Apple silicon (jpackage makes app bundles only there), after
`./get-llama.sh` (llama.cpp's macos-arm64 release, with Metal) and `./mvnw -pl app -am package -Dskiko.target=macos-arm64`.
It makes `dist/lingosmash-macos-arm64` with `LingoSmash.app` and `lingosmash-macos-arm64.tar.gz`. The bundle's
main launcher is the window (`Contents/MacOS/lingosmash-ui`, what a double-click opens), the command line is
the second one (`Contents/MacOS/lingosmash`, run by the script `lingosmash` beside the bundle: started
through a relative link, jpackage's macOS launcher looks for the bundle from the current folder, which failed
on GitHub's runner). llama.cpp's libraries
are in `Contents/Frameworks`, where a bundle keeps its code: codesign, which jpackage runs (ad hoc), takes
every file there for code, so llama.cpp's licence is beside the bundle as `LICENSE-llama.cpp.txt`, and the
launchers name the folder with `-Dlingosmash.libdir`. The models go to
`~/Library/Application Support/lingosmash/models`. The bundle is not signed by Apple: a downloaded copy is
opened the first time with right-click > Open, or after `xattr -dr com.apple.quarantine LingoSmash.app`.

It is built and tried only on GitHub's macOS runners so far (see below); not tried by hand on a Mac.

## Builds on GitHub

`.github/workflows/app.yml` runs on every push and pull request that changes the app (`app/`, and `branding/`
for the window's icons; the website in `../site` has its own workflow): the tests on Ubuntu (tests that need a
model are skipped there), then the three distributions as build artifacts. The Linux one is built on Ubuntu
22.04, so that jpackage's launchers need no newer glibc; the Windows one is prepared on Ubuntu as described
above and packaged on a Windows runner; the macOS one is built on a macOS 15 runner (Apple silicon). Each is
then tried on its platform, on Ubuntu 24.04, Windows Server 2025 and macOS 15: `--info`, `--check`, the
first-run download of the small model (cached between runs) and a translation, on Windows with Slovak
letters in the arguments and in a console with code page 437; on Linux the same through a llama-server of
the same llama.cpp release, which must give the same text; and the window's `--smoke-test` (on Linux on a
virtual display, Xvfb; drawn by Skia in software everywhere). Each is also tried with settings an
organisation sets, written by root or an administrator to their real place.

A pull request that touches only tests (`app/src/test`, `core/src/test`) and documents (`*.md`) cannot change a
distribution: its tests run, and the distributions are neither built nor tried. A push to `main`, a run by hand
and a release always build them.

The native executables (Linux: the command line and the window; Windows: the command line) are built and
tried only when asked: **Actions > app > Run workflow** with "build the GraalVM native executables as well",
or the repository variable `NATIVE_BUILDS` set to `true` for every run.

## Releases

The repository holds parts that are released on their own (the app now, a server perhaps later), so every
part has its own tags: `app/v1.2.0`, `server/v1.0.0`, the convention of Go modules in a subfolder. A release of
the app is made by `.github/workflows/app-release.yml`, in one of two ways:

- **Actions > release app > Run workflow** with the version, `1.2.0` (or `1.3.0-rc.1`, a pre-release): it
  builds the chosen branch's head with all of `app.yml`, and only when everything passed creates the tag
  `app/v1.2.0` at that commit and the release.
- **`git tag app/v1.2.0 && git push origin app/v1.2.0`**: the same for the tagged commit.

The version goes into the jars (`./mvnw -pl app -am package -Drevision=1.2.0`; the pom's own is `0.1.0-SNAPSHOT`) and so
into `lingosmash --version`; jpackage takes its numbers (`1.3.0` of `1.3.0-rc.1`; on macOS a 0.x version
stays jpackage's default 1.0 in the bundle). The release carries the three archives (Linux, Windows, macOS),
`SHA256SUMS`, and `update.json` with `update.json.sig` for the app's update check (signed with the secret
`UPDATE_SIGNING_KEY`, and checked against `Updates.KEYS` before anything is published), and its notes start at the previous `app/v*` tag, whatever other parts tagged in
between. Only app releases are the repository's "latest" (pre-releases are not): the website links to
`releases/latest/download/...`, and GitHub has one latest release per repository.

## Tests

`./mvnw -pl app -am verify` (in the repository root) runs 728 tests: 134 in `../core` (languages, prompts, a glossary's terms in a text,
paragraph splitting, formatting as tags, lines a model left out, UTF-8 decoding, the trimmed output, the llama-server client against a fake server),
which need nothing, and 594 in 68 classes here, those of `../ee` among them. Of those, most need nothing either (options, log filter, the glossary's file, documents made by the tests,
struct layouts, the window's behaviour, menu and screens, its texts in its eleven languages, the command line and the window's glossary against core's fake llama-server,
the command line and the window's engine against a fake LingoSmash server, the system check on made-up computers, the single-instance socket in a folder of its own, the brand's colours
and icons); the classes that use the libraries mostly need a model as well, and the 63 of `GoldenTest` need
the libraries and the three models. `X11ClipboardTest` starts an X server of its own and needs
`Xvfb`. What is missing is skipped, not failed: before the split into `../core`,
without libraries Maven reported `Tests run: 162, Failures: 0, Errors: 0, Skipped: 30`, without models
`Skipped: 24`.
`ModelDownloadTest` runs the model download against a web server on localhost that answers ranges, ignores
them and breaks off; the tests never download a real model.
The native executables have no tests in the build. The command line's was run by hand on every option and
error case and on the 27 recorded texts of one paragraph, all identical to the recording; the build on GitHub
runs both of them in its smoke tests. With documents it was run by hand on two PDFs, a `.docx` and an `.odt`.

`GoldenTest` forces the CPU, 8 threads and a context of 4096 and expects the recorded text exactly. That holds
for ggml's CPU variants `alderlake` and `haswell`; with `piledriver` 8 of the 30 texts differed. On a CPU with
AVX-512 or without AVX2 ggml picks another variant and the build can fail; with `-Doracle.lenient=true` any
non-blank translation that ends by itself passes, and the token ids stay strict.

## Things to know

- **The first run needs the network**, once: 5.1 GB from Hugging Face (about 75 s at 70 MB/s here), then
  5.2 GB of disk in the models directory. `HTTPS_PROXY` is used when it is set.
- **Memory**: the default model needs about 5.2 GiB of RAM on the CPU, more with a larger `--ctx`; on a GPU it is in
  the GPU's memory. The Java heap plays no role.
- **Threads** (CPU): 8 by default, but `--threads 16` was faster on these 16 cores (10.9-11.0 tokens/s, same text).
- **Non-ASCII arguments need a UTF-8 locale.** Under `LC_ALL=C` the JVM turns every byte of such a character into U+FFFD;
  the program warns and translates what it got. Standard input is always read as UTF-8.
- **A fenced code block is one paragraph**, blank lines and all, and is copied as it is; a blank line
  anywhere else splits paragraphs.
- **A paragraph must fit the context together with its translation.** If its prompt leaves less than 16 tokens
  of room, the run fails before anything is written: shorten it or raise `--ctx`.
- **A failed write ends the run quietly with exit code 0**: a closed pipe (`... | head -1`) or a full disk.
- **Ctrl+C** is not handled: the JVM exits with 130 at once, and the text so far has no final line end.
- **The window keeps the model loaded** for as long as it or its tray icon is there: about 5.2 GiB of RAM on the
  CPU, or the GPU's memory. Its clipboard watcher sees every text that is copied; it keeps a hash of the last
  one and uses a text only when it was copied twice. Compose's renderer unpacks itself into `~/.skiko` (19 MB).
- **Help and info go to standard output**: `--help`, `--version`, `--info` and `--list-languages`.

## Bumping llama.cpp

1. In `get-llama.sh` set `BUILD`, `TAG`, the three `ASSET_SHA256` (Linux CPU, Linux Vulkan, macOS), the seven
   `HEADERS` checksums and the library file names in its header comment; run it, and once more with
   `LLAMA_BACKEND=cpu` into a scratch folder. A header that `llama.h` newly includes goes into `HEADERS` here and in
   `scripts/gen-bindings.sh`. The macOS asset cannot run here: check its checksum on a downloaded copy, and that
   it has every file the script's patterns name.
2. In `make-dist-windows.sh` set `LLAMA_ZIP`, `LLAMA_URL` and `LLAMA_SHA256`, and check that the zip still has
   every file the script unzips.
3. Update the version in the header comment of `jextract/llama.includes`, then run `scripts/gen-bindings.sh`
   (Docker): `jextract/bindings.properties` records the filter's checksum too. The script names any entry of the
   filter that is no longer generated. Read the diff and adapt the callers (`Llama.kt`, `NativeLibs.kt`,
   `NativeLog.kt`, `Info.kt`). Keep `ValueLayout.OfInt` out of what Kotlin touches (see the comment in
   `jextract/llama.includes`). If `NativeImageMetadataTest` fails, put the lines it prints into
   `reachability-metadata.json`.
4. Where a struct changed, update `src/test/resources/layouts.tsv` with gcc's `sizeof`, `offsetof` and
   `_Alignof` for the new headers (gcc is in the image `scripts/gen-bindings.sh` uses);
   `LayoutTest` compares the regenerated bindings with it.
5. Compare `FakeLlamaServer` in `../core` with a llama-server of the new release (see "A llama-server"): `/props`,
   `/tokenize`, a streamed `/completion`, `/health` and the errors. Change the fake where the real one now answers
   otherwise in what the clients read, and give it the `build_info` the real `/props` reports, in `LlamaServerTest`
   and in the example in `LlamaServer.kt` as well.
6. Run `./mvnw verify` on JDK 25 and on JDK 27. `ProfileTest` and the token ids of `GoldenTest` must still
   pass. If only translated texts differ, the new version computes differently: record
   `../core/src/test/resources/oracle.json` again with the release's own `llama-tokenize` and `llama-completion`.
7. Name the new build where the old one is named: the README texts that `make-dist.sh`, `make-dist-macos.sh` and
   `make-dist-windows.sh` write, the made-up `libllama.so.1.x.y` in `ArchivesTest`, the skills `verify` and
   `test-quality` in `../.claude/skills`, and this file: the pin at the top, the sizes in "What it proves", "Quick
   start", "GPU or CPU" and "Distribution" (measured again), and "GPU or CPU", "A llama-server" and "Windows". A
   sentence that names the build something was tried with names the new one only once it was tried again.
   `git grep` for the old build and version finds the rest; `oracle.json` keeps the build it was recorded with
   until it is recorded again.

## Not done

- Linux x86_64, Windows x64 and macOS arm64 (Windows and macOS only on GitHub's runners, Windows also under Wine). The
  libraries and the model sit next to the program, not inside it.
- The native executables are built by scripts, not by Maven (no `native-maven-plugin` profile), only with
  Oracle GraalVM 25 (in a container here, directly on GitHub), and are tried only by the smoke tests of the
  build on GitHub. It was not run on a CPU without
  AVX2, and the distribution was not run outside containers on this machine.
- Documents: one under way does not survive the program's end, and a click on the tray's message of a finished one does
  not open it. Text in charts, SmartArt and comments stays
  as it is, and the proofing language is not changed. The translations were not opened in Word. A PDF is not
  translated into a PDF, and a scan not at all (no text recognition). With the original kept, a formula in an `.odt` is
  in the original's line alone, and a paragraph has one direction: Arabic beside Slovak has its full stops on the wrong side.
- A glossary: not on a LingoSmash server, not with TranslateGemma; the popup does not say when it is not used. One file at a time, for one direction, and
  no way to say "never translate" but a term that is its own translation. Tried from English into Slovak and German and from
  Slovak into English, with a few terms and not with hundreds.
- Greedy decoding only, no sampling options; the token limit is the only guard against a model that loops.
- A paragraph that is too long is refused, not split. Of Markdown only code blocks and quotes are known to the
  program; the rest is the model's to keep. No rich text from the clipboard, and a typed text is not shown paragraph against paragraph.
- The GPU path ran on one integrated Intel GPU; no discrete, AMD or NVIDIA GPU was tried, and nothing ran on
  another machine or CPU apart from GitHub's runners (CPU only). There is no speed check that would prefer the
  CPU where a GPU is slower; `--check` estimates speeds, it does not measure them.
- The window: Ctrl+C+C under Wayland needs wl-clipboard; with real key presses it was tried under X11 only.
  Under X11 a program that by itself copies two different texts within a second, without selecting them, and refuses the
  first to be read, can bring the popup up with the second.
  Whether the window gets the focus when it comes up is the desktop's decision. Its native executable is experimental (see "Distribution"),
  and Linux only.
- Translation quality was not assessed beyond the few texts above.
- The window's texts in French, German, Slovak, Czech, Swedish, Danish and Norwegian were not read by native speakers.
  Those in Simplified Chinese, Japanese and Korean were reviewed once, with the website's, in December 2026.
- Traditional Chinese, for the window and the website. Chinese, Japanese and Korean were drawn in the window with one font
  (Noto Sans CJK on Linux); which font Windows and macOS take for them was not looked at.
- The native command line does not work with a LingoSmash server: the call is given up (grpc-java or protobuf in the native
  image). The native window was not tried with one, nor with documents.
- A server's API key is stored in clear text, not in the system's keyring.
- Settings an organisation sets were tried on macOS with a property list in `/Library/Managed Preferences`, not with a
  profile of an MDM. There is no address of an organisation's own for updates (a mirror, where GitHub cannot be reached).
  There is no ADMX template for Group Policy's editor and no configuration profile, and the models'
  folder cannot be set.
- The scripts that made `oracle.json` and `layouts.tsv` belong to the research, not to this project.
