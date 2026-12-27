package eu.hlavki.lingosmash.ee

import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.HandWrittenCalls
import eu.hlavki.lingosmash.PolicySource
import eu.hlavki.lingosmash.spellingOf
import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemorySegment
import java.lang.foreign.SymbolLookup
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

    /** Asked once: there are the system's keys among them as well, some hundred. */
    private val forced: List<String> by lazy { preferences.keys().filter(preferences::isForced) }

    override fun value(name: String): String? {
        // the name as it is in the documents is asked for in any case, listed or not
        val key = spellingOf(name, (forced + listOf(name).filter(preferences::isForced)).distinct()) ?: return null
        return preferences.text(key) ?: throw Failure(
            "cannot understand the setting $name of your organisation, in $place: it is neither a string nor a whole number",
        )
    }

    override fun names(): List<String> = forced

    private companion object {
        /** The app bundle's identifier (`make-dist-macos.sh`). */
        const val APPLICATION = "eu.hlavki.lingosmash"
    }
}

/** The preferences of [application], through CoreFoundation, Foundation and FFM. What goes wrong is a [Failure]: nobody knows then what is set. */
private class CoreFoundation(private val application: String) : MacPreferences.Preferences {

    /**
     * The keys of `[NSUserDefaults standardUserDefaults]`, which searches the forced preferences of the bundle the program
     * runs from, the user's and the system's. `CFPreferencesCopyKeyList` has no forced ones, whatever user and host it is
     * asked for (tried on macOS 15).
     */
    override fun keys(): List<String> = call { userDefaultsKeys() }

    /** Boolean CFPreferencesAppValueIsForced(CFStringRef key, CFStringRef applicationID) */
    override fun isForced(key: String): Boolean = call { app ->
        function("CFPreferencesAppValueIsForced", PolicyCalls.CF_PREFERENCES_IS_FORCED).invoke(string(key), app) as Boolean
    }

    /** CFPropertyListRef CFPreferencesCopyAppValue(CFStringRef key, CFStringRef applicationID) */
    override fun text(key: String): String? = call { app ->
        val value = owned(function("CFPreferencesCopyAppValue", PolicyCalls.CF_PREFERENCES_COPY).invoke(string(key), app) as MemorySegment)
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

        /** [reference], a new one of the caller's, released with the arena: `void CFRelease(CFTypeRef cf)`. */
        fun owned(reference: MemorySegment): MemorySegment {
            if (reference == MemorySegment.NULL) return reference
            val release = function("CFRelease", PolicyCalls.CF_RELEASE)
            return reference.reinterpret(arena) { release.invoke(it) }
        }

        /** CFStringRef CFStringCreateWithCString(CFAllocatorRef alloc, const char *cStr, CFStringEncoding encoding) */
        fun string(text: String): MemorySegment = owned(
            function("CFStringCreateWithCString", PolicyCalls.CF_STRING_CREATE).invoke(MemorySegment.NULL, arena.allocateFrom(text), UTF_8) as MemorySegment,
        )

        fun userDefaultsKeys(): List<String> {
            // the class is Foundation's, the functions are the Objective-C runtime's
            SymbolLookup.libraryLookup(FOUNDATION, Arena.global())
            val runtime = SymbolLookup.libraryLookup(OBJECTIVE_C, Arena.global())
            fun objc(name: String, descriptor: FunctionDescriptor) = Linker.nativeLinker().downcallHandle(runtime.findOrThrow(name), descriptor)
            // Class objc_getClass(const char *name), SEL sel_registerName(const char *str), id objc_msgSend(id self, SEL op)
            val selector = objc("sel_registerName", HandWrittenCalls.OBJC_LOOKUP)
            val send = objc("objc_msgSend", HandWrittenCalls.OBJC_SEND_FOR_OBJECT)
            fun MemorySegment.send(message: String) = send.invoke(this, selector.invoke(arena.allocateFrom(message)) as MemorySegment) as MemorySegment

            // void *objc_autoreleasePoolPush(void), void objc_autoreleasePoolPop(void *pool): what the messages return is the pool's
            val pool = objc("objc_autoreleasePoolPush", PolicyCalls.OBJC_POOL_PUSH).invoke() as MemorySegment
            try {
                val defaults = objc("objc_getClass", HandWrittenCalls.OBJC_LOOKUP).invoke(arena.allocateFrom("NSUserDefaults")) as MemorySegment
                // an NSArray is a CFArray, and an NSString a CFString
                val keys = defaults.send("standardUserDefaults").send("dictionaryRepresentation").send("allKeys")
                // CFIndex CFArrayGetCount(CFArrayRef theArray), const void *CFArrayGetValueAtIndex(CFArrayRef theArray, CFIndex idx)
                val count = function("CFArrayGetCount", PolicyCalls.CF_GET_LONG).invoke(keys) as Long
                val valueAt = function("CFArrayGetValueAtIndex", PolicyCalls.CF_ARRAY_GET)
                return (0 until count).mapNotNull { textOf(valueAt.invoke(keys, it) as MemorySegment) }
            } finally {
                objc("objc_autoreleasePoolPop", PolicyCalls.OBJC_POOL_POP).invoke(pool)
            }
        }

        /** A CFString, CFBoolean or CFNumber as text; null for anything else. */
        fun textOf(value: MemorySegment): String? {
            // CFTypeID CFGetTypeID(CFTypeRef cf), CFTypeID CFStringGetTypeID(void) and so on
            val type = function("CFGetTypeID", PolicyCalls.CF_GET_LONG).invoke(value) as Long
            fun isA(kind: String) = type == function("${kind}GetTypeID", PolicyCalls.CF_TYPE_ID).invoke() as Long
            return when {
                isA("CFString") -> {
                    // CFIndex CFStringGetLength(CFStringRef theString), in UTF-16 units: at most 3 bytes of UTF-8 each
                    val length = function("CFStringGetLength", PolicyCalls.CF_GET_LONG).invoke(value) as Long
                    val buffer = arena.allocate(length * 3 + 1)
                    // Boolean CFStringGetCString(CFStringRef theString, char *buffer, CFIndex bufferSize, CFStringEncoding encoding)
                    val copied = function("CFStringGetCString", PolicyCalls.CF_STRING_GET)
                        .invoke(value, buffer, buffer.byteSize(), UTF_8) as Boolean
                    if (copied) buffer.getString(0) else null
                }

                // Boolean CFBooleanGetValue(CFBooleanRef boolean)
                isA("CFBoolean") -> if (function("CFBooleanGetValue", PolicyCalls.CF_BOOLEAN_GET).invoke(value) as Boolean) "1" else "0"
                isA("CFNumber") -> {
                    val number = arena.allocate(JAVA_LONG)
                    // Boolean CFNumberGetValue(CFNumberRef number, CFNumberType theType, void *valuePtr): false when it was rounded
                    val exact = function("CFNumberGetValue", PolicyCalls.CF_NUMBER_GET).invoke(value, SINT64, number) as Boolean
                    if (exact) number.get(JAVA_LONG, 0).toString() else null
                }

                else -> null
            }
        }
    }

    private companion object {
        const val LIBRARY = "/System/Library/Frameworks/CoreFoundation.framework/CoreFoundation"
        const val FOUNDATION = "/System/Library/Frameworks/Foundation.framework/Foundation"
        const val OBJECTIVE_C = "/usr/lib/libobjc.A.dylib"

        /** `kCFStringEncodingUTF8` */
        const val UTF_8 = 0x08000100

        /** `kCFNumberSInt64Type` */
        const val SINT64 = 4L
    }
}
