package app.scanplay.scan

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

private enum class Ask { NONE, AGAIN, BLOCKED }

/** Returns the action for the Scan button. It handles every permission case. */
@Composable
fun rememberCameraGate(onGranted: () -> Unit, onPickPhoto: () -> Unit): () -> Unit {
    val ctx = LocalContext.current
    var ask by rememberSaveable { mutableStateOf(Ask.NONE) }
    var inSettings by rememberSaveable { mutableStateOf(false) }

    fun granted() = ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) {
            ask = Ask.NONE
            onGranted()
        } else {
            val canAsk = ActivityCompat.shouldShowRequestPermissionRationale(
                ctx as Activity, Manifest.permission.CAMERA
            )
            ask = if (canAsk) Ask.AGAIN else Ask.BLOCKED
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (inSettings) {
            inSettings = false
            if (granted()) { ask = Ask.NONE; onGranted() }
        }
    }

    if (ask != Ask.NONE) {
        val blocked = ask == Ask.BLOCKED
        AlertDialog(
            onDismissRequest = { ask = Ask.NONE },
            icon = { Icon(Icons.Outlined.PhotoCamera, null) },
            title = { Text("Camera permission needed") },
            text = {
                Text(
                    if (blocked) "Camera access is off. In settings, open Permissions, then Camera, then Allow."
                    else "The camera is only used to read game codes. Nothing is recorded or sent."
                )
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    Button({
                        if (blocked) {
                            inSettings = true
                            ctx.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", ctx.packageName, null),
                                )
                            )
                        } else {
                            ask = Ask.NONE
                            launcher.launch(Manifest.permission.CAMERA)
                        }
                    }) { Text(if (blocked) "Open settings" else "Allow camera") }
                    if (blocked) {
                        TextButton({ launcher.launch(Manifest.permission.CAMERA) }) { Text("Ask again") }
                    }
                    TextButton({ ask = Ask.NONE; onPickPhoto() }) { Text("Use a photo instead") }
                }
            },
        )
    }

    return {
        when {
            !ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) -> onPickPhoto()
            granted() -> onGranted()
            else -> launcher.launch(Manifest.permission.CAMERA)
        }
    }
}