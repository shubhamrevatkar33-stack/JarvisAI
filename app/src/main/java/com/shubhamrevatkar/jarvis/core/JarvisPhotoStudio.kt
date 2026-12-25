package com.shubhamrevatkar.jarvis.core

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * JARVIS & LISA V27.0 — AI Photo Studio (Generate & Cinematic Edit)
 * Direct Gemini API using user's key from Settings (zero Render, zero hardcoded keys).
 * Saves generated/edited images straight to Gallery -> Pictures/JARVIS_Studio/.
 */
object JarvisPhotoStudio {

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(28, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    data class StudioResult(
        val success: Boolean,
        val bitmap: Bitmap? = null,
        val savedUri: Uri? = null,
        val message: String
    )

    private val imageModels = listOf(
        "gemini-2.5-flash-image",
        "gemini-2.0-flash-preview-image-generation",
        "gemini-2.0-flash-exp-image-generation",
        "imagen-3.0-generate-002"
    )

    fun generateOrEdit(
        ctx: Context,
        prompt: String,
        inputImageUri: Uri? = null
    ): StudioResult {
        val key = JarvisPrefs.getDirectGeminiKey(ctx).trim().replace("\\s+".toRegex(), "")
        if (key.isBlank()) {
            return StudioResult(false, message = "Settings mein Gemini API key daalo Boss, tabhi photo banegi.")
        }
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            return StudioResult(false, message = "Pehle batao kaisi photo banani ya edit karni hai.")
        }

        val inputBase64 = if (inputImageUri != null) encodeUriToBase64(ctx, inputImageUri) else null
        var lastError = "Abhi image model busy hai, thodi der baad try karo."

        for (model in imageModels) {
            try {
                val res = if (model.startsWith("imagen-")) {
                    if (inputBase64 != null) continue
                    callImagenPredict(key, model, cleanPrompt)
                } else {
                    callGeminiImageContent(key, model, cleanPrompt, inputBase64)
                }
                if (res.first != null) {
                    val bmp = res.first!!
                    val saved = saveToGallery(ctx, bmp)
                    return StudioResult(
                        success = true,
                        bitmap = bmp,
                        savedUri = saved,
                        message = if (saved != null)
                            "Photo ready hai aur Gallery ke JARVIS_Studio folder mein save ho gayi!"
                        else
                            "Photo ready hai Boss!"
                    )
                } else if (!res.second.isNullOrBlank()) {
                    lastError = res.second!!
                }
            } catch (e: Exception) {
                lastError = e.message?.take(120) ?: lastError
            }
        }
        return StudioResult(false, message = lastError)
    }

    private fun callGeminiImageContent(
        apiKey: String,
        model: String,
        prompt: String,
        inputBase64: String?
    ): Pair<Bitmap?, String?> {
        val parts = JSONArray()
        parts.put(JSONObject().put("text", prompt))
        if (!inputBase64.isNullOrBlank()) {
            parts.put(
                JSONObject().put(
                    "inline_data",
                    JSONObject().put("mime_type", "image/jpeg").put("data", inputBase64)
                )
            )
        }
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("parts", parts)))
            .put("generationConfig", JSONObject().put("responseModalities", JSONArray().put("TEXT").put("IMAGE")))

        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
        val req = Request.Builder().url(url).post(body.toString().toRequestBody(JSON_MEDIA)).build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                return null to parseFriendlyError(resp.code, raw)
            }
            val json = JSONObject(raw)
            val candidates = json.optJSONArray("candidates") ?: return null to "Model ne image return nahi ki."
            for (i in 0 until candidates.length()) {
                val cParts = candidates.optJSONObject(i)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts") ?: continue
                for (j in 0 until cParts.length()) {
                    val inline = cParts.optJSONObject(j)?.optJSONObject("inlineData")
                        ?: cParts.optJSONObject(j)?.optJSONObject("inline_data")
                        ?: continue
                    val b64 = inline.optString("data", "")
                    if (b64.isNotBlank()) {
                        val bytes = Base64.decode(b64, Base64.DEFAULT)
                        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        if (bmp != null) return bmp to null
                    }
                }
            }
            return null to "Is prompt ke liye image nahi bani, thoda alag describe karke try karo."
        }
    }

    private fun callImagenPredict(
        apiKey: String,
        model: String,
        prompt: String
    ): Pair<Bitmap?, String?> {
        val body = JSONObject()
            .put("instances", JSONArray().put(JSONObject().put("prompt", prompt)))
            .put("parameters", JSONObject().put("sampleCount", 1))
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:predict?key=$apiKey"
        val req = Request.Builder().url(url).post(body.toString().toRequestBody(JSON_MEDIA)).build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) return null to parseFriendlyError(resp.code, raw)
            val preds = JSONObject(raw).optJSONArray("predictions") ?: return null to "Imagen ne image nahi bheji."
            val b64 = preds.optJSONObject(0)?.optString("bytesBase64Encoded", "").orEmpty()
            if (b64.isBlank()) return null to "Image data khaali aaya."
            val bytes = Base64.decode(b64, Base64.DEFAULT)
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.size) to null
        }
    }

    private fun parseFriendlyError(code: Int, raw: String): String {
        val msg = try {
            JSONObject(raw).optJSONObject("error")?.optString("message", "").orEmpty()
        } catch (_: Throwable) { "" }
        return when {
            code == 429 -> "Free tier image limit abhi full hai. 1 minute baad ya billing ON karke try karo."
            code == 400 || code == 403 -> "API key invalid ya image permission off hai. Settings check karo."
            msg.isNotBlank() -> msg.take(120)
            else -> "Image generate nahi ho paayi (HTTP $code)."
        }
    }

    private fun encodeUriToBase64(ctx: Context, uri: Uri): String? {
        return try {
            ctx.contentResolver.openInputStream(uri)?.use { stream ->
                val src = BitmapFactory.decodeStream(stream) ?: return null
                val maxDim = 1024
                val scale = minOf(maxDim.toFloat() / src.width, maxDim.toFloat() / src.height, 1f)
                val scaled = if (scale < 1f) {
                    Bitmap.createScaledBitmap(src, (src.width * scale).toInt(), (src.height * scale).toInt(), true)
                } else src
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
                Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            }
        } catch (_: Throwable) { null }
    }

    fun shareUriOnWhatsApp(ctx: Context, uri: Uri, caption: String = ""): Boolean {
        return try {
            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(android.content.Intent.EXTRA_STREAM, uri)
                if (caption.isNotBlank()) putExtra(android.content.Intent.EXTRA_TEXT, caption)
                setPackage("com.whatsapp")
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(intent)
            true
        } catch (_: Throwable) { false }
    }

    private fun saveToGallery(ctx: Context, bitmap: Bitmap): Uri? {
        return try {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val fileName = "JARVIS_LISA_$stamp.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/JARVIS_Studio")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = ctx.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        } catch (_: Throwable) { null }
    }
}
