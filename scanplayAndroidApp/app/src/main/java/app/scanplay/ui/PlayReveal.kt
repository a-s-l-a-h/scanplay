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
import kotlinx.coroutines.launch
import kotlin.math.abs

/** How long the QR takes to fade in. */
private const val POP_MS = 220

/** How long the scan line takes to cross the QR. */
private const val SWEEP_MS = 450

/**
 * Real QR fades in and a scan line sweeps it. GameActivity draws this on top of the
 * WebView, so the game loads behind it at the same time.
 *
 * [exit] is 0..1 while the game slides in: the QR fades and drifts to the left,
 * and the background stays. It is a function, so it is read only while drawing.
 * [onScanned] is called once, when the scan line finishes (or the user taps).
 */
@Composable
fun PlayReveal(entry: GameEntry, exit: () -> Float, onScanned: () -> Unit) {
    val view = LocalView.current
    val matrix = remember(entry.id) { encodeQr(entry.payload, Ecc.L) }
    val pop = remember(entry.id) { Animatable(0f) }
    val sweep = remember(entry.id) { Animatable(0f) }
    var scanned by remember(entry.id) { mutableStateOf(false) }
    val done by rememberUpdatedState(onScanned)
    fun finish() { if (!scanned) { scanned = true; done() } }

    LaunchedEffect(entry.id) {
        // Fade-in and scan line run together. There are no delay() calls.
        launch { pop.animateTo(1f, tween(POP_MS, easing = LinearOutSlowInEasing)) }
        sweep.animateTo(1f, tween(SWEEP_MS, easing = FastOutSlowInEasing))
        view.thump()
        finish()
    }

    // Logo orange for the scan line and background.
    val accent = BadgeOrange

    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            // This also stops touches from reaching the WebView underneath.
            .pointerInput(entry.id) { detectTapGestures { finish() } },
        contentAlignment = Alignment.Center,
    ) {
        // Animated background. It comes first in the Box, so it is drawn behind the QR.
        RevealBackground(
            seed = entry.id.hashCode(),
            accent = accent,
            sweep = { sweep.value },
            exit = exit,
        )

        // QR and title leave together: fade out while moving a little to the left.
        Column(
            Modifier.graphicsLayer {
                val e = exit()
                alpha = 1f - (e * 2f).coerceIn(0f, 1f)   // gone at the half way point
                translationX = -e * 120.dp.toPx()
            },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Canvas(
                Modifier.size(280.dp).graphicsLayer {
                    // Small, soft zoom. No spin and no bounce.
                    val p = pop.value
                    scaleX = 0.9f + 0.1f * p
                    scaleY = 0.9f + 0.1f * p
                    alpha = p
                }
            ) {
                drawRoundRect(Color.White, cornerRadius = CornerRadius(24.dp.toPx()))

                // Layer 1: the real QR pixels.
                // "let" (not an early return) so the icon still draws if there is no matrix.
                matrix?.let { m ->
                    val cell = size.width / (m.size + 4)
                    val s = cell + 0.5f   // tiny overlap, so no gaps show between pixels
                    for (y in 0 until m.size) for (x in 0 until m.size) {
                        if (!m.isDark(x, y)) continue
                        drawRect(Color(0xFF111111), Offset((x + 2) * cell, (y + 2) * cell), Size(s, s))
                    }
                }

                // Layer 2: the app icon in the centre. It only covers the picture on screen;
                // the saved payload and the shared QR images are not touched.
                drawIconBadge(sweep = sweep.value)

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
 * It has no timer of its own: [sweep] (0..1) drives its motion,
 * so the reveal takes exactly as long as before.
 */
private fun DrawScope.drawIconBadge(sweep: Float) {
    val badge = BadgeSize.toPx()
    val left = (size.width - badge) / 2f
    val top = (size.height - badge) / 2f

    // One icon unit in screen pixels. The card is 80 units wide (14..94 of 108).
    val unit = badge / 80f

    // Where the scan line is, measured in icon units.
    val lineAt = (size.height * sweep - top) / unit + 14f

    // A word hops up while the line is near it. Result is in logo pixel blocks.
    fun hop(wordCenter: Float) = -0.7f * (1f - abs(lineAt - wordCenter) / 18f).coerceIn(0f, 1f)

    // White margin that separates the icon from the black QR pixels.
    val margin = 10.dp.toPx()
    drawRoundRect(
        Color.White,
        topLeft = Offset(left - margin, top - margin),
        size = Size(badge + margin * 2, badge + margin * 2),
        cornerRadius = CornerRadius(26.dp.toPx()),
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
        )
        withTransform({
            translate(27f, 37.8f)
            scale(2.7f, 2.7f, Offset.Zero)
        }) {
            // 44.55 and 63.45 are the vertical centres of SCAN and PLAY.
            withTransform({ translate(0f, hop(44.55f)) }) {
                drawPath(ScanWord, BadgeOrange)
            }
            withTransform({ translate(0f, hop(63.45f)) }) {
                drawPath(PlayWord, BadgeOrange)
            }
        }
    }

    // Scanner brackets: hidden at first, then close in as the scan line runs.
    if (sweep > 0f) {
        val gap = 5.dp.toPx() + 12.dp.toPx() * (1f - sweep)
        val arm = 12.dp.toPx()
        val stroke = 3.dp.toPx()
        val color = BadgeOrange.copy(alpha = sweep.coerceIn(0f, 1f))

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