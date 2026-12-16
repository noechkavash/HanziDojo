package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Path
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.core.srs.SrsCard
import ua.syt0r.kanji.core.srs.SrsCardKey
import ua.syt0r.kanji.core.stroke_evaluator.KanjiStrokeEvaluator
import ua.syt0r.kanji.presentation.common.ScreenVocabPracticeType
import ua.syt0r.kanji.presentation.screen.main.screen.info.InfoScreenData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.CharacterWriterConfiguration
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.DefaultCharacterWriterState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswers
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeQueueItem
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeQueueProgress
import kotlin.time.Duration

sealed interface VocabPracticeQueueState {

    data object Loading : VocabPracticeQueueState

    data class Review(
        val state: MutableVocabReviewState,
        val progress: PracticeQueueProgress,
        val answers: PracticeAnswers
    ) : VocabPracticeQueueState

    data class Summary(
        val duration: Duration,
        val items: List<VocabSummaryItem>
    ) : VocabPracticeQueueState

}

data class VocabPracticeQueueItem(
    val descriptor: VocabPracticeQueueItemDescriptor,
    override val srsCardKey: SrsCardKey,
    override val srsCard: SrsCard,
    override val deckId: Long,
    override val repeats: Int,
    override val totalMistakes: Int,
    override val data: Deferred<VocabPracticeItemData>,
) : PracticeQueueItem<VocabPracticeQueueItem> {

    override fun copyForRepeat(answer: PracticeAnswer): VocabPracticeQueueItem {
        return copy(
            srsCard = answer.srsAnswer.card,
            repeats = repeats + 1,
            totalMistakes = totalMistakes + answer.mistakes
        )
    }

}

sealed interface VocabPracticeQueueItemDescriptor {

    val cardId: Long
    val practiceType: ScreenVocabPracticeType
    val deckId: Long

    data class Flashcard(
        override val cardId: Long,
        override val deckId: Long,
        val translationInFont: Boolean
    ) : VocabPracticeQueueItemDescriptor {
        override val practiceType: ScreenVocabPracticeType = ScreenVocabPracticeType.Flashcard
    }

    data class ReadingPicker(
        override val cardId: Long,
        override val deckId: Long,
        val showMeaning: Boolean,
        /** null = random between guessing pinyin and guessing characters */
        val forcedMode: ReadingQuizMode? = null,
        /** part of the combined "Writing / Choosing" practice: reviews count towards its schedule */
        val combined: Boolean = false
    ) : VocabPracticeQueueItemDescriptor {
        override val practiceType: ScreenVocabPracticeType
            get() = if (combined) ScreenVocabPracticeType.Writing else ScreenVocabPracticeType.ReadingPicker
    }

    data class Writing(
        override val cardId: Long,
        override val deckId: Long,
        val showKanaReading: Boolean
    ) : VocabPracticeQueueItemDescriptor {
        override val practiceType: ScreenVocabPracticeType = ScreenVocabPracticeType.Writing
    }

}

data class CharacterWriterData(
    val strokeEvaluator: KanjiStrokeEvaluator,
    val character: String,
    val strokes: List<Path>,
    val configuration: CharacterWriterConfiguration
)

sealed interface VocabPracticeItemData {

    fun toReviewState(coroutineScope: CoroutineScope): MutableVocabReviewState

    data class Flashcard(
        val reading: FuriganaString,
        val hiddenReading: FuriganaString,
        val meaning: String,
        val exampleSentence: VocabExampleSentence?,
        val showMeaningInFront: Boolean,
        val vocabReference: InfoScreenData.Vocab
    ) : VocabPracticeItemData {

        override fun toReviewState(
            coroutineScope: CoroutineScope
        ) = MutableVocabReviewState.Flashcard(
            reading,
            hiddenReading,
            meaning,
            exampleSentence,
            showMeaningInFront,
            vocabReference
        )

    }

    data class Reading(
        val mode: ReadingQuizMode,
        val characters: List<ReadingQuizCharacter>,
        val blanks: List<ReadingQuizBlank>,
        val revealedReading: FuriganaString,
        val meaning: String,
        val showMeaning: Boolean,
        val adjacentLayout: Boolean,
        val sweepMillis: Int,
        val vocabReference: InfoScreenData.Vocab,
    ) : VocabPracticeItemData {
        override fun toReviewState(
            coroutineScope: CoroutineScope
        ) = MutableVocabReviewState.Reading(
            mode = mode,
            characters = characters,
            blanks = blanks,
            revealedReading = revealedReading,
            meaning = meaning,
            showMeaning = showMeaning,
            adjacentLayout = adjacentLayout,
            sweepMillis = sweepMillis,
            vocabReference = vocabReference
        )
    }

    data class Writing(
        val meaning: String,
        val summaryReading: FuriganaString,
        val writerData: List<Pair<String, CharacterWriterData?>>,
        val vocabReference: InfoScreenData.Vocab,
        val kanaReading: String,
        val showKanaReading: Boolean
    ) : VocabPracticeItemData {

        override fun toReviewState(
            coroutineScope: CoroutineScope
        ) = MutableVocabReviewState.Writing(
            meaning = meaning,
            summaryReading = summaryReading,
            charactersData = writerData.map { (character, writerData) ->
                if (writerData == null)
                    return@map VocabCharacterWritingData.NoStrokes(character)

                VocabCharacterWritingData.WithStrokes(
                    character = character,
                    writerState = writerData.run {
                        DefaultCharacterWriterState(
                            coroutineScope = coroutineScope,
                            strokeEvaluator = strokeEvaluator,
                            character = character,
                            strokes = strokes,
                            configuration = configuration
                        )
                    }
                )
            },
            vocabReference = vocabReference,
            kanaReading = kanaReading,
            showKanaReading = showKanaReading
        )

    }

}


sealed interface MutableVocabReviewState {

    val asImmutable: VocabReviewState
    val summaryReading: FuriganaString

    class Flashcard(
        override val reading: FuriganaString,
        override val noFuriganaReading: FuriganaString,
        override val meaning: String,
        override val exampleSentence: VocabExampleSentence?,
        override val showMeaningInFront: Boolean,
        override val vocabReference: InfoScreenData.Vocab,
    ) : MutableVocabReviewState, VocabReviewState.Flashcard {

        override val showAnswer: MutableState<Boolean> = mutableStateOf(false)

        override val summaryReading: FuriganaString = reading
        override val asImmutable: VocabReviewState.Flashcard = this

    }

    class Reading(
        override val mode: ReadingQuizMode,
        override val characters: List<ReadingQuizCharacter>,
        override val blanks: List<ReadingQuizBlank>,
        val revealedReading: FuriganaString,
        override val meaning: String,
        override val showMeaning: Boolean,
        override val adjacentLayout: Boolean,
        override val sweepMillis: Int,
        override val vocabReference: InfoScreenData.Vocab,
    ) : MutableVocabReviewState, VocabReviewState.Reading {

        override val asImmutable: VocabReviewState.Reading = this

        override val summaryReading: FuriganaString = revealedReading

        private val mutableSelections = blanks.map { mutableStateOf<String?>(null) }
        override val selections: List<State<String?>> = mutableSelections
        override val activeBlank: MutableState<Int> = mutableStateOf(0)
        override val isFinished: State<Boolean> = derivedStateOf { mutableSelections.all { it.value != null } }

        fun select(blankIndex: Int, answer: String) {
            val selection = mutableSelections.getOrNull(blankIndex) ?: return
            if (selection.value == null) selection.value = answer
        }

        override fun advanceBlank() {
            if (activeBlank.value < blanks.lastIndex) activeBlank.value += 1
        }

    }

    class Writing(
        override val summaryReading: FuriganaString,
        override val charactersData: List<VocabCharacterWritingData>,
        override val meaning: String,
        override val vocabReference: InfoScreenData.Vocab,
        override val kanaReading: String,
        override val showKanaReading: Boolean
    ) : MutableVocabReviewState, VocabReviewState.Writing {
        override val asImmutable: VocabReviewState.Writing = this
        override val revealed: MutableState<Boolean> = mutableStateOf(false)
        override fun revealWord() { revealed.value = true }
        override val selected: MutableState<VocabCharacterWritingData> = mutableStateOf(
            value = charactersData.firstOrNull { it is VocabCharacterWritingData.WithStrokes }
                ?: charactersData.first()
        )
    }

}