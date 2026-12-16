package app.scanplay.qr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface

enum class BackgroundStyle(val label: String, val defaultStrength: Float) {
    DOTS("Dots (photo)", 0.75f),
    SOFT("Watermark", 0.30f),
}

data class ArtOptions(
    val ecc: Ecc = Ecc.L,
    val background: Bitmap? = null,
    val style: BackgroundStyle = BackgroundStyle.DOTS,
    val strength: Float = 0.75f,
    val titleCard: Boolean = false,
)

/** Same drawing rules as the web Maker. */
object QrArt {
    fun render(m: QrMatrix, title: String, o: ArtOptions, target: Int = 1200): Bitmap {
        val quiet = 4
        val cell = maxOf(4, target / (m.size + quiet * 2))
        val width = (m.size + quiet * 2) * cell
        val footer = if (o.titleCard) width / 7 else 0
        val bmp = Bitmap.createBitmap(width, width + footer, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)

        val start = (quiet * cell).toFloat()
        val side = (m.size * cell).toFloat()

        o.background?.let { bg ->
            val scale = maxOf(side / bg.width, side / bg.height)
            val w = bg.width * scale
            val h = bg.height * scale
            val dst = RectF(
                start + (side - w) / 2, start + (side - h) / 2,
                start + (side + w) / 2, start + (side + h) / 2,
            )
            val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = (o.strength * 255).toInt() }
            canvas.save()
            canvas.clipRect(start, start, start + side, start + side)
            canvas.drawBitmap(bg, null, dst, paint)
            canvas.restore()
        }

        val dots = o.background != null && o.style == BackgroundStyle.DOTS
        val black = Paint().apply { color = Color.BLACK }
        val white = Paint().apply { color = Color.WHITE }
        for (y in 0 until m.size) for (x in 0 until m.size) {
            val dark = m.isDark(x, y)
            val l = start + x * cell
            val t = start + y * cell
            if (dots) {
                val inset = if (m.isStructure(x, y)) 0f else cell / 4f
                canvas.drawRect(
                    l + inset, t + inset, l + cell - inset, t + cell - inset,
                    if (dark) black else white,
                )
            } else if (dark) {
                canvas.drawRect(l, t, l + cell, t + cell, black)
            }
        }

        if (o.titleCard) {
            val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textAlign = Paint.Align.CENTER
                typeface = Typeface.DEFAULT_BOLD
                textSize = footer * 0.34f
            }
            canvas.drawText(title, width / 2f, width + footer * 0.34f, text)
            text.typeface = Typeface.DEFAULT
            text.textSize = footer * 0.22f
            canvas.drawText("Scan with SCANPLAY", width / 2f, width + footer * 0.70f, text)
        }
        return bmp
    }
}