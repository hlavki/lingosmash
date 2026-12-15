package eu.hlavki.lingosmash

import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.ValueLayout.ADDRESS
import java.lang.foreign.ValueLayout.JAVA_INT
import java.lang.foreign.ValueLayout.JAVA_LONG

/**
 * The native functions called through FFM that are not in the generated bindings: what they look like to the
 * linker. One place for them, because a native image must be told every shape it calls
 * (reachability-metadata.json, checked by NativeImageMetadataTest), the Windows ones included.
 */
object HandWrittenCalls {
    /** `int setenv(const char *name, const char *value, int overwrite)`, libc */
    val SETENV: FunctionDescriptor = FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS, JAVA_INT)

    /** `LPWSTR GetCommandLineW(void)`, kernel32 */
    val GET_COMMAND_LINE_W: FunctionDescriptor = FunctionDescriptor.of(ADDRESS)

    /** `LPWSTR *CommandLineToArgvW(LPCWSTR lpCmdLine, int *pNumArgs)`, shell32 */
    val COMMAND_LINE_TO_ARGV_W: FunctionDescriptor = FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS)

    /** `HLOCAL LocalFree(HLOCAL hMem)`, kernel32 */
    val LOCAL_FREE: FunctionDescriptor = FunctionDescriptor.of(ADDRESS, ADDRESS)

    /** `BOOL SetDllDirectoryW(LPCWSTR lpPathName)`, kernel32 */
    val SET_DLL_DIRECTORY_W: FunctionDescriptor = FunctionDescriptor.of(JAVA_INT, ADDRESS)

    /** `UINT GetConsoleOutputCP(void)` and `UINT GetConsoleCP(void)`, kernel32 */
    val GET_CODE_PAGE: FunctionDescriptor = FunctionDescriptor.of(JAVA_INT)

    /** `BOOL SetConsoleOutputCP(UINT wCodePageID)` and `BOOL SetConsoleCP(UINT wCodePageID)`, kernel32 */
    val SET_CODE_PAGE: FunctionDescriptor = FunctionDescriptor.of(JAVA_INT, JAVA_INT)

    /** `DWORD GetClipboardSequenceNumber(void)`, user32: the window's Ctrl+C+C on Windows */
    val GET_CLIPBOARD_SEQUENCE_NUMBER: FunctionDescriptor = FunctionDescriptor.of(JAVA_INT)

    /** `Class objc_getClass(const char *name)` and `SEL sel_registerName(const char *str)`, libobjc: Cmd+C+C on macOS */
    val OBJC_LOOKUP: FunctionDescriptor = FunctionDescriptor.of(ADDRESS, ADDRESS)

    /** `objc_msgSend(id self, SEL op)` for a method that returns an object, libobjc */
    val OBJC_SEND_FOR_OBJECT: FunctionDescriptor = FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS)

    /** `objc_msgSend(id self, SEL op)` for a method that returns an NSInteger, libobjc */
    val OBJC_SEND_FOR_LONG: FunctionDescriptor = FunctionDescriptor.of(JAVA_LONG, ADDRESS, ADDRESS)

    val ALL = listOf(
        SETENV, GET_COMMAND_LINE_W, COMMAND_LINE_TO_ARGV_W, LOCAL_FREE, SET_DLL_DIRECTORY_W, GET_CODE_PAGE, SET_CODE_PAGE,
        GET_CLIPBOARD_SEQUENCE_NUMBER, OBJC_LOOKUP, OBJC_SEND_FOR_OBJECT, OBJC_SEND_FOR_LONG,
    )
}
