package eu.hlavki.lingosmash

import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemorySegment
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout.JAVA_LONG
import java.lang.invoke.MethodHandle

/**
 * macOS: the managed preferences of [application], which a configuration profile sets. Only a value that is forced
 * counts: the same name in the user's own preferences (`defaults write`) is the user's and is not looked at. Read with
 * CoreFoundation through FFM.
 */
class MacPreferences(private val application: String = "eu.hlavki.lingosmash") : PolicySource {
    override val place = "the managed preferences of $application"

    /** Empty: CoreFoundation tells the names of the user's preferences, not of the forced ones. */
    override fun names(): List<String> = emptyList()

    override fun value(name: String): String? = coreFoundation { arena, call ->
        // CFStringRef CFStringCreateWithCString(CFAllocatorRef alloc, const char *cStr, CFStringEncoding encoding)
        val create = call("CFStringCreateWithCString", HandWrittenCalls.CF_STRING_CREATE)
        // void CFRelease(CFTypeRef cf)
        val release = call("CFRelease", HandWrittenCalls.CF_RELEASE)
        fun string(text: String) = create.invoke(MemorySegment.NULL, arena.allocateFrom(text), UTF_8) as MemorySegment

        val key = string(name)
        val app = string(application)
        try {
            // Boolean CFPreferencesAppValueIsForced(CFStringRef key, CFStringRef applicationID)
            val isForced = call("CFPreferencesAppValueIsForced", HandWrittenCalls.CF_PREFERENCES_IS_FORCED).invoke(key, app) as Boolean
            if (!isForced) return@coreFoundation null
            // CFPropertyListRef CFPreferencesCopyAppValue(CFStringRef key, CFStringRef applicationID)
            val value = call("CFPreferencesCopyAppValue", HandWrittenCalls.CF_PREFERENCES_COPY).invoke(key, app) as MemorySegment
            if (value == MemorySegment.NULL) return@coreFoundation null
            try {
                textOf(value, arena, call) ?: throw Failure(
                    "cannot understand the setting $name of your organisation, in $place: it is neither a string nor a whole number",
                )
            } finally {
                release.invoke(value)
            }
        } finally {
            release.invoke(app)
            release.invoke(key)
        }
    }

    /** A CFString, CFBoolean or CFNumber as [PolicySource.value] has it; null for anything else. */
    private fun textOf(value: MemorySegment, arena: Arena, call: (String, FunctionDescriptor) -> MethodHandle): String? {
        // CFTypeID CFGetTypeID(CFTypeRef cf), CFTypeID CFStringGetTypeID(void) and so on
        val type = call("CFGetTypeID", HandWrittenCalls.CF_GET_LONG).invoke(value) as Long
        fun isA(kind: String) = type == call("${kind}GetTypeID", HandWrittenCalls.CF_TYPE_ID).invoke() as Long
        return when {
            isA("CFString") -> {
                // CFIndex CFStringGetLength(CFStringRef theString), in UTF-16 units: at most 3 bytes of UTF-8 each
                val length = call("CFStringGetLength", HandWrittenCalls.CF_GET_LONG).invoke(value) as Long
                val buffer = arena.allocate(length * 3 + 1)
                // Boolean CFStringGetCString(CFStringRef theString, char *buffer, CFIndex bufferSize, CFStringEncoding encoding)
                val copied = call("CFStringGetCString", HandWrittenCalls.CF_STRING_GET)
                    .invoke(value, buffer, buffer.byteSize(), UTF_8) as Boolean
                if (copied) buffer.getString(0) else null
            }

            // Boolean CFBooleanGetValue(CFBooleanRef boolean)
            isA("CFBoolean") -> if (call("CFBooleanGetValue", HandWrittenCalls.CF_BOOLEAN_GET).invoke(value) as Boolean) "1" else "0"
            isA("CFNumber") -> {
                val number = arena.allocate(JAVA_LONG)
                // Boolean CFNumberGetValue(CFNumberRef number, CFNumberType theType, void *valuePtr): false when it was rounded
                val exact = call("CFNumberGetValue", HandWrittenCalls.CF_NUMBER_GET).invoke(value, SINT64, number) as Boolean
                if (exact) number.get(JAVA_LONG, 0).toString() else null
            }

            else -> null
        }
    }

    /** Runs [use] with a way to get a function of CoreFoundation. What goes wrong in calling it is a [Failure] too: nobody knows then what is set. */
    private fun <T> coreFoundation(use: (arena: Arena, call: (String, FunctionDescriptor) -> MethodHandle) -> T): T = try {
        Arena.ofConfined().use { arena ->
            val library = SymbolLookup.libraryLookup(LIBRARY, arena)
            use(arena) { name, descriptor -> Linker.nativeLinker().downcallHandle(library.findOrThrow(name), descriptor) }
        }
    } catch (e: Failure) {
        throw e
    } catch (e: Exception) {
        throw unreadable(e)
    } catch (e: LinkageError) {
        throw unreadable(e)
    }

    private fun unreadable(e: Throwable) =
        Failure("cannot read the settings of your organisation in $place: ${e.message ?: e.javaClass.simpleName}")

    private companion object {
        const val LIBRARY = "/System/Library/Frameworks/CoreFoundation.framework/CoreFoundation"

        /** `kCFStringEncodingUTF8` */
        const val UTF_8 = 0x08000100

        /** `kCFNumberSInt64Type` */
        const val SINT64 = 4L
    }
}
