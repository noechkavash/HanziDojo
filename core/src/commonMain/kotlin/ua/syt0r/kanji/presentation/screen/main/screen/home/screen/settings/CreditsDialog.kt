package ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ua.syt0r.kanji.presentation.common.MultiplatformDialog

private val creditsText = """
Hanzi Dojo - created and maintained by noechkavash (GitHub: https://github.com/noechkavash).

It is a Chinese-learning adaptation of Kanji Dojo by syt0r (https://github.com/syt0r/Kanji-Dojo), licensed under GPL-3.0. This app is free software under the same licence; its source code is published on GitHub: https://github.com/noechkavash/HanziDojo

Stroke order and character data: Make Me a Hanzi (https://github.com/skishore/makemeahanzi) - Arphic Public License and LGPL.

Dictionary data: CC-CEDICT (https://cc-cedict.org), CC BY-SA 4.0. Meanings and parts of speech also draw on Wiktionary (https://www.wiktionary.org) via kaikki.org, CC BY-SA 4.0.

Example sentences: Tatoeba (https://tatoeba.org), contributors under CC BY 2.0 FR; pinyin added automatically.

Word and character frequency: SUBTLEX-CH, Cai & Brysbaert (2010), PLoS ONE 5(6): e10729.

HSK word lists: New HSK (3.0) vocabulary lists, grouped by level.

Pinyin, character meanings and example frames were compiled with the help of Claude (Anthropic) and should be checked by a native speaker.
""".trimIndent()

@Composable
fun SettingsCreditsButton() {
    var show by remember { mutableStateOf(false) }
    SettingsTextButton(title = "Credits", onClick = { show = true })
    if (show) {
        MultiplatformDialog(
            onDismissRequest = { show = false },
            title = { Text("Credits") },
            content = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    Text(creditsText)
                }
            },
            buttons = { TextButton(onClick = { show = false }) { Text("Close") } }
        )
    }
}
