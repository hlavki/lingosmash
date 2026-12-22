# When the small model translates the background and not the text

22 December 2026. Hy-MT3's prompt has a place for background information, and every paragraph gets the text before it
there ("Context" in `../../app/README.md`). A report with a table, translated by Hy-MT3 1.8B, came back with the
report's introduction where its signature "Anna Novak" should have been. LingoSmash 0.7.0 does the same with plain text;
a document shows it more often, because it is full of headings, table cells and names.

## How often

Eleven made-up documents (a report, a CV, an invoice, minutes, a manual, a recipe, a letter from a school, a medical
report, a page of questions, a contract and an invitation in Slovak), every text after the first with its background and
without; greedy, Q4_K_M, llama-server b13368, the prompts as `Profile` writes them.

| | Texts | Wrong answers |
|---|---|---|
| 1.8B, with the background, into ten languages | 1,058 | 42 |
| 1.8B, the same without it | 988 | 0 |
| 1.8B, only told the source language, the Slovak contract | 70 | 0 |
| 7B, with the background, into German, French and English | 190 | 0 |

The texts it goes wrong with are short: 3 to 32 characters, though 151 of the 1,058 had more than 60.

## What such an answer looks like

- 34 begin with the template's own heading, translated: "[Hintergrundinformationen]", "[Informacje Wstępne]", or with the
  text itself in brackets.
- 7 are the background without a heading, always far too long: 274 characters for "Kind regards,".
- 1 is the prompt's instruction, translated, and the right answer on the next line.

A good answer to a short text was never longer than three times the text and 20 characters, and never had a line more.

## The rule

An answer of the 1.8B model is given up, and the text asked for once more without the background, when it begins with
a bracket that the text does not have; and for a text of up to 60 characters also when it is longer than four times
the text and 40 characters, or has more lines (`BackgroundWatch` in `core/`). The 7B model's answers are not watched
(`Profile.confusesBackground`). So a long text waits only for its first character, and a short one for its end, which
is a moment.

It was made from the first 834 answers, where it finds all 28 wrong ones, and tried on 224 of five documents it had
not seen: all 14 wrong ones found. It gave up no good answer of the 1,016. If it does, the text is translated without
its context, which is no more than a worse translation.

Leaving the background out for this model altogether would be simpler, and take the context from every paragraph for
one in 25 that goes wrong.

**Not known**: a long text whose answer goes wrong without a bracket. None was seen; it would be shown.
