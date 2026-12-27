package eu.hlavki.lingosmash.ui

import org.freedesktop.dbus.DBusPath
import org.freedesktop.dbus.bin.EmbeddedDBusDaemon
import org.freedesktop.dbus.connections.impl.DBusConnectionBuilder
import org.freedesktop.dbus.interfaces.Properties
import org.freedesktop.dbus.types.UInt32
import org.freedesktop.dbus.types.Variant
import eu.hlavki.lingosmash.ui.i18n.InterfaceLanguage
import eu.hlavki.lingosmash.ui.i18n.Slovak
import eu.hlavki.lingosmash.ui.i18n.WindowLanguage
import java.awt.image.BufferedImage
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The Linux tray on a bus of its own (dbus-java's embedded daemon), with a stand-in for the desktop's
 * StatusNotifierWatcher: what Plasma reads from it, and what its clicks do.
 */
class LinuxTrayTest {
    private class Watcher : StatusNotifierWatcher {
        val registered = LinkedBlockingQueue<String>()

        override fun RegisterStatusNotifierItem(service: String) {
            registered.add(service)
        }

        override fun getObjectPath() = "/StatusNotifierWatcher"
    }

    @Test
    fun `the desktop finds the item, its icon and its menu, and the clicks reach the window`() {
        if (!System.getProperty("os.name").startsWith("Linux")) return
        val address = "unix:path=${createTempDirectory("lingosmash-bus")}/bus"
        // the daemon listens where the connections connect to
        EmbeddedDBusDaemon("$address,listen=true").use { daemon ->
            daemon.startInBackgroundAndWait(10_000)
            DBusConnectionBuilder.forAddress(address).withShared(false).build().use { desktop ->
                val watcher = Watcher()
                desktop.requestBusName("org.kde.StatusNotifierWatcher")
                desktop.exportObject("/StatusNotifierWatcher", watcher)

                val done = LinkedBlockingQueue<String>()
                val actions = TrayActions(
                    open = { done.add("open") }, translateClipboard = { done.add("clipboard") }, quit = { done.add("quit") },
                    checkForUpdates = { done.add("updates") },
                )
                val image =
                    { size: Int -> BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB).also { it.setRGB(0, 0, 0x80FF8200.toInt()) } }
                LinuxTray.start(image, actions, address).use { tray ->
                    val name = assertNotNull(watcher.registered.poll(5, TimeUnit.SECONDS), "the item registers with the watcher")
                    assertTrue(name.startsWith("org.kde.StatusNotifierItem-"), name)

                    val properties =
                        desktop.getRemoteObject(name, LinuxTray.ITEM_PATH, Properties::class.java).GetAll("org.kde.StatusNotifierItem")
                    assertEquals("LingoSmash", properties.getValue("Title").value)
                    assertEquals("Active", properties.getValue("Status").value)
                    assertEquals(LinuxTray.MENU_PATH, (properties.getValue("Menu").value as DBusPath).path)
                    assertEquals("a(iiay)", properties.getValue("IconPixmap").sig)
                    val icons = properties.getValue("IconPixmap").value as List<*>
                    assertEquals(6, icons.size, "the icon in six sizes")

                    val menu = desktop.getRemoteObject(name, LinuxTray.MENU_PATH, DBusMenu::class.java)
                    val layout = menu.GetLayout(0, -1, emptyList()).b
                    assertEquals(0, layout.id)
                    val labels = layout.children.map { child -> labelOf(child) }
                    assertContentEquals(
                        listOf("Open translator", "Translate clipboard", "-", "Check for updates…", "-", "Quit"), labels,
                    )

                    menu.Event(6, "clicked", Variant(""), UInt32(0))
                    assertEquals("quit", done.poll(5, TimeUnit.SECONDS))
                    menu.Event(2, "clicked", Variant(""), UInt32(0))
                    assertEquals("clipboard", done.poll(5, TimeUnit.SECONDS))
                    menu.Event(4, "clicked", Variant(""), UInt32(0))
                    assertEquals("updates", done.poll(5, TimeUnit.SECONDS))
                    // a separator is no entry to click
                    menu.Event(3, "clicked", Variant(""), UInt32(0))
                    assertEquals(null, done.poll(200, TimeUnit.MILLISECONDS))
                    tray.simulateClick()
                    assertEquals("open", done.poll(5, TimeUnit.SECONDS))
                }
            }
        }
    }

    @Test
    fun `another interface language gives the menu and the tooltip its words, and the desktop is told`() {
        if (!System.getProperty("os.name").startsWith("Linux")) return
        val address = "unix:path=${createTempDirectory("lingosmash-bus")}/bus"
        EmbeddedDBusDaemon("$address,listen=true").use { daemon ->
            daemon.startInBackgroundAndWait(10_000)
            DBusConnectionBuilder.forAddress(address).withShared(false).build().use { desktop ->
                val watcher = Watcher()
                desktop.requestBusName("org.kde.StatusNotifierWatcher")
                desktop.exportObject("/StatusNotifierWatcher", watcher)
                val layouts = LinkedBlockingQueue<Long>()
                desktop.addSigHandler(DBusMenu.LayoutUpdated::class.java) { layouts.add(it.revision.toLong()) }
                val tooltips = LinkedBlockingQueue<String>()
                desktop.addSigHandler(StatusNotifierItem.NewToolTip::class.java) { tooltips.add(it.path) }

                val language = WindowLanguage(system = InterfaceLanguage.ENGLISH)
                val actions = TrayActions(open = {}, translateClipboard = {}, quit = {})
                val image = { size: Int -> BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB) }
                LinuxTray.start(image, actions, address, texts = { language.texts }).use { tray ->
                    val name = assertNotNull(watcher.registered.poll(5, TimeUnit.SECONDS), "the item registers with the watcher")
                    val menu = desktop.getRemoteObject(name, LinuxTray.MENU_PATH, DBusMenu::class.java)
                    val item = desktop.getRemoteObject(name, LinuxTray.ITEM_PATH, Properties::class.java)
                    val before = menu.GetLayout(0, -1, emptyList())
                    assertEquals("Open translator", labelOf(before.b.children.first()))

                    language.choose(InterfaceLanguage.SLOVAK)
                    tray.relabel()
                    val revision = assertNotNull(layouts.poll(5, TimeUnit.SECONDS), "the desktop is told that the layout changed")
                    assertTrue(revision > before.a.toLong())
                    assertEquals(LinuxTray.ITEM_PATH, tooltips.poll(5, TimeUnit.SECONDS), "and that the tooltip did")
                    val after = menu.GetLayout(0, -1, emptyList())
                    assertEquals(revision, after.a.toLong())
                    assertContentEquals(listOf("Otvoriť prekladač", "Preložiť schránku", "-", "Ukončiť"), after.b.children.map(::labelOf))
                    val tooltip = item.GetAll("org.kde.StatusNotifierItem").getValue("ToolTip").value
                    assertContains(tooltipText(tooltip), Slovak.descriptor)
                }
            }
        }
    }

    /** A stand-in for the desktop's messages, which keeps what it is asked to show. */
    private class Desktop(private val capabilities: List<String>) : Notifications {
        val shown = LinkedBlockingQueue<Pair<String, String>>()

        override fun GetCapabilities() = capabilities

        override fun Notify(
            appName: String, replacesId: UInt32, appIcon: String, summary: String, body: String,
            actions: List<String>, hints: Map<String, Variant<*>>, expireTimeout: Int,
        ): UInt32 {
            shown.add(summary to body)
            return UInt32(1)
        }

        override fun getObjectPath() = "/org/freedesktop/Notifications"
    }

    @Test
    fun `a message reaches the desktop, with a file's name whole also where the text has markup`() {
        if (!System.getProperty("os.name").startsWith("Linux")) return
        val message = TrayMessage("a<b>.docx", "Saved as a<b> & c.sk.docx")
        for ((capabilities, text) in listOf(
            listOf("body") to "Saved as a<b> & c.sk.docx",
            listOf("body", "body-markup") to "Saved as a&lt;b&gt; &amp; c.sk.docx",
        )) {
            val address = "unix:path=${createTempDirectory("lingosmash-bus")}/bus"
            EmbeddedDBusDaemon("$address,listen=true").use { daemon ->
                daemon.startInBackgroundAndWait(10_000)
                DBusConnectionBuilder.forAddress(address).withShared(false).build().use { bus ->
                    bus.requestBusName("org.kde.StatusNotifierWatcher")
                    bus.exportObject("/StatusNotifierWatcher", Watcher())
                    val image = { size: Int -> BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB) }
                    LinuxTray.start(image, TrayActions(open = {}, translateClipboard = {}, quit = {}), address).use { tray ->
                        assertFailsWith<Exception>("nobody shows messages yet") { tray.show(message) }
                        val desktop = Desktop(capabilities)
                        bus.requestBusName("org.freedesktop.Notifications")
                        bus.exportObject("/org/freedesktop/Notifications", desktop)
                        tray.show(message)
                        assertEquals("a<b>.docx" to text, desktop.shown.poll(5, TimeUnit.SECONDS))
                    }
                }
            }
        }
    }

    /** The text of a tooltip, whichever form the client's library gives it in: the struct, or its fields. */
    private fun tooltipText(tooltip: Any?): String = when (tooltip) {
        is ToolTip -> tooltip.text
        is Array<*> -> tooltip[3] as String
        else -> error("a tooltip as ${tooltip?.javaClass}")
    }

    @Test
    fun `the icon's pixels go out as ARGB in network byte order`() {
        val image = BufferedImage(2, 1, BufferedImage.TYPE_INT_ARGB)
        image.setRGB(0, 0, 0x11223344)
        image.setRGB(1, 0, 0xFF0057D9.toInt())
        val pixmap = LinuxTray.pixmap(image)
        assertEquals(2, pixmap.width)
        assertContentEquals(byteArrayOf(0x11, 0x22, 0x33, 0x44, 0xFF.toByte(), 0x00, 0x57, 0xD9.toByte()), pixmap.data)
    }

    /** The label of a child of the layout, "-" for a separator, whichever form the client's library gives it in. */
    private fun labelOf(child: Variant<*>): String {
        val item = child.value
        val properties = when (item) {
            is MenuItem -> item.properties
            is Array<*> -> item[1] as Map<*, *>
            else -> error("a child of the menu as ${item?.javaClass}")
        }
        if ((properties["type"] as? Variant<*>)?.value == "separator") return "-"
        return (properties["label"] as Variant<*>).value as String
    }
}

/** The tray's menu, as every system's tray gets it. */
class TrayMenuTest {
    @Test
    fun `it checks for updates only in a build that has versions to look for`() {
        val checkout = TrayActions(open = {}, translateClipboard = {}, quit = {})
        assertEquals(listOf("Open translator", "Translate clipboard", null, "Quit"), trayMenu(checkout).map { it.first })
        var checked = 0
        val distribution = TrayActions(open = {}, translateClipboard = {}, quit = {}, checkForUpdates = { checked++ })
        val menu = trayMenu(distribution)
        assertEquals(
            listOf("Open translator", "Translate clipboard", null, "Check for updates…", null, "Quit"),
            menu.map { it.first },
        )
        menu.single { it.first == "Check for updates…" }.second()
        assertEquals(1, checked)
    }

    @Test
    fun `its words are the interface language's`() {
        val distribution = TrayActions(open = {}, translateClipboard = {}, quit = {}, checkForUpdates = {})
        assertEquals(
            listOf("Otvoriť prekladač", "Preložiť schránku", null, "Skontrolovať aktualizácie…", null, "Ukončiť"),
            trayMenu(distribution, Slovak).map { it.first },
        )
    }
}
