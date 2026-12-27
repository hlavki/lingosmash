# Translating documents: design

Status: built, for the command line, the window and a LingoSmash server: .docx and .odt, and the text of a .pdf, also
with the original kept beside its translation.

The owner's words: "translate docx and odt as first, then maybe pdf [...] make it simple but powerful".

## What the user sees

```console
$ lingosmash --to sk --document report.docx
lingosmash: the translation is in report.sk.docx
```

In the window: a file dropped on it, or *Document…* beside Paste. It has a row under the panes, with its progress and
Stop, then Open and Show in folder.

The translation is a new file that looks like the old one: the same styles, tables, pictures, headers and footnotes,
bold words bold and links around their words. The document itself is never changed, and no file is replaced.

## Decisions

**No new dependency for .docx and .odt.** The JDK opens both formats. The libraries for them bring 15 to 23 MB, one format each or both,
and none decides where the bold words go in a translation (`../research/document-translation.md`).

**The document is edited, not made again.** Only the paragraphs with text to translate are written anew; every other
element, style and file in the archive is copied. What the program does not know about, it cannot lose.

**The words first, then the formatting.** A paragraph with formatting inside is asked for twice: without it, and then
with numbered tags and the first answer as the reference. Asked once, with tags, the model damages sentences. When the
model loses the tags, the translation stays, without the formatting, and the user is told how many times.

**XML is written here** (`Xml.kt`, 60 lines): the JDK's writer is its XSLT engine, which in the native executable misses
its tables and fails, after the last paragraph.

**What is not text is not sent**: numbers, web and e-mail addresses, pictures, formulas, comments. Fields (a page
number, a reference, a name in a form letter) are read in their sentence and stay fields, also when the model loses the
tags: they are put back where their words stand unchanged.

**Tracked changes count as accepted**: a deleted word is not translated and is not in the translation.

**What can be refused is refused at the start**, not after an hour: a file with a password, the old .doc, a
translation that exists already. The file is written at the end, whole or not at all.

**`--document`, not `--file`.** `lingosmash < notes.txt` translates a file's text already, to standard output;
llama.cpp's own `--file` reads a prompt. The name says that this is something else: a document, and a new one out of it.

**The window starts at once and asks nothing.** The languages are in view above the panes, and a wrong one is a Stop
away. The rows are a list, because several files are easily dropped together; they go one after the other.

**A typed text goes before a document.** There is one llama thread, and a document can hold it for an hour. The
engine is given one paragraph at a time, and the paragraph under way gives way at its next token and is begun again: at
most one paragraph's work is lost. Waiting for the paragraph's end instead would put some seconds before every typed
text.

**A document ends with its model.** Finishing it with another one would mix two translators in one text, and after a
switch away from a server nothing more may go there.

**A LingoSmash server gets texts, not files.** It could take the document and give one back, and then it would hold the
user's whole file, read archives from strangers and need the XML code. It gets the words and a number for each format,
and the client puts the answers in. What a format is stays here.

**A call of its own, `TranslateDocument`, with many texts.** One `Translate` per paragraph would hit the rate limit (60 a
minute) after a minute, and could not carry formats. Tags in the text of `Translate` would make every client know how the
models like them. The texts are answered one by one, so a call that breaks off costs only the texts under way.

**In the window it runs beside everything else.** The server has a line of its own for all that is asked of it, so the
document gets a second connection, and nothing gives way here.

**A PDF becomes a .docx with its text.** A PDF that looks like the old one needs the translation to fit where the text was,
letters the file does not have, and a model that recognises a page's layout. A document that can be read, corrected and
printed is what a translation is wanted for most of the time. It is said in the row and on the command line that the
pictures and the layout are missing.

**PDFBox reads it**: 3.8 MB, Apache-2.0, and it needs no module the distributions' Java runtime does not have already.
Finding the paragraphs is the program's own, 170 lines: PDFBox's own way cut some of the brand guide's in two, and knows
no headings, lists or tables.

**What a PDF loses is never silent.** A running title is kept once instead of dropped, because a letter to three people
has its greeting at the same place on three pages.

## The original with its translation (built)

Issue #38. A translation is checked against its original, paragraph against paragraph, and a reader of one language
wants to see what was there.

```console
$ lingosmash --to sk --bilingual --document report.docx
lingosmash: the translation is in report.sk.bilingual.docx
```

**Each paragraph keeps its text, and its translation follows in the same paragraph, on a new line.** A line break, not
a second paragraph and not a table of two columns:

- it is the same everywhere a paragraph can be: in a table's cell, a header, a footnote, a text box. A table of two
  columns has no place for a table, and a header has no place for one at all;
- a list's item stays one item. A second paragraph would be item 2, and taking its number away is a rule for every
  kind of list the two formats have;
- the paragraph's spacing keeps the pair together and apart from the next pair, with nothing added to the document's
  styles;
- it is the edit the program makes already: the paragraph's words are written anew, now with the old ones before them.

**The original's words keep their formatting**, as they are copied, not read and written again: what the program does
not know about, it cannot lose. The translation's formatting is placed as in a translation alone.

**Nothing marks which is which.** They are two languages, the original always first. A colour or italics would be
formatting the document did not have, in a text that may be italic already.

**A paragraph that is not translated stays single**: a number, an address, a paragraph the model was not asked about.

**`--bilingual`, and a file of its own**, `report.sk.bilingual.docx`, so that it stands beside `report.sk.docx` and
neither is refused because the other exists. In the window it is a choice in the settings, **Keep the original in
translated documents**, for the documents given from then on.

**A PDF** becomes a .docx first, as before, and then the same.

**A LingoSmash server** notices nothing: it gets texts and gives texts.

Refused, with the reason:

- **Two columns in a table**: above.
- **A second document's worth of paragraphs after the first**: it is the two files side by side, which the user has.
- **Sentence against sentence**: the model translates a paragraph, and where a sentence of it went is not known.

What it costs the reader: a heading has two lines, and a table of contents made from headings shows both; a document
of ten pages has about twenty.

Decided when it was built:

- **What a file can have once is with the original alone**: pictures, the numbers of footnotes, bookmarks, comments. A
  second reference to a footnote would be a second footnote.
- **A field is a field in both lines when it only shows something** (a page number, a reference, a name in a form letter).
  One that counts, asks, or belongs to a form or another program is its words in the translation: a second `SEQ` would
  make every later figure's number wrong, and a second form field would be one more to fill in.
  Those words do not follow when the document is edited and the figures move.
- **A formula in a line of a `.docx` is in both lines**, because the sentence needs it. In an `.odt` it is an object as a
  picture is, and stays with the original.
- **Tracked changes are accepted in the original too**, or it would show a word that the translation does not have, and
  refusing a change later would leave the translation behind. The document itself still has them.
- **The whole line is repeated, tabs included**: heading, tab, page number. The second line has the same tab stops.
- **A page break is there once.** One that ends the paragraph is moved behind the translation, else the translation
  would be on the next page; one in the middle is a line break in the second line.
- **An answer that is the text itself stays single**: a name in a table's cell twice tells nobody anything.
- **One setting of the file is changed**, because a word processor spreads a line that ends in a line break over the
  whole width of a justified paragraph: `doNotExpandShiftReturn` in Word's settings,
  `DoNotJustifyLinesWithManualBreak` in LibreOffice's. It counts for line breaks the document had as well. Only a
  document with the original kept gets it; the settings of a translation alone are copied. LibreOffice follows it in both formats;
  it could not be tried in Word.
- **A file without settings gets them** (`SettingsPart`), entered in the file's own lists: 2 of the 94 .docx tried have
  none, and 299 of the 530 .odt lack them or LibreOffice's set in them, Word's among them. In an .odt it takes 24
  settings and not one: where the set is there, LibreOffice takes what is missing in it for an old version's, and with one
  setting alone it drew 59 of 60 files another way. With the values it uses for a file without the set, all 60 were as
  before, but for the time that one shows. In a .docx LibreOffice draws a file with a settings part a little otherwise than
  without one, also when the part is empty: of 26 files whose settings were taken away and made anew, words moved in 6,
  by 10 points at most.
- **Which settings are a .docx's, its text decides**: those it has a relationship to, as for Word. Settings that only the
  list of types has get the relationship, and those that only the relationship names, or that are not there at all, get the
  rest. In an .odt settings that the manifest does not list get their entry.
- **Two kinds of .odt go without**, rather than be refused or damaged: one whose manifest has a `DOCTYPE`, which is not
  read, and one without a manifest, where the new part would be listed nowhere.
- **A paragraph has one direction**, the original's. A line of Slovak under one of Arabic has its full stop on the
  wrong side, and the other way round; the letters are in order.
- **`--bilingual` without `--document` is refused**: standard output carries the translation alone.

## Where it lives

- `core/`: `FormattedText` (the tags) and `Translator.translateFormatted` (how a model is asked). It knows no file.
- `proto/`: `TranslateDocument`. `server/`: `LlamaServerBackend.translateDocument`, a text a paragraph's turn in the line.
- `app/`, package `document`: `TextDocument` (the archive), `Xml` (its XML), `WordFormat` and `OpenDocumentFormat` (a paragraph's
  XML; `append` puts a translation after its original), `Passage` (what is translated as one text), `SettingsPart` (its settings, also for a file that
  has none). For a PDF `PdfLines` (letters to lines, the only file that knows PDFBox),
  `PdfParagraphs` (lines to paragraphs) and `WordFile` (paragraphs to a .docx).
- `app/`, package `ui`: `Documents` (the list and its order), `DocumentRows` (what is drawn), and
  `TranslationEngine.translate(document)`, where a document gives way.

## Weighed and refused

- **POI, docx4j, ODFDOM**: see above.
- **Okapi**: made for this and knows both formats, but it brings 18.6 MB and its own model of a translation project,
  and the tags would still be the program's to place.
- **LibreOffice as a converter**: it would have to be installed, and a .docx converted there and back is no longer
  the same document.
- **Every run translated by itself**: it needs no tags, and "Pay the", "full amount", "within 14 days" are not
  sentences.

- **LibreOffice for reading a PDF**: it makes a text box of every line.
- **The lines of a PDF sorted by where they are**: two columns would be read across, a line of one and a line of the
  other. They are read in the order the file has them, which is the order they were written in.

## Limits of the first version

- Text in charts, SmartArt and embedded objects stays as it is, and so do comments and the document's properties.
- The proofing language of the text is not changed: Word may underline the translation until it is told.
- A form control filled with text becomes that text.
- It was tried with documents of LibreOffice and with 723 test files of Apache POI and the ODF Toolkit, which include
  files Word made; with the original kept, with 750 of them. The translations were not opened in Word itself.
