package eu.hlavki.lingosmash.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.EncodedImageFormat
import eu.hlavki.lingosmash.Languages
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Draws the screens into PNG files under target/ui-screens, without a window or a display: a way to look at
 * the window from a build server, and a test that the screens can be drawn at all.
 */
class ScreenshotTest {
    private val directory: Path = Files.createDirectories(Path.of("target", "ui-screens"))

    private fun draw(name: String, content: @Composable () -> Unit) {
        val scene = ImageComposeScene(width = 980, height = 560) { TranslatorTheme(content) }
        try {
            val png = scene.render().encodeToData(EncodedImageFormat.PNG)!!.bytes
            Files.write(directory.resolve("$name.png"), png)
            assertTrue(png.size > 2000, "$name.png has only ${png.size} bytes")
        } finally {
            scene.close()
        }
    }

    @Test
    fun `the translator with a text and its translation`() {
        // Unconfined: the fake engine answers inside replace(), so the model is filled when it is drawn
        val model = TranslatorModel(FakeEngine(), Languages.HYMT3, needsSource = false, CoroutineScope(Dispatchers.Unconfined), typingPause = 0)
        model.chooseTarget(Languages.HYMT3.resolve("sk"))
        model.replace("The meeting has been moved to next Tuesday because the conference room is being renovated.\n\nThank you for your understanding.")
        draw("translator") { TranslatorScreen(model, "Hy-MT3-7B-IQ2.gguf  ·  GPU: Intel(R) Arc(tm) B390 (PTL)", copy = {}, paste = { null }) }
    }

    @Test
    fun `the empty translator`() {
        val model = TranslatorModel(FakeEngine(), Languages.HYMT3, needsSource = false, CoroutineScope(Dispatchers.Unconfined))
        draw("empty") { TranslatorScreen(model, "Hy-MT3-7B-IQ2.gguf  ·  CPU: Intel(R) Core(TM) Ultra X9 388H", copy = {}, paste = { null }) }
    }

    @Test
    fun `a model that names the source language`() {
        val model = TranslatorModel(FakeEngine(), Languages.TRANSLATEGEMMA, needsSource = true, CoroutineScope(Dispatchers.Unconfined))
        draw("with-source") { TranslatorScreen(model, "translategemma-4b-it.Q4_K_M.gguf  ·  CPU", copy = {}, paste = { null }) }
    }

    @Test
    fun `loading and failure`() {
        draw("loading") { LoadingScreen() }
        draw("failed") { FailedScreen("model file not found: models/Hy-MT3-7B-IQ2.gguf (fetch a model with ./get-model.sh)") }
    }
}
