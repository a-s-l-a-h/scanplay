package app.scanplay.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp

/* ============================================================
   EDIT HERE: all the words and links of the popup.
   ============================================================ */

private const val ABOUT_TITLE = "What is SCANPLAY?"

private const val ABOUT_TEXT = "SCANPLAY squeezes a game into a code you can scan and play."

/** A link shown under the text: the words on screen, then the web address. */
private class AboutLink(val label: String, val url: String)

// The list is empty for now, so no links are shown.
// To add links later, remove the // and put your real addresses.
private val ABOUT_LINKS = listOf<AboutLink>(
    // AboutLink("QR code showcase", "https://example.com/showcase"),
    // AboutLink("SCANPLAY website", "https://example.com"),
)

/* ============================================================
   Popup layout. No need to edit below for text or link changes.
   ============================================================ */

/** [onClose] is called by OK, by the close icon, by Back and by tapping outside. */
@Composable
fun AboutDialog(onClose: () -> Unit) {
    // Opens links in the phone's browser, so the app itself needs no internet permission.
    val uriHandler = LocalUriHandler.current

    AlertDialog(
        onDismissRequest = onClose,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(ABOUT_TITLE, Modifier.weight(1f))
                IconButton(onClose) { Icon(Icons.Rounded.Close, "Close") }
            }
        },
        text = {
            // Scrollable, so longer text in the future still fits on small screens.
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(ABOUT_TEXT)
                ABOUT_LINKS.forEach { link ->
                    TextButton(
                        // runCatching: do not crash if the phone has no app to open the link.
                        onClick = { runCatching { uriHandler.openUri(link.url) } },
                        contentPadding = PaddingValues(0.dp),
                    ) { Text(link.label) }
                }
            }
        },
        confirmButton = { TextButton(onClose) { Text("OK") } },
    )
}