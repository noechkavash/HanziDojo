package ua.syt0r.kanji.presentation.screen.main.screen.home.screen.general_dashboard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.painterResource
import ua.syt0r.kanji.Res
import ua.syt0r.kanji.github
import ua.syt0r.kanji.presentation.common.MultiplatformDialog
import ua.syt0r.kanji.presentation.common.theme.Dimens

object SocialLinks {
    const val Email = "noechkavash@proton.me"
    const val GitHubName = "noechkavash"
    const val GitHubUrl = "https://github.com/noechkavash/HanziDojo"
}

/** Clicking tries to open the mail app; if that is impossible shows the address with a copy button. */
@Composable
fun rememberEmailAction(): Pair<() -> Unit, @Composable () -> Unit> {
    val uriHandler = LocalUriHandler.current
    var showFallback by remember { mutableStateOf(false) }
    val action: () -> Unit = {
        val opened = runCatching { uriHandler.openUri("mailto:${SocialLinks.Email}") }.isSuccess
        if (!opened) showFallback = true
    }
    val dialog: @Composable () -> Unit = {
        if (showFallback) {
            ContactDialog(
                title = "Email",
                text = SocialLinks.Email,
                icon = { Icon(Icons.Default.Email, null) },
                onDismissRequest = { showFallback = false }
            )
        }
    }
    return action to dialog
}

@Composable
fun GitHubDialog(onDismissRequest: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    ContactDialog(
        title = "GitHub",
        text = SocialLinks.GitHubName,
        copyText = SocialLinks.GitHubUrl,
        icon = { Icon(painterResource(Res.drawable.github), null) },
        onDismissRequest = onDismissRequest,
        extraButton = {
            TextButton(onClick = {
                runCatching { uriHandler.openUri(SocialLinks.GitHubUrl) }
                onDismissRequest()
            }) { Text("Open") }
        }
    )
}

@Composable
fun GitHubLogo() = Icon(painterResource(Res.drawable.github), null)

@Composable
fun EmailLogo(): ImageVector = Icons.Default.Email

/** Same look as the "version changes" popup. */
@Composable
private fun ContactDialog(
    title: String,
    text: String,
    icon: @Composable () -> Unit,
    onDismissRequest: () -> Unit,
    copyText: String = text,
    extraButton: @Composable () -> Unit = {}
) {
    val clipboard = LocalClipboardManager.current
    MultiplatformDialog(onDismissRequest) {
        Column(
            modifier = Modifier.padding(
                start = Dimens.ContentPadding,
                top = Dimens.ContentPadding,
                end = Dimens.ContentPadding,
                bottom = Dimens.ContentPadding / 2
            ),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpacingMid)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                icon()
                Text(text, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                IconButton(onClick = { clipboard.setText(AnnotatedString(copyText)) }) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                extraButton()
                TextButton(onClick = onDismissRequest) { Text("Close") }
            }
        }
    }
}
