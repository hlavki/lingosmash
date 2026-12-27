package eu.hlavki.lingosmash.ee

import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.ManagedSettings
import eu.hlavki.lingosmash.PolicySource
import java.time.LocalDate

/**
 * What an organisation has set for this computer, where its system keeps that, and whether it has a licence for it. The
 * app takes the [ManagedSettings] from here and obeys them.
 */
object OrganisationPolicy {
    private const val LICENCE = "Licence"

    /** Where a licence is to be had. */
    private const val SHOP = "https://lingosmash.app"

    /**
     * What [source] has, in force with a licence that one of [keys] signed, also with one that ran out before [today]. Where
     * nothing is set, the licence is not looked at; settings without a valid one are a [Failure].
     */
    fun read(
        source: PolicySource = sourceOf(System.getProperty("os.name")),
        keys: List<String> = Licence.KEYS,
        today: LocalDate = LocalDate.now(),
    ): ManagedSettings = ManagedSettings.read(WithoutLicence(source)) {
        val licence = source.value(LICENCE) ?: throw unlicensed("$LICENCE is not among them")
        Licence.check(licence, keys, today) ?: throw unlicensed("$LICENCE is damaged, or not one of LingoSmash's")
    }

    private fun unlicensed(why: String) =
        Failure("the settings of your organisation need a licence of LingoSmash Enterprise: $why (see $SHOP)")

    /** The settings of [source] that are the app's: a licence sets nothing by itself. */
    private class WithoutLicence(private val source: PolicySource) : PolicySource by source {
        override fun names(): List<String> = source.names().filterNot { it.equals(LICENCE, ignoreCase = true) }
    }

    private fun sourceOf(os: String): PolicySource = when {
        os.startsWith("Windows") -> WindowsRegistry()
        os.startsWith("Mac") -> MacPreferences()
        else -> PolicyFile()
    }
}
