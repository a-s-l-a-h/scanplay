package app.scanplay.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

/* ============================================================
   Home screen logo: "SCAN" over "PLAY" in pixel blocks,
   with a small arcade scene beside it.
   All drawing is done in "blocks": 1 block = one logo pixel.
   ============================================================ */

/** Size of one pixel block. Change this to make the whole logo bigger or smaller. */
private val PixelSize = 4.dp

private val LogoOrange = Color(0xFFFF6A28)
private val StarColor = Color(0xFFF09458)

private fun pixelPath(data: String) = PathParser().parsePathString(data).toPath()

// One path per letter (same pixels as the launcher icon), so letters can move alone.
private val ScanLetters = listOf(
    pixelPath("M0,0h4v1H0z M0,1h1v1H0z M0,2h4v1H0z M3,3h1v1H3z M0,4h4v1H0z"),                     // S
    pixelPath("M5,0h4v1H5z M5,1h1v3H5z M5,4h4v1H5z"),                                             // C
    pixelPath("M11,0h2v1h-2z M10,1h1v4h-1z M13,1h1v4h-1z M11,2h2v1h-2z"),                         // A
    pixelPath("M15,0h1v5h-1z M16,1h1v1h-1z M17,2h1v1h-1z M18,3h1v1h-1z M19,0h1v5h-1z"),           // N
)

private val PlayLetters = listOf(
    pixelPath("M0,7h4v1H0z M0,8h1v4H0z M3,8h1v1H3z M0,9h4v1H0z"),                                 // P
    pixelPath("M5,7h1v5H5z M5,11h4v1H5z"),                                                        // L
    pixelPath("M11,7h2v1h-2z M10,8h1v4h-1z M13,8h1v4h-1z M11,9h2v1h-2z"),                         // A
    pixelPath("M15,7h1v1h-1z M19,7h1v1h-1z M16,8h1v1h-1z M18,8h1v1h-1z M17,9h1v3h-1z"),           // Y
)

@Composable
fun HeaderLogo(modifier: Modifier = Modifier) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val tapSource = remember { MutableInteractionSource() }

    // Switch to crisp white on saturated backgrounds (like #FF4D4D), keep orange on dark/cream.
    val coloredBg = MaterialTheme.colorScheme.background.luminance() in 0.05f..0.65f
    val logoColor = if (coloredBg) Color.White else LogoOrange
    val starColor = if (coloredBg) Color(0xFFFFD6D6) else StarColor

    // 0..1 while the invader is jumping (after a tap).
    val jump = remember { Animatable(0f) }

    // One shared loop drives everything. We keep the State object (no "by") and read
    // it only while drawing, so the home screen is not recomposed on every frame.
    val loop = rememberInfiniteTransition(label = "logo")
    val time = loop.animateFloat(
        0f, 1f, infiniteRepeatable(tween(4000, easing = LinearEasing)), label = "time"
    )

    Canvas(
        modifier
            .fillMaxWidth()
            .height(PixelSize * 14)   // 12 logo rows + room for hopping
            .semantics { contentDescription = "SCANPLAY" }   // for screen readers
            .clickable(interactionSource = tapSource, indication = null) {
                view.tick()
                scope.launch {
                    jump.snapTo(0f)
                    jump.animateTo(1f, tween(500, easing = LinearEasing))
                }
            }
    ) {
        val t = time.value
        val unit = PixelSize.toPx()
        val widthInBlocks = size.width / unit

        // From here on, 1 = one pixel block. Row 0 is the top of "SCAN".
        withTransform({
            scale(unit, unit, Offset.Zero)
            translate(0f, 1f)
        }) {
            fun block(x: Float, y: Float, w: Float, h: Float, color: Color) =
                drawRect(color, Offset(x, y), Size(w, h))

            // Draws both words. "PLAY" letters hop one after another.
            fun words(color: Color) {
                ScanLetters.forEach { drawPath(it, color) }
                PlayLetters.forEachIndexed { i, letter ->
                    val p = (t - 0.30f - i * 0.06f) / 0.14f
                    val lift = if (p in 0f..1f) sin(p * PI.toFloat()) else 0f
                    withTransform({ translate(0f, -lift) }) { drawPath(letter, color) }
                }
            }
            // Draw the logo (the PLAY letters hop inside words()).
            words(logoColor)

            // The arcade scene uses the free space to the right of the logo.
            val laneStart = 24f
            val laneLength = widthInBlocks - laneStart - 6f
            if (laneLength <= 0f) return@withTransform   // very narrow screen: logo only

            // Twinkling stars.
            val blink = (t * 6f).toInt() % 2 == 0
            block(laneStart + laneLength * 0.15f, 1f, 1f, 1f, starColor.copy(alpha = if (blink) 0.8f else 0.2f))
            block(laneStart + laneLength * 0.60f, 4f, 1f, 1f, starColor.copy(alpha = if (blink) 0.2f else 0.8f))
            block(laneStart + laneLength * 0.95f, 0f, 1f, 1f, starColor.copy(alpha = if (blink) 0.6f else 0.2f))

            // Invader: walks right then left, moving one whole block at a time.
            val walk = if (t < 0.5f) t * 2f else (1f - t) * 2f
            val x = laneStart + floor(walk * laneLength)
            val y = 9f - sin(jump.value * PI.toFloat()) * 7f   // feet line up with "PLAY"

            block(x + 1f, y, 1f, 1f, logoColor)        // left antenna
            block(x + 3f, y, 1f, 1f, logoColor)        // right antenna
            block(x, y + 1f, 5f, 1f, logoColor)        // body
            if ((t * 16f).toInt() % 2 == 0) {           // two leg frames
                block(x, y + 2f, 1f, 1f, logoColor)
                block(x + 2f, y + 2f, 1f, 1f, logoColor)
                block(x + 4f, y + 2f, 1f, 1f, logoColor)
            } else {
                block(x + 1f, y + 2f, 1f, 1f, logoColor)
                block(x + 3f, y + 2f, 1f, 1f, logoColor)
            }
        }
    }
}