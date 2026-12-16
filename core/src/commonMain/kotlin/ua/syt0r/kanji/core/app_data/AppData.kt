package ua.syt0r.kanji.core.app_data

import kotlinx.coroutines.Deferred
import kotlinx.serialization.Serializable
import ua.syt0r.kanji.BuildConfig
import ua.syt0r.kanji.core.app_data.data.CharacterRadical
import ua.syt0r.kanji.core.app_data.data.DetailedJapaneseWord
import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.core.app_data.data.JapaneseWord
import ua.syt0r.kanji.core.app_data.data.KanjiData
import ua.syt0r.kanji.core.app_data.data.RadicalData
import ua.syt0r.kanji.core.app_data.data.ReadingType
import ua.syt0r.kanji.core.app_data.db.AppDataDatabase

const val AppDataDatabaseVersion: Long = BuildConfig.appDataDatabaseVersion.toLong()
const val AppDataDatabaseResourceName: String = BuildConfig.appDataAssetName

interface AppDataDatabaseProvider {
    fun provideAsync(): Deferred<AppDataDatabase>
}

interface AppDataRepository {

    suspend fun getStrokes(character: String): List<String>
    suspend fun getRadicalsInCharacter(character: String): List<CharacterRadical>

    suspend fun getMeanings(kanji: String): List<String>
    suspend fun getReadings(kanji: String): Map<String, ReadingType>
    suspend fun getClassificationsForKanji(kanji: String): List<String>
    suspend fun getKanjiForClassification(classification: String): List<String>
    suspend fun getCharacterReadingsOfLength(length: Int, limit: Int): List<String>
    suspend fun getData(kanji: String): KanjiData?

    suspend fun getCharacterTemplates(): List<CharacterTemplateData>

    /** Every (character, pinyin reading) pair, most frequent characters first */
    suspend fun getAllCharacterReadings(): List<Pair<String, String>>

    suspend fun getRadicals(): List<RadicalData>
    suspend fun getCharactersWithRadicals(radicals: List<String>): List<String>
    suspend fun getAllRadicalsInCharactersWithSelectedRadicals(radicals: Set<String>): List<String>

    suspend fun getWordsWithTextCount(text: String): Int
    suspend fun getWordsWithText(
        text: String,
        offset: Int = 0,
        limit: Int = Int.MAX_VALUE
    ): List<JapaneseWord>

    suspend fun getWordExamples(letter: String): List<JapaneseWord>

    suspend fun getWord(id: Long, kanjiReading: String?, kanaReading: String): JapaneseWord?
    suspend fun findWords(
        id: Long?,
        kanjiReading: String?,
        kanaReading: String?
    ): List<JapaneseWord>

    suspend fun getKanaWordsWithTextCount(text: String): Int
    suspend fun getKanaWords(char: String, limit: Int, offset: Int): List<JapaneseWord>
    suspend fun getDetailedWord(id: Long): DetailedJapaneseWord?

    suspend fun getImportDeckWordsCount(classification: String): Int
    suspend fun getImportDeckWords(classification: String): List<ImportDeckWord>

    suspend fun getSentencesWithTextCount(text: String): Int
    suspend fun getSentencesWithText(
        text: String,
        offset: Int = 0,
        limit: Int = Int.MAX_VALUE
    ): List<Sentence>

    suspend fun getWordSenses(idList: Set<Long>): List<VocabSenseGroup>

}

/** Resampled stroke centerlines used for handwriting recognition ('x,y x,y ...;' per stroke) */
data class CharacterTemplateData(
    val character: String,
    val strokeCount: Int,
    val template: String
)

data class ImportDeckWord(
    val id: Long,
    val kanji: String?,
    val kana: String,
    val meaning: String?
)

class VocabSenseGroup(
    val wordId: Long,
    val senseList: List<Sense>
) {

    data class Sense(
        val glossary: List<String>,
        val kanjiRestrictions: List<String>,
        val kanaRestrictions: List<String>
    )

    private fun getMatchingSense(kanjiReading: String?, kanaReading: String): Sense {
        return senseList.first {
            val kanjiCheck = kanjiReading == null ||
                    it.kanjiRestrictions.isEmpty() ||
                    it.kanjiRestrictions.contains(kanjiReading)
            val kanaCheck = it.kanaRestrictions.isEmpty() ||
                    it.kanaRestrictions.contains(kanaReading)
            kanjiCheck && kanaCheck
        }
    }

    fun getMatchingMeaning(kanjiReading: String?, kanaReading: String): String {
        return getMatchingSense(kanjiReading, kanaReading).glossary.joinToString()
    }

}

data class Sentence(
    val value: String,
    val translation: String,
    val furigana: FuriganaString
)

@Serializable
sealed interface WordClassification {

    val dbValue: String

    @Serializable
    data class HSK(
        val level: Int
    ) : WordClassification {

        override val dbValue: String = "h$level"

        companion object {
            val all: List<HSK> = (1..8).map { HSK(it) }
        }
    }

    /** Sentence frames such as 是……的, practised by writing the frame characters into gaps */
    @Serializable
    data object Frames : WordClassification {
        override val dbValue: String = "f"
    }

}
