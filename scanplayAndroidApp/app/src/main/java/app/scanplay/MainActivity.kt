package app.scanplay

import android.app.ActivityOptions
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.scanplay.core.Parsed
import app.scanplay.core.Payload
import app.scanplay.data.GameEntry
import app.scanplay.game.GameActivity
import app.scanplay.game.WebViewPool
import app.scanplay.scan.QrDecoder
import app.scanplay.scan.ScanScreen
import app.scanplay.scan.rememberCameraGate
import app.scanplay.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import app.scanplay.data.ControlStore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as App
        setContent {
            val mode by app.settings.themeMode.collectAsStateWithLifecycle()
            ScanPlayTheme(mode) { Root(app) }
        }
    }

    // Runs at app start AND every time we come back from a game.
    // The WebView is made ~0.7 s later, after the home screen is already visible,
    // so the first screen is not delayed. It does nothing if one is already ready.
    override fun onResume() {
        super.onResume()
        WebViewPool.scheduleWarmUp(applicationContext)
    }
}

@Composable
private fun Root(app: App) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val games by app.repo.games.collectAsStateWithLifecycle()
    val mode by app.settings.themeMode.collectAsStateWithLifecycle()
    var scanning by remember { mutableStateOf(false) }
    var revealing by remember { mutableStateOf<GameEntry?>(null) }
    var sharing by remember { mutableStateOf<GameEntry?>(null) }

    fun toast(t: String) = Toast.makeText(ctx, t, Toast.LENGTH_SHORT).show()

    fun accept(bytes: ByteArray): String? = when (val p = Payload.parse(bytes)) {
        is Parsed.Bad -> p.reason
        is Parsed.Game -> {
            revealing = app.repo.add(bytes, p.title)
            scanning = false
            null
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val codes = withContext(Dispatchers.Default) {
                runCatching { QrDecoder.fromUri(ctx, uri) }.getOrDefault(emptyList())
            }
            var error: String? = "No QR code found in that picture"
            for (code in codes) {
                error = accept(code)
                if (error == null) break
            }
            error?.let { toast(it) }
        }
    }
    val pickImage = {
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
    val scan = rememberCameraGate(onGranted = { scanning = true }, onPickPhoto = pickImage)

    BackHandler(scanning) { scanning = false }
    BackHandler(revealing != null) { revealing = null }

    Box(Modifier.fillMaxSize()) {
        HomeScreen(
            games = games,
            themeMode = mode,
            onScan = scan,
            onGallery = pickImage,
            onOpen = { revealing = it },
            onShare = { sharing = it },
            onToggleFavorite = { app.repo.toggleFavorite(it.id) },   // star / un-star a card and save it
            onDelete = { app.repo.delete(it.id); ControlStore.remove(ctx, it.id) },
            onCycleTheme = { app.settings.cycleTheme() },
        )
        AnimatedVisibility(
            scanning,
            enter = slideInVertically { it / 3 } + fadeIn(),
            exit = fadeOut(),
        ) {
            ScanScreen(onCode = { accept(it) }, onGallery = pickImage, onClose = { scanning = false })
        }
        revealing?.let { entry ->
            PlayReveal(entry) {
                val intent = Intent(ctx, GameActivity::class.java)
                    .putExtra(GameActivity.EXTRA_ID, entry.id)
                val fade = ActivityOptions.makeCustomAnimation(
                    ctx, android.R.anim.fade_in, android.R.anim.fade_out
                )
                ctx.startActivity(intent, fade.toBundle())
                scope.launch { delay(500); revealing = null }
            }
        }
        sharing?.let { ShareSheet(it) { sharing = null } }
    }
}