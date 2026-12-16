package ua.syt0r.kanji.presentation.screen.main.screen.home.screen.search.use_case

import androidx.compose.runtime.mutableStateOf
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.presentation.common.PaginatableJapaneseWordList
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.search.SearchScreenContract

class SearchScreenProcessInputUseCase(
    private val appDataRepository: AppDataRepository
) : SearchScreenContract.ProcessInputUseCase {

    private var readings: List<Pair<String, String>>? = null

    override suspend fun process(
        input: String
    ): SearchScreenContract.ScreenState {

        // Characters that appear in the query (typed or drawn) and exist in the dictionary
        val queryCharacters = input.mapNotNull {
            val charString = it.toString()
            val isKnown = appDataRepository.getStrokes(charString).isNotEmpty() &&
                    appDataRepository.getReadings(charString).isNotEmpty()
            if (isKnown) charString else null
        }.distinct()

        // A single pinyin syllable (with or without tone) lists every character with that sound
        val soundCharacters = PinyinQuery.parse(input)?.let { query ->
            val all = readings ?: appDataRepository.getAllCharacterReadings().also { readings = it }
            all.filter { (_, reading) -> query.matches(reading) }
                .map { it.first }
                .distinct()
        } ?: emptyList()

        val characters = (queryCharacters + soundCharacters).distinct()

        val (wordsCount, words) = input.takeIf { it.isNotEmpty() }
            ?.let {
                val wordsCount = appDataRepository.getWordsWithTextCount(input)
                val words = appDataRepository.getWordsWithText(
                    text = it,
                    limit = SearchScreenContract.InitialWordsCount
                )
                wordsCount to words
            }
            ?: (0 to emptyList())

        return SearchScreenContract.ScreenState(
            isLoading = false,
            characters = characters,
            words = mutableStateOf(PaginatableJapaneseWordList(wordsCount, words)),
            query = input
        )
    }

}

/** One pinyin syllable typed by the user: base letters plus an optional tone (marks or a trailing 1-5). */
internal class PinyinQuery private constructor(private val base: String, private val tone: Int?) {

    fun matches(reading: String): Boolean {
        val (readingBase, readingTone) = split(reading)
        return readingBase == base && (tone == null || tone == readingTone)
    }

    companion object {

        private val toneMarks: Map<Char, Pair<Char, Int>> = buildMap {
            fun add(base: Char, marked: String) = marked.forEachIndexed { i, c -> put(c, base to (i + 1)) }
            add('a', "āáǎà"); add('e', "ēéěè"); add('i', "īíǐì"); add('o', "ōóǒò"); add('u', "ūúǔù")
            add('v', "ǖǘǚǜ")
            put('ń', 'n' to 2); put('ň', 'n' to 3); put('ǹ', 'n' to 4)
            put('ḿ', 'm' to 2)
        }

        fun split(text: String): Pair<String, Int> {
            var tone = 5
            val base = buildString {
                text.lowercase().forEach { c ->
                    val marked = toneMarks[c]
                    when {
                        marked != null -> { append(marked.first); tone = marked.second }
                        c == 'ü' -> append('v')
                        c == '\'' || c == ' ' -> {}
                        else -> append(c)
                    }
                }
            }
            return base to tone
        }

        /** Returns null unless the whole input could be a single syllable (letters, optional tone). */
        fun parse(input: String): PinyinQuery? {
            val trimmed = input.trim().lowercase()
            if (trimmed.isEmpty() || trimmed.length > 8) return null
            var text = trimmed
            var digitTone: Int? = null
            if (text.last() in '1'..'5') {
                digitTone = text.last().digitToInt()
                text = text.dropLast(1)
            }
            if (text.isEmpty()) return null
            val ok = text.all { it in 'a'..'z' || it == 'ü' || toneMarks.containsKey(it) }
            if (!ok) return null
            val (base, markTone) = split(text)
            val hasMark = text.any { toneMarks.containsKey(it) }
            val tone = digitTone ?: if (hasMark) markTone else null
            return PinyinQuery(base, tone)
        }
    }
}
