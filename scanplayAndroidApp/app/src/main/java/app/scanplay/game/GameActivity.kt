package app.scanplay.game

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.webkit.*
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.view.doOnLayout
import androidx.webkit.WebViewAssetLoader
import app.scanplay.App
import app.scanplay.core.Parsed
import app.scanplay.core.Payload
import app.scanplay.ui.ScanPlayTheme
import app.scanplay.ui.isDark
import java.io.ByteArrayInputStream
import app.scanplay.data.ControlStore

class GameActivity : ComponentActivity() {
    companion object {
        const val EXTRA_ID = "id"
        private const val TAG = "ScanPlay"   // filter logcat by this tag
    }

    private var web: WebView? = null
    private lateinit var game: Parsed.Game
    private lateinit var template: String
    private var loadedDark: Boolean? = null
    private var ready by mutableStateOf(false)
    private var waitingSince = 0L
    private val handler = Handler(Looper.getMainLooper())

    // The finished game page. The WebView asks for it on a background thread, so @Volatile.
    @Volatile
    private var pageBytes = ByteArray(0)

    // Serves the engine scripts from assets/lib. Built once, used by shouldInterceptRequest.
    private val loader by lazy {
        WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this)).build()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as App
        val entry = intent.getStringExtra(EXTRA_ID)?.let { app.repo.get(it) }
        val parsed = entry?.let { Payload.parse(it.payload) }
        if (parsed !is Parsed.Game) { fail("This code is not a valid game"); return }
        game = parsed
        // Already read in the background by App.onCreate, so this is normally instant.
        template = GamePage.template(this)

        setContent {
            val mode by app.settings.themeMode.collectAsStateWithLifecycle()
            val dark = mode.isDark()
            ScanPlayTheme(mode) {
                val bg = MaterialTheme.colorScheme.background
                val configuration = LocalConfiguration.current
                val landscape = configuration.screenWidthDp > configuration.screenHeightDp
                val fade by animateFloatAsState(if (ready) 1f else 0f, tween(280), label = "fade")

                Column(Modifier.fillMaxSize().background(bg).safeDrawingPadding()) {
                    if (!landscape) Row(
                        Modifier.fillMaxWidth().height(56.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton({ finish() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                        Text(
                            game.title, Modifier.weight(1f), maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        IconButton({ load(dark) }) { Icon(Icons.Outlined.Refresh, "Restart") }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        AndroidView(
                            // CHANGED: take the ready-made WebView from the pool, then add our clients.
                            factory = {
                                WebViewPool.take(this@GameActivity).also { view ->
                                    attachClients(view)
                                    web = view
                                    view.onResume()   // activity onResume() ran before web existed, so resume here
                                }
                            },
                            update = { view ->
                                view.setBackgroundColor(bg.toArgb())
                                // A theme change restarts the game in the new colours.
                                if (loadedDark != dark) {
                                    loadedDark = dark                 // claim now so recomposition can't schedule twice
                                    view.doOnLayout { load(dark) }    // load only once the WebView has its real size
                                }
                            },
                            modifier = Modifier.fillMaxSize().alpha(fade),
                        )
                        if (landscape) Row(Modifier.align(Alignment.TopEnd).padding(4.dp)) {
                            FilledTonalIconButton({ finish() }, Modifier.size(34.dp)) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", Modifier.size(18.dp))
                            }
                            FilledTonalIconButton({ load(dark) }, Modifier.size(34.dp)) {
                                Icon(Icons.Outlined.Refresh, "Restart", Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Builds the page in memory, then asks the WebView to open PAGE_URL.
     * shouldInterceptRequest below answers that request with [pageBytes].
     * A fresh page (and fresh security nonce) is built on every load.
     */
    private fun load(dark: Boolean) {
        loadedDark = dark
        waitingSince = 0L
        val controls = ControlStore.get(this, intent.getStringExtra(EXTRA_ID)!!)
        pageBytes = GamePage.build(template, game.source, dark, controls).toByteArray(Charsets.UTF_8)
        web?.loadUrl(GamePage.PAGE_URL)
    }

    /** Clients are per-activity (they call fail() and set ready), so they are set after take(). */
    private fun attachClients(view: WebView) {
        val cardId = intent.getStringExtra(EXTRA_ID)!!
        view.addJavascriptInterface(object {
            @JavascriptInterface
            fun save(json: String) = ControlStore.put(applicationContext, cardId, json)
        }, "ScanPlayHost")
        view.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse {
                val u = r.url
                val p = u.path.orEmpty()
                val sameHost = r.method == "GET" && u.scheme == "https" && u.host == GamePage.HOST

                // 1) The game page itself, served from memory with status 200.
                if (sameHost && p == GamePage.PAGE_PATH) {
                    return WebResourceResponse(
                        "text/html", "utf-8", 200, "OK",
                        mapOf("Cache-Control" to "no-store"),
                        ByteArrayInputStream(pageBytes),
                    )
                }

                // 2) Only the engine scripts in assets/lib/*.js may load.
                val ok = sameHost && p.startsWith("/assets/lib/") && p.endsWith(".js") && !p.contains("..")
                return (if (ok) loader.shouldInterceptRequest(u) else null)
                    ?: WebResourceResponse(
                        "text/plain", "utf-8", 403, "Blocked", emptyMap(),
                        ByteArrayInputStream(ByteArray(0)),
                    )
            }

            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest) = true

            override fun onPageFinished(v: WebView, url: String) {
                // The pooled WebView first shows about:blank; only our game page counts.
                if (url == GamePage.PAGE_URL) ready = true
            }

            // Show the REAL reason in logcat if the page ever fails (filter by tag "ScanPlay").
            override fun onReceivedError(v: WebView, r: WebResourceRequest, e: WebResourceError) {
                if (r.isForMainFrame) Log.e(TAG, "Page error ${e.errorCode} ${e.description} for ${r.url}")
            }

            override fun onReceivedHttpError(v: WebView, r: WebResourceRequest, e: WebResourceResponse) {
                if (r.isForMainFrame) Log.e(TAG, "HTTP error ${e.statusCode} for ${r.url}")
            }

            override fun onRenderProcessGone(v: WebView, d: RenderProcessGoneDetail): Boolean {
                fail("The game stopped")
                return true
            }
        }

        view.webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(m: ConsoleMessage) = true
            override fun onPermissionRequest(r: PermissionRequest) = r.deny()
            override fun onJsAlert(v: WebView, u: String, m: String, r: JsResult): Boolean {
                r.cancel(); return true
            }
            override fun onJsConfirm(v: WebView, u: String, m: String, r: JsResult): Boolean {
                r.cancel(); return true
            }
            override fun onJsPrompt(
                v: WebView, u: String, m: String, d: String?, r: JsPromptResult
            ): Boolean { r.cancel(); return true }
        }
    }

    // A game stuck in an endless loop cannot answer this ping, so it gets closed.
    private val ping = object : Runnable {
        override fun run() {
            val view = web ?: return
            val now = SystemClock.elapsedRealtime()
            if (waitingSince > 0 && now - waitingSince > 5000) {
                view.webViewRenderProcess?.terminate()
                fail("The game froze")
                return
            }
            if (waitingSince == 0L) {
                waitingSince = now
                view.evaluateJavascript("1") { waitingSince = 0L }
            }
            handler.postDelayed(this, 1000)
        }
    }

    private fun fail(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        finish()
    }

    override fun onResume() {
        super.onResume()
        web?.onResume()
        waitingSince = 0L
        handler.postDelayed(ping, 1000)
    }

    override fun onPause() {
        handler.removeCallbacks(ping)
        web?.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        handler.removeCallbacks(ping)
        // CHANGED: let the pool know first, so the WebView no longer points at this activity.
        web?.let { WebViewPool.release(it); it.destroy() }
        web = null
        super.onDestroy()
    }
}