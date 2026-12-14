package eu.hlavki.lingosmash.ui

import java.awt.Color
import java.awt.RenderingHints
import java.awt.image.BufferedImage

/**
 * The icon of the window and of the tray: an "L" on a dark blue square, drawn here, so that the program needs
 * no image file. The letter is two rectangles, not text: AWT's fonts are not needed, which a native image of
 * the window cannot initialize (see README, "Not done").
 */
fun appIcon(size: Int = 128): BufferedImage {
    val image = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
    val g = image.createGraphics()
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
    g.color = Color(0x0F, 0x2B, 0x46)
    g.fillRoundRect(0, 0, size, size, size / 4, size / 4)
    g.color = Color.WHITE
    val stroke = size * 3 / 20
    val left = size * 5 / 16
    val top = size / 5
    val bottom = size - size / 5
    g.fillRect(left, top, stroke, bottom - top) // the stem
    g.fillRect(left, bottom - stroke, size * 7 / 16, stroke) // the foot
    g.dispose()
    return image
}
