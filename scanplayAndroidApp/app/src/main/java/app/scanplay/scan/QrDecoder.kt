package app.scanplay.scan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import zxingcpp.BarcodeReader

/** The only file that touches zxing-cpp. We always use bytes, never text. */
object QrDecoder {
    fun newReader() = BarcodeReader().apply {
        options.tryRotate = true
        options.tryInvert = true
        options.tryDownscale = true
    }

    fun loadBitmap(ctx: Context, uri: Uri, maxSide: Int = 3000): Bitmap? = runCatching {
        val source = ImageDecoder.createSource(ctx.contentResolver, uri)
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val big = maxOf(info.size.width, info.size.height)
            if (big > maxSide) decoder.setTargetSampleSize((big + maxSide - 1) / maxSide)
        }
    }.getOrNull()

    /** Tries several sizes, which helps with photo-background codes. */
    fun fromBitmap(bitmap: Bitmap): List<ByteArray> {
        val reader = newReader().apply { options.tryHarder = true }
        for (scale in floatArrayOf(1f, 0.6f, 0.4f)) {
            val img = if (scale == 1f) bitmap else Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true,
            )
            val found = reader.read(img).mapNotNull { it.bytes }
            if (found.isNotEmpty()) return found
        }
        return emptyList()
    }

    fun fromUri(ctx: Context, uri: Uri): List<ByteArray> =
        loadBitmap(ctx, uri)?.let { fromBitmap(it) } ?: emptyList()
}

class QrAnalyzer(private val onBytes: (ByteArray) -> Unit) : ImageAnalysis.Analyzer {
    private val reader = QrDecoder.newReader()
    private var frame = 0

    override fun analyze(proxy: ImageProxy) {
        try {
            reader.options.tryHarder = frame++ % 4 == 0   // mostly fast, sometimes thorough
            reader.read(proxy).firstNotNullOfOrNull { it.bytes }?.let(onBytes)
        } catch (e: Exception) {
            // Skip a bad frame.
        } finally {
            proxy.close()
        }
    }
}