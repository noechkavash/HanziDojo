package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case

import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.search.use_case.PinyinQuery

/**
 * Index of every character reading in the dictionary, used to build the wrong answers of the
 * reading quiz: homophones for "guess the character", similar-sounding syllables for
 * "guess the pinyin".
 */
class ReadingQuizIndex(readings: List<Pair<String, String>>) {

    /** toned syllable ("háng") -> characters, most frequent first */
    val charsByReading: Map<String, List<String>> =
        readings.groupBy({ it.second }, { it.first }).mapValues { it.value.distinct() }

    /** toneless base ("hang") -> characters */
    val charsByBase: Map<String, List<String>> =
        readings.groupBy({ PinyinQuery.split(it.second).first }, { it.first }).mapValues { it.value.distinct() }

    /** toneless base -> toned syllables that really exist */
    val readingsByBase: Map<String, List<String>> =
        readings.map { it.second }.distinct().groupBy { PinyinQuery.split(it).first }

    val allSyllables: List<String> = readings.map { it.second }.distinct()

    /** The most common characters, used to fill up answer lists */
    val commonCharacters: List<String> = readings.map { it.first }.distinct().take(1500)

    /** Frequency rank of every character (0 = most common) */
    val rank: Map<String, Int> = readings.map { it.first }.distinct().withIndex().associate { it.value to it.index }

    companion object {

        private var cached: ReadingQuizIndex? = null

        suspend fun get(repository: AppDataRepository): ReadingQuizIndex {
            cached?.let { return it }
            return ReadingQuizIndex(repository.getAllCharacterReadings()).also { cached = it }
        }

    }

}

object ReadingQuizGenerator {

    // Pairs of sounds that learners (and the language over time) mix up
    private val initialSwaps = listOf(
        "zh" to "z", "ch" to "c", "sh" to "s", "zh" to "ch", "z" to "c", "s" to "sh",
        "zh" to "sh", "x" to "sh", "x" to "s", "j" to "zh", "q" to "ch", "j" to "z",
        "q" to "c", "j" to "q", "n" to "l", "l" to "r", "f" to "h", "b" to "p",
        "d" to "t", "g" to "k"
    )

    private val finalSwaps = listOf(
        "an" to "ang", "en" to "eng", "in" to "ing", "ian" to "iang", "uan" to "uang",
        "ai" to "ei", "ou" to "uo", "ie" to "ue", "un" to "ong", "ong" to "eng"
    )

    private fun splitInitial(base: String): Pair<String, String> {
        val initial = listOf("zh", "ch", "sh").firstOrNull { base.startsWith(it) }
            ?: base.take(1).takeIf { it in "bpmfdtnlgkhjqxrzcsyw" }
            ?: ""
        return initial to base.removePrefix(initial)
    }

    /** Wrong pinyin answers that sound close to [correct] (all of them are real syllables). */
    fun pinyinOptions(
        correct: String,
        alternativeReading: String?,
        count: Int,
        index: ReadingQuizIndex
    ): List<String> {
        val (base, tone) = PinyinQuery.split(correct)
        val (initial, final) = splitInitial(base)
        val result = linkedSetOf(correct)

        // 1. the character's other reading (the "which reading fits this word" trap)
        alternativeReading?.takeIf { it != correct }?.let { result.add(it) }

        // 2. sound-alike syllables
        val similarBases = buildList {
            initialSwaps.forEach { (a, b) ->
                if (initial == a) add(b + final)
                if (initial == b) add(a + final)
            }
            finalSwaps.forEach { (a, b) ->
                if (final == a) add(initial + b)
                if (final == b) add(initial + a)
            }
        }.distinct().filter { it in index.readingsByBase }.shuffled()

        similarBases.forEach { similar ->
            val toned = index.readingsByBase.getValue(similar)
            result.add(toned.firstOrNull { PinyinQuery.split(it).second == tone } ?: toned.random())
        }

        // 3. the same syllable with other tones
        index.readingsByBase[base].orEmpty().filter { it != correct }.shuffled().take(2).forEach { result.add(it) }

        // 4. anything else
        var guard = 0
        while (result.size < count && guard++ < 200) result.add(index.allSyllables.random())

        return result.take(count).shuffled()
    }

    /**
     * Wrong character answers: homophones (same pinyin) and characters that share a radical with the
     * right one, then same sound in another tone, then common characters.
     */
    fun characterOptions(
        correct: String,
        pinyin: String,
        radicalMates: List<String>,
        count: Int,
        index: ReadingQuizIndex
    ): List<String> {
        val result = linkedSetOf(correct)
        val base = PinyinQuery.split(pinyin).first
        val wanted = count - 1
        val homophoneTarget = (wanted + 1) / 2

        val homophones = index.charsByReading[pinyin].orEmpty().filter { it != correct }.take(12).shuffled()
        homophones.take(homophoneTarget).forEach { result.add(it) }

        val mates = radicalMates.filter { it != correct }
            .sortedBy { index.rank[it] ?: Int.MAX_VALUE }.take(14).shuffled()
        mates.forEach { if (result.size < count) result.add(it) }

        // not enough radical mates: more homophones, then the same sound with another tone
        homophones.forEach { if (result.size < count) result.add(it) }
        index.charsByBase[base].orEmpty().filter { it != correct }.take(12).shuffled()
            .forEach { if (result.size < count) result.add(it) }

        var guard = 0
        while (result.size < count && guard++ < 200) result.add(index.commonCharacters.random())

        return result.take(count).shuffled()
    }

}
