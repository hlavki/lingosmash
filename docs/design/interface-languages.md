# The window in the website's languages: design

Status: built, all four steps of the plan (section 6), decided by the owner on 2026-12-20 (section 7). The
window's steps came in pull request #5, the website's in #6, both merged on 2026-12-20. Where the build
differs from this note (the tray's menu on Windows, made at each opening; the language list's root collation
and accent-free search), the sections say so or `app/README.md` does. On 2026-12-27 the owner asked for three languages the website does not
have, Simplified Chinese, Japanese and Korean: section 8. The sections before it speak of the eight.

## What the user sees

The window speaks the language of the system when it is one of the eight the website has
(`site/src/i18n/languages.ts`): English, Français, Deutsch, Slovenčina, Čeština, Svenska, Dansk, Norsk
(Bokmål). On any other system it stays English.

*Settings > General* gets a first row, **Interface language**, with a list: **Default**, then the eight
languages, each under its own name, in the website's order. Default follows the system and is what a new
installation has. A choice counts at once, as every setting does: the window, the popup, the open dialog and
the tray's menu change their words without a restart, and the choice is remembered.

Not in scope:

- **The command line.** `lingosmash`, both programs' `--help`, what `-v` logs and what goes to standard error
  stay English: they are read in terminals, scripts and bug reports.
- **Errors from below.** The window words its own texts. What it passes on from the code it shares with the
  command line stays English inside a translated frame: a `Failure`'s message under "The translator cannot
  start", the problem sentence of `SystemCheck`, the device a model runs on ("integrated GPU: ..."), and the
  labels of the files the window offers to free (`ModelStore.freeable`: "..., a download that did not finish").
- **Languages the website does not have**, and languages written from right to left.
- **An option of the command line.** The setting is the only way to choose; a window started to try a
  language gets it from its own preferences.

## 1. Where the texts live

Today the texts are string literals where they are drawn or made: about 150 in `TranslatorScreen.kt`,
`WindowMenu.kt`, `SettingsDialog.kt`, `TranslationPopup.kt`, `UpdateNotice.kt`, `FreeSpace.kt`,
`TranslatorModel.kt` and `NativeTray.kt`.

They move into one interface, `Texts`, in the package `eu.hlavki.lingosmash.ui.i18n` (the website's texts are
in `site/src/i18n/`): a property for a fixed text (`copy`, `detectLanguage`), a function for one with
something in it (`downloadingModel(model)`, `characters(count)`, `tokensPerSecond(perSecond)`). `English`
implements it and is the source, as `en.ts` is on the website; each other language is one more object in a
file of its own. A text missing in a language does not compile, and neither does one with a wrong argument:
what `site/src/i18n/index.ts` checks when the site is built, the compiler checks here.

Kotlin and not a table of keys, because of what the texts need:

- **Plurals.** "125 characters" is `1 znak`, `2 znaky`, `5 znakov` in Slovak; a function decides in each
  language's own way.
- **Order and agreement.** "German · detected" cannot be built by joining words: Slovak says
  `Rozpoznané: nemčina`. Every sentence is whole in every language.
- **Numbers and units.** A language says how it writes them: `1.3 s` in English, `1,3 s` in the seven others;
  French writes `5,1 Go` as its website does.

`InterfaceLanguage` is the list of the eight: the code, the language's own name, its `Texts`, and
`of(locale)`, which finds the system's (`nb`, `nn` and `no` are Norwegian, as on the website; everything
unknown is English). The system's language is `Locale.getDefault(Locale.Category.DISPLAY)`.

## 2. How the window gets them

- **Composables** read the texts of the language in use from a `CompositionLocal` that `TranslatorApp`
  provides, so no composable gets one more parameter.
- **State classes** that make texts today (`TranslatorModel.note`, the status and outcome of `UpdateNotice`,
  the advice of `WindowMenu`) keep what happened, not the sentence, and word it when asked, through the texts
  they are given. That is what lets a change of the language show at once, also in a note that is already on
  the screen. Their properties stay strings, so their tests read them as before.
- **The tray's menu** (`NativeTray.kt`: `LinuxTray`, `WindowsTray`, Compose's) is built from the texts in use
  and built again when the language changes: Linux's tells the desktop with dbusmenu's `LayoutUpdated` and the
  item's `NewToolTip`, and the desktop asks again; Windows' is made each time it opens; Compose's is composed
  anew.
- **`WindowSettings`** remembers the choice as `interfaceLanguage`, a code; no entry is Default.

## 3. The names of the languages to translate between

The pickers show the models' languages by their English names (`core`'s `hymt3-languages.tsv`, 102, and
`translategemma-languages.tsv`, 581). A Slovak window that lists "German" and "Slovak" is half done.

Decided: tables of the names in each interface language, in the app's resources, made from the JDK's own
data (CLDR) by a script kept in the repository, and a test that every language of both models has a name in
every table. Measured on JDK 27: all 102 and all 581 have a name in each of the eight languages. The search
in a list matches the name shown and the English one.

Why not ask the JDK while the window runs: the runtime in a distribution is linked from what `jdeps` finds
(`make-dist.sh`), which is `java.base` without `jdk.localedata`. Measured with `--limit-modules java.base`:
German in Slovak is "German", and 1.5 in Slovak is "1.5", not "nemčina" and "1,5". It would work in the IDE
and in the tests and be English in every release, with no test to say so. Adding the module changes what is
shipped, on three platforms.

A name stands in a sentence only in its dictionary form: Slovak "in German" is `v nemčine`, which no table
has. The sentences are worded around it ("Text already in the target language (nemčina)").

## 4. What stays as it is

- The language a translation goes into at the first start is still the system's (`Languages.defaultFor`),
  whatever the interface speaks.
- LingoSmash, Ctrl+C+C, the models' names and their licences are not translated.
- The brand's voice holds in every language (`branding/README.md`): brief, plain, active, and no claim the
  program does not keep. The descriptor in the About dialog takes the website's wording of each language.

## 5. Tests

- Every text of every language is not blank, and a text with an argument shows the argument (run over the
  interface's members, so a new text is covered without a new test).
- `InterfaceLanguage.of`: `sk_SK` is Slovak; `nb`, `nn` and `no` are Norwegian; `pt` is English.
- The setting: Default at first; a choice is remembered and shows at once, in the window, an open dialog and
  the popup (`ScreenInteractionTest`, `WindowMenuTest`, `TranslationPopupTest`); Default removes the entry.
- The tray's menu in the chosen language (`LinuxTrayTest`).
- `ScreenshotTest` draws the screens in German as well, the longest of the eight, to see what no longer fits.
- **The existing tests say English**, whatever the system: this machine is Slovak, and a test that took the
  system's language would fail here and pass on GitHub.

## 6. Plan

Steps 1 to 3 are one pull request for the app, a commit each (the owner's choice); step 4 is the website's.

1. **The texts in one place** (a refactor): `Texts` and `English`, the composables and the state classes on
   them. Nothing reads differently; no test changes, and `ScreenshotTest`'s pictures are the same before and
   after.
2. **Seven languages and the setting**: the translations, `InterfaceLanguage`, the row in the settings, the
   system's language as the default, the tray. `app/README.md` ("Desktop window", "Tests", "Not done"),
   `CLAUDE.md` and `site/README.md` stop saying that the interface is English only.
3. **The names of the languages** (section 3).
4. **The website** names the app's buttons as each language now has them; today they are English in every
   language because the app's were.

## 7. Decisions

Decided by the request: the eight languages of the website; a setting, whose first entry, Default, is the
system's language.

Decided by the owner, 2026-12-20:

1. **The names of the 102 and 581 languages are translated**, from tables made from CLDR (section 3), as
   step 3, rather than left English.
2. **Errors from below stay English** (see "Not in scope"). Translating every `Failure` would reach into
   `core/` and the command line.
3. **One pull request for the app** with a commit per step, and the website's in a pull request of its own.

Taken as proposed, with no objection:

4. **Numbers follow the interface language**: a decimal comma in the seven languages.
5. **No option on the command line.**
6. **Who reads the translations.** Slovak and Czech can be read by the owner. French, German, Swedish, Danish
   and Norwegian are written without a native speaker having read them, as the website's are; the pull
   request says so.

Refused:

- **`.properties` bundles with `MessageFormat`**: keys are found, or not, while the window runs; the plural of
  a Slavic language is awkward in `ChoiceFormat`; a native image needs each bundle registered.
- **Compose's own resources** (`stringResource`): their accessors are generated by the Gradle plugin, and
  this build is Maven's.
- **Letting the loaded model translate the interface**: texts nobody has read, different with every model,
  and none before a model is there.

## 8. Simplified Chinese, Japanese and Korean

In the window only, after the website's eight in the list. What they needed beyond a file each:

- **The code is `zh-Hans`**, in the preferences and in the table's name, not `zh`: Traditional Chinese can come
  beside it as `zh-Hant`. `InterfaceLanguage.of` goes by the script, else by the region (Taiwan, Hong Kong and
  Macao write Traditional), and gives those readers English rather than the other script unasked.
- **Sentences are not joined with a space** in Chinese and Japanese, and end in a full stop of their own:
  `Texts.fullStop`, with `sentence` and `sentences` for the texts that are put together, and `timeAndSpeed`.
- **No font is bundled.** A language no font of the system can draw is not offered and not taken from the system
  (`InterfaceLanguage.hasFont`). Refused: listing it all the same, which leads into a window of boxes whose
  settings cannot be read; and bundling a font, tens of megabytes for every user, which would be the owner's decision.
