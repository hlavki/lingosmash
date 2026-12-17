package eu.hlavki.lingosmash

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CodeBlocksTest {
    private fun blocks(text: String) = CodeBlocks.ranges(text).map { text.substring(it.first, it.last + 1) }

    @Test
    fun `a block runs from its fence to the next line of at least as many, backticks or tildes`() {
        assertEquals(listOf("```\nls -la\n```"), blocks("Run:\n```\nls -la\n```\nDone."))
        assertEquals(listOf("~~~sh\nls\n~~~"), blocks("~~~sh\nls\n~~~"))
        // the language after the opening fence belongs to it; a blank line inside does not end the block
        assertEquals(listOf("```bash\nls\n\ncd /tmp\n```"), blocks("```bash\nls\n\ncd /tmp\n```\n\nText."))
        // a longer fence holds shorter ones, and tildes do not close backticks
        assertEquals(listOf("````\n```\ninner\n```\n````"), blocks("````\n```\ninner\n```\n````"))
        assertEquals(listOf("```\n~~~\n```"), blocks("```\n~~~\n```\nafter"))
        assertEquals(listOf("```\none\n```", "```\ntwo\n```"), blocks("```\none\n```\n\nBetween.\n\n```\ntwo\n```"))
    }

    @Test
    fun `a fence may be indented by three spaces, and one that is never closed takes the rest`() {
        assertEquals(listOf("```\ncode\n   ```"), blocks("   ```\ncode\n   ```"))
        assertEquals(emptyList(), blocks("    ```\nfour spaces are no fence\n    ```"))
        assertEquals(listOf("```\ncode\n\nmore"), blocks("Text.\n\n```\ncode\n\nmore\n"))
        // a fence is at the start of its line, and a closing one stands alone
        assertEquals(emptyList(), blocks("Use ``` to open a block."))
        assertEquals(listOf("```\na ``` b\n```"), blocks("```\na ``` b\n```"))
    }

    @Test
    fun `a paragraph is a block when it is nothing else`() {
        assertTrue(CodeBlocks.isBlock("```\nls\n```"))
        assertTrue(CodeBlocks.isBlock("```\nnever closed"))
        assertFalse(CodeBlocks.isBlock("Run:\n```\nls\n```"))
        assertFalse(CodeBlocks.isBlock("Just text."))
        assertFalse(CodeBlocks.isBlock(""))
    }

    @Test
    fun `a text without its blocks is what is left to translate`() {
        assertEquals("Run:\n\nDone.", CodeBlocks.without("Run:\n```\nls -la\n```\nDone."))
        assertEquals("No code here.", CodeBlocks.without("No code here."))
        assertEquals("", CodeBlocks.without("```\nls\n```"))
    }
}
