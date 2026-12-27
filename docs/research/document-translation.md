# Translating documents: what .docx, .odt and .pdf ask for, and what the model does with formatting

December 2026. Library sizes are those of the jars Maven resolves at run time, measured in an empty repository.
The model's answers are Hy-MT3's (Q4_K_M, greedy, through llama-server b13368 with raw prompts) and
TranslateGemma's, into Slovak and German. What was decided from this is in `../design/documents.md`.

## The files

A `.docx` and an `.odt` are zip archives with XML in them, and the JDK reads and writes both. The text is in one
file (`word/document.xml`, `content.xml`), with footnotes, headers and footers beside it. A PDF is something else:
it says where on a page each letter is drawn, and has no paragraphs.

| | .docx | .odt | .pdf | Jars | Size | Licence |
|---|---|---|---|---|---|---|
| **The JDK alone** (`java.util.zip`, `java.xml`) | yes | yes | no | 0 | 0 | |
| Apache POI 6.0.1 | yes | no | no | 13 | 20.1 MB | Apache-2.0 |
| docx4j 17.3.9 | yes | no | no | 31 | 22.7 MB | Apache-2.0 |
| ODFDOM 0.12.0 | no | yes | no | 27 | 14.7 MB | Apache-2.0 |
| Okapi's filters 1.48.0, made for translation tools | yes | yes | no | 12 | 18.6 MB | Apache-2.0 |
| PDFBox 3.0.8 | no | no | reads and writes | 4 | 3.8 MB | Apache-2.0 |
| OpenPDF 4.0.1 | no | no | writes | 1 | 2.3 MB | LGPL or MPL |

The command line's whole jar has 8.7 MB. The libraries for .docx and .odt model everything such a file can hold, so
that a program can make one. A translation makes nothing: it replaces the words of paragraphs that are there. What is
hard about it, which words of the translation are bold, none of them does.

## Formatting: what the model does with tags

A sentence with bold words goes to the model with numbered tags, `Pay the <1>full amount</1> within 14 days.`, and
the answer says where the bold words are now. Fourteen sentences with 1 to 3 tags each, into two languages, asked in
five ways; "same words" is how often the words are exactly those of the translation without tags:

| Asked | Hy-MT3 7B: tags kept | same words | Hy-MT3 1.8B: tags kept | same words |
|---|---|---|---|---|
| The usual prompt, with tags in the text | 28 of 28 | 10 | 27 of 28 | 9 |
| Hy-MT3's "Delimiters" template | 28 | 11 | 27 | 2 |
| Its "Structured Data" template, as XML | 28 | 10 | 16 | 2 |
| Its "Terminology" template, with the translation without tags as the reference | 26 | **25** | 19 | **25** |
| Its "Background" template, with the same | 24 | 21 | 10 | 21 |

The first three keep the tags and pay with the sentence. The model follows the tags' order and translates what is
between them by itself:

| | |
|---|---|
| English | The contract ends on `<1>`31 March 2027`</1>` and is `<2>`not`</2>` renewed automatically. |
| Without tags | Zmluva končí 31. marca 2027 a automaticky sa neobnovuje. |
| Usual prompt | Zmluva končí `<1>`31. marca 2027`</1>` a `<2>`nie`</2>` sa automaticky obnovuje. (no longer a sentence) |
| With the reference | Zmluva končí `<1>`31. marca 2027`</1>` a automaticky sa `<2>`neobnovuje`</2>`. |

So the words come from a translation without tags, and the tags from a second answer that has it as its reference;
the usual prompt with tags is there for when that one loses some. As it is built (`Translator.translateFormatted`),
with one of the fourteen sentences replaced:

| | Formatting kept | Same words | Answers for 28 sentences |
|---|---|---|---|
| Hy-MT3 7B | 28 of 28 | 25 | 58 |
| Hy-MT3 1.8B | 28 of 28 | 17 | 64 |
| TranslateGemma 4B, which has no such template and gets the usual prompt | 9 of 28 | 22 | 56 |

TranslateGemma mostly leaves the tags out. Its translation is then right, without the bold words.

## Real documents

The reading and writing was tried on 723 files with a "translation" that answers what it was asked: the 126 .docx
under 400 kB of Apache POI's tests, many of them saved by Word or made to break a reader, and 597 .odt of the ODF
Toolkit's. 700 were read and written; the others were refused: broken on purpose, a password, a `DOCTYPE`, tables
2,000 deep.

- **As LibreOffice reads them**, before and after: 276 of the 284 it converted (copies of the same file left out) had
  the same text. The eight others: four had deleted text of tracked changes, which LibreOffice exports and a
  translation leaves out, one soft hyphens, two the time of day, one a space more. LibreOffice did not finish or
  convert 22 more.
- **As it draws them**: of 92 documents, 74 had the same first three pages to the pixel, two could not be drawn, and
  16 differed in tracked changes or in the width of spaces beside formatted words, which take the format of the
  paragraph.

The same with the original kept (`--bilingual`), on 27 December 2026 with 750 files: the 126 .docx again, and the 624 .odt the ODF
Toolkit's repository has now, copies left out. The "translation" was the text in «». 624 were written, with 116,504
texts; the 126 others were refused, all of them without `--bilingual` too: 101 have no text, the rest is broken or
protected. No written file has a picture, a footnote, a bookmark, a comment or a form's field more often than its original.

- **As LibreOffice reads them**: it converted 622. The two others, of Apache POI, hang it as they are. One more only
  opened after it was written again, so 621 were compared: in 605 every word of the original was there, in its order.
  Of the 16 others 8 show their own name or the time, 5 had deleted text of tracked changes, and 3 have «» of their
  own, which the comparison cut out.
- **A justified paragraph**: LibreOffice spread the original's last line over the page's width, in both formats, until the
  file's setting for it was changed (`../design/documents.md`). Word could not be tried. All 624 files have the setting, the
  301 whose originals had no place for it too; LibreOffice opened the 68 of those it was given: 2 .docx, the 25 .odt
  saved by Microsoft Office, and 41 others.

## PDF

- **Reading**: PDFBox's text of a page printed from LibreOffice had every paragraph, list and row of a table in
  order, in 0.1 s; of the brand guide, a designed page, it had all the words, some paragraphs cut in two and the
  colours' names apart from their values. `WrappedLines` in `core/` already joins the lines of a paragraph. A scanned
  page has no text at all: that is OCR, another model.
- **Writing the translation back into the page** is what a user would like and what costs most. The translation is
  longer or shorter than the text, the file has only the letters it used (no "ľ" in an English one), and nothing says
  what belongs to a paragraph. BabelDOC and PDFMathTranslate (AGPL-3.0) do it, in Python with a model that recognises
  a page's layout.
- **LibreOffice as a converter** does not help: it makes a text box of every line (27 on that page), so sentences
  arrive in pieces.
- PDFBox needs the JDK's `java.desktop` module, for its geometry: the window has it, the native command line does not.
