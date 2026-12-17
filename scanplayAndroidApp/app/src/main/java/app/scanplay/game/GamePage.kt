package app.scanplay.game

import android.content.Context
import org.json.JSONObject
import java.security.SecureRandom

object GamePage {
    const val BASE = "https://appassets.androidplatform.net/assets/"

    // The game page is served from memory at this address.
    // It MUST stay under /assets/ so "lib/bundle.js" in frame.html resolves to /assets/lib/bundle.js.
    const val HOST = "appassets.androidplatform.net"
    const val PAGE_PATH = "/assets/play.html"
    const val PAGE_URL = "https://$HOST$PAGE_PATH"

    @Volatile
    private var cachedTemplate: String? = null

    /** Reads frame.html once and keeps it. App.onCreate calls this on a background thread. */
    fun template(ctx: Context): String =
        cachedTemplate ?: ctx.applicationContext.assets.open("frame.html")
            .bufferedReader().use { it.readText() }
            .also { cachedTemplate = it }

    private fun nonce() = ByteArray(16).also { SecureRandom().nextBytes(it) }
        .joinToString("") { "%02x".format(it) }

    private fun csp(n: String) =
        "default-src 'none'; script-src 'self' 'nonce-$n' 'unsafe-eval'; style-src 'unsafe-inline'; " +
                "img-src data: blob:; media-src data: blob:; connect-src 'none'; font-src 'none'; " +
                "frame-src 'none'; object-src 'none'; worker-src 'none'; base-uri 'none'; form-action 'none'"

    private fun safe(s: String) =
        Regex("</(script)", RegexOption.IGNORE_CASE)
            .replace(s) { "<\\/" + it.groupValues[1] }
            .replace("<!--", "<\\!--")

    fun build(template: String, source: String, dark: Boolean, controls: String, background: Int): String {
        val n = nonce()
        // Android colour (ARGB number) to CSS "#rrggbb". The alpha part is dropped.
        val bgCss = "#%06x".format(background and 0xFFFFFF)
        val cfg = JSONObject().put("mode", 0).put("a", false).put("b", false)
            .put("saved", JSONObject.NULL).put("dark", dark).put("controls", controls)
            .put("bg", bgCss).toString()
        // The app decides the theme, even if the game asked for another one.
        val engineTheme = if (dark) "dark" else "simple"
        val themed = source + "\n;if(typeof options==='object'&&options)options.theme='$engineTheme';"
        return template
            .replace("{{THEME}}", if (dark) "dark" else "light")
            .replace("{{CSP}}", csp(n))
            .replace("{{NONCE}}", n)
            .replace("{{CFG}}", cfg)
            .replace("{{GAME}}", safe(themed))   // last, so game text is never a placeholder
    }
}