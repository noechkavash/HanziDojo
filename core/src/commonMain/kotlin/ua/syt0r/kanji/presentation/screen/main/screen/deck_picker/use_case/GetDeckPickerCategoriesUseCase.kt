package ua.syt0r.kanji.presentation.screen.main.screen.deck_picker.use_case

import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.WordClassification
import ua.syt0r.kanji.presentation.screen.main.screen.deck_picker.data.DeckPickerCategory
import ua.syt0r.kanji.presentation.screen.main.screen.deck_picker.data.DeckPickerLetterCategories
import ua.syt0r.kanji.presentation.screen.main.screen.deck_picker.data.DeckPickerScreenConfiguration
import ua.syt0r.kanji.presentation.screen.main.screen.deck_picker.data.VocabDeckPickerDeck

interface GetDeckPickerCategoriesUseCase {
    suspend operator fun invoke(configuration: DeckPickerScreenConfiguration): List<DeckPickerCategory>
}

class DefaultGetDeckPickerCategoriesUseCase(
    private val appDataRepository: AppDataRepository
) : GetDeckPickerCategoriesUseCase {

    override suspend fun invoke(
        configuration: DeckPickerScreenConfiguration
    ): List<DeckPickerCategory> {
        return when (configuration) {
            DeckPickerScreenConfiguration.Letters -> getLetterCategories()
            DeckPickerScreenConfiguration.Vocab -> getVocabCategories()
        }
    }

    private fun getLetterCategories(): List<DeckPickerCategory> {
        return DeckPickerLetterCategories
    }

    private suspend fun getVocabCategories(): List<DeckPickerCategory> {
        return listOf(
            DeckPickerCategory(
                title = { deckPicker.hskTitle },
                description = { deckPicker.hskDescription(this) },
                items = WordClassification.HSK.all.map { hsk ->
                    VocabDeckPickerDeck(
                        title = { deckPicker.hskItem(hsk.level) },
                        classification = hsk,
                        wordsCount = appDataRepository.getImportDeckWordsCount(hsk.dbValue)
                    )
                }
            ),
            DeckPickerCategory(
                title = { "Sentence frames" },
                description = {
                    androidx.compose.ui.text.AnnotatedString(
                        "Grammar frames such as 是……的 or 连……都. You see sentences with gaps and write the frame characters in order."
                    )
                },
                items = listOf(
                    VocabDeckPickerDeck(
                        title = { "Common frames" },
                        classification = WordClassification.Frames,
                        wordsCount = appDataRepository.getImportDeckWordsCount(WordClassification.Frames.dbValue)
                    )
                )
            )
        )
    }

}
