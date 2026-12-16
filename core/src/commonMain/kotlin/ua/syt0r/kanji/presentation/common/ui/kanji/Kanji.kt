package ua.syt0r.kanji.presentation.common.ui.kanji

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import ua.syt0r.kanji.core.lerpTo
import ua.syt0r.kanji.core.svg.SvgCommandParser
import ua.syt0r.kanji.core.svg.SvgPathCreator
import ua.syt0r.kanji.presentation.common.ExcludeNavigationGesturesModifier

const val KanjiSize = 109
const val StrokeWidth = 3f

@Composable
fun defaultStrokeColor(): Color {
    return MaterialTheme.colorScheme.onSurface
}

@Composable
fun Kanji(
    strokes: List<Path>,
    modifier: Modifier = Modifier,
    strokeColor: Color = defaultStrokeColor(),
    stokeWidth: Float = StrokeWidth
) {
    Canvas(modifier) {
        strokes.forEach { drawKanjiStroke(it, strokeColor, stokeWidth) }
    }
}

@Composable
fun Kanji(
    strokes: State<List<Path>>,
    modifier: Modifier = Modifier,
    strokeColor: Color = defaultStrokeColor(),
    stokeWidth: Float = StrokeWidth
) {
    Canvas(modifier) {
        strokes.value.forEach { drawKanjiStroke(it, strokeColor, stokeWidth) }
    }
}

@Composable
fun Stroke(
    path: Path,
    modifier: Modifier = Modifier,
    color: Color = defaultStrokeColor(),
    stokeWidth: Float = StrokeWidth
) {
    Canvas(modifier) {
        clipRect { drawKanjiStroke(path, color, stokeWidth) }
    }
}

class StrokeInputState(
    val keepLastDrawnStroke: Boolean
) {

    val internalShowStroke = mutableStateOf(keepLastDrawnStroke)
    val internalPath = mutableStateOf(Path(), neverEqualPolicy())
    /** Points of the stroke being drawn (in [KanjiSize] units) and their pen width factors */
    val internalPoints = mutableStateListOf<Offset>()
    val internalFactors = mutableStateListOf<Float>()
    val internalDrawAreaSize = mutableStateOf(0)

    fun hideStroke() {
        internalShowStroke.value = false
    }

}

@Composable
fun rememberStrokeInputState(
    keepLastDrawnStroke: Boolean = false
): StrokeInputState {
    return remember { StrokeInputState(keepLastDrawnStroke) }
}

@Composable
fun StrokeInput(
    onUserPathDrawn: (Path) -> Unit,
    state: StrokeInputState = rememberStrokeInputState(),
    modifier: Modifier = Modifier,
    color: Color = defaultStrokeColor(),
    stokeWidth: Float = StrokeWidth
) {

    Canvas(
        modifier = modifier
            .then(ExcludeNavigationGesturesModifier)
            .onGloballyPositioned { state.internalDrawAreaSize.value = it.size.height }
            .pointerInput(Unit) {
                // Records from the first touch (no touch-slop delay) and keeps the extra samples
                // the system batches on fast strokes; the trail is smoothed and its width follows
                // the finger speed.
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val area = state.internalDrawAreaSize.value.toFloat().coerceAtLeast(1f)
                    val width = TrailWidthTracker()
                    val raw = mutableListOf<Offset>()

                    fun add(position: Offset, time: Long) {
                        val point = Offset(position.x / area * KanjiSize, position.y / area * KanjiSize)
                        raw.add(point)
                        state.internalPoints.add(point)
                        state.internalFactors.add(width.next(position, time))
                    }

                    state.internalPoints.clear()
                    state.internalFactors.clear()
                    state.internalShowStroke.value = true
                    add(down.position, down.uptimeMillis)

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        change.historical.forEach { add(it.position, it.uptimeMillis) }
                        add(change.position, change.uptimeMillis)
                        change.consume()
                        if (!change.pressed) break
                    }

                    val minX = raw.minOf { it.x }; val maxX = raw.maxOf { it.x }
                    val minY = raw.minOf { it.y }; val maxY = raw.maxOf { it.y }
                    val moved = maxOf(maxX - minX, maxY - minY) > 1.5f     // ignore plain taps

                    if (moved) {
                        val path = smoothPathOf(raw)
                        state.internalPath.value = path
                        onUserPathDrawn(path)
                    }
                    if (!state.keepLastDrawnStroke || !moved) {
                        state.internalShowStroke.value = false
                    }
                }
            }
    ) {
        if (state.internalShowStroke.value && state.internalPoints.isNotEmpty()) {
            val scale = size.maxDimension / KanjiSize
            clipRect {
                drawSmoothTrail(
                    points = state.internalPoints.map { it * scale },
                    factors = state.internalFactors.toList(),
                    baseWidth = stokeWidth * scale,
                    color = color
                )
            }
        }
    }

}

@Composable
fun AnimatedStroke(
    fromPath: Path,
    toPath: Path,
    progress: () -> Float,
    modifier: Modifier = Modifier,
    strokeColor: Color = defaultStrokeColor(),
    stokeWidth: Float = StrokeWidth
) {
    Canvas(modifier) {
        val path = fromPath.lerpTo(toPath, progress())
        drawKanjiStroke(path, strokeColor, stokeWidth)
    }
}

expect fun DrawScope.drawKanjiStroke(
    path: Path,
    color: Color,
    width: Float,
    drawProgress: Float? = null
)

fun parseKanjiStrokes(strokes: List<String>): List<Path> {
    return strokes.map { SvgCommandParser.parse(it) }
        .map { SvgPathCreator.convert(it) }
}
