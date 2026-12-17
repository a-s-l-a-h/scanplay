package app.scanplay.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/* ============================================================
   Background of the QR reveal: calm drifting pixels.
   Pixels float out slowly from behind the code and a soft glow
   builds during the scan. It stays on screen until the game
   has slid over it.
   ============================================================ */

/** Number of flying pixels. Lower it for a calmer look. */
private const val PIXEL_COUNT = 28

/** Time for one drift loop. A bigger number means slower pixels. */
private const val DRIFT_MS = 4000

private val WarpOrange = Color(0xFFFF6A28)
private val WarpGold = Color(0xFFF5A623)

/** One flying pixel. All values are random but fixed for one reveal. */
private class WarpPixel(
    val dirX: Float,      // direction from the centre
    val dirY: Float,
    val start: Float,     // starting distance, 0..1
    val speed: Int,       // whole number, so the loop repeats without a jump
    val size: Float,      // size in dp
    val colorIndex: Int,
)

/**
 * [sweep] and [exit] are functions (not plain values), so they are read only while
 * drawing. This avoids recomposing the screen on every frame.
 */
@Composable
fun RevealBackground(seed: Int, accent: Color, sweep: () -> Float, exit: () -> Float) {
    // Created once per reveal, then reused on every frame.
    val pixels = remember(seed) {
        val r = Random(seed)
        List(PIXEL_COUNT) { i ->
            // Spread evenly around the circle, with a little randomness.
            val angle = (i + r.nextFloat()) / PIXEL_COUNT * 2f * PI.toFloat()
            WarpPixel(
                dirX = cos(angle),
                dirY = sin(angle),
                start = r.nextFloat(),
                speed = 1 + r.nextInt(2),
                size = 3f + r.nextInt(3) * 2f,   // 3, 5 or 7 dp
                colorIndex = r.nextInt(3),
            )
        }
    }

    // Switch glow & particles to bright white/gold on saturated backgrounds (like #FF4D4D).
    val coloredBg = MaterialTheme.colorScheme.background.luminance() in 0.05f..0.65f
    val glowColor = if (coloredBg) Color.White else WarpOrange
    val p0 = if (coloredBg) Color.White else WarpOrange
    val p1 = if (coloredBg) Color(0xFFFFE082) else WarpGold
    val p2 = if (coloredBg) Color(0xFFFFD6D6) else accent

    // Keeps the pixels drifting. It does not control how long the reveal lasts.
    val time = rememberInfiniteTransition(label = "warp").animateFloat(
        0f, 1f, infiniteRepeatable(tween(DRIFT_MS, easing = LinearEasing)), label = "time"
    )

    Canvas(Modifier.fillMaxSize()) {
        val t = time.value
        val s = sweep()
        val e = exit()

        // The QR sits a little above the screen centre, because the title is below it.
        val middle = Offset(size.width / 2f, size.height / 2f - 28.dp.toPx())
        val reach = hypot(size.width, size.height) / 2f   // distance to the corners
        val inner = 130.dp.toPx()                         // pixels start behind the QR

        // 1) Soft glow behind the QR. It grows while the code is being scanned.
        val glowRadius = 190.dp.toPx() + 90.dp.toPx() * s
        val glowAlpha = (if (coloredBg) 0.14f + 0.16f * s else 0.08f + 0.10f * s) * (1f - e)
        drawCircle(
            Brush.radialGradient(
                // (1f - e): the glow dims gently while the QR leaves.
                listOf(glowColor.copy(alpha = glowAlpha), Color.Transparent),
                center = middle,
                radius = glowRadius,
            ),
            radius = glowRadius,
            center = middle,
        )

        // 2) Drifting pixels.
        pixels.forEach { p ->
            val travel = (p.start + t * p.speed) % 1f
            val distance = inner + travel * reach
            val color = when (p.colorIndex) {
                0 -> p0
                1 -> p1
                else -> p2
            }
            // New pixels fade in, so they do not appear suddenly.
            val alpha = (travel * 4f).coerceAtMost(1f) * 0.6f
            val side = p.size.dp.toPx() * (0.6f + travel * 0.8f)   // closer = bigger
            val head = Offset(middle.x + p.dirX * distance, middle.y + p.dirY * distance)

            drawRect(
                color.copy(alpha = alpha),
                Offset(head.x - side / 2f, head.y - side / 2f),
                Size(side, side),
            )
        }
    }
}