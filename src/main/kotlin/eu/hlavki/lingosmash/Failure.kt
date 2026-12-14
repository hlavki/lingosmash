package eu.hlavki.lingosmash

/**
 * An error meant for the user. The program prints "lingosmash: <message>" on stderr and exits with [exitCode]:
 * 1 for a runtime failure (libraries or model cannot be loaded, native error), 2 for a usage error.
 */
class Failure(message: String, val exitCode: Int = 1) : RuntimeException(message)

/** A [Failure] for a command line that makes no sense: exit code 2. */
fun usageError(message: String) = Failure(message, exitCode = 2)
