package ua.syt0r.kanji.presentation.common.ui.kanji

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.sqrt

/**
 * Pen width follows the finger speed: thinner while moving fast, back to full width when slow.
 * The factor changes gradually so the line never has abrupt thickness jumps.
 */
class TrailWidthTracker {

    private var factor = 1f
    private var lastTime = -1L
    private var lastPosition = Offset.Zero

    /** @return width factor in 0.45..1 for the sample at [position] / [timeMillis] */
    fun next(position: Offset, timeMillis: Long): Float {
        if (lastTime < 0) {
            lastTime = timeMillis
            lastPosition = position
            return factor
        }
        val dt = (timeMillis - lastTime).coerceAtLeast(1L)
        val speed = (position - lastPosition).getDistance() / dt           // pixels per millisecond
        val target = 1f - 0.55f * ((speed - 0.35f) / 2.0f).coerceIn(0f, 1f)
        factor += (target - factor) * 0.12f
        lastTime = timeMillis
        lastPosition = position
        return factor
    }

}

/** Smooth curve (quadratic segments through the midpoints) instead of a jagged polyline. */
fun smoothPathOf(points: List<Offset>): Path = Path().apply {
    if (points.isEmpty()) return@apply
    moveTo(points[0].x, points[0].y)
    if (points.size == 1) {
        lineTo(points[0].x + 0.01f, points[0].y)
        return@apply
    }
    for (i in 1 until points.size - 1) {
        val mid = (points[i] + points[i + 1]) / 2f
        quadraticTo(points[i].x, points[i].y, mid.x, mid.y)
    }
    lineTo(points.last().x, points.last().y)
}

/**
 * Draws the finger trail as one smooth filled ribbon with round ends. [factors] holds a width
 * factor per point (see [TrailWidthTracker]); [baseWidth] is the full pen width in pixels.
 */
fun DrawScope.drawSmoothTrail(
    points: List<Offset>,
    factors: List<Float>,
    baseWidth: Float,
    color: Color
) {
    if (points.isEmpty()) return
    fun factorAt(i: Int) = factors.getOrElse(i) { 1f }

    if (points.size < 3) {
        points.forEachIndexed { i, p -> drawCircle(color, baseWidth * factorAt(i) / 2f, p) }
        return
    }

    // 1) centre line: quadratic curves through the midpoints, sampled densely
    val centre = ArrayList<Offset>()
    val widths = ArrayList<Float>()
    centre.add(points.first()); widths.add(factorAt(0))
    for (i in 1 until points.size - 1) {
        val p0 = if (i == 1) points[0] else (points[i - 1] + points[i]) / 2f
        val p1 = points[i]
        val p2 = (points[i] + points[i + 1]) / 2f
        for (k in 1..4) {
            val t = k / 4f
            val u = 1f - t
            centre.add(Offset(
                u * u * p0.x + 2 * u * t * p1.x + t * t * p2.x,
                u * u * p0.y + 2 * u * t * p1.y + t * t * p2.y
            ))
            widths.add(factorAt(i))
        }
    }
    centre.add(points.last()); widths.add(factorAt(points.lastIndex))

    // 2) offset both sides by half the local width
    val left = ArrayList<Offset>(centre.size)
    val right = ArrayList<Offset>(centre.size)
    var normal = Offset(0f, -1f)
    for (j in centre.indices) {
        val a = centre[maxOf(j - 1, 0)]
        val b = centre[minOf(j + 1, centre.lastIndex)]
        val tx = b.x - a.x
        val ty = b.y - a.y
        val length = sqrt(tx * tx + ty * ty)
        if (length > 1e-3f) normal = Offset(-ty / length, tx / length)
        val radius = baseWidth * widths[j] / 2f
        left.add(centre[j] + normal * radius)
        right.add(centre[j] - normal * radius)
    }

    val ribbon = Path().apply {
        moveTo(left[0].x, left[0].y)
        for (j in 1 until left.size) lineTo(left[j].x, left[j].y)
        for (j in right.indices.reversed()) lineTo(right[j].x, right[j].y)
        close()
    }
    drawPath(ribbon, color)
    drawCircle(color, baseWidth * widths.first() / 2f, centre.first())
    drawCircle(color, baseWidth * widths.last() / 2f, centre.last())
}
