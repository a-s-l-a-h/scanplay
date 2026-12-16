package app.scanplay.ui

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.scanplay.data.GameEntry
import app.scanplay.qr.*
import app.scanplay.scan.QrDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class Preview(val options: ArtOptions, val bitmap: Bitmap, val scans: Boolean)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShareSheet(entry: GameEntry, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var options by remember { mutableStateOf(ArtOptions()) }
    var preview by remember { mutableStateOf<Preview?>(null) }
    val matrices = remember(entry.id) { Ecc.entries.associateWith { encodeQr(entry.payload, it) } }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val photo = withContext(Dispatchers.IO) { QrDecoder.loadBitmap(ctx, uri, 1600) }
            if (photo != null) options = options.copy(background = photo)
        }
    }

    LaunchedEffect(options) {
        delay(120)   // wait while the slider is moving
        val m = matrices[options.ecc] ?: return@LaunchedEffect
        preview = withContext(Dispatchers.Default) {
            val bmp = QrArt.render(m, entry.title, options)
            val ok = runCatching {
                QrDecoder.fromBitmap(bmp).any { it.contentEquals(entry.payload) }
            }.getOrDefault(false)
            Preview(options, bmp, ok)
        }
    }

    val current = preview?.takeIf { it.options == options }

    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Share ${entry.title}", style = MaterialTheme.typography.titleLarge)

            Box(Modifier.size(260.dp), contentAlignment = Alignment.Center) {
                preview?.let {
                    Image(
                        it.bitmap.asImageBitmap(), "QR preview", Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                    )
                } ?: CircularProgressIndicator()
            }
            Text(
                when {
                    current == null -> "Checking…"
                    current.scans -> "✓ Scan test passed"
                    else -> "Could not read this one. Try less strength or remove the photo."
                },
                color = if (current?.scans == false) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Ecc.entries.forEach { e ->
                    FilterChip(
                        selected = options.ecc == e,
                        enabled = matrices[e] != null,
                        onClick = { options = options.copy(ecc = e) },
                        label = { Text("ECC ${e.name}") },
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({
                    picker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }) { Text("Background photo") }
                if (options.background != null) {
                    TextButton({ options = options.copy(background = null) }) { Text("Remove") }
                }
            }

            if (options.background != null) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BackgroundStyle.entries.forEach { s ->
                        FilterChip(
                            selected = options.style == s,
                            onClick = { options = options.copy(style = s, strength = s.defaultStrength) },
                            label = { Text(s.label) },
                        )
                    }
                }
                Slider(
                    options.strength, { options = options.copy(strength = it) },
                    valueRange = 0.1f..1f,
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Add title under the code", Modifier.weight(1f))
                Switch(options.titleCard, { options = options.copy(titleCard = it) })
            }

            Button(
                { current?.let { ShareHelper.share(ctx, it.bitmap, entry.id, entry.title) } },
                Modifier.fillMaxWidth(), enabled = current != null,
            ) { Text("Share") }
            OutlinedButton(
                {
                    current?.let {
                        val ok = ShareHelper.saveToGallery(ctx, it.bitmap, entry.id)
                        Toast.makeText(
                            ctx, if (ok) "Saved to Pictures/SCANPLAY" else "Could not save",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                },
                Modifier.fillMaxWidth(), enabled = current != null,
            ) { Text("Save to gallery") }
        }
    }
}