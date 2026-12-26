# A glossary: does Hy-MT3 use the user's terms, and what else changes

26 December 2026. Hy-MT3 7B and 1.8B (both Q4_K_M, greedy), in a llama-server of llama.cpp b13368 with raw prompts, on
the integrated GPU (Intel Arc B390). From English into Slovak and German, and from Slovak into English and German. The
answers were read by the program's author's assistant, not by a translator.

`desktop-translators.md` tried the model card's "Terminology" template once: the terms were used, and "uploads" became
*nahrádza* (replaces). This is the testing it asked for.

## What was asked

Nine terms with a translation the model does not choose by itself, such as *release pipeline* = *vydávacia linka*,
*repository* = *úložisko*, *landlord* = *majiteľ bytu*, *notice period* = *výpovedná lehota*; in German *Freigabestrecke*,
*Ablage*, *Wohnungsgeber*, *Kündigungszeitraum*. Twenty sentences: eight about software and eight of a lease, with 32
uses of a term between them, singular and plural and in several cases, and four sentences with no term at all.

Told in two ways, each with one line per term, `release pipeline translates to vydávacia linka`:

- the model card's **"Terminology"** template (`Reference the following translations:`), which `Profile.referenceParts`
  uses already to put formatting into a translation;
- the lines as **background information**, where `Profile.prefixParts` puts the paragraph before.

And each with only the terms that are in the sentence, or with all nine every time.

## The terms are used, and declined

Uses of a term that came out as the glossary has it, of 32:

| | 7B, Slovak | 7B, German | 1.8B, Slovak | 1.8B, German |
|---|---|---|---|---|
| No glossary | 9 | 0 | 3 | 0 |
| Terminology, the terms in the sentence | **32** | **32** | **32** | **32** |
| Terminology, all nine | 32 | 32 | 32 | 32 |
| Background, the terms in the sentence | 32 | 32 | 32 | 27 |
| Background, all nine | 32 | 32 | 32 | 32 |

The 7B model declines them: *do úložiska*, *tri úložiská*, *prehľadovú tabuľu*, *počas výpovednej lehoty*, *majiteľa
bytu*, *dva nové zostavovacie agenty*, *žiadosti o začlenenie*; in German *des Kündigungszeitraums*, *die Mietparteien*.
The 1.8B model left two of its 32 in Slovak as the glossary has them: *ktoré žiadosť o začlenenie*, *skrátil výpovednú
lehota*.

The glossary also repairs what the model gets wrong alone: *landlord* was *prevádzkovateľ nehnuteľnosti* (an operator of
a property) three times, *notice period* was *lehota na oznámenie*, *na upozornenie* and *na vypovedanie* in three
sentences, *build agent* was *build agent* and *agent na kompiláciu*.

## What else changes

- **A sentence with no term of the glossary** is word for word the same when it gets no terms: it gets the usual
  prompt. Given all nine terms, 2 of 4 changed with the 7B model in Slovak and 1 of 4 in German (*Ďakujem* became
  *Ďakujeme*, *fotky* became *fotografie*), and all 4 with the 1.8B model in Slovak. So only the terms that are in a text
  go with it.
- **The other words of a sentence with a term** change now and then, mostly for nothing: *videla* or *zistila*, *pred
  nastehovaním* or *predtým, ako sa nastehuje*, and *Preštuduj* became *Preštudujte*, the formal address.
- **Two errors that the usual prompt does not make**, with the 7B model in Slovak: *nahrádza* for "uploads" once more,
  in 1 of the 16 sentences with their terms as background (the Terminology template wrote *nahraje*), and the Czech
  *do zítra* for "by tomorrow" in 1 of the 6 paragraphs below, in every way that gave it a term.
- **Forty more terms that are not in the text**, 49 in all: the same three answers as with nine.

## With the paragraph before

The program gives a paragraph the one before it as background, so that "the doctor" is a woman after "Dr. Anna Novak".
Six paragraphs with such a context and a term, 7B into Slovak:

| Told | The terms used | The context kept |
|---|---|---|
| The context alone, as today | 2 of 8 | *volala lekárka* |
| The Terminology template alone | 8 of 8 | *volal lekár* |
| Background: the context, then the terms | **8 of 8** | ***volala lekárka*** |
| Background: the terms, then the context | 8 of 8 | *volal lekár* |
| Both templates in one prompt, which the model was not trained for | 8 of 8 | *volal lekár* |

Only one of the six tells the ways apart, the doctor. The others came out alike in all four ways with terms.

## A word in another sense

The glossary's word, meant otherwise, with its term given (7B, Slovak):

| | Without the glossary | With it |
|---|---|---|
| a thick deposit of mud | *hrubú vrstvu bahna* | the same |
| a large deposit of copper | *ložiskovú zložku medi* | *veľkú kauciu medi* (a bail of copper) |
| a repository of old maps | *úložisko starých map* | the same |
| the dashboard of the car | *palubnú dosku auta* | *prehľadovú tabuľu auta* |
| the estate agent showed us a building (the term is *build agent*) | *Realitný makléř* | the same |

Two of five: the model does what the glossary says. A glossary is for one subject.

## From Slovak

Four sentences of a lease with the terms declined in them (*výpovednej lehoty*, *nájomcovia*, *prenajímateľa*) and the
glossary in the nominative (*výpovedná lehota* = *termination period*, *nájomca* = *lessee*): every term used, into English
(*the lessees requested the lessor to shorten the termination period*) and into German (*Die Mietparteien haben den
Wohnungsgeber um eine Verkürzung des Kündigungszeitraums gebeten*). All four terms were given each time; finding them in
the text is the program's part and was not measured.

## Not tried

TranslateGemma, which has no such template. Other languages than these three. A glossary of hundreds of terms. Two terms
of which one is a part of the other. A term with formatting inside it. Whether the second answer of a paragraph with
formatting (`Translator.translateFormatted`) keeps the terms of the first: it is asked to use the first one's words, and
did in 25 of 28 (`document-translation.md`).
