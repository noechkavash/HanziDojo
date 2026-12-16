package ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.koin.compose.koinInject
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.ImportDeckWord
import ua.syt0r.kanji.presentation.common.AppDropdownMenu
import ua.syt0r.kanji.presentation.common.AppDropdownMenuItem
import ua.syt0r.kanji.presentation.common.MultiplatformDialog

/** A circle with "!" in the top-right of the Characters screen; opens the read-only interjections list. */
@Composable
fun InterjectionsCircleButton() {
    var showInterjections by remember { mutableStateOf(false) }
    IconButton(onClick = { showInterjections = true }) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .size(24.dp)
                .border(2.dp, MaterialTheme.colorScheme.onSurface, androidx.compose.foundation.shape.CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("!", style = MaterialTheme.typography.labelLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        }
    }
    if (showInterjections) InterjectionsDialog { showInterjections = false }
}

@Composable
private fun InterjectionsDialog(onDismiss: () -> Unit) {
    val repository: AppDataRepository = koinInject()
    var words by remember { mutableStateOf<List<ImportDeckWord>?>(null) }
    LaunchedEffect(Unit) { words = repository.getImportDeckWords("i") }

    MultiplatformDialog(
        onDismissRequest = onDismiss,
        title = { Text("Interjections") },
        content = {
            Text(
                "Exclamations you will hear in conversation. Just for reference - no writing practice.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            val list = words
            when {
                list == null -> Text("Loading...")
                else -> Column {
                    list.forEach { word ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(Modifier.width(96.dp)) {
                                Text(word.kanji ?: word.kana, style = MaterialTheme.typography.titleLarge)
                                Text(word.kana, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(word.meaning ?: "", Modifier.weight(1f))
                        }
                    }
                }
            }
        },
        buttons = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
