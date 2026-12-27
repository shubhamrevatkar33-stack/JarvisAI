package com.shubhamrevatkar.jarvis.core

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * V27.6 PRESENTATION READY — Silent Front-Camera Intruder Capture (Camera2 API)
 * - Uses repeating AE/AWB warmup frames (skips first 8 dark/black frames or waits ~700ms)
 *   so auto-exposure converges cleanly -> NEVER saves a blank/black photo!
 * - Verifies JPEG payload size before saving to Gallery: Pictures/JARVIS_Security/
 * - Zero preview popup, zero flash, zero shutter sound.
 */
object JarvisIntruderCamera {

    private val busy = AtomicBoolean(false)

    @SuppressLint("MissingPermission")
    fun captureSilentFrontPhoto(context: Context, onSaved: ((String?) -> Unit)? = null) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            onSaved?.invoke(null)
            return
        }
        if (!busy.compareAndSet(false, true)) {
            onSaved?.invoke(null)
            return
        }

        val thread = HandlerThread("JarvisIntruderCam").apply { start() }
        val handler = Handler(thread.looper)
        val done = AtomicBoolean(false)
        val frameCount = AtomicInteger(0)
        val openedAtMs = System.currentTimeMillis()
        var activeDevice: CameraDevice? = null
        var activeSession: CameraCaptureSession? = null
        var activeReader: ImageReader? = null

        fun finish(savedName: String?) {
            if (!done.compareAndSet(false, true)) return
            try { activeSession?.stopRepeating() } catch (_: Throwable) {}
            try { activeSession?.close() } catch (_: Throwable) {}
            try { activeDevice?.close() } catch (_: Throwable) {}
            try { activeReader?.close() } catch (_: Throwable) {}
            try { thread.quitSafely() } catch (_: Throwable) {}
            busy.set(false)
            onSaved?.invoke(savedName)
        }

        try {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            var frontId: String? = null
            for (id in cm.cameraIdList) {
                val chars = cm.getCameraCharacteristics(id)
                if (chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_FRONT) {
                    frontId = id
                    break
                }
            }
            val camId = frontId ?: cm.cameraIdList.firstOrNull()
            if (camId == null) {
                finish(null)
                return
            }

            val reader = ImageReader.newInstance(640, 480, ImageFormat.JPEG, 4)
            activeReader = reader

            // Safety timeout so camera never hangs open
            handler.postDelayed({
                if (!done.get()) finish(null)
            }, 5500L)

            reader.setOnImageAvailableListener({ r ->
                if (done.get()) return@setOnImageAvailableListener
                val img = try { r.acquireLatestImage() } catch (_: Throwable) { null } ?: return@setOnImageAvailableListener
                try {
                    val count = frameCount.incrementAndGet()
                    val elapsed = System.currentTimeMillis() - openedAtMs
                    val buffer = img.planes[0].buffer
                    val bytes = ByteArray(buffer.remaining())
                    buffer.get(bytes)

                    // Wait for Camera2 AE/AWB warmup (skip first 8 frames AND at least 750ms)
                    // Also check payload is not a tiny blank/black frame (accept smaller only after 16 frames)
                    val warmedUp = (count >= 8 && elapsed >= 750L && bytes.size > 14_000) || (count >= 16 && bytes.size > 6_000)
                    if (warmedUp) {
                        val savedName = saveToGallery(context, bytes)
                        finish(savedName)
                    }
                } catch (_: Throwable) {
                    if (frameCount.get() >= 18) finish(null)
                } finally {
                    try { img.close() } catch (_: Throwable) {}
                }
            }, handler)

            cm.openCamera(camId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    if (done.get()) {
                        try { camera.close() } catch (_: Throwable) {}
                        return
                    }
                    activeDevice = camera
                    try {
                        val surface = reader.surface
                        @Suppress("DEPRECATION")
                        camera.createCaptureSession(listOf(surface), object : CameraCaptureSession.StateCallback() {
                            override fun onConfigured(session: CameraCaptureSession) {
                                if (done.get()) return
                                activeSession = session
                                try {
                                    // Repeating preview request warms up Auto-Exposure & Auto-White-Balance!
                                    val req = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                                        addTarget(surface)
                                        set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
                                        set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                                        set(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO)
                                        set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                                        set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF)
                                    }.build()
                                    session.setRepeatingRequest(req, null, handler)
                                } catch (_: Throwable) {
                                    finish(null)
                                }
                            }

                            override fun onConfigureFailed(session: CameraCaptureSession) {
                                finish(null)
                            }
                        }, handler)
                    } catch (_: Throwable) {
                        finish(null)
                    }
                }

                override fun onDisconnected(camera: CameraDevice) = finish(null)
                override fun onError(camera: CameraDevice, error: Int) = finish(null)
            }, handler)
        } catch (_: Throwable) {
            finish(null)
        }
    }

    private fun saveToGallery(context: Context, jpegBytes: ByteArray): String? {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "JARVIS_Intruder_$stamp.jpg"
        return try {
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/JARVIS_Security")
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(jpegBytes) }
                    fileName
                } else null
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "JARVIS_Security")
                dir.mkdirs()
                FileOutputStream(File(dir, fileName)).use { it.write(jpegBytes) }
                fileName
            }
        } catch (_: Throwable) {
            null
        }
    }
}
