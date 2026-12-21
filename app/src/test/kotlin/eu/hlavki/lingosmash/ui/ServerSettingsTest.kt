package eu.hlavki.lingosmash.ui

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.runSkikoComposeUiTest
import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.Fit
import eu.hlavki.lingosmash.KnownModel
import eu.hlavki.lingosmash.Verdict
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** This computer or a server, as the settings choose it: the state, then the page that draws it. */
@OptIn(ExperimentalTestApi::class)
class ServerSettingsTest {
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val connected = mutableListOf<Pair<String, String?>>()
    private var left = 0

    private fun settings(address: String = "", key: String = "", inUse: Boolean = false, answer: suspend () -> Unit = {}) = ServerSettings(
        scope, address, key, inUse,
        connectTo = { to, with ->
            answer()
            connected += to to with
        },
        leave = { left++ },
    )

    @Test
    fun `choosing a server only shows its form, connecting uses it, and this computer counts at once`() {
        val server = settings()
        server.chooseServer()
        assertTrue(server.shown)
        assertFalse(server.inUse, "nothing is connected yet")
        server.type(" http://host:8080 ")
        server.connect()
        assertEquals(listOf<Pair<String, String?>>("http://host:8080" to null), connected)
        assertTrue(server.inUse)
        server.chooseThisComputer()
        assertFalse(server.inUse)
        assertEquals(1, left)
    }

    @Test
    fun `looking at the form and back changes nothing`() {
        val server = settings()
        server.chooseServer()
        server.chooseThisComputer()
        assertEquals(0, left, "the model here was in use all along")
    }

    @Test
    fun `what is no address is said without asking any server`() {
        val server = settings(address = "host:8080")
        server.connect()
        assertEquals(ServerSettings.Problem.NoAddress, server.failure)
        assertEquals(emptyList(), connected)
        server.type("grpc://host:8070")
        assertNull(server.failure, "a change takes the message away")
    }

    @Test
    fun `a server that does not answer leaves this computer in use`() {
        val server = settings(address = "http://host:8080") { throw Failure("cannot reach it") }
        server.connect()
        assertEquals("cannot reach it", assertIs<ServerSettings.Problem.Refused>(server.failure).message)
        assertFalse(server.inUse)
        assertFalse(server.connecting)
    }

    @Test
    fun `a try given up no longer counts, whenever it ends`() {
        val answer = CompletableDeferred<Unit>()
        val server = settings(address = "http://host:8080") { answer.await() }
        server.connect()
        assertTrue(server.connecting)
        server.chooseThisComputer()
        assertFalse(server.connecting)
        answer.complete(Unit)
        assertFalse(server.inUse)
        assertEquals(emptyList(), connected)
    }

    private fun ComposeUiTest.show(server: ServerSettings, models: Int = 1, serverModel: String? = null) {
        val menu = WindowMenu(
            scope, server,
            options = { KnownModel.entries.take(models).map { ModelOption(Verdict(it, Fit.GOOD, 20.0, "", emptyList(), null), downloaded = true) } },
            measure = { error("not measured") }, choose = {}, version = "1",
        )
        menu.showSettings(SettingsPage.MODELS)
        setContent { TranslatorTheme { SettingsDialog(menu, current = null, serverModel = serverModel) } }
        waitForIdle()
    }

    @Test
    fun `the page asks for the address and the key, and Enter connects`() = runComposeUiTest {
        show(settings())
        onNodeWithText("Hy-MT3 7B").assertExists()
        onNodeWithText("A server").performClick()
        waitForIdle()
        onNodeWithText("Hy-MT3 7B").assertDoesNotExist()
        onNodeWithText("Connect").assertIsNotEnabled()
        onNode(hasSetTextAction() and hasText("Address")).performTextInput("grpc://host:8070")
        onNode(hasSetTextAction() and hasText("API key, if it wants one")).performTextInput("secret")
        waitForIdle()
        onNodeWithText("••••••").assertExists("the key is not shown")
        onNodeWithText("Connect").assertIsEnabled()
        onNode(hasSetTextAction() and hasText("Address")).performImeAction()
        waitForIdle()
        assertEquals(listOf<Pair<String, String?>>("grpc://host:8070" to "secret"), connected)
    }

    @Test
    fun `the page names the model of the server in use, until its address is changed`() = runComposeUiTest {
        val server = settings(address = "http://host:8080", inUse = true)
        show(server, serverModel = "Hy-MT3-7B-Q4_K_M.gguf")
        onNodeWithText("Connected: Hy-MT3-7B-Q4_K_M.gguf").assertExists()
        onNodeWithText("Connect").assertIsNotEnabled()
        server.type("http://other:8080")
        waitForIdle()
        onNodeWithText("Connected: Hy-MT3-7B-Q4_K_M.gguf").assertDoesNotExist()
        onNodeWithText("Connect").assertIsEnabled()
    }

    @Test
    fun `a server that did not answer at the start can be tried again`() = runComposeUiTest {
        show(settings(address = "http://host:8080", inUse = true), serverModel = null)
        onNodeWithText("Connect").assertIsEnabled()
    }

    @Test
    fun `a page that fits shows no scrollbar`() = runComposeUiTest {
        show(settings(), models = KnownModel.entries.size)
        onNodeWithTag("scrollbar").assertDoesNotExist()
    }

    @Test
    fun `in a small window a page that goes on below shows a scrollbar`() = runSkikoComposeUiTest(size = Size(800f, 420f)) {
        show(settings(), models = KnownModel.entries.size)
        onNodeWithTag("scrollbar").assertExists()
    }
}
