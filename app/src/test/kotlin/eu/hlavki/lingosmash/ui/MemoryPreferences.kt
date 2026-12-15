package eu.hlavki.lingosmash.ui

import java.util.prefs.AbstractPreferences

/** Java preferences in memory, for [WindowSettings] in tests: nothing reaches the user's own. */
class MemoryPreferences : AbstractPreferences(null, "") {
    val values = mutableMapOf<String, String>()
    override fun putSpi(key: String, value: String) {
        values[key] = value
    }

    override fun getSpi(key: String): String? = values[key]
    override fun removeSpi(key: String) {
        values.remove(key)
    }

    override fun removeNodeSpi() {}
    override fun keysSpi(): Array<String> = values.keys.toTypedArray()
    override fun childrenNamesSpi(): Array<String> = emptyArray()
    override fun childSpi(name: String): AbstractPreferences = throw UnsupportedOperationException()
    override fun syncSpi() {}
    override fun flushSpi() {}
}
