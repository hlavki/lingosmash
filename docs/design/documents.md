# Translating documents: design

Status: a first version is built for the command line (.docx and .odt), waiting for the owner's word on the options
below. Not built: the window, a LingoSmash server, PDF.

The owner's words: "translate docx and odt as first, then maybe pdf [...] make it simple but powerful".

## What the user sees

```console
$ lingosmash --to sk --document report.docx
lingosmash: the translation is in report.sk.docx
```

The translation is a new file that looks like the old one: the same styles, tables, pictures, headers and footnotes,
bold words bold and links around their words. The document itself is never changed, and no file is replaced.

## Decisions

**No new dependency.** The JDK opens both formats. The libraries for them bring 15 to 23 MB, one format each or both,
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

## Where it lives

- `core/`: `FormattedText` (the tags) and `Translator.translateFormatted` (how a model is asked). It knows no file.
- `app/`, package `document`: `TextDocument` (the archive), `Xml` (its XML), `WordFormat` and `OpenDocumentFormat` (a paragraph's
  XML), `Passage` (what is translated as one text).

## Weighed and refused

- **POI, docx4j, ODFDOM**: see above.
- **Okapi**: made for this and knows both formats, but it brings 18.6 MB and its own model of a translation project,
  and the tags would still be the program's to place.
- **LibreOffice as a converter**: it would have to be installed, and a .docx converted there and back is no longer
  the same document.
- **Every run translated by itself**: it needs no tags, and "Pay the", "full amount", "within 14 days" are not
  sentences.

## To decide

1. **The options**: `-d`, `--document FILE` and `-o`, `--output FILE`, as built?
2. **The window**: a document dropped on it, with the progress in the status line and a way to stop. A page takes
   about a minute on this integrated GPU, so it must run beside other translations; there is one llama thread.
3. **A LingoSmash server**: the second question needs a field in `proto/`, for the text with tags. Until then
   `--document` refuses `grpc://`; a llama-server works.
4. **PDF**: proposed is to read it with PDFBox (3.8 MB, a new dependency) and to write a .docx with its paragraphs,
   not a PDF that looks the same. Only for the window at first, because PDFBox needs `java.desktop`.

## Limits of the first version

- Text in charts, SmartArt and embedded objects stays as it is, and so do comments and the document's properties.
- The proofing language of the text is not changed: Word may underline the translation until it is told.
- A form control filled with text becomes that text.
- It was tried with documents of LibreOffice and with 723 test files of Apache POI and the ODF Toolkit, which include
  files Word made. The translations were not opened in Word itself.
