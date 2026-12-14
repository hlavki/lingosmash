package eu.hlavki.lingosmash.ui

import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage

/** The icon of the window and of the tray: drawn here, so that the program needs no image file. */
fun appIcon(size: Int = 128): BufferedImage {
    val image = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
    val g = image.createGraphics()
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
    g.color = Color(0x0F, 0x2B, 0x46)
    g.fillRoundRect(0, 0, size, size, size / 4, size / 4)
    g.color = Color.WHITE
    g.font = Font(Font.SANS_SERIF, Font.BOLD, size * 5 / 8)
    val metrics = g.fontMetrics
    val letter = "T"
    g.drawString(letter, (size - metrics.stringWidth(letter)) / 2, (size - metrics.height) / 2 + metrics.ascent)
    g.dispose()
    return image
}
