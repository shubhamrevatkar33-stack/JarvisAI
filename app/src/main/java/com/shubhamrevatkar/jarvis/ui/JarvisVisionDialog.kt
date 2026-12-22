package com.shubhamrevatkar.jarvis.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.os.Handler
import android.os.HandlerThread
import android.util.Base64
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import java.io.ByteArrayOutputStream

@SuppressLint("MissingPermission")
@Composable
fun JarvisVisionDialog(
    accent: Color,
    statusText: String,
    onAnalyzeFrame: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var useFrontCamera by remember { mutableStateOf(true) }
    var liveWatchOn by remember { mutableStateOf(false) }
    var textureRef by remember { mutableStateOf<TextureView?>(null) }

    LaunchedEffect(liveWatchOn) {
        while (liveWatchOn) {
            delay(8000L)
            textureRef?.bitmap?.let { bmp ->
                onAnalyzeFrame(encodeBitmap(bmp))
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF06101B), RoundedCornerShape(18.dp))
                .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(9.dp).background(if (liveWatchOn) Color(0xFFFF3B5C) else accent, RoundedCornerShape(50)))
                    Text(
                        if (liveWatchOn) "LIVE VISION · WATCHING" else "JARVIS OPTICAL VISION",
                        color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold
                    )
                }
                Text("✕", color = Color(0xFFAEC6DC), fontSize = 18.sp, modifier = Modifier.clickable { onDismiss() })
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(270.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .background(Color.Black)
            ) {
                key(useFrontCamera) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            TextureView(ctx).also { tv ->
                                textureRef = tv
                                tv.surfaceTextureListener = Camera2Helper(ctx, useFrontCamera)
                            }
                        }
                    )
                }
            }

            Text(
                statusText.ifBlank { "Camera ready hai boss. Tap 'Look Now' ya 'Live Watch' ON karein." },
                color = Color(0xFFD5EAF9),
                fontSize = 12.sp,
                lineHeight = 16.sp
            )

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(accent.copy(alpha = 0.22f), RoundedCornerShape(10.dp))
                        .border(1.dp, accent, RoundedCornerShape(10.dp))
                        .clickable {
                            textureRef?.bitmap?.let { onAnalyzeFrame(encodeBitmap(it)) }
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Look Now", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(if (liveWatchOn) Color(0xFFFF3B5C).copy(alpha = 0.28f) else Color(0xFF0E2033), RoundedCornerShape(10.dp))
                        .border(1.dp, if (liveWatchOn) Color(0xFFFF3B5C) else accent.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .clickable { liveWatchOn = !liveWatchOn }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (liveWatchOn) "Stop Watch" else "Live Watch", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier = Modifier
                        .background(Color(0xFF0E2033), RoundedCornerShape(10.dp))
                        .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .clickable { useFrontCamera = !useFrontCamera }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Flip", color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private fun encodeBitmap(src: Bitmap): String {
    val maxDim = 512
    val scale = maxDim.toFloat() / maxOf(src.width, src.height).coerceAtLeast(1)
    val resized = if (scale < 1f) {
        Bitmap.createScaledBitmap(src, (src.width * scale).toInt().coerceAtLeast(1), (src.height * scale).toInt().coerceAtLeast(1), true)
    } else src
    val out = ByteArrayOutputStream()
    resized.compress(Bitmap.CompressFormat.JPEG, 65, out)
    return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}

@SuppressLint("MissingPermission")
private class Camera2Helper(
    private val context: Context,
    private val useFront: Boolean
) : TextureView.SurfaceTextureListener {

    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var bgThread: HandlerThread? = null
    private var bgHandler: Handler? = null

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        bgThread = HandlerThread("JarvisCam").also { it.start(); bgHandler = Handler(it.looper) }
        val mgr = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val targetFacing = if (useFront) CameraCharacteristics.LENS_FACING_FRONT else CameraCharacteristics.LENS_FACING_BACK
        val camId = mgr.cameraIdList.firstOrNull { id ->
            mgr.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) == targetFacing
        } ?: mgr.cameraIdList.firstOrNull() ?: return

        try {
            mgr.openCamera(camId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    cameraDevice = camera
                    surface.setDefaultBufferSize(640, 480)
                    val s = Surface(surface)
                    val req = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                        addTarget(s)
                        set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
                    }
                    camera.createCaptureSession(listOf(s), object : CameraCaptureSession.StateCallback() {
                        override fun onConfigured(session: CameraCaptureSession) {
                            captureSession = session
                            session.setRepeatingRequest(req.build(), null, bgHandler)
                        }
                        override fun onConfigureFailed(session: CameraCaptureSession) = Unit
                    }, bgHandler)
                }
                override fun onDisconnected(camera: CameraDevice) { camera.close() }
                override fun onError(camera: CameraDevice, error: Int) { camera.close() }
            }, bgHandler)
        } catch (_: Exception) { }
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) = Unit
    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        try { captureSession?.close() } catch (_: Exception) {}
        try { cameraDevice?.close() } catch (_: Exception) {}
        bgThread?.quitSafely()
        return true
    }
}
