package ua.syt0r.kanji.presentation.screen.main.screen.home.screen.dashboard_common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import ua.syt0r.kanji.presentation.common.AppDropdownMenu
import ua.syt0r.kanji.presentation.common.ScreenVocabPracticeType

/** Which quiz types the "Writing / Choosing" practice uses; saved in the practice preferences. */
@Stable
class VocabQuizSelection(
    private val preferences: PreferencesContract.PracticePreferences,
    private val scope: CoroutineScope
) {

    var draw by mutableStateOf(true)
        private set
    var pinyin by mutableStateOf(true)
        private set
    var characters by mutableStateOf(true)
        private set

    suspend fun load() {
        draw = preferences.vocabQuizDraw.get()
        pinyin = preferences.vocabQuizPinyin.get()
        characters = preferences.vocabQuizCharacters.get()
        if (!draw && !pinyin && !characters) { draw = true; pinyin = true; characters = true }
    }

    /** At least one box always stays ticked. */
    fun toggle(kind: Kind) {
        val ticked = listOf(draw, pinyin, characters).count { it }
        val current = when (kind) { Kind.Draw -> draw; Kind.Pinyin -> pinyin; Kind.Characters -> characters }
        if (current && ticked == 1) return
        when (kind) {
            Kind.Draw -> { draw = !draw; scope.launch { preferences.vocabQuizDraw.set(draw) } }
            Kind.Pinyin -> { pinyin = !pinyin; scope.launch { preferences.vocabQuizPinyin.set(pinyin) } }
            Kind.Characters -> { characters = !characters; scope.launch { preferences.vocabQuizCharacters.set(characters) } }
        }
    }

    /** e.g. "Draw + Pinyin", or "all three" */
    val summary: String
        get() = if (draw && pinyin && characters) "all three" else listOfNotNull(
            "Draw".takeIf { draw }, "Pinyin".takeIf { pinyin }, "Characters".takeIf { characters }
        ).joinToString(" + ")

    enum class Kind { Draw, Pinyin, Characters }

}

@Composable
fun rememberVocabQuizSelection(): VocabQuizSelection {
    val preferences = koinInject<PreferencesContract.PracticePreferences>()
    val scope = rememberCoroutineScope()
    val selection = remember { VocabQuizSelection(preferences, scope) }
    LaunchedEffect(Unit) { selection.load() }
    return selection
}

/**
 * Practice type menu for vocab decks:
 * radio choice between Writing / Choosing (with its three combinable quiz types) and Flashcards.
 */
@Composable
fun VocabPracticeTypeMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    selectedType: ScreenVocabPracticeType,
    pendingTypes: Set<ScreenVocabPracticeType>,
    quiz: VocabQuizSelection,
    onSelect: (ScreenVocabPracticeType) -> Unit
) {
    val writingSelected = selectedType != ScreenVocabPracticeType.Flashcard

    AppDropdownMenu(expanded = expanded, onDismissRequest = onDismissRequest) {

        MenuRadioRow(
            label = "Writing / Choosing",
            selected = writingSelected,
            showIndicator = ScreenVocabPracticeType.Writing in pendingTypes,
            onClick = { onSelect(ScreenVocabPracticeType.Writing) }
        )

        Column(Modifier.padding(start = 40.dp, end = 12.dp)) {
            MenuCheckRow("Draw the characters", quiz.draw, writingSelected) {
                quiz.toggle(VocabQuizSelection.Kind.Draw)
            }
            MenuCheckRow("Choose the pinyin", quiz.pinyin, writingSelected) {
                quiz.toggle(VocabQuizSelection.Kind.Pinyin)
            }
            MenuCheckRow("Choose the characters", quiz.characters, writingSelected) {
                quiz.toggle(VocabQuizSelection.Kind.Characters)
            }
        }

        MenuRadioRow(
            label = "Flashcards",
            selected = !writingSelected,
            showIndicator = ScreenVocabPracticeType.Flashcard in pendingTypes,
            onClick = { onSelect(ScreenVocabPracticeType.Flashcard) }
        )

    }
}

@Composable
private fun MenuRadioRow(
    label: String,
    selected: Boolean,
    showIndicator: Boolean,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label, style = MaterialTheme.typography.bodyLarge)
        if (showIndicator) IndicatorCircle(modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun MenuCheckRow(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.4f)
            .clickable(enabled = enabled, onClick = onToggle)
    ) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled, modifier = Modifier.padding(8.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}
