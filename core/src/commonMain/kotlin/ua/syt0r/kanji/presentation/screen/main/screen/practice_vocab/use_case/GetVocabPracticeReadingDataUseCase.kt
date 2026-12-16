package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case

import ua.syt0r.kanji.core.VocabCardResolver
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.core.toInfoScreenData
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.ReadingQuizBlank
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.ReadingQuizCharacter
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.ReadingQuizMode
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeItemData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueItemDescriptor
import kotlin.random.Random

interface GetVocabPracticeReadingDataUseCase {
    suspend operator fun invoke(
        descriptor: VocabPracticeQueueItemDescriptor.ReadingPicker
    ): VocabPracticeItemData.Reading
}

class DefaultGetVocabPracticeReadingDataUseCase(
    private val vocabCardResolver: VocabCardResolver,
    private val appDataRepository: AppDataRepository,
    private val practicePreferences: PreferencesContract.PracticePreferences
) : GetVocabPracticeReadingDataUseCase {

    override suspend fun invoke(
        descriptor: VocabPracticeQueueItemDescriptor.ReadingPicker
    ): VocabPracticeItemData.Reading {
        val card = vocabCardResolver.resolveUserCard(descriptor.cardId)
        val index = ReadingQuizIndex.get(appDataRepository)

        val revealedReading: FuriganaString = card.furigana
            ?: FuriganaString(listOf(ua.syt0r.kanji.core.app_data.data.FuriganaStringCompound(
                card.kanjiReading ?: card.kanaReading, card.kanaReading.takeIf { card.kanjiReading != null }
            )))

        // Every single character of the word with its own pinyin
        val characters = revealedReading.compounds.flatMap { compound ->
            if (compound.text.length == 1) listOf(ReadingQuizCharacter(compound.text, compound.annotation))
            else compound.text.map { ReadingQuizCharacter(it.toString(), null) }
        }

        val sweepMillis = when (practicePreferences.vocabQuizSweepSpeed.get()) {
            0 -> 1400
            2 -> 500
            else -> 900
        }
        val adjacentSetting = practicePreferences.vocabQuizAdjacentOptions.get()

        // Adjacent characters that have a reading can be tested together (1 to 3 of them)
        val eligible = characters.indices.filter { characters[it].pinyin != null }
        val runs = splitIntoRuns(eligible)

        if (runs.isEmpty()) {
            // No per-character readings (rare): ask for the whole reading, wrong answers from similar readings
            val reading = card.kanaReading
            val options = (listOf(reading) + appDataRepository.getCharacterReadingsOfLength(reading.length, 8))
                .distinct().take(4).shuffled()
            val blank = ReadingQuizBlank(0, card.kanjiReading ?: reading, reading, options, reading)
            return VocabPracticeItemData.Reading(
                mode = ReadingQuizMode.GuessPinyin,
                characters = listOf(ReadingQuizCharacter(card.kanjiReading ?: reading, null)),
                blanks = listOf(blank),
                revealedReading = revealedReading,
                meaning = card.meaning,
                showMeaning = descriptor.showMeaning,
                adjacentLayout = true,
                sweepMillis = sweepMillis,
                vocabReference = card.toInfoScreenData()
            )
        }

        val run = runs.random()
        val maxBlanks = minOf(3, run.size)
        val blankCount = if (maxBlanks >= 2 && Random.nextInt(4) != 0) Random.nextInt(2, maxBlanks + 1) else 1
        val start = run.first() + Random.nextInt(0, run.size - blankCount + 1)
        val positions = (start until start + blankCount).toList()

        val mode = descriptor.forcedMode
            ?: if (Random.nextBoolean()) ReadingQuizMode.GuessPinyin else ReadingQuizMode.GuessCharacters
        // the "adjacent" setting decides how several blanks are shown (one blank has nothing to sequence)
        val adjacentLayout = blankCount < 2 || adjacentSetting
        val optionCount = if (adjacentLayout) 4 else 6

        val blanks = positions.map { position ->
            val character = characters[position].character
            val pinyin = characters[position].pinyin!!
            when (mode) {
                ReadingQuizMode.GuessPinyin -> {
                    // 50%: the character's other reading is offered as a wrong answer
                    val alternative = appDataRepository.getReadings(character).keys
                        .firstOrNull { it != pinyin }
                        ?.takeIf { Random.nextBoolean() }
                    ReadingQuizBlank(
                        position, character, pinyin,
                        ReadingQuizGenerator.pinyinOptions(pinyin, alternative, optionCount, index),
                        correct = pinyin
                    )
                }

                ReadingQuizMode.GuessCharacters -> {
                    // characters that share a radical with the right one make good look-alike answers
                    val radicalMates = appDataRepository.getRadicalsInCharacter(character)
                        .map { it.radical }.distinct()
                        .flatMap { appDataRepository.getCharactersWithRadicals(listOf(it)) }
                        .distinct()
                    ReadingQuizBlank(
                        position, character, pinyin,
                        ReadingQuizGenerator.characterOptions(character, pinyin, radicalMates, optionCount, index),
                        correct = character
                    )
                }
            }
        }

        return VocabPracticeItemData.Reading(
            mode = mode,
            characters = characters,
            blanks = blanks,
            revealedReading = revealedReading,
            meaning = card.meaning,
            showMeaning = descriptor.showMeaning || mode == ReadingQuizMode.GuessCharacters,
            adjacentLayout = adjacentLayout,
            sweepMillis = sweepMillis,
            vocabReference = card.toInfoScreenData()
        )
    }

    private fun splitIntoRuns(indices: List<Int>): List<List<Int>> {
        val runs = mutableListOf<MutableList<Int>>()
        indices.forEach { i ->
            if (runs.isNotEmpty() && runs.last().last() == i - 1) runs.last().add(i) else runs.add(mutableListOf(i))
        }
        return runs
    }

}
