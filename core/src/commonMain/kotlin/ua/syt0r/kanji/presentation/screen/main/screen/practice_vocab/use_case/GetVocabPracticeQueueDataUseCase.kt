package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case

import ua.syt0r.kanji.core.srs.SrsCardRepository
import ua.syt0r.kanji.core.user_data.preferences.PreferencesNewCardsOrder
import ua.syt0r.kanji.presentation.common.ScreenVocabPracticeType
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.VocabPracticeScreenContract.ScreenState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.ReadingQuizMode
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeCardConfigurationData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueItemDescriptor
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeScreenConfiguration

interface GetVocabPracticeQueueDataUseCase {
    suspend operator fun invoke(
        configuration: VocabPracticeScreenConfiguration,
        configuratedState: ScreenState.Configuration
    ): List<VocabPracticeQueueItemDescriptor>
}

class DefaultGetVocabPracticeQueueDataUseCase(
    private val srsCardRepository: SrsCardRepository
) : GetVocabPracticeQueueDataUseCase {

    override suspend fun invoke(
        configuration: VocabPracticeScreenConfiguration,
        configuratedState: ScreenState.Configuration
    ): List<VocabPracticeQueueItemDescriptor> {
        return configuration.cards
            .let {
                val srsCardCache = srsCardRepository.getAll()
                val defaultCardsOrder = configuration.cards.map {
                    val srsKey = configuration.practiceType.dataType.toSrsKey(it.cardId)
                    VocabPracticeCardConfigurationData(
                        cardId = it.cardId,
                        deckId = it.deckId,
                        srsCardKey = srsKey,
                        isNew = srsCardCache.contains(srsKey).not()
                    )
                }

                val newCards = defaultCardsOrder.filter { it.isNew }
                val nonNewCards = defaultCardsOrder.filterNot { it.isNew }

                val selectorState = configuratedState.cardsSelectorState
                val shuffle = selectorState.shuffle.value
                val newCardsOrder = selectorState.newCardsOrder.value

                fun <T> List<T>.withShuffleApplied(): List<T> =
                    if (shuffle) shuffled() else this

                when (newCardsOrder) {
                    PreferencesNewCardsOrder.First -> newCards.withShuffleApplied()
                        .plus(nonNewCards.withShuffleApplied())

                    PreferencesNewCardsOrder.Last -> nonNewCards.withShuffleApplied()
                        .plus(newCards.withShuffleApplied())

                    PreferencesNewCardsOrder.Mixed -> defaultCardsOrder.withShuffleApplied()
                }
            }
            .take(configuratedState.cardsSelectorState.selectedCountIntState.value)
            .asSequence()
            .map { (wordId, deckId) ->
                val practiceType = configuratedState.practiceType
                val quiz = configuratedState.wordQuiz
                // Reading and writing practice share the same three quiz types; each card gets one
                // of the enabled types at random (if none is ticked, all three are used)
                val enabled = buildList {
                    if (quiz.draw.value) add(QuizKind.Draw)
                    if (quiz.pinyin.value) add(QuizKind.Pinyin)
                    if (quiz.characters.value) add(QuizKind.Characters)
                }.ifEmpty { QuizKind.entries }

                val kind = when (practiceType) {
                    ScreenVocabPracticeType.Flashcard -> null
                    else -> enabled.random()
                }

                when {
                    practiceType == ScreenVocabPracticeType.Flashcard -> {
                        VocabPracticeQueueItemDescriptor.Flashcard(
                            cardId = wordId,
                            deckId = deckId,
                            translationInFont = configuratedState.flashcard.translationInFront.value
                        )
                    }

                    kind == QuizKind.Draw -> {
                        VocabPracticeQueueItemDescriptor.Writing(
                            cardId = wordId,
                            deckId = deckId,
                            showKanaReading = configuratedState.writing.showKanaReading.value
                        )
                    }

                    else -> {
                        VocabPracticeQueueItemDescriptor.ReadingPicker(
                            cardId = wordId,
                            deckId = deckId,
                            showMeaning = configuratedState.readingPicker.showMeaning.value,
                            combined = true,
                            forcedMode = if (kind == QuizKind.Pinyin) ReadingQuizMode.GuessPinyin
                            else ReadingQuizMode.GuessCharacters
                        )
                    }
                }
            }
            .toList()
    }

}

private enum class QuizKind { Draw, Pinyin, Characters }
