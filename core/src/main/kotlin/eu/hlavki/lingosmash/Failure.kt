package eu.hlavki.lingosmash

import java.io.IOException
import java.nio.file.AccessDeniedException
import java.nio.file.FileSystemException
import java.nio.file.NoSuchFileException

/**
 * An error meant for the user. The program prints "lingosmash: <message>" on stderr and exits with [exitCode]:
 * 1 when the run failed (libraries, model, download, llama-server, a paragraph too long), 2 for a usage error.
 * Open for the failures a caller tells apart ([ParagraphTooLong]).
 */
open class Failure(message: String, val exitCode: Int = 1) : RuntimeException(message)

/** A [Failure] for a command line that makes no sense: exit code 2. */
fun usageError(message: String) = Failure(message, exitCode = 2)

/** An I/O error in words: the JDK's file exceptions carry only the path as their message. */
fun describe(e: IOException): String = when (e) {
    is AccessDeniedException -> "permission denied: ${e.file}"
    is NoSuchFileException -> "no such file: ${e.file}"
    is FileSystemException -> listOfNotNull(e.file, e.reason).joinToString(": ")
    else -> e.message ?: "input/output error"
}
