package app.scanplay.scan

import android.content.pm.PackageManager
import android.os.SystemClock
import android.util.Size
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FlashlightOff
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.scanplay.ui.thump
import kotlinx.coroutines.delay
import java.util.concurrent.Executors

/** [onCode] returns an error text, or null when the code was accepted. */
@Composable
fun ScanScreen(onCode: (ByteArray) -> String?, onGallery: () -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val owner = LocalLifecycleOwner.current
    val latest by rememberUpdatedState(onCode)
    var message by remember { mutableStateOf<String?>(null) }
    var torch by remember { mutableStateOf(false) }
    val controller = remember { LifecycleCameraController(ctx) }
    val preview = remember {
        PreviewView(ctx).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE }
    }

    DisposableEffect(owner) {
        val executor = Executors.newSingleThreadExecutor()
        val main = ContextCompat.getMainExecutor(ctx)
        var done = false
        var lastAt = 0L

        controller.setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
        controller.imageAnalysisResolutionSelector = ResolutionSelector.Builder()
            .setResolutionStrategy(
                ResolutionStrategy(
                    Size(1920, 1080),
                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                )
            ).build()
        controller.setImageAnalysisAnalyzer(executor, QrAnalyzer { bytes ->
            main.execute {
                val now = SystemClock.elapsedRealtime()
                if (!done && now - lastAt > 1200) {
                    lastAt = now
                    val error = latest(bytes)
                    if (error == null) { done = true; view.thump() } else message = error
                }
            }
        })
        controller.bindToLifecycle(owner)
        preview.controller = controller   // gives pinch zoom and tap to focus

        onDispose {
            done = true
            controller.clearImageAnalysisAnalyzer()
            controller.unbind()
            executor.shutdown()
        }
    }

    LaunchedEffect(message) { if (message != null) { delay(2600); message = null } }

    val enter = remember { Animatable(1.35f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 260f)) }
    val loop = rememberInfiniteTransition(label = "finder")
    val breathe by loop.animateFloat(
        0.985f, 1.015f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "breathe"
    )
    val sweep by loop.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "sweep",
    )

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(factory = { preview }, modifier = Modifier.fillMaxSize())

        Canvas(Modifier.fillMaxSize()) {
            val side = size.minDimension * 0.72f * enter.value * breathe
            val left = (size.width - side) / 2
            val top = (size.height - side) / 2
            val arm = side * 0.16f
            val stroke = Stroke(5.dp.toPx(), cap = StrokeCap.Round)
            for ((cx, cy) in listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1)) {
                val x = left + cx * side
                val y = top + cy * side
                val path = Path().apply {
                    moveTo(x + if (cx == 0) arm else -arm, y)
                    lineTo(x, y)
                    lineTo(x, y + if (cy == 0) arm else -arm)
                }
                drawPath(path, Color.White, style = stroke)
            }
            val y = top + side * (0.1f + 0.8f * sweep)
            drawLine(
                Color.White.copy(alpha = 0.55f),
                Offset(left + side * 0.08f, y), Offset(left + side * 0.92f, y),
                strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round,
            )
        }

        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            FilledTonalIconButton(onClose) { Icon(Icons.Rounded.Close, "Close") }
            if (ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)) {
                FilledTonalIconButton({ torch = !torch; controller.enableTorch(torch) }) {
                    Icon(
                        if (torch) Icons.Outlined.FlashlightOff else Icons.Outlined.FlashlightOn,
                        "Torch",
                    )
                }
            }
        }

        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                message ?: "Point at a SCANPLAY code. Pinch to zoom.",
                color = Color.White, textAlign = TextAlign.Center,
            )
            FilledTonalButton(onGallery) {
                Icon(Icons.Outlined.Image, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Choose from gallery")
            }
        }
    }
}