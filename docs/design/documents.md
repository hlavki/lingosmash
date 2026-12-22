# Translating documents: design

Status: built, for the command line, the window and a LingoSmash server: .docx and .odt, and the text of a .pdf.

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

## Where it lives

- `core/`: `FormattedText` (the tags) and `Translator.translateFormatted` (how a model is asked). It knows no file.
- `proto/`: `TranslateDocument`. `server/`: `LlamaServerBackend.translateDocument`, a text a paragraph's turn in the line.
- `app/`, package `document`: `TextDocument` (the archive), `Xml` (its XML), `WordFormat` and `OpenDocumentFormat` (a paragraph's
  XML), `Passage` (what is translated as one text). For a PDF `PdfLines` (letters to lines, the only file that knows PDFBox),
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
  files Word made. The translations were not opened in Word itself.
