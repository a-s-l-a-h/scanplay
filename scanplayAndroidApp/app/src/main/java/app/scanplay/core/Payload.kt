package app.scanplay.core

import org.brotli.dec.BrotliInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest

sealed interface Parsed {
    class Game(val source: String, val title: String) : Parsed
    class Bad(val reason: String) : Parsed
}

/**
 * Format v1: 'S' 'P' 1 reserved, then Brotli-compressed UTF-8 JavaScript. No QR size limit.
 * "SP" means ScanPlay. The web Maker and Showcase must write these same two bytes.
 */
object Payload {
    // Crash protection only (stops a "zip bomb"). Not a game size rule.
    private const val MEMORY_GUARD = 8 * 1024 * 1024
    private val titleRx = Regex("""title\s*[:=]\s*(["'`])(.{1,40}?)\1""")

    fun parse(d: ByteArray): Parsed {
        // Magic header check: the first two bytes must be "SP" (ScanPlay).
        if (d.size < 5 || d[0] != 'S'.code.toByte() || d[1] != 'P'.code.toByte())
            return Parsed.Bad("This is not a SCANPLAY code")
        if (d[2].toInt() != 1) return Parsed.Bad("This game needs a newer version of the app")

        val out = ByteArrayOutputStream()
        try {
            BrotliInputStream(ByteArrayInputStream(d, 4, d.size - 4)).use { input ->
                val buf = ByteArray(4096)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > MEMORY_GUARD) return Parsed.Bad("This code unpacks to too much data")
                }
            }
        } catch (e: Exception) {
            return Parsed.Bad("The game data is damaged")
        }

        val source = String(out.toByteArray(), Charsets.UTF_8)
        val title = titleRx.find(source)?.groupValues?.get(2)
            ?.filter { !it.isISOControl() }?.trim()
        return Parsed.Game(source, if (title.isNullOrEmpty()) "Untitled game" else title)
    }

    fun idOf(payload: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(payload).take(8)
            .joinToString("") { "%02x".format(it) }
}