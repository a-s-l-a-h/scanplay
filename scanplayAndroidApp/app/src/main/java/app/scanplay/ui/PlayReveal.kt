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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import app.scanplay.data.GameEntry
import app.scanplay.qr.Ecc
import app.scanplay.qr.encodeQr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
                val m = matrix ?: return@Canvas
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