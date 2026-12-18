package app.scanplay.data

import android.util.AtomicFile
import app.scanplay.core.Payload
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class GameEntry(
    val id: String,
    val title: String,
    val addedAt: Long,
    val payload: ByteArray,
    val favorite: Boolean = false,   // true = the player starred this card
    val origin: String = "scan",     // "scan" = scanned by the player, "defaultgames___v1" = built-in starter game
)

/** The scanned bytes are saved as games/<id>.qr. A small index keeps titles and order. */
class GameRepository(root: File) {
    private val dir = File(root, "games").apply { mkdirs() }
    private val index = AtomicFile(File(dir, "index.json"))
    private val _games = MutableStateFlow(load())
    val games: StateFlow<List<GameEntry>> = _games.asStateFlow()

    fun get(id: String) = _games.value.firstOrNull { it.id == id }

    @Synchronized
    fun add(payload: ByteArray, title: String, origin: String = "scan"): GameEntry {
        // Content hash + time, so every scan gets its own card, even for the same code.
        val now = System.currentTimeMillis()
        val entry = GameEntry("${Payload.idOf(payload)}-$now", title, now, payload, false, origin)
        File(dir, "${entry.id}.qr").writeBytes(payload)
        _games.value = listOf(entry) + _games.value
        save()
        return entry
    }

    /** Stars or un-stars one card, then saves the change. */
    @Synchronized
    fun toggleFavorite(id: String) {
        // Make a NEW object for the changed card (do not edit the old one),
        // so StateFlow and Compose notice the change and redraw the list.
        _games.value = _games.value.map {
            if (it.id != id) it
            else GameEntry(it.id, it.title, it.addedAt, it.payload, !it.favorite, it.origin)
        }
        save()
    }

    @Synchronized
    fun delete(id: String) {
        _games.value = _games.value.filter { it.id != id }
        File(dir, "$id.qr").delete()
        save()
    }

    private fun save() {
        val arr = JSONArray()
        _games.value.forEach {
            arr.put(
                JSONObject().put("id", it.id).put("title", it.title).put("t", it.addedAt)
                    .put("fav", it.favorite).put("origin", it.origin)
            )
        }
        val stream = index.startWrite()
        try {
            stream.write(arr.toString().toByteArray())
            index.finishWrite(stream)
        } catch (e: Exception) {
            index.failWrite(stream)
        }
    }

    private fun load(): List<GameEntry> = runCatching {
        val arr = JSONArray(String(index.readFully()))
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.getJSONObject(i)
            val file = File(dir, "${o.getString("id")}.qr")
            if (!file.exists()) null
            else GameEntry(
                o.getString("id"), o.getString("title"), o.getLong("t"), file.readBytes(),
                // optBoolean gives false for games saved before this update (no "fav" key).
                o.optBoolean("fav", false),
                o.optString("origin", "scan"),   // cards saved before this update count as scanned
            )
        }
    }.getOrDefault(emptyList())
}