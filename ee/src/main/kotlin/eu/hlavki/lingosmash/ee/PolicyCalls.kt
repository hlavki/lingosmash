package eu.hlavki.lingosmash.ee

import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.ValueLayout.ADDRESS
import java.lang.foreign.ValueLayout.JAVA_BOOLEAN
import java.lang.foreign.ValueLayout.JAVA_INT
import java.lang.foreign.ValueLayout.JAVA_LONG

/**
 * The native functions that [WindowsRegistry] and [MacPreferences] call, as the linker sees them. In one place, as the
 * app's [eu.hlavki.lingosmash.HandWrittenCalls] are: a native image must be told every shape
 * (reachability-metadata.json, checked by NativeImageMetadataTest).
 */
object PolicyCalls {
    /** `void *objc_autoreleasePoolPush(void)`, libobjc: the managed preferences on macOS */
    val OBJC_POOL_PUSH: FunctionDescriptor = FunctionDescriptor.of(ADDRESS)

    /** `void objc_autoreleasePoolPop(void *pool)`, libobjc */
    val OBJC_POOL_POP: FunctionDescriptor = FunctionDescriptor.ofVoid(ADDRESS)

    /** `LSTATUS RegGetValueW(HKEY, LPCWSTR, LPCWSTR, DWORD, LPDWORD, PVOID, LPDWORD)`, advapi32: what an organisation sets */
    val REG_GET_VALUE_W: FunctionDescriptor = FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS, ADDRESS, JAVA_INT, ADDRESS, ADDRESS, ADDRESS)

    /** `LSTATUS RegOpenKeyExW(HKEY, LPCWSTR, DWORD, REGSAM, PHKEY)`, advapi32 */
    val REG_OPEN_KEY_EX_W: FunctionDescriptor = FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS, JAVA_INT, JAVA_INT, ADDRESS)

    /** `LSTATUS RegEnumValueW(HKEY, DWORD, LPWSTR, LPDWORD, LPDWORD, LPDWORD, LPBYTE, LPDWORD)`, advapi32 */
    val REG_ENUM_VALUE_W: FunctionDescriptor =
        FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT, ADDRESS, ADDRESS, ADDRESS, ADDRESS, ADDRESS, ADDRESS)

    /** `LSTATUS RegCloseKey(HKEY)`, advapi32 */
    val REG_CLOSE_KEY: FunctionDescriptor = FunctionDescriptor.of(JAVA_INT, ADDRESS)

    /** `CFStringRef CFStringCreateWithCString(CFAllocatorRef, const char *, CFStringEncoding)`, CoreFoundation: the same on macOS */
    val CF_STRING_CREATE: FunctionDescriptor = FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS, JAVA_INT)

    /** `Boolean CFPreferencesAppValueIsForced(CFStringRef, CFStringRef)`, CoreFoundation */
    val CF_PREFERENCES_IS_FORCED: FunctionDescriptor = FunctionDescriptor.of(JAVA_BOOLEAN, ADDRESS, ADDRESS)

    /** `CFPropertyListRef CFPreferencesCopyAppValue(CFStringRef, CFStringRef)`, CoreFoundation */
    val CF_PREFERENCES_COPY: FunctionDescriptor = FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS)

    /** `const void *CFArrayGetValueAtIndex(CFArrayRef, CFIndex)`, CoreFoundation */
    val CF_ARRAY_GET: FunctionDescriptor = FunctionDescriptor.of(ADDRESS, ADDRESS, JAVA_LONG)

    /** `CFTypeID CFGetTypeID(CFTypeRef)`, `CFIndex CFStringGetLength(CFStringRef)` and `CFIndex CFArrayGetCount(CFArrayRef)`, CoreFoundation */
    val CF_GET_LONG: FunctionDescriptor = FunctionDescriptor.of(JAVA_LONG, ADDRESS)

    /** `CFTypeID CFStringGetTypeID(void)`, and those of CFBoolean and CFNumber, CoreFoundation */
    val CF_TYPE_ID: FunctionDescriptor = FunctionDescriptor.of(JAVA_LONG)

    /** `Boolean CFStringGetCString(CFStringRef, char *, CFIndex, CFStringEncoding)`, CoreFoundation */
    val CF_STRING_GET: FunctionDescriptor = FunctionDescriptor.of(JAVA_BOOLEAN, ADDRESS, ADDRESS, JAVA_LONG, JAVA_INT)

    /** `Boolean CFBooleanGetValue(CFBooleanRef)`, CoreFoundation */
    val CF_BOOLEAN_GET: FunctionDescriptor = FunctionDescriptor.of(JAVA_BOOLEAN, ADDRESS)

    /** `Boolean CFNumberGetValue(CFNumberRef, CFNumberType, void *)`, CoreFoundation */
    val CF_NUMBER_GET: FunctionDescriptor = FunctionDescriptor.of(JAVA_BOOLEAN, ADDRESS, JAVA_LONG, ADDRESS)

    /** `void CFRelease(CFTypeRef)`, CoreFoundation */
    val CF_RELEASE: FunctionDescriptor = FunctionDescriptor.ofVoid(ADDRESS)

    val ALL = listOf(
        OBJC_POOL_PUSH, OBJC_POOL_POP,
        REG_GET_VALUE_W, REG_OPEN_KEY_EX_W, REG_ENUM_VALUE_W, REG_CLOSE_KEY,
        CF_STRING_CREATE, CF_PREFERENCES_IS_FORCED, CF_PREFERENCES_COPY, CF_ARRAY_GET, CF_GET_LONG, CF_TYPE_ID, CF_STRING_GET, CF_BOOLEAN_GET,
        CF_NUMBER_GET, CF_RELEASE,
    )
}
