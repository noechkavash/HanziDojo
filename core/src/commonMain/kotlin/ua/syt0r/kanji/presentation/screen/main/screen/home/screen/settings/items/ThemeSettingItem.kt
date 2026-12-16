package ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.items

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import ua.syt0r.kanji.core.theme_manager.ThemeManager
import ua.syt0r.kanji.core.user_data.preferences.PreferencesTheme
import ua.syt0r.kanji.presentation.common.resources.string.StringResolveScope
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.screen.main.MainNavigationState
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.SettingsPreferencePickerDialog
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.SettingsScreenContract
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.DisplayableEnum

enum class DisplayableTheme(
    val prefType: PreferencesTheme,
    override val titleResolver: StringResolveScope<String>
) : DisplayableEnum {

    System(PreferencesTheme.System, { settings.themeSystem }),
    Light(PreferencesTheme.Light, { settings.themeLight }),
    Dark(PreferencesTheme.Dark, { settings.themeDark }),
    Amoled(PreferencesTheme.Amoled, { settings.themeAmoled });

    companion object {
        /** The styles the "Normal" circle chooses between. */
        val normalStyles = listOf(System, Light, Dark, Amoled)

        fun from(prefType: PreferencesTheme): DisplayableTheme =
            normalStyles.firstOrNull { it.prefType == prefType } ?: System
    }

}

class ThemeSettingItem(
    private val themeManager: ThemeManager
) : SettingsScreenContract.ListItem {

    @Composable
    override fun content(mainNavigationState: MainNavigationState) {

        val coroutineScope = rememberCoroutineScope()
        var showPicker by rememberSaveable { mutableStateOf(false) }

        val current = themeManager.currentTheme.value
        val isNormal = current != PreferencesTheme.EInk && current != PreferencesTheme.EInkInverted
        val currentNormal = DisplayableTheme.from(current)

        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {

            Text(
                text = resolveString { settings.themeTitle },
                style = MaterialTheme.typography.bodyLarge
            )

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                ThemeCircle(
                    label = resolveString { settings.themeNormal },
                    fill = Brush.linearGradient(
                        0f to Color(0xFFFCFCFC), 0.5f to Color(0xFFFCFCFC),
                        0.5f to Color(0xFF201A1A), 1f to Color(0xFF201A1A)
                    ),
                    ring = Color(0xFF857372),
                    selected = isNormal,
                    onClick = {
                        if (!isNormal) {
                            coroutineScope.launch { themeManager.changeTheme(PreferencesTheme.System) }
                        }
                    }
                )
                ThemeCircle(
                    label = resolveString { settings.themeEInk },
                    fill = Brush.linearGradient(listOf(Color.White, Color.White)),
                    ring = Color.Black,
                    selected = current == PreferencesTheme.EInk,
                    onClick = {
                        coroutineScope.launch { themeManager.changeTheme(PreferencesTheme.EInk) }
                    }
                )
                ThemeCircle(
                    label = resolveString { settings.themeEInkInverted },
                    fill = Brush.linearGradient(listOf(Color.Black, Color.Black)),
                    ring = Color.White,
                    selected = current == PreferencesTheme.EInkInverted,
                    onClick = {
                        coroutineScope.launch { themeManager.changeTheme(PreferencesTheme.EInkInverted) }
                    }
                )
            }
        }

        if (isNormal) {
            ListItem(
                headlineContent = { Text(resolveString { settings.themeNormalStyle }) },
                supportingContent = { Text(resolveString(currentNormal.titleResolver)) },
                modifier = Modifier.clip(MaterialTheme.shapes.medium)
                    .fillMaxWidth()
                    .clickable { showPicker = true },
            )
        }

        if (showPicker) {
            SettingsPreferencePickerDialog(
                onDismissRequest = { showPicker = false },
                title = resolveString { settings.themeNormalStyle },
                options = DisplayableTheme.normalStyles,
                defaultSelected = currentNormal,
                onSelected = { coroutineScope.launch { themeManager.changeTheme(it.prefType) } }
            )
        }

    }

}

@Composable
private fun ThemeCircle(
    label: String,
    fill: Brush,
    ring: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(fill)
                .border(
                    border = if (selected) BorderStroke(4.dp, accent) else BorderStroke(2.dp, ring),
                    shape = CircleShape
                )
        )
        Text(
            text = label,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}
