package eu.hlavki.lingosmash

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Which terms of a glossary are in a text: whatever their endings, and as few look-alikes as that allows. */
class GlossaryTest {
    /** The terms of [terms] found in [text]. */
    private fun found(text: String, vararg terms: String): List<String> =
        Glossary(terms.map { Term(it, "translated") }).termsIn(text).map { it.text }

    private fun assertFound(term: String, vararg texts: String) =
        texts.forEach { assertEquals(listOf(term), found(it, term), "\"$term\" in \"$it\"") }

    private fun assertNotFound(term: String, vararg texts: String) =
        texts.forEach { assertEquals(emptyList(), found(it, term), "\"$term\" in \"$it\"") }

    @Test
    fun `a term is found in every form of its words`() {
        assertFound("repository", "the repository", "three repositories had no owner", "the repository's owner")
        assertFound("build agent", "two new build agents", "the build-agent", "a build\nagent")
        assertFound("výpovedná lehota", "počas výpovednej lehoty", "dve výpovedné lehoty", "s výpovednou lehotou", "bez výpovedných lehôt")
        assertFound("nájomca", "nájomcovia", "s nájomcami", "dvoch nájomcov", "nájomcu")
        assertFound("nájomník", "nájomníci", "nájomníkovi")
        assertFound("prenajímateľ", "prenajímateľa", "prenajímateľovi", "prenajímatelia")
        assertFound("cena", "ceny", "cenou", "v cenách")
        assertFound("Mietpartei", "die Mietparteien")
        assertFound("Vertrag", "die Verträge", "des Vertrages")
        assertFound("трудовой договор", "по трудовому договору")
        assertFound("договор", "с договорами")
    }

    @Test
    fun `the vowel before the last letter may go as well`() {
        assertFound("zamestnanec", "zamestnanca", "zamestnancovi", "zamestnanci")
        assertFound("odsek", "odseku")
        assertFound("účinok", "účinku", "účinky")
        assertFound("kupec", "kupca")
    }

    @Test
    fun `words that only look alike are not found`() {
        assertNotFound("nájomca", "nájomné", "nájomného", "nájom")
        assertNotFound("build agent", "the estate agent showed us a building", "the agent of the build", "a build and an agent")
        assertNotFound("note", "not", "nothing")
        assertNotFound("lease", "at least", "the last")
        assertNotFound("case", "cast", "cash")
        assertNotFound("contractor", "contract")
        assertNotFound("net", "network")
        assertNotFound("tenant", "ten")
        assertNotFound("receipt", "receives")
        // short words and numbers have no endings
        assertNotFound("IT", "item", "its")
        assertNotFound("ISO 9001", "ISO 9002", "ISO 90011")
        assertFound("ISO 9001", "certified to iso 9001")
    }

    /** What the rule costs: these get the term though it is another word. docs/research/glossary.md says what that does. */
    @Test
    fun `look-alikes that differ only in the ending are found`() {
        assertFound("tenant", "tenancy")
        assertFound("customs", "a customer")
        assertFound("notice", "noticeable")
        assertFound("part", "a party")
    }

    /** The term belongs in the glossary in its basic form, and these forms in lines of their own. */
    @Test
    fun `a form that changes more than the ending is missed`() {
        assertNotFound("repositories", "the repository")
        assertNotFound("index", "the indices")
        assertNotFound("арендный договор", "арендного договора")
        assertNotFound("otec", "otca")
    }

    @Test
    fun `case does not matter, and neither does how an accent is written`() {
        assertFound("Pull Request", "PULL REQUEST", "a pull request")
        assertFound("nájomca", "NÁJOMCA", "na\u0301jomca")
    }

    @Test
    fun `a term inside a longer one is not there by itself, unless it is elsewhere too`() {
        val terms = arrayOf("notice", "notice period", "period")
        assertEquals(listOf("notice period"), found("The notice periods are long.", *terms))
        assertEquals(listOf("notice", "notice period"), found("During the notice period no notice is sent.", *terms))
        assertEquals(listOf("notice"), found("They sent a notice.", *terms))
        // neither inside the other: both
        assertEquals(listOf("build agent", "agent log"), found("the build agent log", "build agent", "agent log"))
    }

    @Test
    fun `a script without spaces between words is searched character by character`() {
        assertFound("合同", "本合同自签字之日起生效。")
        assertNotFound("合同", "合并同意")
        assertFound("サーバー", "このサーバーは停止しました")
        assertFound("สัญญา", "ผู้เช่าลงนามในสัญญาเช่า")
        // in Korean the particles are endings
        assertFound("계약서", "계약서를 보냈다")
    }

    @Test
    fun `a term without a word is none, and an empty text has none`() {
        assertEquals(1, Glossary(listOf(Term("§", "a"), Term("deposit", "b"))).size)
        assertFalse(Glossary.hasWords(" § "))
        assertTrue(Glossary.hasWords("§ 5"))
        assertEquals(emptyList(), found("", "deposit"))
        assertEquals(emptyList(), found("a", "notice period"))
    }
}
