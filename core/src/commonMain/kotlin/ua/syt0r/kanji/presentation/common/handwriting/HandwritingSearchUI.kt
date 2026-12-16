package ua.syt0r.kanji.presentation.common.handwriting

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.presentation.common.ui.kanji.TrailWidthTracker
import ua.syt0r.kanji.presentation.common.ui.kanji.drawSmoothTrail

/** Side of the pen button and of every result square. */
private val SquircleSize = 48.dp
private val SquircleShape = RoundedCornerShape(percent = 32)

/** Shared state of the pen / drawing pad that sits next to a search box. */
@Stable
class HandwritingState {
    var active by mutableStateOf(false)
    val strokes = mutableStateListOf<List<Offset>>()
    /** Pen width factor of every point of every stroke (thinner when drawn fast) */
    val strokeFactors = mutableStateListOf<List<Float>>()
    var results by mutableStateOf<List<String>>(emptyList())

    fun clearDrawing() {
        strokes.clear()
        strokeFactors.clear()
        results = emptyList()
    }
}

@Composable
fun rememberHandwritingState(): HandwritingState = remember { HandwritingState() }

/** Pen icon in a squircle; toggles the drawing pad. Place it to the left of the search box. */
@Composable
fun HandwritingPenButton(state: HandwritingState, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(SquircleSize)
            .clip(SquircleShape)
            .background(
                if (state.active) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .clickable {
                state.active = !state.active
                if (!state.active) state.clearDrawing()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Default.Edit, contentDescription = "Draw to search")
    }
}

/**
 * Replaces the text box while the pad is open: a row of squircles (same size as the pen button),
 * best match on the left, weaker matches to the right.
 */
@Composable
fun HandwritingResultsRow(
    state: HandwritingState,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.height(SquircleSize), contentAlignment = Alignment.CenterStart) {
        if (state.results.isEmpty()) {
            Text(
                text = "Draw below",
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.padding(start = 8.dp)
            )
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                items(state.results) { character ->
                    Box(
                        modifier = Modifier
                            .size(SquircleSize)
                            .clip(SquircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable {
                                onPick(character)
                                state.clearDrawing()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = character, fontSize = 26.sp)
                    }
                }
            }
        }
    }
}

private var cachedTemplates: List<HandwritingTemplate>? = null

/** Drawing area with undo / clear. Runs the recogniser after every stroke. */
@Composable
fun HandwritingPad(state: HandwritingState, modifier: Modifier = Modifier) {
    val repository: AppDataRepository = koinInject()
    var templates by remember { mutableStateOf(cachedTemplates) }

    LaunchedEffect(state.active) {
        if (state.active && templates == null) {
            val loaded = withContext(Dispatchers.Default) {
                HandwritingRecognizer.buildTemplates(repository.getCharacterTemplates())
            }
            cachedTemplates = loaded
            templates = loaded
        }
    }

    LaunchedEffect(state.strokes.size, templates) {
        val loaded = templates
        if (loaded == null || state.strokes.isEmpty()) {
            state.results = emptyList()
            return@LaunchedEffect
        }
        val snapshot = state.strokes.toList()
        state.results = withContext(Dispatchers.Default) {
            HandwritingRecognizer.recognize(snapshot, loaded)
        }
    }

    AnimatedVisibility(
        visible = state.active,
        enter = expandVertically(),
        exit = shrinkVertically(),
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val lineColor = MaterialTheme.colorScheme.onSurface
            val guideColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
            val current = remember { mutableStateListOf<Offset>() }
            val currentFactors = remember { mutableStateListOf<Float>() }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        // Records from the very first touch (no touch-slop delay) and includes the
                        // intermediate samples the system batches between frames on fast strokes.
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                down.consume()
                                val width = TrailWidthTracker()
                                val points = mutableListOf(down.position)
                                val factors = mutableListOf(width.next(down.position, down.uptimeMillis))
                                current.clear(); currentFactors.clear()
                                current.add(down.position); currentFactors.add(factors[0])
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    change.historical.forEach {
                                        val f = width.next(it.position, it.uptimeMillis)
                                        points.add(it.position); factors.add(f)
                                        current.add(it.position); currentFactors.add(f)
                                    }
                                    val f = width.next(change.position, change.uptimeMillis)
                                    points.add(change.position); factors.add(f)
                                    current.add(change.position); currentFactors.add(f)
                                    change.consume()
                                    if (!change.pressed) break
                                }
                                if (points.size < 2) {
                                    points.add(points[0] + Offset(1f, 1f)); factors.add(factors[0])
                                }
                                state.strokes.add(points.toList())
                                state.strokeFactors.add(factors.toList())
                                current.clear(); currentFactors.clear()
                            }
                        }
                ) {
                    drawLine(guideColor, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), 2f)
                    drawLine(guideColor, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 2f)

                    val penWidth = 9.dp.toPx()
                    state.strokes.forEachIndexed { i, points ->
                        drawSmoothTrail(points, state.strokeFactors.getOrElse(i) { emptyList() }, penWidth, lineColor)
                    }
                    if (current.isNotEmpty()) {
                        drawSmoothTrail(current.toList(), currentFactors.toList(), penWidth, lineColor)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = { if (state.strokes.isNotEmpty()) { state.strokes.removeAt(state.strokes.lastIndex); state.strokeFactors.removeAt(state.strokeFactors.lastIndex) } }) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo stroke")
                }
                IconButton(onClick = { state.clearDrawing() }) {
                    Icon(Icons.Default.Delete, contentDescription = "Clear drawing")
                }
            }
        }
    }
}
