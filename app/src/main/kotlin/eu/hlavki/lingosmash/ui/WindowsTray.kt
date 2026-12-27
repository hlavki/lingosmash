package eu.hlavki.lingosmash.ui

import eu.hlavki.lingosmash.ui.i18n.Texts
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemorySegment
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout.ADDRESS
import java.lang.foreign.ValueLayout.JAVA_BYTE
import java.lang.foreign.ValueLayout.JAVA_INT
import java.lang.foreign.ValueLayout.JAVA_LONG
import java.lang.foreign.ValueLayout.JAVA_SHORT
import java.lang.invoke.MethodHandle
import java.lang.invoke.MethodHandles
import java.lang.invoke.MethodType
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO
import kotlin.concurrent.thread

/**
 * The tray icon on Windows: an icon in the notification area (Shell_NotifyIconW) with a menu of Win32's own
 * (TrackPopupMenu), which Windows draws in its style and at the display's scale. AWT's tray menu is owner-drawn:
 * AWT paints it with Java's fonts. Everything runs on a thread of its own with a hidden window, whose window
 * procedure, an FFM upcall, gets the clicks; the calls are user32's and shell32's, through FFM.
 *
 * Only on the JVM (the window is not built as a native image for Windows), so these calls are not in the
 * native-image metadata. The menu is made each time it opens, in the language of [texts] then.
 */
class WindowsTray private constructor(
    private val image: (Int) -> BufferedImage,
    private val actions: TrayActions,
    private val texts: () -> Texts,
) : NativeTray {
    private val arena = Arena.global()
    private val notifyIconData: MemorySegment = arena.allocate(NOTIFYICONDATA_SIZE)
    private var window: MemorySegment = MemorySegment.NULL
    private var taskbarCreated = -1

    @Volatile
    private var closed = false

    override fun simulateClick() {
        Win32.postMessage.invoke(window, WM_TRAY, 0L, WM_LBUTTONUP.toLong())
    }

    override fun show(message: TrayMessage) = Arena.ofConfined().use { local ->
        check(!closed && Win32.shellNotifyIcon.invoke(NIM_MODIFY, balloon(local, window, message)) as Int != 0) {
            "Shell_NotifyIconW refused the message"
        }
    }

    // the menu is made anew at each opening: nothing to do
    override fun relabel() {}

    override fun close() {
        if (closed) return
        closed = true
        Win32.postMessage.invoke(window, WM_CLOSE_TRAY, 0L, 0L)
    }

    /** The tray thread: the window, the icon and the menu, then the messages until [close]. */
    private fun run(started: CompletableFuture<Unit>) {
        try {
            // the menu and the icon at the display's scale, whatever AWT decided for the process
            try {
                Win32.setThreadDpiAwarenessContext.invoke(MemorySegment.ofAddress(DPI_AWARENESS_CONTEXT_PER_MONITOR_AWARE_V2))
            } catch (_: Throwable) {
                // before Windows 10 1607
            }
            val instance = Win32.getModuleHandle.invoke(MemorySegment.NULL) as MemorySegment
            val procedure = Linker.nativeLinker().upcallStub(
                MethodHandles.lookup().bind(
                    this, "windowProcedure",
                    MethodType.methodType(
                        Long::class.javaPrimitiveType,
                        MemorySegment::class.java,
                        Int::class.javaPrimitiveType,
                        Long::class.javaPrimitiveType,
                        Long::class.javaPrimitiveType
                    ),
                ),
                Win32.WNDPROC, arena,
            )
            val className = utf16("LingoSmashTray")
            val windowClass = arena.allocate(WNDCLASSEX_SIZE)
            windowClass.set(JAVA_INT, 0, WNDCLASSEX_SIZE.toInt())
            windowClass.set(ADDRESS, 8, procedure)
            windowClass.set(ADDRESS, 24, instance)
            windowClass.set(ADDRESS, 64, className)
            check(Win32.registerClassEx.invoke(windowClass) as Short != 0.toShort()) { "RegisterClassExW failed" }
            // a hidden top-level window, never shown: one for messages only would not hear "TaskbarCreated"
            window = Win32.createWindowEx.invoke(
                WS_EX_TOOLWINDOW, className, utf16("LingoSmash"), 0, 0, 0, 0, 0,
                MemorySegment.NULL, MemorySegment.NULL, instance, MemorySegment.NULL,
            ) as MemorySegment
            check(window != MemorySegment.NULL) { "CreateWindowExW failed" }

            notifyIconData.set(JAVA_INT, 0, NOTIFYICONDATA_SIZE.toInt())
            notifyIconData.set(ADDRESS, 8, window)
            notifyIconData.set(JAVA_INT, 16, 1)
            notifyIconData.set(JAVA_INT, 20, NIF_MESSAGE or NIF_ICON or NIF_TIP)
            notifyIconData.set(JAVA_INT, 24, WM_TRAY)
            notifyIconData.set(ADDRESS, 32, icon())
            val tip = "LingoSmash".toByteArray(Charsets.UTF_16LE)
            MemorySegment.copy(tip, 0, notifyIconData, JAVA_BYTE, 40, tip.size)
            taskbarCreated = Win32.registerWindowMessage.invoke(utf16("TaskbarCreated")) as Int
            if (Win32.shellNotifyIcon.invoke(NIM_ADD, notifyIconData) as Int == 0) {
                // Without a taskbar yet (started before Explorer, at login; a machine without one) the icon comes
                // with the taskbar's "TaskbarCreated"; with one, Windows refused it.
                val taskbar = Win32.findWindow.invoke(utf16("Shell_TrayWnd"), MemorySegment.NULL) as MemorySegment
                check(taskbar == MemorySegment.NULL) { "Shell_NotifyIconW refused the icon" }
            }
            // an icon left behind by a program that ended stays there until the mouse passes over it
            Runtime.getRuntime().addShutdownHook(Thread { if (!closed) Win32.shellNotifyIcon.invoke(NIM_DELETE, notifyIconData) })
            started.complete(Unit)
        } catch (e: Throwable) {
            started.completeExceptionally(e)
            return
        }
        val message = arena.allocate(MSG_SIZE)
        while (Win32.getMessage.invoke(message, MemorySegment.NULL, 0, 0) as Int > 0) {
            Win32.translateMessage.invoke(message)
            Win32.dispatchMessage.invoke(message)
        }
    }

    /** The symbol at the size of a small icon on this display, as an HICON made from PNG data. */
    private fun icon(): MemorySegment {
        val dpi = try {
            Win32.getDpiForSystem.invoke() as Int
        } catch (_: Throwable) {
            96
        }
        val size = 16 * dpi / 96
        val png = ByteArrayOutputStream().also { ImageIO.write(image(size), "png", it) }.toByteArray()
        val data = arena.allocate(png.size.toLong())
        MemorySegment.copy(png, 0, data, JAVA_BYTE, 0, png.size)
        val icon = Win32.createIconFromResourceEx.invoke(data, png.size, 1, 0x00030000, size, size, 0) as MemorySegment
        check(icon != MemorySegment.NULL) { "CreateIconFromResourceEx failed" }
        return icon
    }

    /** The window procedure, called by DispatchMessageW on the tray thread. An exception must not escape: it would end the JVM. */
    @Suppress("unused") // through the upcall stub
    private fun windowProcedure(hwnd: MemorySegment, message: Int, wParam: Long, lParam: Long): Long {
        try {
            when (message) {
                WM_TRAY -> {
                    when (lParam.toInt()) {
                        WM_LBUTTONUP -> actions.open()
                        WM_RBUTTONUP, WM_CONTEXTMENU -> showMenu(hwnd)
                    }
                    return 0
                }

                WM_CLOSE_TRAY -> {
                    Win32.shellNotifyIcon.invoke(NIM_DELETE, notifyIconData)
                    Win32.destroyWindow.invoke(hwnd)
                    return 0
                }

                WM_DESTROY -> {
                    Win32.postQuitMessage.invoke(0)
                    return 0
                }
                // Explorer started again: its new notification area has no icon of ours
                taskbarCreated -> {
                    Win32.shellNotifyIcon.invoke(NIM_ADD, notifyIconData)
                    return 0
                }
            }
        } catch (_: Throwable) {
        }
        return Win32.defWindowProc.invoke(hwnd, message, wParam, lParam) as Long
    }

    /** The menu at the mouse, made for this opening in the language the window speaks now; then what was chosen. */
    private fun showMenu(hwnd: MemorySegment) {
        val entries = trayMenu(actions, texts())
        val command = Arena.ofConfined().use { local ->
            val menu = Win32.createPopupMenu.invoke() as MemorySegment
            check(menu != MemorySegment.NULL) { "CreatePopupMenu failed" }
            try {
                entries.forEachIndexed { i, (label, _) ->
                    val ok = if (label == null) {
                        Win32.appendMenu.invoke(menu, MF_SEPARATOR, 0L, MemorySegment.NULL)
                    } else {
                        // the menu keeps a copy of the text
                        Win32.appendMenu.invoke(menu, MF_STRING, (i + 1).toLong(), local.allocateFrom(label, Charsets.UTF_16LE))
                    }
                    check(ok as Int != 0) { "AppendMenuW failed" }
                }
                // the entry a click on the icon does, in bold, as Windows shows it
                Win32.setMenuDefaultItem.invoke(menu, 1, 0)
                val point = local.allocate(8)
                Win32.getCursorPos.invoke(point)
                // without it, the menu would not close when one clicks elsewhere
                Win32.setForegroundWindow.invoke(hwnd)
                Win32.trackPopupMenu.invoke(
                    menu,
                    TPM_RIGHTBUTTON or TPM_RETURNCMD or TPM_NONOTIFY,
                    point.get(JAVA_INT, 0),
                    point.get(JAVA_INT, 4),
                    0,
                    hwnd,
                    MemorySegment.NULL,
                ) as Int
            } finally {
                Win32.destroyMenu.invoke(menu)
            }
        }
        Win32.postMessage.invoke(hwnd, WM_NULL, 0L, 0L)
        if (command in 1..entries.size) entries[command - 1].second()
    }

    private fun utf16(text: String): MemorySegment = arena.allocateFrom(text, Charsets.UTF_16LE)

    /** user32, shell32 and kernel32, as far as the tray needs them. */
    private object Win32 {
        /** `LRESULT WNDPROC(HWND, UINT, WPARAM, LPARAM)` */
        val WNDPROC: FunctionDescriptor = FunctionDescriptor.of(JAVA_LONG, ADDRESS, JAVA_INT, JAVA_LONG, JAVA_LONG)

        private val linker = Linker.nativeLinker()
        private val user32 = SymbolLookup.libraryLookup("user32", Arena.global())
        private val shell32 = SymbolLookup.libraryLookup("shell32", Arena.global())
        private val kernel32 = SymbolLookup.libraryLookup("kernel32", Arena.global())

        private fun user32(name: String, descriptor: FunctionDescriptor): MethodHandle =
            linker.downcallHandle(user32.findOrThrow(name), descriptor)

        val registerClassEx = user32("RegisterClassExW", FunctionDescriptor.of(JAVA_SHORT, ADDRESS))
        val createWindowEx = user32(
            "CreateWindowExW",
            FunctionDescriptor.of(
                ADDRESS,
                JAVA_INT,
                ADDRESS,
                ADDRESS,
                JAVA_INT,
                JAVA_INT,
                JAVA_INT,
                JAVA_INT,
                JAVA_INT,
                ADDRESS,
                ADDRESS,
                ADDRESS,
                ADDRESS
            ),
        )
        val defWindowProc = user32("DefWindowProcW", WNDPROC)
        val getMessage = user32("GetMessageW", FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS, JAVA_INT, JAVA_INT))
        val translateMessage = user32("TranslateMessage", FunctionDescriptor.of(JAVA_INT, ADDRESS))
        val dispatchMessage = user32("DispatchMessageW", FunctionDescriptor.of(JAVA_LONG, ADDRESS))
        val postMessage = user32("PostMessageW", FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT, JAVA_LONG, JAVA_LONG))
        val destroyWindow = user32("DestroyWindow", FunctionDescriptor.of(JAVA_INT, ADDRESS))
        val postQuitMessage = user32("PostQuitMessage", FunctionDescriptor.ofVoid(JAVA_INT))
        val registerWindowMessage = user32("RegisterWindowMessageW", FunctionDescriptor.of(JAVA_INT, ADDRESS))
        val createPopupMenu = user32("CreatePopupMenu", FunctionDescriptor.of(ADDRESS))
        val destroyMenu = user32("DestroyMenu", FunctionDescriptor.of(JAVA_INT, ADDRESS))
        val appendMenu = user32("AppendMenuW", FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT, JAVA_LONG, ADDRESS))
        val setMenuDefaultItem = user32("SetMenuDefaultItem", FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT, JAVA_INT))
        val trackPopupMenu =
            user32("TrackPopupMenu", FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT, JAVA_INT, JAVA_INT, JAVA_INT, ADDRESS, ADDRESS))
        val getCursorPos = user32("GetCursorPos", FunctionDescriptor.of(JAVA_INT, ADDRESS))
        val setForegroundWindow = user32("SetForegroundWindow", FunctionDescriptor.of(JAVA_INT, ADDRESS))
        val createIconFromResourceEx = user32(
            "CreateIconFromResourceEx",
            FunctionDescriptor.of(ADDRESS, ADDRESS, JAVA_INT, JAVA_INT, JAVA_INT, JAVA_INT, JAVA_INT, JAVA_INT),
        )
        val setThreadDpiAwarenessContext by lazy { user32("SetThreadDpiAwarenessContext", FunctionDescriptor.of(ADDRESS, ADDRESS)) }
        val getDpiForSystem by lazy { user32("GetDpiForSystem", FunctionDescriptor.of(JAVA_INT)) }
        val findWindow = user32("FindWindowW", FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS))
        val shellNotifyIcon: MethodHandle =
            linker.downcallHandle(shell32.findOrThrow("Shell_NotifyIconW"), FunctionDescriptor.of(JAVA_INT, JAVA_INT, ADDRESS))
        val getModuleHandle: MethodHandle =
            linker.downcallHandle(kernel32.findOrThrow("GetModuleHandleW"), FunctionDescriptor.of(ADDRESS, ADDRESS))
    }

    companion object {
        private const val WM_NULL = 0x0000
        private const val WM_DESTROY = 0x0002
        private const val WM_CONTEXTMENU = 0x007B
        private const val WM_LBUTTONUP = 0x0202
        private const val WM_RBUTTONUP = 0x0205
        private const val WM_TRAY = 0x8001 // WM_APP + 1: the icon's messages
        private const val WM_CLOSE_TRAY = 0x8002 // WM_APP + 2: close()
        private const val WS_EX_TOOLWINDOW = 0x00000080
        private const val NIM_ADD = 0
        private const val NIM_MODIFY = 1
        private const val NIM_DELETE = 2
        private const val NIF_MESSAGE = 0x1
        private const val NIF_ICON = 0x2
        private const val NIF_TIP = 0x4
        private const val NIF_INFO = 0x10
        private const val MF_STRING = 0x0
        private const val MF_SEPARATOR = 0x800
        private const val TPM_RIGHTBUTTON = 0x0002
        private const val TPM_NONOTIFY = 0x0080
        private const val TPM_RETURNCMD = 0x0100
        private const val DPI_AWARENESS_CONTEXT_PER_MONITOR_AWARE_V2 = -4L

        /** The structures' sizes on x64. */
        private const val WNDCLASSEX_SIZE = 80L
        private const val MSG_SIZE = 48L
        private const val NOTIFYICONDATA_SIZE = 976L

        /**
         * A NOTIFYICONDATAW that shows [message] at the icon of [window] and changes nothing else of it. It is not the
         * tray's own, which adds the icon again when Explorer starts again: the message would come again with it.
         */
        internal fun balloon(arena: Arena, window: MemorySegment, message: TrayMessage): MemorySegment {
            val data = arena.allocate(NOTIFYICONDATA_SIZE)
            data.set(JAVA_INT, 0, NOTIFYICONDATA_SIZE.toInt())
            data.set(ADDRESS, 8, window)
            data.set(JAVA_INT, 16, 1)
            data.set(JAVA_INT, 20, NIF_INFO)
            putText(data, 304, 256, message.text) // szInfo
            putText(data, 820, 64, message.title) // szInfoTitle
            return data
        }

        /** Writes [text] into a field of [size] UTF-16 characters, its closing zero included; a longer one ends in dots. */
        private fun putText(data: MemorySegment, offset: Long, size: Int, text: String) {
            val fitting = if (text.length < size) text else text.take(size - 2).trimEnd { it.isHighSurrogate() } + "…"
            val bytes = fitting.toByteArray(Charsets.UTF_16LE)
            MemorySegment.copy(bytes, 0, data, JAVA_BYTE, offset, bytes.size)
        }

        /** Starts the tray thread and waits for the icon; throws when Windows refused any of it. */
        fun start(image: (Int) -> BufferedImage, actions: TrayActions, texts: () -> Texts): WindowsTray {
            val tray = WindowsTray(image, actions, texts)
            val started = CompletableFuture<Unit>()
            thread(isDaemon = true, name = "tray") { tray.run(started) }
            started.get(10, TimeUnit.SECONDS)
            return tray
        }

        /** Whether the taskbar is dark (Windows 10 and 11 have it so unless one chose light): the icon in one colour is white there. */
        fun taskbarIsDark(): Boolean = try {
            val process = ProcessBuilder(
                "reg",
                "query",
                """HKCU\Software\Microsoft\Windows\CurrentVersion\Themes\Personalize""",
                "/v",
                "SystemUsesLightTheme"
            )
                .redirectErrorStream(true).start()
            val output = process.inputStream.bufferedReader().readText()
            process.waitFor(5, TimeUnit.SECONDS)
            !Regex("""SystemUsesLightTheme\s+REG_DWORD\s+0x0*1\b""").containsMatchIn(output)
        } catch (_: Exception) {
            true
        }
    }
}
