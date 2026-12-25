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

/**
 * Silent Front-Camera Intruder Capture (Camera2 API)
 * - Captures 1 JPEG silently when someone touches/moves the phone or tries unauthorized commands
 *   while Protection Shield / Away Mode is ON.
 * - Saves straight to phone Gallery: Pictures/JARVIS_Security/intruder_<timestamp>.jpg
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

        fun cleanup(device: CameraDevice?, reader: ImageReader?) {
            try { device?.close() } catch (_: Throwable) {}
            try { reader?.close() } catch (_: Throwable) {}
            try { thread.quitSafely() } catch (_: Throwable) {}
            busy.set(false)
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
                cleanup(null, null)
                onSaved?.invoke(null)
                return
            }

            val reader = ImageReader.newInstance(640, 480, ImageFormat.JPEG, 1)
            var activeDevice: CameraDevice? = null

            // Safety timeout so camera never hangs open
            handler.postDelayed({
                if (busy.get()) cleanup(activeDevice, reader)
            }, 6000L)

            reader.setOnImageAvailableListener({ r ->
                var savedName: String? = null
                try {
                    val img = r.acquireLatestImage()
                    if (img != null) {
                        val buffer = img.planes[0].buffer
                        val bytes = ByteArray(buffer.remaining())
                        buffer.get(bytes)
                        img.close()
                        savedName = saveToGallery(context, bytes)
                    }
                } catch (_: Throwable) {
                } finally {
                    cleanup(activeDevice, reader)
                    onSaved?.invoke(savedName)
                }
            }, handler)

            cm.openCamera(camId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    activeDevice = camera
                    try {
                        val surface = reader.surface
                        @Suppress("DEPRECATION")
                        camera.createCaptureSession(listOf(surface), object : CameraCaptureSession.StateCallback() {
                            override fun onConfigured(session: CameraCaptureSession) {
                                try {
                                    val req = camera.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
                                        addTarget(surface)
                                        set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
                                        set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF)
                                    }.build()
                                    session.capture(req, null, handler)
                                } catch (_: Throwable) {
                                    cleanup(camera, reader)
                                    onSaved?.invoke(null)
                                }
                            }

                            override fun onConfigureFailed(session: CameraCaptureSession) {
                                cleanup(camera, reader)
                                onSaved?.invoke(null)
                            }
                        }, handler)
                    } catch (_: Throwable) {
                        cleanup(camera, reader)
                        onSaved?.invoke(null)
                    }
                }

                override fun onDisconnected(camera: CameraDevice) {
                    cleanup(camera, reader)
                    onSaved?.invoke(null)
                }

                override fun onError(camera: CameraDevice, error: Int) {
                    cleanup(camera, reader)
                    onSaved?.invoke(null)
                }
            }, handler)
        } catch (_: Throwable) {
            try { thread.quitSafely() } catch (_: Throwable) {}
            busy.set(false)
            onSaved?.invoke(null)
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
