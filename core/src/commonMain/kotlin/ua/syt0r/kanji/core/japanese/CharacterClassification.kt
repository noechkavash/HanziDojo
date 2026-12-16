package ua.syt0r.kanji.core.japanese

import kotlinx.serialization.Serializable


@Serializable
sealed interface CharacterClassification {

    @Serializable
    sealed interface Kana : CharacterClassification {

        val characters: List<String>

        @Serializable
        object Hiragana : Kana {
            override val characters: List<String> = allHiraganaReadings.keys
                .map { it.toString() }
        }

        @Serializable
        object Katakana : Kana {
            override val characters: List<String> = Hiragana.characters
                .map { hiraganaToKatakana(it.first()).toString() }
        }

        companion object {
            val all = listOf(Hiragana, Katakana)
        }

    }

    interface DBDefined {

        val dbValue: String

        companion object {
            fun fromDbValue(value: String): CharacterClassification {
                val prefix = value.first()
                val number = value.substring(1).toInt()
                return when (prefix) {
                    'h' -> HSK(number)
                    else -> error("unsupported classification [$value]")
                }
            }
        }

    }

    /** HSK level 1..7 (7 = HSK 7-9), 8 = extra common words/characters from subtitle frequency data */
    @Serializable
    data class HSK(
        val level: Int
    ) : CharacterClassification, DBDefined {

        override val dbValue: String = "h$level"

        companion object {

            val all: List<HSK> = (1..8).map { HSK(it) }

        }

    }

}
