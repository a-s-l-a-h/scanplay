package app.scanplay.data

import android.content.Context

/** Saves the player's control settings separately for every card. */
object ControlStore {
    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences("controls", Context.MODE_PRIVATE)

    fun get(ctx: Context, id: String): String = prefs(ctx).getString(id, "") ?: ""

    fun put(ctx: Context, id: String, json: String) {
        // Real settings are small and never contain "{{" (used by the page placeholders).
        if (json.length > 4000 || "{{" in json) return
        prefs(ctx).edit().putString(id, json).apply()
    }

    fun remove(ctx: Context, id: String) = prefs(ctx).edit().remove(id).apply()
}