package app.scanplay.data

import android.content.Context
import app.scanplay.core.Parsed
import app.scanplay.core.Payload

/* ============================================================
   DEFAULT GAME (a real scanned card, placed on first launch)

   What this does:
   - On the very first launch of a fresh install, it saves ONE real SCANPLAY
     payload into the normal game list, exactly like a scanned QR code.
   - So the card behaves like every other card: QR reveal, Share QR, favorite, delete.
   - Each default game is added once. If the player deletes the card, it does NOT come back.
   - If a new default game is pasted in an app update, it is added as a new card.
     Old cards (default and scanned) are never removed.
   - Nothing else in the app knows about this file, except one call in App.kt.

   Edit ONLY this file to:
   - change the default game  -> paste a new payload into PAYLOAD_HEX
   - turn it off              -> set ENABLED = false
   - remove it completely     -> delete this file and the one marked line in App.kt

   How to make PAYLOAD_HEX:
   1. Open the Maker (makerPage/index.html) and put the game in "1 · Your game code".
   2. In "3 · Packed payload" press "Copy payload (hex)".
   3. Paste it between the triple quotes below (spaces and new lines are fine).
   ============================================================ */
object DefaultGame {

    /** false = never add the default game. */
    private const val ENABLED = true

    /**
     * Remembers WHICH default games were already added (by payload id),
     * so a deleted card is never added again, and a new default is added once.
     */
    private const val PREFS = "default_game"
    private const val KEY_SEEDED = "seeded_ids"

    /**
     * Label put on every default card added by this build. Scanned cards use "scan".
     * A normal update only needs a new PAYLOAD_HEX, the label stays the same.
     */
    private const val ORIGIN = "defaultgames___v1"

    /**
     * Emergency cleanup. Every card with one of these labels is deleted at app start.
     * Normally EMPTY. If a bad default shipped under "defaultgames___v1":
     *   1) change ORIGIN above to "defaultgames___v2"
     *   2) put "defaultgames___v1" in this set
     *   3) paste the fixed game into PAYLOAD_HEX
     * Never put the current ORIGIN here.
     */
    // private val PURGE_ORIGINS = setOf("defaultgames___v1")   // enable only in an emergency

    /** The packed game ("SP" header + Brotli) as hex, copied from the Maker. */
    private const val PAYLOAD_HEX = """
53 50 01 00 1b 17 08 00 1c 07 b9 29 eb 1e 70 44 dc 65 59 a1 68 ea 22 64 84 24 b3 bf e6 f4 4f d7 d5 52 a3 57 2d 76 f3 0c 65 ef 03 a2 43 4b 34 53 e0 e0 01 94 53 71 9b 6a 78 e9 62 14 c7 16 41 49 f1 b8 76 58 0a 22 aa bb 7e b6 b1 92 fe 69 dd 5c 37 7b b9 03 f8 f9 35 57 af 0d f3 90 59 69 48 2d ff bf 7b bb 9b e8 bf 89 5a c2 3d c2 1a 23 7a a8 13 ad 58 48 64 42 5d 04 70 53 1f 74 1c 3b 4c 83 9a 2c a6 15 7d 29 12 b9 08 b4 be 81 ba 3f 9c f2 80 a7 a3 f7 dc 51 f6 79 7b ce 6d 93 47 cf a7 f2 91 26 71 c0 a3 f7 9a d8 01 9f 35 f1 03 00 81 7f ad 08 ff 1f e1 3d 09 bf f5 9a 3c 1e cd e5 d9 1c 9e 2c b2 10 84 69 a6 6f a7 4d 53 1f f0 fc 23 42 91 86 95 5d 7c 7d a3 eb 74 77 07 c9 54 10 ec d7 1f bc 7d b9 ce 04 bd cb 39 2b 28 7b 53 7b ae 61 db 94 46 d7 c8 64 5a 26 01 6f 80 56 7b df 54 30 5e 6b c0 08 b1 a2 03 bd 36 64 35 ba db 6a c0 df 5c 6b 5c 41 90 6f eb 9f 67 19 00 d3 96 bc 66 cb 49 8d 12 ec fe 82 dc 7a ee e0 a1 53 44 0a 00 25 20 68 36 fa 12 89 f8 00 4a 02 fa 12 10 20 35 ff 30 a5 eb e4 14 db db f8 1f 98 ab 01 c1 2e be 21 5e 1b c0 2f 28 e3 ce 8a cb ac 7c 30 82 f2 96 20 80 fa 8b 90 ac 3a 1b 17 21 2e 6a 56 3f cd e5 bd a4 4c 2c 2b ab cb 52 48 52 49 79 4f 2b 5f 97 d8 b1 1f 02 3e ed 52 dc f4 22 c1 1e 35 9b 8b 79 f0 be cc 8a 4c 17 fe 7d 62 54 aa 3f c3 74 56 4c b3 30 39 44 65 80 d5 58 d1 58 55 8d 19 8b e8 c9 c6 b5 79 d9 fa 6c 59 d1 f4 bd a5 6c 18 9c 22 50 73 80 0d 6a c1 30 95 45 15 4f 98 47 58 63 b2 0b 4a 5c 87 0a 71 95 1a e6 54 de 7f a3 bf fc 0f 7e 11 2d eb 9d d2 dc dd 72 b9 40 4d 76 c2 88 1c c0 e9 c2 09 31 35 87 bb 75 1b 7b 16 aa ec 72 1a 6c 80 61 44 eb 5d e6 59 41 62 97 b0 ad 19 e5 36 1d 3c c0 d5 60 2d 05 4a 68 cf 14 aa b4 67 4a cd 78 af ea 8c 3f 11 7d 03 30 8e f6 bc 82 4b e8 7d 99 af 64 9d f1 f5 dc 64 67 29 d2 fd 5f e3 a6 9a 21 85 2d bb 1b 9c f0 52 6a 2b 72 3f a1 ca 2c c4 a3 0b 02 4e 83 36 4b 84 18 a9 a8 d6 15 8d e1 57 57 bf 3b 41 e0 b8 ac ec 35 b0 34 92 d6 14 47 92 64 6a 22 62 a0 27 61 04 43 02 97 59 d7 ff 61 3d 62 6e 64 8b 82 c8 df c6 78 ad 9a 29 67 45 9a 55 86 96 43 d9 39 f0 4b 65 26 4a 5c 77 e2 aa 90 0a c5 a4 ba 10 7d d5 94 42 3a 30 94 49 98 54 62 7c c1 dc 90 2f 0f 71 16 16 cd 24 33 e4 ae bf 0b 43 d1 cd b4 4b 2c bd 96 d7 4c 32 20 1c 66 38 ac de 22 88 c6 84 18 a7 45 35 08 98 4a 23 32 e8 a0 1e 0d 06 f4 a9 6f 21 5d 18 20 e6 56 d9 0c 59 37 41 d0 15 7e 81 ad cd 36 c7 47 b6 28 c1 12 c9 3a 54 30 77 81 8b 75 5c 68 8e 30 05 7d ff 62 cd 61 82 1b 6f bf b2 59 57 79 5b f1 d9 64 cc 17 c7 56 25 1e 26 64 8b ce 62 2b e2 b1 77 ab 49 a6 06 40 9d 95 b5 01 05 e3 4b d5 64 f8 10 bb 8a f2 7b 67 f0 e6 02 32 5f 88 cb bc 44 68 ff 2e a4 5e 78 44 a2 be af 96 f1 54 b5 1f 29 b3 9c 60 cc 3a 24 0a ea 77 d7 c4 a8 fa 5e c3 bc 33 ae 0d 4d aa 91 1e 19 04 6f 85 53 31 a5 99 79 8d a2 a0 c9 d0 05 9a ef 20 7b 5b 36 91 37 c5 af 1e 35 05 ff 0e e0 af ea 14 30 43 22 58 5f c9 75 ed 5e 74 15 b6 ac c9 4d 41 49 c0 31 70 82 b3 69 c2 43 5e 35 cf c7 9c d0 24 a8 d2 50 f6 9a 27 72 68 bf 9a 60 18 84 c9 81 ee 7c f3 66 75 eb 3d 51 b4 08 a3 45 da 17 4a 2a 81 46 46 82 a8 83 68 08 f1 c4 8d 8b 7c 6b 15 58 c5 ab 82 7b 66 48 81 82 0b f2 3d 46 30 a1 24 a5 b9 6d 6e 92 26 ca 2c 47 bc 98 5d 76 33 81 01 5b 02 f2 7f 7b 71 12 b7 48 55 92 21 30 71 30 d4 74 19 04 9c 60 10 e5 ca 02 fb 44 a8 b9 30 42 a9 7d 66 87 79 40 73 20 69 e0 1e 01 86 28 5c f3 fa 2b 71 cb 2e f6 ec 5f 02
"""

    /** Call once from App.onCreate. Safe to call on every start. */
    fun seedIfFirstRun(ctx: Context, repo: GameRepository) {
        if (!ENABLED) return

        // No usable payload (not pasted yet, or damaged): do nothing and try again next start.
        val bytes = decode(PAYLOAD_HEX) ?: return
        val game = Payload.parse(bytes) as? Parsed.Game ?: return

        val prefs = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        // Changes automatically whenever you paste a different game into PAYLOAD_HEX.
        val id = Payload.idOf(bytes)

        // 1) Emergency cleanup only. Normally PURGE_ORIGINS is empty, so nothing is deleted.
        //    Old default cards stay. Scanned cards are never touched.
        // repo.games.value
        //     .filter { it.origin in PURGE_ORIGINS && it.origin != ORIGIN }
        //     .forEach {
        //         repo.delete(it.id)
        //         ControlStore.remove(ctx, it.id)
        //     }

        // 2) Add the CURRENT default once.
        // Copy the set: the one returned by SharedPreferences must not be modified.
        val seeded = prefs.getStringSet(KEY_SEEDED, emptySet())!!.toMutableSet()
        if (id in seeded) return   // already handled (a deleted default does not come back)

        // Mark first, so we can never add it twice, even if something fails below.
        seeded.add(id)
        prefs.edit().putStringSet(KEY_SEEDED, seeded).apply()

        // Safety: the same game is already in the list. Do not duplicate.
        if (repo.games.value.any { it.id.startsWith("$id-") }) return

        repo.add(bytes, game.title, ORIGIN)
    }

    /** Hex text to bytes. Ignores spaces and new lines. Returns null if it is not valid hex. */
    private fun decode(hex: String): ByteArray? = runCatching {
        val clean = hex.filter { !it.isWhitespace() }
        if (clean.isEmpty() || clean.length % 2 != 0) return null
        ByteArray(clean.length / 2) { clean.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
    }.getOrNull()
}