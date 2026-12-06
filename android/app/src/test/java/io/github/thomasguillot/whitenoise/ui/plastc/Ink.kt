package io.github.thomasguillot.whitenoise.ui.plastc

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap

/** Where [ink] covers an image drawn over [paper]: the box of pixels at least half ink, and the coverage-weighted centre. */
internal data class InkMeasure(val box: Rect, val centroid: Offset)

internal fun ImageBitmap.ink(ink: Color, paper: Color, within: Rect? = null): InkMeasure = toPixelMap().ink(ink, paper, within)

internal fun PixelMap.ink(ink: Color, paper: Color, within: Rect? = null): InkMeasure {
    val pixels = this
    val area = within ?: Rect(0f, 0f, width.toFloat(), height.toFloat())
    val from = paper.luminance()
    val span = ink.luminance() - from
    var left = Int.MAX_VALUE
    var top = Int.MAX_VALUE
    var right = Int.MIN_VALUE
    var bottom = Int.MIN_VALUE
    var weight = 0.0
    var sx = 0.0
    var sy = 0.0
    for (y in area.top.toInt() until area.bottom.toInt()) {
        for (x in area.left.toInt() until area.right.toInt()) {
            val cover = ((pixels[x, y].luminance() - from) / span).coerceIn(0f, 1f)
            if (cover >= 0.5f) {
                left = minOf(left, x)
                top = minOf(top, y)
                right = maxOf(right, x + 1)
                bottom = maxOf(bottom, y + 1)
            }
            if (cover >= 0.25f) {
                weight += cover
                sx += cover * (x + 0.5)
                sy += cover * (y + 0.5)
            }
        }
    }
    check(weight > 0.0) { "no ink found" }
    return InkMeasure(
        Rect(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat()),
        Offset((sx / weight).toFloat(), (sy / weight).toFloat()),
    )
}

/** A centred square [side] px across, to measure a glyph away from its part's edges. */
internal fun PixelMap.middle(side: Float): Rect = Rect(Offset(width / 2f, height / 2f), side / 2f)
