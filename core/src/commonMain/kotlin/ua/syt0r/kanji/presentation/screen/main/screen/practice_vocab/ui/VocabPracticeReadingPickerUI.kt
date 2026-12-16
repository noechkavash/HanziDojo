package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowOutward
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ua.syt0r.kanji.core.app_data.data.JapaneseWord
import ua.syt0r.kanji.presentation.common.theme.extraColorScheme
import ua.syt0r.kanji.presentation.common.ui.CenteredBoxWithSide
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.ExpandablePracticeAnswerButtonsRow
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.ExpandableVocabPracticeAnswersRowState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswers
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.ReadingQuizMode
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabReviewState
import kotlin.math.abs
import kotlin.math.roundToInt

private val OptionShape = RoundedCornerShape(14.dp)

@Composable
fun VocabPracticeReadingPickerUI(
    reviewState: VocabReviewState.Reading,
    answers: PracticeAnswers,
    onInfoClick: () -> Unit,
    onAnswerSelected: (Int, String) -> Unit,
    onNextClick: (PracticeAnswer) -> Unit,
    onFeedbackClick: (JapaneseWord) -> Unit
) {

    val finished by reviewState.isFinished

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
    ) {

        QuizWord(reviewState)

        val correctCount = reviewState.blanks.indices.count {
            reviewState.selections[it].value == reviewState.blanks[it].correct
        }

        if (finished) {
            Text(
                text = "$correctCount / ${reviewState.blanks.size} correct",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        if (finished || reviewState.showMeaning) {
            CenteredBoxWithSide(
                modifier = Modifier.widthIn(max = 400.dp),
                placeSideContentAtStart = false,
                centerContent = {
                    Text(
                        text = reviewState.meaning,
                        style = MaterialTheme.typography.displaySmall,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                sideContent = {
                    IconButton(enabled = finished, onClick = onInfoClick) {
                        Icon(Icons.Default.ArrowOutward, null)
                    }
                }
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        if (!finished) {
            if (reviewState.adjacentLayout) AdjacentOptions(reviewState, onAnswerSelected)
            else SequentialOptions(reviewState, onAnswerSelected)
        }

        val updatedState = rememberUpdatedState(reviewState to answers)

        ExpandablePracticeAnswerButtonsRow(
            state = remember {
                derivedStateOf {
                    val (state, updatedAnswers) = updatedState.value
                    ExpandableVocabPracticeAnswersRowState(
                        answers = updatedAnswers,
                        showButton = state.isFinished.value
                    )
                }
            },
            onClick = {
                // more correct than incorrect = correct; a tie or fewer counts as incorrect
                val incorrectCount = reviewState.blanks.size - correctCount
                val updatedAnswer = it.copy(mistakes = if (correctCount > incorrectCount) 0 else 1)
                onNextClick(updatedAnswer)
            },
            modifier = Modifier.width(IntrinsicSize.Max)
        )
    }
}

/** The word with its blanks; after the last answer the blanks are underlined green (right) or red (wrong). */
@Composable
private fun QuizWord(reviewState: VocabReviewState.Reading) {
    val finished by reviewState.isFinished
    val active by reviewState.activeBlank

    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(top = 24.dp)
    ) {
        reviewState.characters.forEachIndexed { position, item ->
            val blankIndex = reviewState.blanks.indexOfFirst { it.position == position }
            val blank = reviewState.blanks.getOrNull(blankIndex)
            val selection = blank?.let { reviewState.selections[blankIndex].value }

            val showPinyinGuess = blank != null && reviewState.mode == ReadingQuizMode.GuessPinyin
            val showCharacterGuess = blank != null && reviewState.mode == ReadingQuizMode.GuessCharacters

            // What is displayed above / in the slot
            val annotation: String = when {
                blank == null -> item.pinyin.orEmpty()
                finished -> blank.pinyin
                showPinyinGuess -> selection ?: "?"
                else -> blank.pinyin
            }
            val characterText: String = when {
                blank == null || finished -> item.character
                showCharacterGuess -> selection ?: "？"
                else -> item.character
            }

            val underline: Color? = when {
                blank == null -> null
                finished -> if (selection == blank.correct) MaterialTheme.extraColorScheme.success else MaterialTheme.colorScheme.error
                !reviewState.adjacentLayout && blankIndex == active -> MaterialTheme.colorScheme.primary
                selection != null -> MaterialTheme.colorScheme.outline
                else -> MaterialTheme.colorScheme.outlineVariant
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = annotation, style = MaterialTheme.typography.bodyLarge)
                Text(text = characterText, style = MaterialTheme.typography.displayLarge)
                Box(
                    Modifier
                        .padding(top = 2.dp)
                        .width(44.dp)
                        .height(5.dp)
                        .background(underline ?: Color.Transparent, RoundedCornerShape(3.dp))
                )
                if (finished && blank != null && selection != blank.correct) {
                    // show what was chosen instead
                    Text(
                        text = selection.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

/** One tall column of options for every blank, side by side. */
@Composable
private fun AdjacentOptions(
    reviewState: VocabReviewState.Reading,
    onAnswerSelected: (Int, String) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 8.dp)
    ) {
        reviewState.blanks.forEachIndexed { blankIndex, blank ->
            val selection by reviewState.selections[blankIndex]
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                blank.options.forEach { option ->
                    OptionTile(
                        text = option,
                        containerColor = if (selection == option) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant,
                        enabled = selection == null,
                        onClick = { onAnswerSelected(blankIndex, option) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

/**
 * Shows the options of one blank in a 3x2 grid. After an answer a grey line sweeps from right to
 * left; tiles close to the line shrink as if far away, and a tile switches to the next blank's
 * option the moment the line passes over it.
 */
@Composable
private fun SequentialOptions(
    reviewState: VocabReviewState.Reading,
    onAnswerSelected: (Int, String) -> Unit
) {
    val active by reviewState.activeBlank
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    var sweeping by remember { mutableStateOf(false) }
    var chosen by remember { mutableStateOf<String?>(null) }
    var fromIndex by remember { mutableStateOf(active) }

    val lineFraction = 1f - progress.value
    val lastBlank = reviewState.blanks.lastIndex

    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 8.dp)
    ) {
        val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
        val shownBlank = if (sweeping) fromIndex else active
        val nextBlank = (fromIndex + 1).coerceAtMost(lastBlank)

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (row in 0 until 2) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (col in 0 until 3) {
                        val tileIndex = row * 3 + col
                        val centerFraction = (col + 0.5f) / 3f
                        val passed = sweeping && lineFraction < centerFraction
                        val blankIndex = if (passed) nextBlank else shownBlank
                        val option = reviewState.blanks[blankIndex].options.getOrNull(tileIndex).orEmpty()

                        val scale = if (!sweeping) 1f else {
                            val distance = abs(centerFraction - lineFraction) / 0.22f
                            val t = distance.coerceIn(0f, 1f)
                            0.4f + 0.6f * (t * t * (3f - 2f * t))
                        }
                        // the smaller the tile, the lighter/greyer it is; at full size it has its normal colour
                        val shrunk = ((1f - scale) / 0.6f).coerceIn(0f, 1f)
                        val isChosen = !passed && sweeping && chosen == option
                        val normalColor = if (isChosen) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                        val tileColor = lerp(normalColor, Color(0xFFB9B9BF), shrunk)

                        OptionTile(
                            text = option,
                            containerColor = tileColor,
                            enabled = !sweeping,
                            onClick = {
                                chosen = option
                                onAnswerSelected(active, option)
                                if (active < lastBlank) {
                                    fromIndex = active
                                    sweeping = true
                                    scope.launch {
                                        progress.snapTo(0f)
                                        progress.animateTo(
                                            1f,
                                            tween(reviewState.sweepMillis, easing = LinearEasing)
                                        )
                                        reviewState.advanceBlank()
                                        sweeping = false
                                        chosen = null
                                        progress.snapTo(0f)
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .graphicsLayer(scaleX = scale, scaleY = scale)
                        )
                    }
                }
            }
        }

    }
}

@Composable
private fun OptionTile(
    text: String,
    containerColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(OptionShape)
            .background(containerColor)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp)
        )
    }
}
