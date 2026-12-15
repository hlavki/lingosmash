package eu.hlavki.lingosmash.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.loadSvgPainter
import androidx.compose.ui.unit.Density
import java.util.concurrent.TimeUnit

/**
 * The brand (branding/README.md, branding/brand-guide.pdf) in the window: its colour tokens, light and dark, and
 * its artwork. The tokens are those of branding/colors.css (BrandTest compares them); the SVGs are copied from
 * branding/ into the jar by the build.
 */
object Brand {
    /** One theme's tokens, named as in colors.css. */
    class Tokens(
        val background: Color,
        val surface: Color,
        val surfaceMuted: Color,
        val text: Color,
        val textMuted: Color,
        val border: Color,
        val primary: Color,
        val primaryHover: Color,
        val onPrimary: Color,
        val accent: Color,
        val onAccent: Color,
        val focus: Color,
        val danger: Color,
    )

    val Light = Tokens(
        background = Color(0xFFF7F9FC),
        surface = Color(0xFFFFFFFF),
        surfaceMuted = Color(0xFFEEF2F7),
        text = Color(0xFF081128),
        textMuted = Color(0xFF536174),
        border = Color(0xFFCDD6E2),
        primary = Color(0xFF0057D9),
        primaryHover = Color(0xFF0049BA),
        onPrimary = Color(0xFFFFFFFF),
        accent = Color(0xFFFF8200),
        onAccent = Color(0xFF081128),
        focus = Color(0xFF0057D9),
        danger = Color(0xFFB42332),
    )

    val Dark = Tokens(
        background = Color(0xFF0B1221),
        surface = Color(0xFF121E33),
        surfaceMuted = Color(0xFF1C2A42),
        text = Color(0xFFF1F5FC),
        textMuted = Color(0xFFA5B2C7),
        border = Color(0xFF34445E),
        primary = Color(0xFF79B2FF),
        primaryHover = Color(0xFFA5CAFF),
        onPrimary = Color(0xFF081128),
        accent = Color(0xFFFF9D36),
        onAccent = Color(0xFF081128),
        focus = Color(0xFF79B2FF),
        danger = Color(0xFFFF8590),
    )

    /** Material's scheme from the tokens: primary for interaction, the accent as secondary, quiet backgrounds. */
    fun colorScheme(tokens: Tokens): ColorScheme {
        val dark = tokens === Dark
        val base = if (dark) darkColorScheme() else lightColorScheme()
        return base.copy(
            primary = tokens.primary,
            onPrimary = tokens.onPrimary,
            primaryContainer = tokens.surfaceMuted,
            onPrimaryContainer = tokens.text,
            secondary = tokens.accent,
            onSecondary = tokens.onAccent,
            background = tokens.background,
            onBackground = tokens.text,
            surface = tokens.surface,
            onSurface = tokens.text,
            surfaceVariant = tokens.surfaceMuted,
            onSurfaceVariant = tokens.textMuted,
            surfaceContainer = tokens.surface,
            surfaceContainerHigh = tokens.surface,
            outline = tokens.border,
            outlineVariant = tokens.border,
            error = tokens.danger,
        )
    }

    /** The folded L alone, transparent: the header, the waiting screens. */
    fun symbol(density: Density): Painter = svg("symbol.svg", density)

    /**
     * The symbol in one colour, as the guide wants it in the tray ("Use the monochrome tray symbol at small
     * sizes"): ink on a light desktop, white on a dark one. Made from symbol.svg, see [monochromeSvg].
     */
    fun monochromeSymbol(density: Density, dark: Boolean): Painter =
        loadSvgPainter(monochromeSvg(symbolSvg(), dark).byteInputStream(), density)

    /** symbol.svg as text. */
    internal fun symbolSvg(): String = String(resource("symbol.svg").use { it.readBytes() }, Charsets.UTF_8)

    /**
     * [symbolSvg] in one colour, with a thin gap where the colours change in the full symbol: the blue L lies on
     * the orange base, and a mask cuts the base along the L's outline, [gap] units wide (of the symbol's 320;
     * at a tray's 22 pixels about one). The L stays whole, so the gap shows only along the L's edge over the
     * base, the fold of the colour symbol.
     */
    internal fun monochromeSvg(symbolSvg: String, dark: Boolean, gap: Int = FOLD_GAP): String {
        val colour = if (dark) "#FFFFFF" else "#081128"
        val shapes = Regex("""<path fill="url\(#ls-[a-z]+\)" d="([^"]+)"/>""").findAll(symbolSvg).toList()
        check(shapes.size == 2) { "symbol.svg: expected its two shapes, found ${shapes.size}" }
        val (base, fold) = shapes
        // white shows, black hides; the stroke lies half outside the L, which is the gap, and half under it
        val mask = """<mask id="ls-fold" maskUnits="userSpaceOnUse" x="-1000" y="-1000" width="3000" height="3000">""" +
                """<rect x="-1000" y="-1000" width="3000" height="3000" fill="#FFFFFF"/>""" +
                """<path d="${fold.groupValues[1]}" fill="none" stroke="#000000" stroke-width="${2 * gap}" stroke-linejoin="round"/></mask>"""
        return symbolSvg
            .replace("</defs>", "$mask</defs>")
            .replace(base.value, """<path fill="$colour" mask="url(#ls-fold)" d="${base.groupValues[1]}"/>""")
            .replace(fold.value, """<path fill="$colour" d="${fold.groupValues[1]}"/>""")
    }

    /** The gap of the one-colour symbol, in the symbol's units (it is 320 wide). */
    const val FOLD_GAP = 12

    fun appIcon(density: Density): Painter = svg("app-icon.svg", density)

    private fun svg(name: String, density: Density): Painter = resource(name).use { loadSvgPainter(it, density) }

    private fun resource(name: String) = Brand::class.java.getResourceAsStream("brand/$name") ?: error("brand/$name is not in the jar")

    /**
     * Whether the desktop is in a dark theme. Compose cannot tell on Linux, so the freedesktop portal is asked
     * (org.freedesktop.appearance color-scheme: 1 dark, 2 light, 0 no preference), as KDE Plasma 6 and GNOME
     * answer it; elsewhere, and when nothing answers within a second, [fallback].
     */
    fun prefersDark(fallback: Boolean): Boolean {
        if (!System.getProperty("os.name").startsWith("Linux")) return fallback
        return try {
            val process = ProcessBuilder(
                "busctl", "--user", "call", "org.freedesktop.portal.Desktop", "/org/freedesktop/portal/desktop",
                "org.freedesktop.portal.Settings", "ReadOne", "ss", "org.freedesktop.appearance", "color-scheme",
            ).redirectError(ProcessBuilder.Redirect.DISCARD).start()
            if (!process.waitFor(1, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                return fallback
            }
            // "v u 1"
            when (process.inputStream.bufferedReader().readText().trim().substringAfterLast(' ')) {
                "1" -> true
                "2" -> false
                else -> fallback
            }
        } catch (_: Exception) {
            fallback // no busctl
        }
    }
}
