package app.scanplay.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import app.scanplay.data.GameEntry
import app.scanplay.qr.Ecc
import app.scanplay.qr.encodeQr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.random.Random

/** Real QR pops in, a fast scan sweeps it, then its pixels burst into the game. */
@Composable
fun PlayReveal(entry: GameEntry, onDone: () -> Unit) {
    val view = LocalView.current
    val matrix = remember(entry.id) { encodeQr(entry.payload, Ecc.L) }
    val jitter = remember(entry.id) {
        Random(entry.id.hashCode()).let { r -> FloatArray(997) { r.nextFloat() - 0.5f } }
    }
    val pop = remember(entry.id) { Animatable(0.4f) }
    val sweep = remember(entry.id) { Animatable(0f) }
    val burst = remember(entry.id) { Animatable(0f) }
    var finished by remember(entry.id) { mutableStateOf(false) }
    val done by rememberUpdatedState(onDone)
    fun finish() { if (!finished) { finished = true; done() } }

    LaunchedEffect(entry.id) {
        launch { pop.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 380f)) }
        delay(180)
        sweep.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
        view.thump()
        delay(110)
        burst.animateTo(1f, tween(400, easing = FastOutLinearInEasing))
        finish()
    }

    val accent = MaterialTheme.colorScheme.primary
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .pointerInput(entry.id) { detectTapGestures { finish() } },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(
                Modifier.size(280.dp).graphicsLayer {
                    scaleX = pop.value
                    scaleY = pop.value
                    rotationZ = (1f - pop.value) * -18f
                }
            ) {
                val b = burst.value
                drawRoundRect(Color.White.copy(alpha = 1f - b), cornerRadius = CornerRadius(24.dp.toPx()))

                // Layer 1: the real QR pixels.
                // "let" (not an early return) so the icon still draws if there is no matrix.
                matrix?.let { m ->
                    val cell = size.width / (m.size + 4)
                    val mid = m.size / 2f
                    // On dark theme the flying pixels change to the accent colour so they stay visible.
                    val pixel = if (b > 0f) accent.copy(alpha = 1f - b) else Color(0xFF111111)
                    for (y in 0 until m.size) for (x in 0 until m.size) {
                        if (!m.isDark(x, y)) continue
                        val j = jitter[(y * m.size + x) % jitter.size]
                        val dx = (x - mid) * cell * b * (1.2f + j)
                        val dy = (y - mid) * cell * b * (1.2f - j) + b * b * size.height * 0.25f
                        val s = cell * (1f - b * 0.5f) + 0.5f
                        drawRect(pixel, Offset((x + 2) * cell + dx, (y + 2) * cell + dy), Size(s, s))
                    }
                }

                // Layer 2: the app icon in the centre. It only covers the picture on screen;
                // the saved payload and the shared QR images are not touched.
                drawIconBadge(sweep = sweep.value, burst = b)

                // Layer 3: the scan line, drawn last so it passes over the icon too.
                if (sweep.value > 0f && sweep.value < 1f) {
                    val y = size.height * sweep.value
                    drawLine(
                        accent, Offset(8.dp.toPx(), y), Offset(size.width - 8.dp.toPx(), y),
                        strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round,
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
            Text(
                entry.title, style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.graphicsLayer { alpha = 1f - burst.value },
            )
        }
    }
}

/* ============================================================
   Center icon badge. Same colours and shapes as the launcher icon.
   Everything is built once and reused on every frame.
   ============================================================ */

/** Size of the icon card. Change this one value to make it bigger or smaller. */
private val BadgeSize = 80.dp

private val BadgeOrange = Color(0xFFFF6A28)

// Same gradient as ic_launcher_background.xml (in the icon's 108 x 108 space).
private val BadgeBackground = Brush.radialGradient(
    0f to Color(0xFFFFFBF3),
    0.55f to Color(0xFFFFF0D9),
    1f to Color(0xFFFFD9AE),
    center = Offset(54f, 54f),
    radius = 62f,
)

// Same path data as ic_launcher_foreground.xml, split so each word can move on its own.
private val ScanWord = PathParser().parsePathString(
    "M0,0h4v1H0z M0,1h1v1H0z M0,2h4v1H0z M3,3h1v1H3z M0,4h4v1H0z M5,0h4v1H5z M5,1h1v3H5z M5,4h4v1H5z M11,0h2v1h-2z M10,1h1v4h-1z M13,1h1v4h-1z M11,2h2v1h-2z M15,0h1v5h-1z M16,1h1v1h-1z M17,2h1v1h-1z M18,3h1v1h-1z M19,0h1v5h-1z"
).toPath()

private val PlayWord = PathParser().parsePathString(
    "M0,7h4v1H0z M0,8h1v4H0z M3,8h1v1H3z M0,9h4v1H0z M5,7h1v5H5z M5,11h4v1H5z M11,7h2v1h-2z M10,8h1v4h-1z M13,8h1v4h-1z M11,9h2v1h-2z M15,7h1v1h-1z M19,7h1v1h-1z M16,8h1v1h-1z M18,8h1v1h-1z M17,9h1v3h-1z"
).toPath()

/**
 * Draws the icon in the middle of the QR canvas.
 * It has no timer of its own: [sweep] and [burst] (both 0..1) drive all the motion,
 * so the reveal takes exactly as long as before.
 */
private fun DrawScope.drawIconBadge(sweep: Float, burst: Float) {
    val fade = (1f - burst).coerceIn(0f, 1f)
    if (fade == 0f) return

    val badge = BadgeSize.toPx()
    val left = (size.width - badge) / 2f
    val top = (size.height - badge) / 2f

    // One icon unit in screen pixels. The card is 80 units wide (14..94 of 108).
    val unit = badge / 80f

    // Where the scan line is, measured in icon units.
    val lineAt = (size.height * sweep - top) / unit + 14f

    // A word hops up while the line is near it. Result is in logo pixel blocks.
    fun hop(wordCenter: Float) = -0.7f * (1f - abs(lineAt - wordCenter) / 18f).coerceIn(0f, 1f)

    // During the burst the whole badge grows a little, like diving into the game.
    withTransform({ scale(1f + burst * 0.45f, 1f + burst * 0.45f, center) }) {

        // White margin that separates the icon from the black QR pixels.
        val margin = 10.dp.toPx()
        drawRoundRect(
            Color.White,
            topLeft = Offset(left - margin, top - margin),
            size = Size(badge + margin * 2, badge + margin * 2),
            cornerRadius = CornerRadius(26.dp.toPx()),
            alpha = fade,
        )

        // The icon itself, drawn with the same coordinates as the launcher vectors.
        withTransform({
            translate(left, top)
            scale(unit, unit, Offset.Zero)
            translate(-14f, -14f)
        }) {
            drawRoundRect(
                BadgeBackground,
                topLeft = Offset(14f, 14f),
                size = Size(80f, 80f),
                cornerRadius = CornerRadius(20f),
                alpha = fade,
            )
            withTransform({
                translate(27f, 37.8f)
                scale(2.7f, 2.7f, Offset.Zero)
            }) {
                // 44.55 and 63.45 are the vertical centres of SCAN and PLAY.
                withTransform({ translate(0f, hop(44.55f)) }) {
                    drawPath(ScanWord, BadgeOrange, alpha = fade)
                }
                withTransform({ translate(0f, hop(63.45f)) }) {
                    drawPath(PlayWord, BadgeOrange, alpha = fade)
                }
            }
        }

        // Scanner brackets: hidden at first, then close in as the scan line runs.
        if (sweep > 0f) {
            val gap = 5.dp.toPx() + 12.dp.toPx() * (1f - sweep)
            val arm = 12.dp.toPx()
            val stroke = 3.dp.toPx()
            val color = BadgeOrange.copy(alpha = sweep.coerceIn(0f, 1f) * fade)

            // One L shape per corner. dx and dy point from the corner back to the centre.
            fun corner(x: Float, y: Float, dx: Float, dy: Float) {
                drawLine(color, Offset(x, y), Offset(x + dx * arm, y), stroke, StrokeCap.Round)
                drawLine(color, Offset(x, y), Offset(x, y + dy * arm), stroke, StrokeCap.Round)
            }
            corner(left - gap, top - gap, 1f, 1f)
            corner(left + badge + gap, top - gap, -1f, 1f)
            corner(left - gap, top + badge + gap, 1f, -1f)
            corner(left + badge + gap, top + badge + gap, -1f, -1f)
        }
    }
}