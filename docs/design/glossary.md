# A glossary: design

Status: built, for the command line and the window, with Hy-MT3 here or on a llama-server. Not on a LingoSmash server, which has
no place for it yet (question 2). What was decided while it was built is in "Decided when it was built" and "The window".

Issue #34. The measurements are in `../research/glossary.md`.

## What the user sees

```console
$ cat lease.tsv
notice period	výpovedná lehota
landlord	prenajímateľ
$ lingosmash --to sk --glossary lease.tsv --document contract.docx
lingosmash: the translation is in contract.sk.docx
```

Wherever the text has *notice period*, the translation has *výpovedná lehota*, in the case the sentence needs:
*počas výpovednej lehoty*. The same with a text given as an argument or on standard input, and in the window, where the
file is chosen in the settings and named in the status line.

## Decisions

**A file of two columns with a tab between them**: the term, and its translation. A spreadsheet saves it, a text editor
writes it, and it needs no rules for quotes. An empty line and a line starting with `#` are skipped; a line without a
tab is refused at the start, with its number. The file is for one direction: the one the user translates in.

**`--glossary FILE`.** It is the word DeepL and the translators' tools use.

**Only the terms that are in a text go to the model with it.** A paragraph with none gets today's prompt and today's
translation, word for word. Given the whole glossary, sentences without a term changed (2 of 4 with the 7B model, 4 of 4
with the 1.8B).

**A term is in a text when its words are, in their order, whatever their endings.** *repositories* is *repository*,
*výpovednej lehoty* is *výpovedná lehota*: letters are compared without regard to case, and a word's last letters may
differ. A term found where it is not costs little (forty terms that were not in a text
changed no word of its translation); a term not found is lost. How many letters may differ is measured when it is built, with words that only look alike
(*nájomca*, *nájomné*).

**After the paragraph before, as background information.** Hy-MT3's "Terminology" template has no place for the
context, and alone it loses it: "the doctor" is a man again after "Dr. Anna Novak". As lines of background after the
context, both hold. A text with no context (the first paragraph, a single sentence) gets the "Terminology" template, which
made one error fewer.

**When a paragraph is too long for its context and its terms, the context goes first.** The terms are what the user
asked for.

**The second answer of a paragraph with formatting is asked as today**: it takes its words from the first, which had
the terms.

**Hy-MT3 only.** TranslateGemma has no template for it; with `--glossary` it is refused at the start, in words that name
the models that take one. The 1.8B model uses the terms and declines most of them (30 of 32); the README says so.

**The glossary is the user's text**: nothing logs or prints a term. `-v` says how many terms the file has and how many
texts got one.

**What it is not, and the README says**: a word of the glossary meant otherwise gets the term as well (a *deposit* of
copper became a *kaucia*), and a paragraph with terms is at times worded otherwise than without. A glossary is for one
subject.

## Decided when it was built

**How many letters may differ.** The term's last letter may give way, and up to four may follow, no more than the two words
have in common, which is three at least. So *nájomca* is *nájomcovia* and not *nájomné*. Two refinements: a vowel gives way to
a vowel, because *lease* was in every "at least", and misspelled a word there; and the vowel before the last letter may go
(*zamestnanec*, *zamestnanca*). Accents do not count (*lehota*, *lehôt*). A word with a digit has no endings. The words stand one
after the other. What is found and what is not is the table in `GlossaryTest`.

**Of a term inside a longer one, the longer goes.** *notice* does not go with "notice period", unless it is also elsewhere
in the text. With both the translations were as good, but in one order "uploads" was *nahrádza* again.

**The form of address goes into the "Terminology" template** as its sentence of the "Style" template: all of 12 answers had
the term and the form of address.

**The language of the source is background**, so with `--from` a text gets the background template, the terms last. Ahead of the
language, or in the "Terminology" template, "Gift im Lager" was a present again.

**Formatting that is lost twice**: the third answer of a paragraph with formatting, asked for from its text with tags alone, gets
the terms too. It does not see the first answer.

**A paragraph too long with its terms is refused** as any other, rather than translated without them unsaid.

**The same term twice is refused**, by the numbers of both lines: the model would be told both.

## The window

**One file, in the settings** (*General*, under the form of address), chosen in the system's dialog and taken away with the cross
beside its name. The dialog shows every file: programs save two columns as `.tsv`, `.txt` or `.csv`. So a film can be chosen by
mistake, and more than 10 MB are not read. The preferences keep the path, never a term.

**A file is read when it is chosen**, and one that is no glossary is refused there, in `GlossaryFile`'s words, by the number of
its line. The one in use stays, as with a server that does not answer.

**It is read again for every text, and at the start of every document.** No restart and no watching of the file: what the user
changes in their editor counts from the next translation on. 10,000 terms take less than a tenth of a second (67 ms once Java
had warmed up). A document keeps the terms it began with, as it keeps the form of address. A text that is translated already
stays as it is until it is translated again; choosing the same file again does that.

**A file that is gone or broken by then fails the translation**, where the window shows every failure: under the pane, in the popup,
in the document's row, which has *Try again*. To go on without the terms would be a translation that looks as if it had them.

**With TranslateGemma or a LingoSmash server the window translates without it and says so**, in the status line, in the colour of a
problem, and in the settings: "Glossary not used: only Hy-MT3 takes one". The command line refuses, because there the glossary
was asked for in the same breath. In the window it was chosen once, and another model later: a window that translated nothing
until the glossary is taken away would be worse than one that says what it does. The file is then not read, so it fails nothing.

**The second language gets no terms.** A text that already is in the target goes into the second language, and the file is for
the target: a Slovak word for *leasing* has no business in an English translation. The command line has no second language.

**Whether a text is in the target is asked without the terms.** It shows when the model gives the text back as it is. Told that
*landlord* is *majiteľ bytu*, Hy-MT3 gave "Náš landlord nám včera zvýšil nájomné" back with the term in it, which is no copy, and
the text stayed Slovak. Eight Slovak sentences with a term's own word in them: seven came back so with the 1.8B model. So a text
that has a term is first asked for without its terms, up to the first words that tell, and then goes where it goes without
a glossary: of the eight, four into English with the 1.8B model and three with the 7B; in the others the model changes the first
words without any glossary too ("repozitár"). It takes the prompt and a few words once more, only for a text that has a term
and whose language is detected: 0.3 s with the 1.8B model on the GPU (B390). Taking a replaced term for the word it replaced was not tried: the terms come declined, and in more words
or fewer.

**The popup does not name it.** It has no status line, and says nothing of an out-of-date server either.

## Where it lives

- `core/`: `Glossary` (the terms, and which of them are in a text) and the two prompts in `Profile`, beside
  `prefixParts` and `referenceParts`. `Translator` takes a glossary as it takes a `Formality`.
- `app/`: reading the file (`GlossaryFile`), the option (`Options`, `Main`), and the window's part: the choice (`GlossarySettings`,
  drawn by `SettingsDialog`), its path (`WindowSettings`), and the engine, which reads the file and knows what takes no terms
  (`TranslationEngine`, `TranslationSide`).
- A llama-server (`--server http://`) gets the prompts the app builds, so it needs nothing new.

## Weighed and refused

- **The whole glossary with every text**: it changes texts that have none of its terms, and costs its length in tokens
  for each paragraph.
- **The "Terminology" template for everything**: it loses the context.
- **Both templates in one prompt**: the model was not trained for it, and it lost the context too.
- **The term put in after the translation, by the program**: it would have to find the model's own word for it and
  decline the new one.
- **CSV, TBX, or the formats of translators' tools**: rules for quotes, or XML, for two columns of words.
- **Terms found by the model in a document, to keep them alike**: another feature, and one that needs a model which
  answers questions.

## Limits of the first version

- One glossary at a time, for one direction; the file does not say which.
- No way to mark a word as "never translate", other than a term that is its own translation.
- No editing of terms in the window: the file is the user's, in the user's editor.

## Questions for the owner

The first pull request takes the second half of 1, the refusal of 2, and 3 as it is above.

1. **The window in the first version, or the command line first?** The note assumes both, the window as a second pull
   request.
2. **A LingoSmash server (`--server grpc://`).** Its `Translate` and `TranslateDocument` take a text, not a prompt, so
   terms need a new field in `proto/` and a server that knows it. In the first version: refused with `grpc://`, in
   words that say so; or the field, in a pull request of its own?
3. **The file's format**: two columns with a tab, as above?
