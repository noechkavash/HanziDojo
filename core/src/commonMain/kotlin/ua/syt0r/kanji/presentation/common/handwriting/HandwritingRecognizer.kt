package ua.syt0r.kanji.presentation.common.handwriting

import androidx.compose.ui.geometry.Offset
import ua.syt0r.kanji.core.app_data.CharacterTemplateData
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Small offline handwriting recogniser. Drawn strokes are normalised to a unit box, resampled to
 * [PointsPerStroke] points and compared with the stored stroke centrelines of every character.
 * Stroke matching is greedy and only mildly sensitive to stroke order, so slightly wrong order
 * or a missing/extra stroke still finds the character. Results are ordered best first; common
 * characters get a tiny bonus (templates arrive sorted by frequency).
 */
class HandwritingTemplate(val character: String, val strokes: List<FloatArray>, val rank: Int)

object HandwritingRecognizer {

    private const val PointsPerStroke = 8
    private const val MissingStrokePenalty = 0.45f
    private const val OrderPenalty = 0.015f
    private const val FrequencyPenalty = 0.00003f

    fun buildTemplates(data: List<CharacterTemplateData>): List<HandwritingTemplate> {
        return data.mapIndexed { index, item ->
            val strokes = item.template.split(';').map { stroke ->
                val values = FloatArray(PointsPerStroke * 2)
                stroke.trim().split(' ').forEachIndexed { i, pair ->
                    val (x, y) = pair.split(',')
                    values[i * 2] = x.toFloat()
                    values[i * 2 + 1] = y.toFloat()
                }
                values
            }
            HandwritingTemplate(item.character, normalize(strokes), index)
        }
    }

    fun recognize(
        input: List<List<Offset>>,
        templates: List<HandwritingTemplate>,
        limit: Int = 12
    ): List<String> {
        if (input.isEmpty() || templates.isEmpty()) return emptyList()
        val strokes = normalize(input.map { resample(it) })
        val n = strokes.size
        val allowedDifference = if (n >= 6) 3 else 2

        return templates.asSequence()
            .filter { abs(it.strokes.size - n) <= allowedDifference }
            .map { it to score(strokes, it.strokes) + it.rank * FrequencyPenalty }
            .sortedBy { it.second }
            .take(limit)
            .map { it.first.character }
            .toList()
    }

    private fun score(input: List<FloatArray>, template: List<FloatArray>): Float {
        val n = input.size
        val m = template.size
        val cost = Array(n) { i ->
            FloatArray(m) { j -> strokeDistance(input[i], template[j]) + OrderPenalty * abs(i - j) }
        }
        val usedInput = BooleanArray(n)
        val usedTemplate = BooleanArray(m)
        var total = 0f
        repeat(min(n, m)) {
            var best = Float.MAX_VALUE
            var bi = -1
            var bj = -1
            for (i in 0 until n) {
                if (usedInput[i]) continue
                for (j in 0 until m) {
                    if (usedTemplate[j]) continue
                    if (cost[i][j] < best) {
                        best = cost[i][j]; bi = i; bj = j
                    }
                }
            }
            usedInput[bi] = true
            usedTemplate[bj] = true
            total += best
        }
        total += MissingStrokePenalty * abs(n - m)
        return total / max(n, m)
    }

    private fun strokeDistance(a: FloatArray, b: FloatArray): Float {
        var sum = 0f
        for (k in 0 until PointsPerStroke) {
            sum += hypot(a[k * 2] - b[k * 2], a[k * 2 + 1] - b[k * 2 + 1])
        }
        return sum / PointsPerStroke
    }

    /** Scales all strokes together into the unit square, keeping the aspect ratio, centred. */
    private fun normalize(strokes: List<FloatArray>): List<FloatArray> {
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        strokes.forEach { s ->
            for (k in 0 until PointsPerStroke) {
                minX = min(minX, s[k * 2]); maxX = max(maxX, s[k * 2])
                minY = min(minY, s[k * 2 + 1]); maxY = max(maxY, s[k * 2 + 1])
            }
        }
        val width = maxX - minX
        val height = maxY - minY
        val size = max(max(width, height), 1e-4f)
        val offsetX = (1f - width / size) / 2f
        val offsetY = (1f - height / size) / 2f
        return strokes.map { s ->
            FloatArray(PointsPerStroke * 2).also { out ->
                for (k in 0 until PointsPerStroke) {
                    out[k * 2] = (s[k * 2] - minX) / size + offsetX
                    out[k * 2 + 1] = (s[k * 2 + 1] - minY) / size + offsetY
                }
            }
        }
    }

    private fun resample(points: List<Offset>): FloatArray {
        val out = FloatArray(PointsPerStroke * 2)
        if (points.size < 2) {
            val p = points.firstOrNull() ?: Offset.Zero
            for (k in 0 until PointsPerStroke) {
                out[k * 2] = p.x; out[k * 2 + 1] = p.y
            }
            return out
        }
        val segments = FloatArray(points.size - 1) {
            hypot(points[it + 1].x - points[it].x, points[it + 1].y - points[it].y)
        }
        val total = segments.sum()
        if (total < 1e-3f) {
            for (k in 0 until PointsPerStroke) {
                out[k * 2] = points[0].x; out[k * 2 + 1] = points[0].y
            }
            return out
        }
        var segment = 0
        var accumulated = 0f
        for (k in 0 until PointsPerStroke) {
            val target = total * k / (PointsPerStroke - 1)
            while (segment < segments.size - 1 && accumulated + segments[segment] < target) {
                accumulated += segments[segment]
                segment++
            }
            val f = if (segments[segment] == 0f) 0f else
                ((target - accumulated) / segments[segment]).coerceIn(0f, 1f)
            val a = points[segment]
            val b = points[segment + 1]
            out[k * 2] = a.x + (b.x - a.x) * f
            out[k * 2 + 1] = a.y + (b.y - a.y) * f
        }
        return out
    }

}
