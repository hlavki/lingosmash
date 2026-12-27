package eu.hlavki.lingosmash

import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemorySegment
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout.ADDRESS
import java.lang.foreign.ValueLayout.JAVA_LONG

/**
 * macOS: the managed preferences of [APPLICATION], which a configuration profile sets. Only a value that is forced
 * counts: the same name in the user's own preferences (`defaults write`) is the user's and is not looked at.
 */
class MacPreferences internal constructor(private val preferences: Preferences) : PolicySource {
    constructor() : this(CoreFoundation(APPLICATION))

    /** The preferences of an application as macOS has them, the user's and the forced ones; the tests have their own. */
    internal interface Preferences {
        /** The keys there are, as they are spelled; not promised to be all of them. */
        fun keys(): List<String>

        /** Whether [key], in exactly this spelling, has a value that is forced. */
        fun isForced(key: String): Boolean

        /** The value of [key] as [PolicySource.value] has it; null for one that is no string, boolean or whole number. */
        fun text(key: String): String?
    }

    override val place = "the managed preferences of $APPLICATION"

    override fun value(name: String): String? {
        // The name as it is in the documents is asked for in any case, listed or not
        val key = spellingOf(name, (preferences.keys() + name).distinct().filter(preferences::isForced)) ?: return null
        return preferences.text(key) ?: throw Failure(
            "cannot understand the setting $name of your organisation, in $place: it is neither a string nor a whole number",
        )
    }

    override fun names(): List<String> = preferences.keys().filter(preferences::isForced)

    private companion object {
        /** The app bundle's identifier (`make-dist-macos.sh`). */
        const val APPLICATION = "eu.hlavki.lingosmash"
    }
}

/** The preferences of [application], through CoreFoundation and FFM. What goes wrong is a [Failure]: nobody knows then what is set. */
private class CoreFoundation(private val application: String) : MacPreferences.Preferences {

    override fun keys(): List<String> = call { app ->
        // both users and both hosts: which of them has the managed ones is macOS's to know
        val lists = listOf("kCFPreferencesAnyUser", "kCFPreferencesCurrentUser").flatMap { user ->
            listOf("kCFPreferencesAnyHost", "kCFPreferencesCurrentHost").map { host -> user to host }
        }
        lists.flatMap { (user, host) -> keysOf(app, constant(user), constant(host)) }.distinct()
    }

    /** Boolean CFPreferencesAppValueIsForced(CFStringRef key, CFStringRef applicationID) */
    override fun isForced(key: String): Boolean = call { app ->
        function("CFPreferencesAppValueIsForced", HandWrittenCalls.CF_PREFERENCES_IS_FORCED).invoke(string(key), app) as Boolean
    }

    /** CFPropertyListRef CFPreferencesCopyAppValue(CFStringRef key, CFStringRef applicationID) */
    override fun text(key: String): String? = call { app ->
        val value = owned(function("CFPreferencesCopyAppValue", HandWrittenCalls.CF_PREFERENCES_COPY).invoke(string(key), app) as MemorySegment)
        if (value == MemorySegment.NULL) null else textOf(value)
    }

    private fun <T> call(use: Calls.(app: MemorySegment) -> T): T = try {
        Arena.ofConfined().use { arena -> Calls(arena).run { use(string(application)) } }
    } catch (e: Failure) {
        throw e
    } catch (e: Exception) {
        throw unreadable(e)
    } catch (e: LinkageError) {
        throw unreadable(e)
    }

    private fun unreadable(e: Throwable) =
        Failure("cannot read the settings of your organisation in the preferences of $application: ${e.message ?: e.javaClass.simpleName}")

    /** CoreFoundation's functions for the time of one [arena], at whose end the objects made with them are released. */
    private class Calls(private val arena: Arena) {
        // not the arena's: it is called once more while the arena closes, for what is released then
        private val library = SymbolLookup.libraryLookup(LIBRARY, Arena.global())

        fun function(name: String, descriptor: FunctionDescriptor) = Linker.nativeLinker().downcallHandle(library.findOrThrow(name), descriptor)

        /** The CFStringRef that the global variable [name] holds. */
        fun constant(name: String): MemorySegment = library.findOrThrow(name).reinterpret(ADDRESS.byteSize()).get(ADDRESS, 0)

        /** [reference], a new one of the caller's, released with the arena: `void CFRelease(CFTypeRef cf)`. */
        fun owned(reference: MemorySegment): MemorySegment {
            if (reference == MemorySegment.NULL) return reference
            val release = function("CFRelease", HandWrittenCalls.CF_RELEASE)
            return reference.reinterpret(arena) { release.invoke(it) }
        }

        /** CFStringRef CFStringCreateWithCString(CFAllocatorRef alloc, const char *cStr, CFStringEncoding encoding) */
        fun string(text: String): MemorySegment = owned(
            function("CFStringCreateWithCString", HandWrittenCalls.CF_STRING_CREATE).invoke(MemorySegment.NULL, arena.allocateFrom(text), UTF_8) as MemorySegment,
        )

        fun keysOf(app: MemorySegment, user: MemorySegment, host: MemorySegment): List<String> {
            // CFArrayRef CFPreferencesCopyKeyList(CFStringRef applicationID, CFStringRef userName, CFStringRef hostName)
            val keys = owned(function("CFPreferencesCopyKeyList", HandWrittenCalls.CF_PREFERENCES_KEYS).invoke(app, user, host) as MemorySegment)
            if (keys == MemorySegment.NULL) return emptyList()
            // CFIndex CFArrayGetCount(CFArrayRef theArray)
            val count = function("CFArrayGetCount", HandWrittenCalls.CF_GET_LONG).invoke(keys) as Long
            // const void *CFArrayGetValueAtIndex(CFArrayRef theArray, CFIndex idx)
            val valueAt = function("CFArrayGetValueAtIndex", HandWrittenCalls.CF_ARRAY_GET)
            return (0 until count).mapNotNull { textOf(valueAt.invoke(keys, it) as MemorySegment) }
        }

        /** A CFString, CFBoolean or CFNumber as text; null for anything else. */
        fun textOf(value: MemorySegment): String? {
            // CFTypeID CFGetTypeID(CFTypeRef cf), CFTypeID CFStringGetTypeID(void) and so on
            val type = function("CFGetTypeID", HandWrittenCalls.CF_GET_LONG).invoke(value) as Long
            fun isA(kind: String) = type == function("${kind}GetTypeID", HandWrittenCalls.CF_TYPE_ID).invoke() as Long
            return when {
                isA("CFString") -> {
                    // CFIndex CFStringGetLength(CFStringRef theString), in UTF-16 units: at most 3 bytes of UTF-8 each
                    val length = function("CFStringGetLength", HandWrittenCalls.CF_GET_LONG).invoke(value) as Long
                    val buffer = arena.allocate(length * 3 + 1)
                    // Boolean CFStringGetCString(CFStringRef theString, char *buffer, CFIndex bufferSize, CFStringEncoding encoding)
                    val copied = function("CFStringGetCString", HandWrittenCalls.CF_STRING_GET)
                        .invoke(value, buffer, buffer.byteSize(), UTF_8) as Boolean
                    if (copied) buffer.getString(0) else null
                }

                // Boolean CFBooleanGetValue(CFBooleanRef boolean)
                isA("CFBoolean") -> if (function("CFBooleanGetValue", HandWrittenCalls.CF_BOOLEAN_GET).invoke(value) as Boolean) "1" else "0"
                isA("CFNumber") -> {
                    val number = arena.allocate(JAVA_LONG)
                    // Boolean CFNumberGetValue(CFNumberRef number, CFNumberType theType, void *valuePtr): false when it was rounded
                    val exact = function("CFNumberGetValue", HandWrittenCalls.CF_NUMBER_GET).invoke(value, SINT64, number) as Boolean
                    if (exact) number.get(JAVA_LONG, 0).toString() else null
                }

                else -> null
            }
        }
    }

    private companion object {
        const val LIBRARY = "/System/Library/Frameworks/CoreFoundation.framework/CoreFoundation"

        /** `kCFStringEncodingUTF8` */
        const val UTF_8 = 0x08000100

        /** `kCFNumberSInt64Type` */
        const val SINT64 = 4L
    }
}
