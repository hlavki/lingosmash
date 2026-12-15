package eu.hlavki.lingosmash.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import eu.hlavki.lingosmash.Locations
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The window's colours are the brand's: branding/colors.css is their one source. */
class BrandTest {
    /** The custom properties of one block of colors.css: "background" to "#F7F9FC". */
    private fun tokens(block: String): Map<String, String> =
        Regex("""--ls-([a-z-]+):\s*(#[0-9A-Fa-f]{6});""").findAll(block).associate { it.groupValues[1] to it.groupValues[2].uppercase() }

    private fun hex(color: Color) = "#%06X".format(color.toArgb() and 0xFFFFFF)

    private fun assertSame(css: Map<String, String>, tokens: Brand.Tokens) {
        val app = mapOf(
            "background" to tokens.background, "surface" to tokens.surface, "surface-muted" to tokens.surfaceMuted,
            "text" to tokens.text, "text-muted" to tokens.textMuted, "border" to tokens.border,
            "primary" to tokens.primary, "primary-hover" to tokens.primaryHover, "on-primary" to tokens.onPrimary,
            "accent" to tokens.accent, "on-accent" to tokens.onAccent, "focus" to tokens.focus, "danger" to tokens.danger,
        )
        for ((name, color) in app) assertEquals(css[name], hex(color), "--ls-$name")
    }

    @Test
    fun `the light and dark tokens are those of branding colors css`() {
        val css = Files.readString(Locations.home.resolveSibling("branding").resolve("colors.css"))
        val dark = css.substringAfter("[data-theme=\"dark\"]")
        val light = tokens(css.substringBefore("[data-theme=\"dark\"]"))
        assertSame(light, Brand.Light)
        // the dark block names only what differs; the rest is the light one's
        assertSame(light + tokens(dark), Brand.Dark)
    }

    @Test
    fun `the monochrome symbol is both shapes in one colour, the base cut along the fold`() {
        val symbol = String(javaClass.getResourceAsStream("/eu/hlavki/lingosmash/ui/brand/symbol.svg")!!.readBytes(), Charsets.UTF_8)
        val mono = Brand.monochromeSvg(symbol, dark = true)
        val paths = Regex("""<path ([^>]*)/>""").findAll(mono).map { it.groupValues[1] }.toList()
        val filled = paths.filter { it.startsWith("fill=") }
        assertEquals(2, filled.size, mono)
        assertTrue(filled.all { it.startsWith("fill=\"#FFFFFF\"") }, "white on a dark panel")
        assertEquals(1, filled.count { "mask=\"url(#ls-fold)\"" in it }, "the base, and only the base, is cut")
        // the mask cuts along the L's own outline, so the gap is where the colours meet in the full symbol
        val fold = Regex("""d="([^"]+)"""").find(filled.single { "mask=" !in it })!!.groupValues[1]
        assertTrue(
            Regex("""<mask id="ls-fold"[^>]*>.*<path d="${Regex.escape(fold)}" fill="none" stroke="#000000" stroke-width="${2 * Brand.FOLD_GAP}"""").containsMatchIn(
                mono
            )
        )
        assertTrue(
            listOf("url(#ls-blue)", "url(#ls-orange)").none { it in mono.substringAfter("</defs>") },
            "no gradient left on the shapes"
        )
    }

    @Test
    fun `the symbol and the app icon are in the jar and draw`() {
        val density = Density(1f)
        val painters = listOf(
            Brand.symbol(density),
            Brand.appIcon(density),
            Brand.monochromeSymbol(density, dark = false),
            Brand.monochromeSymbol(density, dark = true)
        )
        for (painter in painters) {
            assertTrue(painter.intrinsicSize.width > 0 && painter.intrinsicSize.height > 0)
        }
    }
}
