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
     * sizes"): ink on a light desktop, white on a dark one. Made from symbol.svg, both shapes filled alike, which
     * is how the guide's single-colour versions look.
     */
    fun monochromeSymbol(density: Density, dark: Boolean): Painter =
        loadSvgPainter(monochromeSvg(String(resource("symbol.svg").use { it.readBytes() }, Charsets.UTF_8), dark).byteInputStream(), density)

    /**
     * [symbolSvg] with its two gradient shapes as one path of one colour. Drawn as two shapes, the fold where
     * they meet would show a seam: anti-aliasing lets the background through along an edge both only half cover.
     * One path is rasterized as one area. The second shape is turned to run the same way round as the first,
     * else the thin strip where they overlap would count as outside (nonzero rule).
     */
    internal fun monochromeSvg(symbolSvg: String, dark: Boolean): String {
        val colour = if (dark) "#FFFFFF" else "#081128"
        val shapes = Regex("""<path fill="url\(#ls-[a-z]+\)" d="([^"]+)"/>""").findAll(symbolSvg).toList()
        check(shapes.size == 2) { "symbol.svg: expected its two shapes, found ${shapes.size}" }
        val first = SvgPath.parse(shapes[0].groupValues[1])
        val second = SvgPath.parse(shapes[1].groupValues[1]).let { if (it.clockwise != first.clockwise) it.reversed() else it }
        val merged = """<path fill="$colour" d="${first.text()} ${second.text()}"/>"""
        return symbolSvg.replace(shapes[0].value, merged).replace(shapes[1].value, "")
    }

    /** One closed shape of absolute M, L, C and Z commands, the only ones the brand's artwork uses. */
    internal class SvgPath(private val start: Pair<Double, Double>, private val segments: List<List<Pair<Double, Double>>>) {
        /** In the SVG's y-down coordinates, by the signed area of the points it passes. */
        val clockwise: Boolean
            get() {
                val points = listOf(start) + segments.map { it.last() }
                return points.zip(points.drop(1) + points.take(1)).sumOf { (a, b) -> a.first * b.second - b.first * a.second } > 0
            }

        /** The same shape, the other way round: each segment from its end to its start, curves with their controls swapped. */
        fun reversed(): SvgPath {
            val ends = listOf(start) + segments.map { it.last() }
            val back = segments.indices.reversed().map { i ->
                val segment = segments[i]
                if (segment.size == 3) listOf(segment[1], segment[0], ends[i]) else listOf(ends[i])
            }
            return SvgPath(ends.last(), back)
        }

        fun text(): String = buildString {
            fun point(p: Pair<Double, Double>) = "${number(p.first)},${number(p.second)}"
            append("M ").append(point(start))
            for (segment in segments) append(if (segment.size == 3) " C " else " L ").append(segment.joinToString(" ") { point(it) })
            append(" Z")
        }

        private fun number(value: Double) = if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()

        companion object {
            fun parse(d: String): SvgPath {
                val tokens = Regex("""[MLCZ]|-?\d+(?:\.\d+)?""").findAll(d).map { it.value }.toList()
                var i = 0
                fun point() = tokens[i++].toDouble() to tokens[i++].toDouble()
                require(tokens.firstOrNull() == "M") { "a path that does not start with M: $d" }
                i++
                val start = point()
                val segments = mutableListOf<List<Pair<Double, Double>>>()
                while (i < tokens.size) {
                    when (val command = tokens[i++]) {
                        "L" -> segments += listOf(point())
                        "C" -> segments += listOf(point(), point(), point())
                        "Z" -> break
                        else -> error("unexpected $command in $d")
                    }
                }
                return SvgPath(start, segments)
            }
        }
    }

    /** The symbol on its white tile: the window's icon, as the guide has it for launchers. */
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
