package eu.hlavki.lingosmash

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ProfileTest {
    @Test
    fun `the prompt is the recorded prompt, byte for byte, for every oracle entry`() {
        assertEquals(30, Oracle.entries.size)
        for (entry in Oracle.entries) {
            val prompt = entry.profile.prefix(entry.source, entry.target) + entry.text.trim() + entry.profile.suffix
            assertEquals(entry.rawPrompt, prompt, entry.id)
        }
    }

    @Test
    fun `the oracle covers every profile`() {
        assertEquals(Profile.entries.toSet(), Oracle.entries.map { it.profile }.toSet())
    }

    @Test
    fun `a profile is detected from a marker in the chat template`() {
        assertEquals(Profile.TRANSLATEGEMMA, Profile.detect("{{ bos_token }}{%- set source_lang_code = message['content'] -%}"))
        assertEquals(Profile.HYMT3_7B, Profile.detect("{% set content = content + '<|extra_0|>' %}"))
        // the marker of the small model as the oracle's prompts have it
        val small = Oracle.entries.first { it.profile == Profile.HYMT3_1_8B }
        assertEquals(Profile.HYMT3_1_8B, Profile.detect(small.rawPrompt))
        assertNull(Profile.detect("<|im_start|>user"))
        assertNull(Profile.detect("<|hy_User|>"), "the real marker has fullwidth bars")
        assertNull(Profile.detect(null))
    }

    @Test
    fun `profiles are found by the name used on the command line`() {
        assertEquals(Profile.HYMT3_7B, Profile.byId("hymt3-7b"))
        assertEquals(Profile.HYMT3_1_8B, Profile.byId("hymt3-1.8b"))
        assertEquals(Profile.TRANSLATEGEMMA, Profile.byId("translategemma"))
        assertNull(Profile.byId("gpt"))
    }
}
