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
    fun `the monochrome symbol is one path of one colour, both shapes running the same way round`() {
        val symbol = Files.readString(Locations.home.resolveSibling("branding").resolve("symbol.svg"))
        val mono = Brand.monochromeSvg(symbol, dark = true)
        val paths = Regex("""<path [^>]*>""").findAll(mono).map { it.value }.toList()
        assertEquals(1, paths.size, mono)
        assertTrue("""fill="#FFFFFF"""" in paths.single())
        assertTrue("url(#" !in paths.single())
        val shapes = Regex("""M [^Z]+Z""").findAll(paths.single()).map { Brand.SvgPath.parse(it.value) }.toList()
        assertEquals(2, shapes.size)
        assertEquals(shapes[0].clockwise, shapes[1].clockwise)
    }

    @Test
    fun `a path turned round twice is the same path`() {
        val path = Brand.SvgPath.parse("M 298,90 C 304,87 310,91 307,100 L 254,296 L 173,332 C 155,340 142,335 145,318 Z")
        assertEquals(!path.clockwise, path.reversed().clockwise)
        assertEquals(path.text(), path.reversed().reversed().text())
    }

    @Test
    fun `the symbol and the app icon are in the jar and draw`() {
        val density = Density(1f)
        val painters = listOf(Brand.symbol(density), Brand.appIcon(density), Brand.monochromeSymbol(density, dark = false), Brand.monochromeSymbol(density, dark = true))
        for (painter in painters) {
            assertTrue(painter.intrinsicSize.width > 0 && painter.intrinsicSize.height > 0)
        }
    }
}
