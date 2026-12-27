package eu.hlavki.lingosmash.ee

import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.LicensedTo
import eu.hlavki.lingosmash.LingoSmashServer
import eu.hlavki.lingosmash.ManagedSettings
import eu.hlavki.lingosmash.PolicySource
import java.time.Duration

/**
 * What an organisation has set for this computer, where its system keeps that, and the licence it needs, which its
 * LingoSmash server has. The app takes the [ManagedSettings] from here and obeys them.
 */
object OrganisationPolicy {
    /** Where a licence is to be had. */
    private const val SHOP = "https://lingosmash.app"

    /** How long the program waits for the server's licence at its start: long enough for one that is there. */
    private val PATIENCE: Duration = Duration.ofSeconds(5)

    /**
     * What [source] has. Where something is set, `Server` must name a LingoSmash server, which
     * [ManagedSettings.askForLicence] then asks for a licence that one of [keys] signed; else it is a [Failure]. Here nobody
     * is asked yet.
     */
    fun read(source: PolicySource = sourceOf(System.getProperty("os.name")), keys: List<String> = Licence.KEYS): ManagedSettings =
        ManagedSettings.read(source) { server ->
            if (server == null) throw unlicensed("Server is not set")
            if (!LingoSmashServer.isNamedBy(server)) throw unlicensed("Server names none (grpc:// or grpcs://)")
            return@read { key -> ask(server, key, keys) }
        }

    /** The licence of [server], also one that ran out; null when it does not answer, or not to a caller with this [key]. */
    private fun ask(server: String, key: String?, keys: List<String>): LicensedTo? {
        val licence = try {
            LingoSmashServer(server, key, infoPatience = PATIENCE).use { it.licence }
        } catch (_: Failure) {
            return null
        }
        if (licence.isBlank()) throw unlicensed("$server has no licence")
        return Licence.check(licence, keys) ?: throw unlicensed("the licence of $server is damaged, or not one of LingoSmash's")
    }

    private fun unlicensed(why: String) =
        Failure("the settings of your organisation need a LingoSmash server with a licence of LingoSmash Enterprise: $why (see $SHOP)")

    private fun sourceOf(os: String): PolicySource = when {
        os.startsWith("Windows") -> WindowsRegistry()
        os.startsWith("Mac") -> MacPreferences()
        else -> PolicyFile()
    }
}
