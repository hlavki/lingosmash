package eu.hlavki.lingosmash.ee

import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.ManagedSettings
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** The managed preferences of macOS, made up: what CoreFoundation itself answers is tried on GitHub's runner. */
class MacPreferencesTest {
    /** Keys with their values, null for one of another type; [own] are the user's, and [unlisted] forced ones that are not among the keys. */
    private class Fake(
        private val forced: Map<String, String?>, private val own: Map<String, String> = emptyMap(), private val unlisted: Set<String> = emptySet(),
    ) : MacPreferences.Preferences {
        override fun keys() = (own.keys + forced.keys).toList() - unlisted
        override fun isForced(key: String) = key in forced
        override fun text(key: String) = forced[key] ?: own[key]
    }

    private fun read(fake: Fake) = ManagedSettings.read(MacPreferences(fake)) { { null } }

    @Test
    fun `a forced name counts in every case, and one the program does not know is told`() {
        val managed = read(Fake(mapOf("server" to "https://ours", "LOCALMODELS" to "0", "Sever" to "x")))
        assertEquals("the server https://ours, no model on this computer", managed.summary)
        assertEquals(listOf("Sever"), managed.unknown)
        assertContains(assertFailsWith<Failure> { read(Fake(mapOf("Updates" to "0", "updates" to "1"))) }.message!!, "more than once")
    }

    @Test
    fun `the user's own preferences do not count and are not told`() {
        val managed = read(Fake(forced = mapOf("updates" to "0"), own = mapOf("Updates" to "1", "Server" to "https://mine", "window" to "x")))
        assertEquals("no updates", managed.summary)
        assertEquals(emptyList(), managed.unknown)
    }

    @Test
    fun `a forced name that is not listed counts as the documents spell it`() {
        assertEquals("no updates", read(Fake(mapOf("Updates" to "0"), unlisted = setOf("Updates"))).summary)
    }

    @Test
    fun `a forced value of another type stops the program`() {
        assertContains(assertFailsWith<Failure> { read(Fake(mapOf("updates" to null))) }.message!!, "neither a string nor a whole number")
    }
}
