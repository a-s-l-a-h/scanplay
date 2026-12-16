package app.scanplay.ui

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.*
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

fun View.tick() { performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK) }
fun View.thump() { performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) }

/** Squash while pressed, spring back on release. */
@Composable
fun Modifier.bouncy(source: InteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.93f else 1f,
        spring(dampingRatio = 0.4f, stiffness = 500f), label = "bouncy",
    )
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

/** Items slide up one after another the first time they appear. */
@Composable
fun Modifier.popIn(order: Int): Modifier {
    var shown by rememberSaveable { mutableStateOf(false) }
    val p = remember { Animatable(if (shown) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!shown) {
            delay(order.coerceAtMost(6) * 60L)
            p.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = 300f))
            shown = true
        }
    }
    return graphicsLayer {
        alpha = p.value.coerceIn(0f, 1f)
        translationY = (1f - p.value) * 60.dp.toPx()
    }
}