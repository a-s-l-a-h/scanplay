package app.scanplay.qr

import android.graphics.Bitmap
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder
import kotlin.math.abs

enum class Ecc(val level: ErrorCorrectionLevel) {
    L(ErrorCorrectionLevel.L), M(ErrorCorrectionLevel.M),
    Q(ErrorCorrectionLevel.Q), H(ErrorCorrectionLevel.H)
}

class QrMatrix(val size: Int, private val dark: BooleanArray, private val align: IntArray) {
    fun isDark(x: Int, y: Int) = dark[y * size + x]

    /** Finder, timing and alignment areas. These stay solid on photo backgrounds. */
    fun isStructure(x: Int, y: Int): Boolean {
        if ((x < 8 && y < 8) || (x >= size - 8 && y < 8) || (x < 8 && y >= size - 8)) return true
        if (x == 6 || y == 6) return true
        return align.any { cx -> abs(x - cx) <= 2 } && align.any { cy -> abs(y - cy) <= 2 }
    }

    /** One pixel per module. Draw it with no filtering to keep sharp edges. */
    fun toBitmap(quiet: Int = 2): Bitmap {
        val n = size + quiet * 2
        val pixels = IntArray(n * n) { -1 }
        for (y in 0 until size) for (x in 0 until size)
            if (isDark(x, y)) pixels[(y + quiet) * n + x + quiet] = 0xFF111111.toInt()
        return Bitmap.createBitmap(pixels, n, n, Bitmap.Config.ARGB_8888)
    }
}

/** Returns null if the bytes do not fit at this error correction level. */
fun encodeQr(payload: ByteArray, ecc: Ecc): QrMatrix? = runCatching {
    // One char per byte, so ZXing writes the exact bytes in byte mode.
    val code = Encoder.encode(
        String(payload, Charsets.ISO_8859_1), ecc.level, emptyMap<EncodeHintType, Any>()
    )
    val m = code.matrix
    val n = m.width
    QrMatrix(
        n,
        BooleanArray(n * n) { m.get(it % n, it / n).toInt() == 1 },
        code.version.alignmentPatternCenters,
    )
}.getOrNull()