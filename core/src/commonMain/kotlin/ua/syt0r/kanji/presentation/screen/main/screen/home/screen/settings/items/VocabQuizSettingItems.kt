package ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.items

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import ua.syt0r.kanji.presentation.common.resources.string.StringResolveScope
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.screen.main.MainNavigationState
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.SettingsPreferencePickerDialog
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.SettingsScreenContract
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.SettingsSwitchRow
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.DisplayableEnum

/** Vocab reading quiz: all option columns at once, or one set after another (only matters for 3 characters). */
class VocabQuizAdjacentSettingItem(
    private val practicePreferences: PreferencesContract.PracticePreferences
) : SettingsScreenContract.ConfigurableListItem {

    private lateinit var enabled: MutableState<Boolean>

    override suspend fun prepare(coroutineScope: CoroutineScope) {
        enabled = mutableStateOf(practicePreferences.vocabQuizAdjacentOptions.get())
        snapshotFlow { enabled.value }
            .drop(1)
            .onEach { practicePreferences.vocabQuizAdjacentOptions.set(it) }
            .launchIn(coroutineScope)
    }

    @Composable
    override fun content(mainNavigationState: MainNavigationState) {
        SettingsSwitchRow(
            title = "Show all answer options at once",
            message = "Applies when 2 or 3 characters are quizzed together. Off: the options appear one set after another.",
            isEnabled = enabled.value,
            onToggled = { enabled.value = !enabled.value }
        )
    }

}

enum class DisplayableSweepSpeed(
    val value: Int,
    override val titleResolver: StringResolveScope<String>
) : DisplayableEnum {
    Slow(0, { "Slow" }),
    Normal(1, { "Normal" }),
    Fast(2, { "Fast" });

    companion object {
        fun from(value: Int) = entries.firstOrNull { it.value == value } ?: Normal
    }
}

/** Speed of the grey line that swaps the answer options in the one-set-at-a-time quiz. */
class VocabQuizSweepSpeedSettingItem(
    private val practicePreferences: PreferencesContract.PracticePreferences
) : SettingsScreenContract.ConfigurableListItem {

    private lateinit var speed: MutableState<DisplayableSweepSpeed>

    override suspend fun prepare(coroutineScope: CoroutineScope) {
        speed = mutableStateOf(DisplayableSweepSpeed.from(practicePreferences.vocabQuizSweepSpeed.get()))
        snapshotFlow { speed.value }
            .drop(1)
            .onEach { practicePreferences.vocabQuizSweepSpeed.set(it.value) }
            .launchIn(coroutineScope)
    }

    @Composable
    override fun content(mainNavigationState: MainNavigationState) {
        var showPicker by rememberSaveable { mutableStateOf(false) }

        ListItem(
            modifier = Modifier.clip(MaterialTheme.shapes.medium)
                .fillMaxWidth()
                .clickable { showPicker = true },
            headlineContent = { Text("Answer sweep animation speed") },
            supportingContent = { Text(resolveString(speed.value.titleResolver)) }
        )

        if (showPicker) {
            SettingsPreferencePickerDialog(
                onDismissRequest = { showPicker = false },
                title = "Answer sweep animation speed",
                options = DisplayableSweepSpeed.entries,
                defaultSelected = speed.value,
                onSelected = { speed.value = it }
            )
        }
    }

}
