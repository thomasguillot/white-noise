package io.github.thomasguillot.whitenoise.ui.plastc

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class ContrastTest {
    private val themes = mapOf("light" to PlastcColors.Light, "dark" to PlastcColors.Dark)

    @Test
    fun inkOnHousing() = assertEach(11.0) { it.ink to it.housing }

    @Test
    fun ink2OnHousing() = assertEach(6.0) { it.ink2 to it.housing }

    @Test
    fun lcdInkOnLcd() = assertEach(7.0) { it.lcdInk to it.lcd }

    @Test
    fun inkOnWell() = assertEach(7.0) { it.ink to it.well }

    @Test
    fun themesKnowWhichIsDark() {
        assertTrue(!PlastcColors.Light.isDark)
        assertTrue(PlastcColors.Dark.isDark)
    }

    private fun assertEach(minimum: Double, pair: (PlastcColors) -> Pair<Color, Color>) {
        themes.forEach { (name, colors) ->
            val (fg, bg) = pair(colors)
            val ratio = contrast(fg, bg)
            assertTrue("$name: %.2f < $minimum".format(ratio), ratio >= minimum)
        }
    }

    private fun contrast(a: Color, b: Color): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    private fun luminance(c: Color): Double {
        fun channel(v: Float): Double = if (v <= 0.04045f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        return 0.2126 * channel(c.red) + 0.7152 * channel(c.green) + 0.0722 * channel(c.blue)
    }
}
