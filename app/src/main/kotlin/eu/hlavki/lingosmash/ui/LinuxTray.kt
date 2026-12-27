package eu.hlavki.lingosmash.ui

import org.freedesktop.dbus.DBusPath
import org.freedesktop.dbus.Struct
import org.freedesktop.dbus.Tuple
import org.freedesktop.dbus.annotations.DBusInterfaceName
import org.freedesktop.dbus.annotations.Position
import org.freedesktop.dbus.connections.impl.DBusConnection
import org.freedesktop.dbus.connections.impl.DBusConnectionBuilder
import org.freedesktop.dbus.interfaces.DBus
import org.freedesktop.dbus.interfaces.DBusInterface
import org.freedesktop.dbus.interfaces.Properties
import org.freedesktop.dbus.messages.DBusSignal
import org.freedesktop.dbus.types.UInt32
import org.freedesktop.dbus.types.Variant
import eu.hlavki.lingosmash.ui.i18n.English
import eu.hlavki.lingosmash.ui.i18n.Texts
import java.awt.image.BufferedImage
import java.util.concurrent.atomic.AtomicLong

// The D-Bus interfaces of a tray icon: KDE's StatusNotifierItem (which GNOME's AppIndicator extension speaks as
// well) and Canonical's dbusmenu for its menu. The names of the methods are D-Bus's.

@Suppress("FunctionName")
@DBusInterfaceName("org.kde.StatusNotifierItem")
interface StatusNotifierItem : DBusInterface {
    fun Activate(x: Int, y: Int)

    fun SecondaryActivate(x: Int, y: Int)

    fun ContextMenu(x: Int, y: Int)

    fun Scroll(delta: Int, orientation: String)

    /** Sent when the tooltip changes: the window speaks another language. */
    class NewToolTip(path: String) : DBusSignal(path)
}

@Suppress("FunctionName")
@DBusInterfaceName("org.kde.StatusNotifierWatcher")
interface StatusNotifierWatcher : DBusInterface {
    fun RegisterStatusNotifierItem(service: String)
}

@Suppress("FunctionName")
@DBusInterfaceName("com.canonical.dbusmenu")
interface DBusMenu : DBusInterface {
    /** The revision of the layout, and the entry [parentId] with its children down to [recursionDepth] (-1: all). */
    fun GetLayout(parentId: Int, recursionDepth: Int, propertyNames: List<String>): DBusPair<UInt32, MenuItem>

    fun GetGroupProperties(ids: List<Int>, propertyNames: List<String>): List<MenuItemProperties>

    fun GetProperty(id: Int, name: String): Variant<*>

    fun Event(id: Int, eventId: String, data: Variant<*>, timestamp: UInt32)

    fun EventGroup(events: List<MenuEvent>): List<Int>

    fun AboutToShow(id: Int): Boolean

    /** The entries to update, and the ids it does not know. */
    fun AboutToShowGroup(ids: List<Int>): DBusPair<List<Int>, List<Int>>

    /** Sent when the menu's words change: the window speaks another language. The desktop asks for the layout again. */
    class LayoutUpdated(path: String, val revision: UInt32, val parent: Int) : DBusSignal(path, revision, parent)
}

/** The desktop's messages, which on Linux are no part of the tray: a service of their own on the same bus. */
@Suppress("FunctionName")
@DBusInterfaceName("org.freedesktop.Notifications")
interface Notifications : DBusInterface {
    fun GetCapabilities(): List<String>

    /** Shows a message and returns its id; an [expireTimeout] of -1 leaves its time to the desktop. */
    fun Notify(
        appName: String, replacesId: UInt32, appIcon: String, summary: String, body: String,
        actions: List<String>, hints: Map<String, Variant<*>>, expireTimeout: Int,
    ): UInt32
}

/** `(iiay)`: an icon of [width] x [height] pixels, ARGB32 in network byte order. */
class Pixmap(
    @field:Position(0) @JvmField val width: Int,
    @field:Position(1) @JvmField val height: Int,
    @field:Position(2) @JvmField val data: ByteArray,
) : Struct()

/** `(sa(iiay)ss)`: icon name, icon, title, text. */
class ToolTip(
    @field:Position(0) @JvmField val iconName: String,
    @field:Position(1) @JvmField val icon: List<Pixmap>,
    @field:Position(2) @JvmField val title: String,
    @field:Position(3) @JvmField val text: String,
) : Struct()

/** `(ia{sv}av)`: an entry of the menu with its properties and its children (each a variant of this). */
class MenuItem(
    @field:Position(0) @JvmField val id: Int,
    @field:Position(1) @JvmField val properties: Map<String, Variant<*>>,
    @field:Position(2) @JvmField val children: List<Variant<*>>,
) : Struct()

/**
 * Two return values. Generic, because dbus-java takes a tuple's types from its type arguments: a tuple class
 * of its own types would give it raw List fields, which it cannot export.
 */
class DBusPair<A, B>(@field:Position(0) @JvmField val a: A, @field:Position(1) @JvmField val b: B) : Tuple()

/** `(ia{sv})` */
class MenuItemProperties(@field:Position(0) @JvmField val id: Int, @field:Position(1) @JvmField val properties: Map<String, Variant<*>>) :
    Struct()

/** `(isvu)` */
class MenuEvent(
    @field:Position(0) @JvmField val id: Int,
    @field:Position(1) @JvmField val eventId: String,
    @field:Position(2) @JvmField val data: Variant<*>,
    @field:Position(3) @JvmField val timestamp: UInt32,
) : Struct()

/**
 * The tray icon on Linux: a StatusNotifierItem on the session bus, registered with the desktop's
 * StatusNotifierWatcher (Plasma's, or GNOME's AppIndicator extension), with a dbusmenu that the desktop draws
 * itself, in its own style and scale. A watcher that starts again (Plasma restarted) gets it registered anew.
 */
class LinuxTray private constructor(private val connection: DBusConnection, private val name: String, private val menu: Menu) :
    NativeTray {

    override fun simulateClick() {
        connection.getRemoteObject(name, ITEM_PATH, StatusNotifierItem::class.java).Activate(0, 0)
    }

    override fun show(message: TrayMessage) {
        val desktop = connection.getRemoteObject(NOTIFICATIONS, NOTIFICATIONS_PATH, Notifications::class.java)
        // where the text may have markup, a file called "a<b>.docx" would lose a part of its name
        val body = if ("body-markup" in desktop.GetCapabilities()) escaped(message.text) else message.text
        desktop.Notify("LingoSmash", UInt32(0), "", message.title, body, emptyList(), emptyMap(), -1)
    }

    private fun escaped(text: String) = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    override fun relabel() {
        connection.sendMessage(DBusMenu.LayoutUpdated(MENU_PATH, menu.relabel(), 0))
        connection.sendMessage(StatusNotifierItem.NewToolTip(ITEM_PATH))
    }

    override fun close() {
        // the bus name goes with the connection, and the watcher drops the item
        connection.close()
    }

    /** The item's properties, as the specification names them; its methods do what the window's tray did. */
    private class Item(private val image: (Int) -> BufferedImage, private val actions: TrayActions, private val texts: () -> Texts) :
        StatusNotifierItem, Properties {
        private val pixmaps by lazy { variant(ICON_SIZES.map { pixmap(image(it)) }, "a(iiay)") }

        private fun properties(): Map<String, Variant<*>> = mapOf(
            "Category" to Variant("ApplicationStatus"),
            "Id" to Variant("lingosmash"),
            "Title" to Variant("LingoSmash"),
            "Status" to Variant("Active"),
            "WindowId" to Variant(0),
            "IconName" to Variant(""),
            "IconThemePath" to Variant(""),
            "IconPixmap" to pixmaps,
            "OverlayIconName" to Variant(""),
            "OverlayIconPixmap" to variant(emptyList<Pixmap>(), "a(iiay)"),
            "AttentionIconName" to Variant(""),
            "AttentionIconPixmap" to variant(emptyList<Pixmap>(), "a(iiay)"),
            "AttentionMovieName" to Variant(""),
            "ToolTip" to Variant(ToolTip("", emptyList(), "LingoSmash", texts().descriptor)),
            "ItemIsMenu" to Variant(false),
            "Menu" to Variant(DBusPath(MENU_PATH)),
        )

        override fun getObjectPath() = ITEM_PATH

        override fun Activate(x: Int, y: Int) = actions.open()

        // the middle button: the clipboard's text, translated
        override fun SecondaryActivate(x: Int, y: Int) = actions.translateClipboard()

        // called only by a desktop that does not read Menu; the window then comes up instead
        override fun ContextMenu(x: Int, y: Int) = actions.open()

        override fun Scroll(delta: Int, orientation: String) {}

        @Suppress("UNCHECKED_CAST")
        override fun <A : Any?> Get(interfaceName: String, propertyName: String): A = properties()[propertyName] as A

        override fun GetAll(interfaceName: String): Map<String, Variant<*>> =
            if (interfaceName == STATUS_NOTIFIER_ITEM || interfaceName.isEmpty()) properties() else emptyMap()

        override fun <A : Any?> Set(interfaceName: String, propertyName: String, value: A) {}
    }

    /**
     * The menu: the entries of [trayMenu] under a root, which the desktop shows as its submenu, in the language of
     * [texts] when the desktop asks. The entries are the same in every language; only their words change, and
     * with them the layout's revision.
     */
    private class Menu(private val actions: TrayActions, private val texts: () -> Texts) : DBusMenu, Properties {
        private val revision = AtomicLong(1)

        private val entries get() = trayMenu(actions, texts())

        /** The words changed: the next revision of the layout. */
        fun relabel() = UInt32(revision.incrementAndGet())

        private fun entry(id: Int): MenuItem {
            val (label, _) = entries[id - 1]
            val properties =
                if (label == null) mapOf("type" to Variant("separator")) else mapOf("label" to Variant(label), "enabled" to Variant(true))
            return MenuItem(id, properties, emptyList())
        }

        private fun root(depth: Int) = MenuItem(
            0,
            mapOf("children-display" to Variant("submenu")),
            if (depth == 0) emptyList() else entries.indices.map { Variant(entry(it + 1)) },
        )

        private fun known(id: Int) = id in 0..entries.size

        override fun getObjectPath() = MENU_PATH

        override fun GetLayout(parentId: Int, recursionDepth: Int, propertyNames: List<String>): DBusPair<UInt32, MenuItem> =
            DBusPair(UInt32(revision.get()), if (parentId == 0 || !known(parentId)) root(recursionDepth) else entry(parentId))

        override fun GetGroupProperties(ids: List<Int>, propertyNames: List<String>): List<MenuItemProperties> =
            ids.filter(::known).map { id -> MenuItemProperties(id, if (id == 0) root(0).properties else entry(id).properties) }

        override fun GetProperty(id: Int, name: String): Variant<*> =
            (if (id == 0) root(0).properties else entry(id).properties)[name] ?: Variant("")

        override fun Event(id: Int, eventId: String, data: Variant<*>, timestamp: UInt32) {
            if (eventId == "clicked" && id in 1..entries.size) entries[id - 1].second()
        }

        override fun EventGroup(events: List<MenuEvent>): List<Int> {
            events.forEach { Event(it.id, it.eventId, it.data, it.timestamp) }
            return events.map { it.id }.filterNot(::known)
        }

        override fun AboutToShow(id: Int) = false

        override fun AboutToShowGroup(ids: List<Int>): DBusPair<List<Int>, List<Int>> = DBusPair(emptyList(), ids.filterNot(::known))

        @Suppress("UNCHECKED_CAST")
        override fun <A : Any?> Get(interfaceName: String, propertyName: String): A = properties()[propertyName] as A

        override fun GetAll(interfaceName: String): Map<String, Variant<*>> = properties()

        override fun <A : Any?> Set(interfaceName: String, propertyName: String, value: A) {}

        private fun properties(): Map<String, Variant<*>> = mapOf(
            "Version" to Variant(UInt32(3)),
            "TextDirection" to Variant("ltr"),
            "Status" to Variant("normal"),
            "IconThemePath" to variant(emptyList<String>(), "as"),
        )
    }

    companion object {
        const val ITEM_PATH = "/StatusNotifierItem"
        const val MENU_PATH = "/MenuBar"
        private const val NOTIFICATIONS = "org.freedesktop.Notifications"
        private const val NOTIFICATIONS_PATH = "/org/freedesktop/Notifications"
        private const val STATUS_NOTIFIER_ITEM = "org.kde.StatusNotifierItem"
        private const val WATCHER = "org.kde.StatusNotifierWatcher"
        /** The sizes the desktop chooses from; Plasma's panel takes 22 to 32 pixels at a scale of 1. */
        private val ICON_SIZES = listOf(16, 22, 24, 32, 48, 64)

        /**
         * Connects to the session bus (or [busAddress]), takes a bus name of the specification's form, exports
         * the item and its menu, and registers it with the watcher. Throws when there is no session bus or no
         * watcher: the caller falls back to Compose's tray. Its words are those of [texts] when the desktop asks.
         */
        fun start(
            image: (Int) -> BufferedImage, actions: TrayActions, busAddress: String? = null, texts: () -> Texts = { English },
        ): LinuxTray {
            val connection =
                (if (busAddress != null) DBusConnectionBuilder.forAddress(busAddress) else DBusConnectionBuilder.forSessionBus())
                    .withShared(false).build()
            try {
                val name = "org.kde.StatusNotifierItem-${ProcessHandle.current().pid()}-1"
                connection.requestBusName(name)
                val menu = Menu(actions, texts)
                connection.exportObject(ITEM_PATH, Item(image, actions, texts))
                connection.exportObject(MENU_PATH, menu)
                fun register() = connection.getRemoteObject(WATCHER, "/StatusNotifierWatcher", StatusNotifierWatcher::class.java)
                    .RegisterStatusNotifierItem(name)
                register()
                // Plasma started again: its new watcher knows nothing of the item
                connection.addSigHandler(DBus.NameOwnerChanged::class.java) { signal ->
                    if (signal.name == WATCHER && signal.newOwner.isNotEmpty()) {
                        try {
                            register()
                        } catch (_: Exception) {
                        }
                    }
                }
                return LinuxTray(connection, name, menu)
            } catch (e: Exception) {
                connection.close()
                throw e
            }
        }

        private fun variant(value: Any, signature: String): Variant<*> = Variant(value, signature)

        /** ARGB32 in network byte order, as the specification wants it. */
        internal fun pixmap(image: BufferedImage): Pixmap {
            val data = ByteArray(image.width * image.height * 4)
            var i = 0
            for (y in 0 until image.height) {
                for (x in 0 until image.width) {
                    val argb = image.getRGB(x, y)
                    data[i++] = (argb ushr 24).toByte()
                    data[i++] = (argb ushr 16).toByte()
                    data[i++] = (argb ushr 8).toByte()
                    data[i++] = argb.toByte()
                }
            }
            return Pixmap(image.width, image.height, data)
        }
    }
}
