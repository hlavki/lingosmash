package eu.hlavki.lingosmash.ui

import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import org.jetbrains.skia.EncodedImageFormat
import eu.hlavki.lingosmash.ManagedSettings
import eu.hlavki.lingosmash.LicensedTo
import eu.hlavki.lingosmash.Gpu
import eu.hlavki.lingosmash.KnownModel
import eu.hlavki.lingosmash.Language
import eu.hlavki.lingosmash.Machine
import eu.hlavki.lingosmash.SystemCheck
import eu.hlavki.lingosmash.Languages
import eu.hlavki.lingosmash.document.TextDocument
import eu.hlavki.lingosmash.ui.i18n.German
import eu.hlavki.lingosmash.ui.i18n.InterfaceLanguage
import eu.hlavki.lingosmash.ui.i18n.LocalTexts
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Draws the screens into PNG files under target/ui-screens, without a window or a display: a way to look at
 * the window from a build server, and a test that the screens can be drawn at all.
 */
class ScreenshotTest {
    private val directory: Path = Files.createDirectories(Path.of("target", "ui-screens"))

    private fun draw(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        val scene = ImageComposeScene(width = 980, height = 600) { TranslatorTheme(dark, content) }
        try {
            // a first frame, then one a second later: menus and dialogs open with an animation
            scene.render(0)
            val png = scene.render(1_000_000_000).encodeToData(EncodedImageFormat.PNG)!!.bytes
            Files.write(directory.resolve("$name.png"), png)
            assertTrue(png.size > 2000, "$name.png has only ${png.size} bytes")
        } finally {
            scene.close()
        }
    }

    @Test
    fun `the translator with a text and its translation`() {
        // Unconfined: the fake engine answers inside replace(), so the model is filled when it is drawn
        val model =
            TranslatorModel(FakeEngine(), Languages.HYMT3, needsSource = false, CoroutineScope(Dispatchers.Unconfined), typingPause = 0)
        model.chooseTarget(Languages.HYMT3.resolve("sk"))
        model.replace("The meeting has been moved to next Tuesday because the conference room is being renovated.\n\nThank you for your understanding.")
        draw("translator") {
            TranslatorScreen(
                model,
                "Hy-MT3-7B-Q4_K_M.gguf  ·  GPU: Intel(R) Arc(tm) B390 (PTL)",
                copy = {},
                paste = { null })
        }
        draw("translator-dark", dark = true) {
            TranslatorScreen(
                model,
                "Hy-MT3-7B-Q4_K_M.gguf  ·  GPU: Intel(R) Arc(tm) B390 (PTL)",
                copy = {},
                paste = { null })
        }
    }

    @Test
    fun `documents under the panes, in every state, and the place to drop one`() {
        val model = TranslatorModel(FakeEngine(), Languages.HYMT3, needsSource = false, CoroutineScope(Dispatchers.Unconfined), typingPause = 0)
        model.chooseTarget(Languages.HYMT3.resolve("sk"))
        model.replace("The meeting has been moved to next Tuesday.")
        // a scope that has ended: the documents stay as the test puts them
        val documents = Documents(FakeEngine(), CoroutineScope(Job().apply { cancel() }), model = { model })
        documents.add(listOf("annual report 2026.docx", "contract.odt", "notes.pdf", "minutes.docx", "thesis.docx").map(Path::of))
        val (report, contract, notes, _, thesis) = documents.all
        report.state = DocumentState.Translated(Path.of("annual report 2026.sk.docx"), TextDocument.Outcome(unformatted = 3, cutShort = 1, tooLong = 0))
        contract.state = DocumentState.Translating(done = 12, total = 21)
        notes.state = DocumentState.Failed("notes.pdf is no document this program can translate: it takes .docx and .odt", unexpected = false)
        draw("documents") { TranslatorScreen(model, "Hy-MT3-7B-Q4_K_M.gguf", copy = {}, paste = { null }, documents = documents) }
        listOf(report, contract, notes).forEach(documents::remove)
        thesis.state = DocumentState.Translated(Path.of("thesis.sk.docx"), TextDocument.Outcome(0, 0, 0))
        draw("documents-dark", dark = true) {
            CompositionLocalProvider(LocalTexts provides German) {
                TranslatorScreen(model, "Hy-MT3-7B-Q4_K_M.gguf", copy = {}, paste = { null }, documents = documents)
            }
        }
        draw("documents-drop") {
            TranslatorScreen(model, "Hy-MT3-7B-Q4_K_M.gguf", copy = {}, paste = { null }, documents = documents)
            DropHere()
        }
    }

    @Test
    fun `the empty translator`() {
        val model = TranslatorModel(FakeEngine(), Languages.HYMT3, needsSource = false, CoroutineScope(Dispatchers.Unconfined))
        draw("empty") {
            TranslatorScreen(
                model,
                "Hy-MT3-7B-Q4_K_M.gguf  ·  CPU: Intel(R) Core(TM) Ultra X9 388H",
                copy = {},
                paste = { null })
        }
    }

    @Test
    fun `the language list with its search field, light and dark`() {
        for (dark in listOf(false, true)) {
            draw(if (dark) "languages-dark" else "languages", dark) {
                Column(
                    Modifier.size(280.dp, 420.dp)
                        .background(androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainer)
                        .padding(vertical = 8.dp)
                ) {
                    LanguageList(Languages.HYMT3.resolve("sk"), Languages.HYMT3) {}
                }
            }
        }
    }

    @Test
    fun `a model that names the source language`() {
        val model = TranslatorModel(FakeEngine(), Languages.TRANSLATEGEMMA, needsSource = true, CoroutineScope(Dispatchers.Unconfined))
        draw("with-source") { TranslatorScreen(model, "translategemma-4b-it.Q4_K_M.gguf  ·  CPU", copy = {}, paste = { null }) }
    }

    /**
     * The screens of the repository's README: the translation is what Hy-MT3-7B (Q4_K_M) answered on the CPU,
     * 8 threads, with the numbers of that run (50 tokens, 6.5 s in all; 14.4 tokens/s while generating).
     */
    @Test
    fun `the README's screens, light and dark`() {
        val source = "The meeting has been moved to next Tuesday because the conference room is being renovated.\n\n" +
                "Thank you for your understanding."
        val translation = "Schôdza bola presunutá na budúci utorok, pretože sa rekonštruuje konferenčná miestnosť.\n\n" +
                "Ďakujem za vaše pochopenie."
        val recorded = object : Engine by FakeEngine() {
            override suspend fun translate(
                text: String, source: Language?, target: Language, second: Language?, onText: (String) -> Unit,
            ): Translated {
                onText(translation)
                return Translated(translation, complete = true, generatedTokens = 50, seconds = 6.54, language = target)
            }
        }
        val model = TranslatorModel(recorded, Languages.HYMT3, needsSource = false, CoroutineScope(Dispatchers.Unconfined), typingPause = 0)
        model.chooseTarget(Languages.HYMT3.resolve("sk"))
        model.replace(source)
        val status = "Hy-MT3-7B-Q4_K_M.gguf  ·  CPU: Intel(R) Core(TM) Ultra X9 388H"
        val menu = menu()
        // none given yet, as the window starts: the pane offers "Document…"
        val documents = Documents(recorded, CoroutineScope(Dispatchers.Unconfined), model = { model })
        draw("readme-light") {
            WithMenu(menu) { TranslatorScreen(model, status, copy = {}, paste = { null }, documents = documents) }
        }
        draw("readme-dark", dark = true) {
            WithMenu(menu) { TranslatorScreen(model, status, copy = {}, paste = { null }, documents = documents) }
        }
    }

    /**
     * The website's popup of Ctrl+C+C, light and dark, at twice the size (sharp on a screen that scales):
     * copied to docs/screenshots/popup-light.png and popup-dark.png.
     */
    @Test
    fun `the site's popup, light and dark`() {
        val translation = "Schôdza bola presunutá na budúci utorok, pretože sa rekonštruuje konferenčná miestnosť."
        val recorded = object : Engine by FakeEngine() {
            override suspend fun translate(
                text: String, source: Language?, target: Language, second: Language?, onText: (String) -> Unit,
            ): Translated {
                onText(translation)
                return Translated(translation, complete = true, generatedTokens = 26, seconds = 1.31, language = target)
            }
        }
        val model = TranslatorModel(recorded, Languages.HYMT3, needsSource = false, CoroutineScope(Dispatchers.Unconfined), typingPause = 0)
        model.chooseTarget(Languages.HYMT3.resolve("sk"))
        model.replace("The meeting has been moved to next Tuesday because the conference room is being renovated.")
        for (dark in listOf(false, true)) {
            val scene = ImageComposeScene(width = 880, height = 540, density = androidx.compose.ui.unit.Density(2f)) {
                TranslatorTheme(dark) { TranslationPopup(model, copy = {}, openWindow = {}, close = {}) }
            }
            try {
                scene.render(0)
                val png = scene.render(1_000_000_000).encodeToData(EncodedImageFormat.PNG)!!.bytes
                Files.write(directory.resolve(if (dark) "site-popup-dark.png" else "site-popup-light.png"), png)
            } finally {
                scene.close()
            }
        }
    }

    /** The window's menu: models as this computer would run them (all but one downloaded), and the check of the computer. */
    private fun menu(server: ServerSettings = ServerSettings(CoroutineScope(Dispatchers.Unconfined)), organisation: OrganisationWatch? = null) = WindowMenu(
        CoroutineScope(Dispatchers.Unconfined), server,
        options = {
            checkResult.verdicts.map { verdict ->
                val here = verdict.model != KnownModel.TRANSLATEGEMMA_4B
                ModelOption(verdict, downloaded = here, stored = if (here) storedBytes.getValue(verdict.model) else 0L)
            }
        },
        measure = { checkResult },
        choose = {},
        version = "0.1.0",
        organisation = organisation,
    )

    private val storedBytes = mapOf(
        KnownModel.HYMT3_7B to 5_145_531_232,
        KnownModel.HYMT3_1_8B to 1_348_432_160,
        KnownModel.TRANSLATEGEMMA_12B to 7_300_794_112,
    )

    /** A distribution that looks for new versions daily and has found none. */
    private fun updates(): UpdateNotice {
        val store = MemoryPreferences().also { it.values["checkForUpdates"] = "true" }
        return UpdateNotice(
            CoroutineScope(Dispatchers.Unconfined), eu.hlavki.lingosmash.Version.parse("0.4.1"), WindowSettings { store }, active = true,
            check = { eu.hlavki.lingosmash.UpdateCheck.UpToDate(eu.hlavki.lingosmash.Version.parse("0.4.1")!!) },
        )
    }

    private val checkResult = run {
        val machine = Machine(
            "Intel(R) Core(TM) Ultra X9 388H",
            16,
            "AVX2",
            62L shl 30,
            41L shl 30,
            listOf(Gpu("Intel(R) Arc(tm) B390 (PTL)", true, 0, 0)),
            90e9,
            Path.of("/home/user/.local/share/lingosmash/models"),
            412_000_000_000,
        )
        CheckResult(machine, SystemCheck.verdicts(machine) { it != KnownModel.TRANSLATEGEMMA_4B }, librariesLoaded = true)
    }

    @Composable
    private fun WithMenu(
        menu: WindowMenu,
        current: KnownModel? = KnownModel.HYMT3_7B,
        updates: UpdateNotice? = null,
        translator: TranslatorModel? = null,
        content: @Composable () -> Unit,
    ) = Box(Modifier.fillMaxSize()) {
        content()
        MenuButton(menu, Modifier.align(Alignment.TopEnd).padding(top = 7.dp, end = 10.dp), updates)
        SettingsDialog(menu, current, updates, translator, formality = translator != null)
        CheckDialog(menu, current)
        AboutDialog(menu)
        RemoveModelDialog(menu)
    }

    @Test
    fun `the menu, the settings, the check of the computer, about, and the note on a slow model`() {
        val model =
            TranslatorModel(FakeEngine(), Languages.HYMT3, needsSource = false, CoroutineScope(Dispatchers.Unconfined), typingPause = 0)
        // not the language of whoever draws them: the screens are the same everywhere
        model.chooseTarget(Languages.HYMT3.resolve("sk"))
        model.replace("The meeting has been moved to next Tuesday.")
        val status = "Hy-MT3-7B-Q4_K_M.gguf  ·  CPU: Intel(R) Core(TM) Ultra X9 388H"
        val updates = updates()
        for (dark in listOf(false, true)) {
            val suffix = if (dark) "-dark" else ""
            draw("menu$suffix", dark) {
                WithMenu(menu().also { it.openMenu() }, updates = updates) { TranslatorScreen(model, status, copy = {}, paste = { null }) }
            }
            draw("settings$suffix", dark) {
                WithMenu(menu().also { it.showSettings() }, updates = updates, translator = model) {
                    TranslatorScreen(model, status, copy = {}, paste = { null })
                }
            }
            draw("settings-models$suffix", dark) {
                WithMenu(menu().also { it.showSettings(SettingsPage.MODELS) }, updates = updates, translator = model) {
                    TranslatorScreen(model, status, copy = {}, paste = { null })
                }
            }
        }
        // a server in place of this computer, connected, and one that did not answer
        for (dark in listOf(false, true)) {
            val server = ServerSettings(CoroutineScope(Dispatchers.Unconfined), address = "grpc://other:8070", key = "secret-key", inUse = true)
            val menu = menu(server).also { it.showSettings(SettingsPage.MODELS) }
            draw(if (dark) "settings-server-dark" else "settings-server", dark) {
                SettingsDialog(menu, current = null, serverModel = "Hy-MT3-7B-Q4_K_M.gguf")
            }
        }
        draw("settings-server-failed") {
            val server = ServerSettings(
                CoroutineScope(Dispatchers.Unconfined), address = "http://other:8080",
                connectTo = { _, _ -> throw eu.hlavki.lingosmash.Failure("cannot reach the llama-server at http://other:8080/: connection refused") },
            )
            server.chooseServer()
            server.connect()
            SettingsDialog(menu(server).also { it.showSettings(SettingsPage.MODELS) }, current = null)
        }
        // the question before a removal, over the settings it was asked from
        draw("settings-remove") {
            val menu = menu().also {
                it.showSettings(SettingsPage.MODELS)
                it.askRemove(it.models!!.first { option -> option.verdict.model == KnownModel.TRANSLATEGEMMA_12B })
            }
            WithMenu(menu, updates = updates, translator = model) { TranslatorScreen(model, status, copy = {}, paste = { null }) }
        }
        draw("check") { WithMenu(menu().also { it.showCheck() }) { TranslatorScreen(model, status, copy = {}, paste = { null }) } }
        draw("about") { WithMenu(menu().also { it.showAbout() }) { TranslatorScreen(model, status, copy = {}, paste = { null }) } }
        val slow = SystemCheck.verdict(checkResult.machine.let {
            Machine(
                it.cpu,
                it.cores,
                it.vectors,
                it.totalMemory,
                it.availableMemory,
                emptyList(),
                30e9,
                it.modelsDir,
                it.freeDisk
            )
        }, KnownModel.HYMT3_7B, downloaded = true)
        draw("slow-note") {
            WithMenu(menu()) { TranslatorScreen(model, status, copy = {}, paste = { null }, note = FitAdvice.statusNote(slow)) }
        }
    }

    @Test
    fun `the glossary in the settings and the status line, in use and not used`() {
        val model =
            TranslatorModel(FakeEngine(), Languages.HYMT3, needsSource = false, CoroutineScope(Dispatchers.Unconfined), typingPause = 0)
        model.chooseTarget(Languages.HYMT3.resolve("sk"))
        model.replace("The landlord called.")
        val file = Path.of("/home/user/lease-of-the-flat-in-the-old-town-2026-signed.tsv")
        val status = "Hy-MT3-7B-Q4_K_M.gguf  ·  CPU: Intel(R) Core(TM) Ultra X9 388H"
        for (noTerms in listOf(null, NoTerms.MODEL)) {
            val name = if (noTerms == null) "glossary" else "glossary-not-used"
            draw(name) { TranslatorScreen(model, status, copy = {}, paste = { null }, glossary = file, noTerms = noTerms) }
            val scope = CoroutineScope(Dispatchers.Unconfined)
            val menu = WindowMenu(
                scope, ServerSettings(scope), options = { emptyList() }, measure = { checkResult }, choose = {}, version = "0.1.0",
                glossary = GlossarySettings(scope, file),
            )
            menu.showSettings()
            draw("settings-$name") { SettingsDialog(menu, current = null, updates(), model, formality = noTerms == null, noTerms = noTerms) }
        }
    }

    @Test
    fun `the translator, its settings, the check and the popup in German, whose words are the longest`() =
        drawScreensIn(InterfaceLanguage.GERMAN)

    /** Where no font has the letters, as on GitHub's runners, the pictures show boxes in their place. */
    @Test
    fun `the same screens in Chinese, Japanese and Korean`() {
        for (language in listOf(InterfaceLanguage.CHINESE_SIMPLIFIED, InterfaceLanguage.JAPANESE, InterfaceLanguage.KOREAN)) drawScreensIn(language)
    }

    private fun drawScreensIn(language: InterfaceLanguage) {
        val model = TranslatorModel(
            FakeEngine(), Languages.HYMT3, needsSource = false, CoroutineScope(Dispatchers.Unconfined), typingPause = 0,
            texts = { language.texts },
        )
        model.chooseTarget(Languages.HYMT3.resolve("sk"))
        model.replace("The meeting has been moved to next Tuesday.")
        val status = "Hy-MT3-7B-Q4_K_M.gguf  ·  CPU: Intel(R) Core(TM) Ultra X9 388H"
        val updates = updates()

        @Composable
        fun InLanguage(content: @Composable () -> Unit) = CompositionLocalProvider(LocalTexts provides language.texts, content = content)
        draw("${language.code}-menu") {
            InLanguage { WithMenu(menu().also { it.openMenu() }, updates = updates) { TranslatorScreen(model, status, copy = {}, paste = { null }) } }
        }
        draw("${language.code}-settings") {
            InLanguage {
                WithMenu(menu().also { it.showSettings() }, updates = updates, translator = model) {
                    TranslatorScreen(model, status, copy = {}, paste = { null })
                }
            }
        }
        draw("${language.code}-settings-models") {
            InLanguage {
                WithMenu(menu().also { it.showSettings(SettingsPage.MODELS) }, updates = updates, translator = model) {
                    TranslatorScreen(model, status, copy = {}, paste = { null })
                }
            }
        }
        val byOrganisation = ServerSettings(
            CoroutineScope(Dispatchers.Unconfined), address = "grpc://translate.example.org", inUse = true,
            addressIsSet = true, offersThisComputer = false,
        )
        val organisation = OrganisationWatch(
            ManagedSettings(server = "grpc://translate.example.org"), LicensedTo("Example s.r.o.", LocalDate.of(2099, 12, 31)), texts = { language.texts },
        )
        draw("${language.code}-settings-organisation") {
            InLanguage {
                WithMenu(menu(byOrganisation, organisation).also { it.showSettings(SettingsPage.MODELS) }, updates = updates, translator = model) {
                    TranslatorScreen(model, status, copy = {}, paste = { null })
                }
            }
        }
        draw("${language.code}-check") { InLanguage { WithMenu(menu().also { it.showCheck() }) { TranslatorScreen(model, status, copy = {}, paste = { null }) } } }
        drawSized("${language.code}-popup", 440, 270) { InLanguage { TranslationPopup(model, copy = {}, openWindow = {}, close = {}) } }
    }

    @Test
    fun `the tray icons on light and dark panels, at the sizes trays use`() {
        draw("tray-icons") {
            val density = LocalDensity.current
            val kinds = listOf(
                Triple("mono", false, Brand.monochromeSymbol(density, dark = false)),
                Triple("mono", true, Brand.monochromeSymbol(density, dark = true)),
                Triple("color", false, Brand.symbol(density)),
                Triple("color", true, Brand.symbol(density)),
            )
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                for ((name, dark, icon) in kinds) {
                    Row(
                        Modifier.background(if (dark) Color(0xFF1C2A42) else Color(0xFFEEF2F7)).padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        for (size in listOf(16, 22, 24, 32, 48, 64)) Image(icon, null, Modifier.size(size.dp))
                        Text("$name, ${if (dark) "dark" else "light"} panel", color = if (dark) Color.White else Color.Black)
                    }
                }
            }
        }
    }

    @Test
    fun `the popup of Ctrl+C+C`() {
        val model =
            TranslatorModel(FakeEngine(), Languages.HYMT3, needsSource = false, CoroutineScope(Dispatchers.Unconfined), typingPause = 0)
        model.chooseTarget(Languages.HYMT3.resolve("sk"))
        model.replace("The meeting has been moved to next Tuesday because the conference room is being renovated.")
        drawSized("popup", 440, 270) { TranslationPopup(model, copy = {}, openWindow = {}, close = {}) }
        drawSized("popup-dark", 440, 270, dark = true) { TranslationPopup(model, copy = {}, openWindow = {}, close = {}) }
        drawSized("popup-loading", 440, 270) { TranslationPopup(null, copy = {}, openWindow = {}, close = {}) }
    }

    private fun drawSized(name: String, width: Int, height: Int, dark: Boolean = false, content: @Composable () -> Unit) {
        val scene = ImageComposeScene(width = width, height = height) { TranslatorTheme(dark, content) }
        try {
            scene.render(0)
            Files.write(directory.resolve("$name.png"), scene.render(1_000_000_000).encodeToData(EncodedImageFormat.PNG)!!.bytes)
        } finally {
            scene.close()
        }
    }

    @Test
    fun `loading and failure`() {
        draw("loading") { LoadingScreen() }
        draw("loading-dark", dark = true) { LoadingScreen() }
        draw("last-failure") { LastScreen("the settings of your organisation need a LingoSmash server with a licence of LingoSmash Enterprise: Server is not set (see https://lingosmash.app)", isFailure = true) }
        draw("last-words") { LastScreen(German.settingsChanged, isFailure = false) }
        draw("failed") { FailedScreen("model file not found: /data/models/my-model.gguf") {} }
    }

    @Test
    fun `the question about new versions, and the notice of one`() {
        val store = MemoryPreferences()
        val updates = UpdateNotice(
            CoroutineScope(Dispatchers.Unconfined), eu.hlavki.lingosmash.Version.parse("0.2.1"), WindowSettings { store }, active = true,
            check = { eu.hlavki.lingosmash.UpdateCheck.UpToDate(eu.hlavki.lingosmash.Version.parse("0.2.1")!!) },
        )
        updates.askIfNeeded()
        draw("update-question") { UpdateDialogs(updates) {} }
        val model =
            TranslatorModel(FakeEngine(), Languages.HYMT3, needsSource = false, CoroutineScope(Dispatchers.Unconfined), typingPause = 0)
        model.chooseTarget(Languages.HYMT3.resolve("sk"))
        model.replace("Thank you for your understanding.")
        draw("update-notice") {
            TranslatorScreen(
                model,
                "Hy-MT3-7B-Q4_K_M.gguf  ·  GPU: Intel(R) Arc(tm) B390 (PTL)",
                copy = {},
                paste = { null },
                update = "LingoSmash 0.3.0 is available"
            )
        }
    }

    @Test
    fun `the question before a download, its no, and the offer to free space`() {
        val folder = "/home/user/.local/share/lingosmash/models"
        draw("ask-download") {
            AskDownloadScreen(
                KnownModel.HYMT3_7B,
                null,
                folder,
                alternative = null,
                download = {},
                keep = {},
                chooseAnother = {})
        }
        draw("ask-download-dark", dark = true) {
            AskDownloadScreen(
                KnownModel.HYMT3_7B,
                null,
                folder,
                alternative = null,
                download = {},
                keep = {},
                chooseAnother = {})
        }
        draw("ask-download-switch") {
            AskDownloadScreen(
                KnownModel.TRANSLATEGEMMA_12B,
                null,
                folder,
                alternative = KnownModel.HYMT3_7B.title,
                download = {},
                keep = {},
                chooseAnother = {})
        }
        val dir = Path.of(folder)
        val items = listOf(
            eu.hlavki.lingosmash.Freeable(
                KnownModel.TRANSLATEGEMMA_12B.title,
                dir.resolve(KnownModel.TRANSLATEGEMMA_12B.file),
                7_300_794_112,
                KnownModel.TRANSLATEGEMMA_12B
            ),
            eu.hlavki.lingosmash.Freeable(
                "Hy-MT3-7B-IQ2.gguf, an earlier version of Hy-MT3 7B",
                dir.resolve("Hy-MT3-7B-IQ2.gguf"),
                3_870_000_000,
                null
            ),
            eu.hlavki.lingosmash.Freeable(
                "${KnownModel.HYMT3_1_8B.title}, a download that did not finish",
                dir.resolve(KnownModel.HYMT3_1_8B.file + ".part"),
                400_000_000,
                KnownModel.HYMT3_1_8B
            ),
        )
        val free = FreeSpace(items, CoroutineScope(Dispatchers.Unconfined), remove = { 0L }, keep = {})
        free.toggle(items[0])
        draw("free-space") { FreeSpaceDialog(free) }
    }
}
