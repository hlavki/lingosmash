package eu.hlavki.lingosmash.ee

import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.PolicySource
import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemorySegment
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout.ADDRESS
import java.lang.foreign.ValueLayout.JAVA_INT
import java.lang.invoke.MethodHandle

/**
 * Windows: the strings and DWORDs of [key] under `HKEY_LOCAL_MACHINE`, where Group Policy and Intune put them and a
 * user cannot write. Read with advapi32 through FFM.
 */
class WindowsRegistry(private val key: String = """Software\Policies\LingoSmash""") : PolicySource {
    override val place = """HKEY_LOCAL_MACHINE\$key"""

    override fun value(name: String): String? = advapi32 { arena, call ->
        // LSTATUS RegGetValueW(HKEY hkey, LPCWSTR lpSubKey, LPCWSTR lpValue, DWORD dwFlags, LPDWORD pdwType, PVOID pvData, LPDWORD pcbData)
        val regGetValueW = call("RegGetValueW", PolicyCalls.REG_GET_VALUE_W)
        val type = arena.allocate(JAVA_INT)
        val size = arena.allocate(JAVA_INT)
        fun get(data: MemorySegment) = regGetValueW.invoke(
            LOCAL_MACHINE, arena.wide(key), arena.wide(name), STRING_OR_DWORD, type, data, size,
        ) as Int

        // without a buffer it tells the size
        when (val status = get(MemorySegment.NULL)) {
            NO_SUCH_NAME -> return@advapi32 null
            UNSUPPORTED_TYPE ->
                throw Failure("cannot understand the setting $name of your organisation, in $place: it is neither a string nor a DWORD")
            else -> requireSuccess(status)
        }
        // on a boundary a DWORD can be read from
        val data = arena.allocate(size.get(JAVA_INT, 0).toLong(), 8)
        requireSuccess(get(data))
        if (type.get(JAVA_INT, 0) == DWORD) data.get(JAVA_INT, 0).toUInt().toString() else data.getString(0, Charsets.UTF_16LE)
    }

    override fun names(): List<String> = advapi32 { arena, call ->
        // LSTATUS RegOpenKeyExW(HKEY hKey, LPCWSTR lpSubKey, DWORD ulOptions, REGSAM samDesired, PHKEY phkResult)
        val regOpenKeyExW = call("RegOpenKeyExW", PolicyCalls.REG_OPEN_KEY_EX_W)
        val opened = arena.allocate(ADDRESS)
        val status = regOpenKeyExW.invoke(LOCAL_MACHINE, arena.wide(key), 0, QUERY_VALUE, opened) as Int
        if (status == NO_SUCH_NAME) return@advapi32 emptyList()
        requireSuccess(status)
        val handle = opened.get(ADDRESS, 0)
        try {
            // LSTATUS RegEnumValueW(HKEY hKey, DWORD dwIndex, LPWSTR lpValueName, LPDWORD lpcchValueName,
            //                       LPDWORD lpReserved, LPDWORD lpType, LPBYTE lpData, LPDWORD lpcbData)
            val regEnumValueW = call("RegEnumValueW", PolicyCalls.REG_ENUM_VALUE_W)
            val name = arena.allocate(LONGEST_NAME * 2L, 2)
            val length = arena.allocate(JAVA_INT)
            val none = MemorySegment.NULL
            buildList {
                while (true) {
                    length.set(JAVA_INT, 0, LONGEST_NAME)
                    // the number of names so far is the index of the next
                    val next = regEnumValueW.invoke(handle, this.size, name, length, none, none, none, none) as Int
                    if (next == NO_MORE_ITEMS) break
                    requireSuccess(next)
                    add(name.getString(0, Charsets.UTF_16LE))
                }
            }
        } finally {
            // LSTATUS RegCloseKey(HKEY hKey)
            call("RegCloseKey", PolicyCalls.REG_CLOSE_KEY).invoke(handle)
        }
    }

    /** Runs [use] with a way to get a function of advapi32. What goes wrong in calling it is a [Failure] too: nobody knows then what is set. */
    private fun <T> advapi32(use: (arena: Arena, call: (String, FunctionDescriptor) -> MethodHandle) -> T): T = try {
        Arena.ofConfined().use { arena ->
            val library = SymbolLookup.libraryLookup("advapi32", arena)
            use(arena) { name, descriptor -> Linker.nativeLinker().downcallHandle(library.findOrThrow(name), descriptor) }
        }
    } catch (e: Failure) {
        throw e
    } catch (e: Exception) {
        throw unreadable(e.message ?: e.javaClass.simpleName)
    } catch (e: LinkageError) {
        throw unreadable(e.message ?: e.javaClass.simpleName)
    }

    private fun requireSuccess(status: Int) {
        if (status != 0) throw unreadable("Windows error $status")
    }

    private fun unreadable(why: String) = Failure("cannot read the settings of your organisation in $place: $why")

    private fun Arena.wide(text: String): MemorySegment = allocateFrom(text, Charsets.UTF_16LE)

    private companion object {
        /** `HKEY_LOCAL_MACHINE`, `(HKEY)(ULONG_PTR)((LONG)0x80000002)`: extended by its sign to 64 bits. */
        val LOCAL_MACHINE: MemorySegment = MemorySegment.ofAddress(0x80000002.toInt().toLong())

        /** `RRF_RT_REG_SZ | RRF_RT_REG_DWORD` */
        const val STRING_OR_DWORD = 0x2 or 0x10

        /** `REG_DWORD` */
        const val DWORD = 4

        /** `KEY_QUERY_VALUE` */
        const val QUERY_VALUE = 1

        /** The most characters a value's name has, and the NUL after them. */
        const val LONGEST_NAME = 16_384

        /** `ERROR_FILE_NOT_FOUND`: no such key, or no such value in it. */
        const val NO_SUCH_NAME = 2

        /** `ERROR_NO_MORE_ITEMS` */
        const val NO_MORE_ITEMS = 259

        /** `ERROR_UNSUPPORTED_TYPE`: the value is there and is neither of the two. */
        const val UNSUPPORTED_TYPE = 1630
    }
}
