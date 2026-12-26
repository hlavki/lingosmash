# LingoSmash: the library

What the app ([`../app`](../app/README.md)) and the server ([`../server`](../server/README.md)) share, so that
both translate the same way:

- **`Profile.kt`**: how each model wants to be asked, its chat template written out, how a model is told
  from its template, and how Hy-MT3 is told the language of a text (`sourceNote`).
- **`Languages.kt`** with `hymt3-languages.tsv` and `translategemma-languages.tsv`: the models' languages, by
  code or English name.
- **`Translator.kt`**, `Paragraphs.kt`, `TrimmedOutput.kt`, `Utf8Decoder.kt`: the prompt in three parts (the
  text without special tokens), the limits, paragraph by paragraph, the answer as it is made, and the
  lines a model left out at its end.
- **`LanguageQuestion.kt`**: asks a model which language a text is in, for the detected source.
- **`SecondLanguage.kt`**, `SameLanguage.kt`: where a text goes that already is in the target language. The
  models give it back word for word; `SameLanguage` sees that in the first words of a translation, and
  `SecondLanguage` says which translations are watched for it and where the text goes then, for the window and
  the server alike. **`RoutedTranslator.kt`** follows it over one `Generator`, for the window's engine: a
  watched translation is held back until its first words tell, and a copy is ended and translated once more.
- **`BackgroundWatch.kt`**: notices an answer that translates the background in place of the text, as Hy-MT3 1.8B's do
  at times, before any of it is written; `Translator` then asks once more without the background.
- **`WrappedLines.kt`**: joins the lines a PDF, a terminal or an e-mail wrapped, before a copied text is
  translated.
- **`CodeBlocks.kt`**, `Quote.kt`: what of a text's formatting the program keeps itself, because the models do
  not reliably: fenced code is copied, a quote keeps its markers.
- **`FormattedText.kt`**: a paragraph of a document with formatting inside it, as numbered tags for the model and back;
  `Translator.translateFormatted` asks for the words first and for the tags after.
- **`Glossary.kt`**: the user's terms, and which of them are in a text, whatever their endings; `Translator` sends those with it,
  and `Profile` has the prompts for them.
- **`Generator.kt`**: what continues a prompt. The app has two: llama.cpp in its own process (its
  `LocalGenerator`, through FFM) and a llama-server; the server has the second.
- **`LlamaServer.kt`**: the client of llama.cpp's llama-server (`/props`, `/tokenize`, `/completion`, streamed).
- **`Failure.kt`**: errors meant for the user.

No llama.cpp, no FFM and no framework here: Kotlin with org.json. It is compiled as Kotlin 2.4 (language and
library), because the server's Quarkus platform brings Kotlin 2.4, whose compiler reads these classes and
whose library runs them; the app builds it with its own Kotlin 2.5.

```bash
./mvnw -pl core verify          # in the repository root: its 132 tests, which need nothing
```

Its test jar carries the fake llama-server and the recorded prompts (`Oracle`, `oracle.json`) to the app's
tests as well.
