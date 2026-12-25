package com.shubhamrevatkar.jarvis.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shubhamrevatkar.jarvis.core.JarvisPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

/**
 * Link #7 Upgraded — V19.0 MASTER ZERO-TIMEOUT Async Cloud APK Builder + Built-In LIVE Terminal UI
 * - Works for ANY custom app request (quiz, billing, POS, restaurant, calculator, school, portfolio, notes, game, gym, etc.)
 * - Uses Backend v18.0 async job queue:
 *   1) POST /build-apk/start -> returns job_id in < 0.5s
 *   2) Poll GET /build-apk/status/{job_id} every 2s (live step logs, zero HTTP timeout)
 *   3) GET /build-apk/download/{job_id} -> saves zip straight into Downloads/JarvisApp_*.zip
 *   4) Auto-invokes Termux RUN_COMMAND to push to separate JarvisApps repo (never overwrites main JarvisAI!)
 */
@Composable
fun JarvisLiveTerminalDialog(
    appPrompt: String = "Ek gym apk bana do",
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var prompt by remember { mutableStateOf(appPrompt) }
    var running by remember { mutableStateOf(false) }
    var seconds by remember { mutableStateOf(0) }
    var activeJob by remember { mutableStateOf<Job?>(null) }
    val scrollState = rememberScrollState()
    val logs = remember {
        mutableStateListOf(
            "JARVIS Cloud APK Terminal v19.0 READY",
            "Developer: Shubham Revatkar",
            "Mode: Async Zero-Timeout Universal App Builder",
            "Any app idea -> Real custom offline UI + Cloud APK!"
        )
    }

    LaunchedEffect(running) {
        if (running) {
            seconds = 0
            while (running) {
                delay(1000L)
                seconds++
            }
        }
    }

    LaunchedEffect(logs.size) {
        scrollState.animateScrollTo(scrollState.maxValue)
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF050A12))
                .padding(14.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (running) Color(0xFFFF3B5C) else Color(0xFF00E676))
                    )
                    Text(
                        if (running) "LIVE · ${seconds}s" else "APK TERMINAL v19",
                        color = Color(0xFF00E5FF),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (running) {
                        Button(
                            onClick = {
                                activeJob?.cancel()
                                activeJob = null
                                running = false
                                logs.add("[STOPPED] Build cancelled by user.")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF3B5C))
                        ) { Text("STOP", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    }
                    TextButton(onClick = onDismiss) { Text("✕", color = Color.White, fontSize = 16.sp) }
                }
            }

            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("Koi bhi App Idea (billing, quiz, POS, game, etc.)") },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFF00E5FF), unfocusedBorderColor = Color(0xFF20395C)
                )
            )
            Spacer(Modifier.height(8.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (running || prompt.isBlank()) return@Button
                        running = true
                        logs.clear()
                        logs.add("$ jarvis-cloud-apk build --async --prompt=\"${prompt.take(40)}\"")
                        logs.add("[1/5] Starting async AI build job on Render...")
                        activeJob = scope.launch {
                            val res = runAsyncCloudBuildApk(
                                ctx = ctx,
                                prompt = prompt,
                                onLog = { msg -> logs.add(msg) }
                            )
                            res.onSuccess { (fileName, appName) ->
                                logs.add("[OK] Custom app generated: $appName")
                                logs.add("[4/5] Saved zip to Downloads/$fileName")
                                val cmd = "rm -rf ~/jarvis_gen_app && mkdir -p ~/jarvis_gen_app && unzip -o ~/storage/downloads/$fileName -d ~/jarvis_gen_app && APP_D=\$(find ~/jarvis_gen_app -maxdepth 2 -name settings.gradle.kts | head -n 1 | xargs dirname) && cd \"\$APP_D\" && git init && git branch -M main && git add . && git commit -m \"Generated: $appName\" && gh repo create shubhamrevatkar33-stack/JarvisApps --public --source=. --remote=origin --push || (git remote add origin https://github.com/shubhamrevatkar33-stack/JarvisApps.git 2>/dev/null; git push -f origin main) && sleep 6 && gh run watch --repo shubhamrevatkar33-stack/JarvisApps"
                                logs.add("[5/5] Sending GitHub Actions Cloud Build to Termux...")
                                val sent = runTermuxCommand(ctx, cmd)
                                if (sent) {
                                    logs.add("[OK] Termux launched! GitHub Actions builds your APK in ~90s.")
                                    logs.add("[OK] Download APK from GitHub > JarvisApps > Actions > Artifacts!")
                                } else {
                                    logs.add("[INFO] Termux permission off — zip is ready in Downloads/$fileName")
                                }
                            }.onFailure { err ->
                                logs.add("[ERROR] ${err.message}")
                                logs.add("[TIP] Push Backend v18.0 ASYNC zip to Render if /build-apk/start returns 404.")
                            }
                            running = false
                            activeJob = null
                        }
                    },
                    enabled = !running,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E676))
                ) { Text("CLOUD BUILD", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp) }

                Button(
                    onClick = {
                        logs.add("$ jarvis-termux ping")
                        val sent = runTermuxCommand(
                            ctx,
                            "echo 'JARVIS Termux Bridge OK for: ${prompt.replace("'", "")}'; ls -lh ~/storage/downloads/JarvisApp_*.zip 2>/dev/null | head -n 3"
                        )
                        logs.add(if (sent) "[OK] Termux invoked! Check Termux window." else "[INFO] Enable Termux RUN_COMMAND permission first.")
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00A8E8))
                ) { Text("TERMUX TEST", fontWeight = FontWeight.Bold, fontSize = 11.sp) }
            }

            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFF02060C), RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFF1A3A5A), RoundedCornerShape(12.dp))
                    .padding(12.dp)
                    .verticalScroll(scrollState)
            ) {
                logs.forEach { line ->
                    Text(
                        line,
                        color = when {
                            line.startsWith("[OK]") -> Color(0xFF00E676)
                            line.startsWith("[ERROR]") || line.startsWith("[STOP") -> Color(0xFFFF4F70)
                            line.startsWith("$") -> Color(0xFF00E5FF)
                            line.startsWith("[TIP]") || line.startsWith("[INFO]") -> Color(0xFFFFD166)
                            else -> Color(0xFFC5D8EE)
                        },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }
            }
        }
    }
}

private fun runTermuxCommand(ctx: Context, bashCmd: String): Boolean {
    return runCatching {
        val i = Intent("com.termux.RUN_COMMAND").apply {
            setPackage("com.termux")
            putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/bash")
            putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arrayOf("-lc", bashCmd))
            putExtra("com.termux.RUN_COMMAND_BACKGROUND", false)
        }
        ctx.startService(i)
        true
    }.getOrDefault(false)
}

private suspend fun runAsyncCloudBuildApk(
    ctx: Context,
    prompt: String,
    onLog: (String) -> Unit
): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
    try {
        val base = JarvisPrefs.getCustomVoiceServerUrl(ctx).substringBeforeLast("/speak").trimEnd('/')
        if (base.isBlank()) return@withContext Result.failure(Exception("Backend URL missing."))

        val client = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()

        // Step 1: Start async job (returns immediately in < 0.5s when server is awake)
        val startBody = JSONObject().put("prompt", prompt).toString()
            .toRequestBody("application/json; charset=utf-8".toMediaType())
        val startReq = Request.Builder().url("$base/build-apk/start").post(startBody).build()

        val jobId = client.newCall(startReq).execute().use { r ->
            if (!r.isSuccessful) {
                return@withContext Result.failure(
                    Exception("Start failed HTTP ${r.code} (deploy Backend v18.0 ASYNC)")
                )
            }
            val json = JSONObject(r.body?.string() ?: "{}")
            json.optString("job_id", "")
        }

        if (jobId.isBlank()) {
            return@withContext Result.failure(Exception("Server did not return a valid job_id."))
        }

        withContext(Dispatchers.Main) {
            onLog("[2/5] Job queued ($jobId). AI building custom app...")
        }

        // Step 2: Poll status every 2 seconds (up to 90 polls = 3 min max)
        var lastStep = ""
        var finalAppName = "JarvisApp"
        var finalFilename = "JarvisApp_${jobId}.zip"
        var ready = false

        for (attempt in 1..90) {
            delay(2000L)
            val statusReq = Request.Builder().url("$base/build-apk/status/$jobId").get().build()
            val statusJson = try {
                client.newCall(statusReq).execute().use { r ->
                    if (!r.isSuccessful) null else JSONObject(r.body?.string() ?: "{}")
                }
            } catch (_: Exception) {
                null
            } ?: continue

            val state = statusJson.optString("state", "")
            val step = statusJson.optString("step", "")
            if (step.isNotBlank() && step != lastStep) {
                lastStep = step
                withContext(Dispatchers.Main) { onLog("  -> $step") }
            }

            when (state) {
                "DONE" -> {
                    finalAppName = statusJson.optString("app_name").ifBlank { "JarvisApp" }
                    finalFilename = statusJson.optString("filename").ifBlank { "JarvisApp_${jobId}.zip" }
                    ready = true
                    break
                }
                "ERROR" -> {
                    return@withContext Result.failure(Exception(step.ifBlank { "Build failed on server." }))
                }
            }
        }

        if (!ready) {
            return@withContext Result.failure(Exception("Build timed out after 3 minutes. Please retry."))
        }

        // Step 3: Download generated Android Gradle + GitHub Actions zip
        withContext(Dispatchers.Main) {
            onLog("[3/5] Downloading $finalFilename...")
        }
        val dlReq = Request.Builder().url("$base/build-apk/download/$jobId").get().build()
        client.newCall(dlReq).execute().use { r ->
            if (!r.isSuccessful) {
                return@withContext Result.failure(Exception("Download failed HTTP ${r.code}"))
            }
            val bytes = r.body?.bytes() ?: return@withContext Result.failure(Exception("Empty zip returned"))
            val appName = r.header("X-App-Name") ?: finalAppName
            val disp = r.header("Content-Disposition") ?: ""
            val fn = Regex("filename=\"([^\"]+)\"").find(disp)?.groupValues?.get(1) ?: finalFilename
            saveToDownloads(ctx, fn, bytes)
            Result.success(fn to appName)
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}

private fun saveToDownloads(ctx: Context, fileName: String, bytes: ByteArray) {
    if (Build.VERSION.SDK_INT >= 29) {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, "application/zip")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        }
        val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        if (uri != null) {
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            return
        }
    }
    val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
    dir.mkdirs()
    FileOutputStream(File(dir, fileName)).use { it.write(bytes) }
}
