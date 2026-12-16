package app.scanplay.game

import android.annotation.SuppressLint
import android.content.Context
import android.content.MutableContextWrapper
import android.os.Handler
import android.os.Looper
import android.view.View
import android.webkit.WebView
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature

/**
 * Keeps ONE ready-made WebView so the game opens fast.
 * Creating a WebView starts Chromium, which is slow, so we do it early
 * (after the home screen is visible) and hand it to GameActivity later.
 * Everything here runs on the main thread only (WebView requires it).
 */
object WebViewPool {
    /** true = scores and control layout are saved, but all games share one storage. */
    const val ALLOW_WEB_STORAGE = false

    private val handler = Handler(Looper.getMainLooper())
    private var warm: WebView? = null   // the ready WebView, if any
    private var inUse = 0               // how many game screens hold a WebView now

    /** Call from MainActivity.onResume. Creates the WebView after a short delay. */
    fun scheduleWarmUp(appCtx: Context, delayMs: Long = 700L) {
        if (warm != null) return
        handler.postDelayed({ warmUp(appCtx) }, delayMs)
    }

    private fun warmUp(appCtx: Context) {
        // Do not build a spare while a game is open: it would waste a renderer process.
        if (warm != null || inUse > 0) return
        warm = runCatching {
            // Loading about:blank starts the renderer process now, not at game start.
            create(appCtx).also { it.loadUrl("about:blank") }
        }.getOrNull()
    }

    /** Gives the ready WebView (or a new one) to the game screen. */
    fun take(activity: Context): WebView {
        val view = warm ?: create(activity.applicationContext)
        warm = null
        inUse++
        // The WebView was made with the app context; now it belongs to this activity.
        (view.context as MutableContextWrapper).baseContext = activity
        return view
    }

    /** Call before destroy(). Stops the WebView from keeping the activity alive. */
    fun release(view: WebView) {
        (view.context as? MutableContextWrapper)?.let { it.baseContext = it.applicationContext }
        inUse = maxOf(0, inUse - 1)
    }

    /** All safe settings live here, so every WebView is locked down the same way. */
    @SuppressLint("SetJavaScriptEnabled")
    private fun create(appCtx: Context): WebView =
        WebView(MutableContextWrapper(appCtx)).apply {
            overScrollMode = View.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false
            isHapticFeedbackEnabled = false
            setOnLongClickListener { true }
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = ALLOW_WEB_STORAGE
                allowFileAccess = false
                allowContentAccess = false
                javaScriptCanOpenWindowsAutomatically = false
                setSupportMultipleWindows(false)
                setGeolocationEnabled(false)
                mediaPlaybackRequiresUserGesture = false
                setSupportZoom(false)
                useWideViewPort = false
                loadWithOverviewMode = false
            }
            // WebView must not recolour the page by itself.
            if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING))
                WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, false)
        }
}