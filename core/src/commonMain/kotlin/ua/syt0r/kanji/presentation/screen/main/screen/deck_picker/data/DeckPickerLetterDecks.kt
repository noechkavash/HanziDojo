package ua.syt0r.kanji.presentation.screen.main.screen.deck_picker.data

import ua.syt0r.kanji.core.japanese.CharacterClassification

private val HskPreviewCharacters = listOf("爱", "错", "按", "编", "博", "操", "凹", "嘛")

private val HskImportItems: List<LetterDeckPickerDeck> = CharacterClassification.HSK.all
    .zip(HskPreviewCharacters)
    .map { (hsk, previewChar) ->
        LetterDeckPickerDeck(
            previewText = previewChar,
            title = { deckPicker.hskItem(hsk.level) },
            classification = hsk
        )
    }

private val HskDeckPickerCategory = DeckPickerCategory(
    title = { deckPicker.hskTitle },
    description = { deckPicker.hskDescription(this) },
    items = HskImportItems
)

val DeckPickerLetterCategories = listOf(
    HskDeckPickerCategory
)
