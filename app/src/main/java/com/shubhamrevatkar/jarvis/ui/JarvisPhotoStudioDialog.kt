package com.shubhamrevatkar.jarvis.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shubhamrevatkar.jarvis.core.JarvisPhotoStudio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * JARVIS & LISA V27.0 — AI Photo Studio Dialog
 * Generate any wallpaper/deity/art or pick own photo for cinematic editing.
 */
@Composable
fun JarvisPhotoStudioDialog(
    initialPrompt: String = "",
    onSpeakStatus: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var prompt by remember { mutableStateOf(initialPrompt) }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var resultBmp by remember { mutableStateOf<Bitmap?>(null) }
    var statusMsg by remember { mutableStateOf("Koi bhi wallpaper/photo describe karo ya apni photo cinematic edit karo.") }
    var busy by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            pickedUri = uri
            statusMsg = "Photo select ho gayi! Ab edit style likho aur Generate dabao."
        }
    }

    val presets = listOf(
        "Cinematic Edit" to "Enhance this photo into a dramatic 4K cinematic portrait with moody volumetric lighting, crisp sharpness, film color grading",
        "Devta / Divine" to "Ultra detailed majestic Hindu deity divine wallpaper, glowing golden aura, dramatic cosmic clouds, 4K cinematic digital art",
        "4K Wallpaper" to "Futuristic glowing neon dark cyberpunk 4K mobile wallpaper, ultra crisp reflections, volumetric lighting",
        "Royal Studio" to "Royal studio portrait lighting, shallow depth of field, warm rim light, crisp DSLR bokeh background"
    )

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF040914))
                .padding(14.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("🎨 AI PHOTO STUDIO", color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                TextButton(onClick = onDismiss) { Text("✕", color = Color(0xFFFF4F70), fontSize = 18.sp) }
            }
            Text("Generate Wallpaper / Devta Art  ·  Cinematic Photo Edit", color = Color(0xFF8AA8C7), fontSize = 11.sp)
            Spacer(Modifier.height(10.dp))

            // Quick Style Chips
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { (label, p) ->
                    Button(
                        onClick = { prompt = p },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0E253D)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(label, color = Color(0xFF00E5FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("Kaisi photo banani ya edit karni hai?") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFF00E5FF),
                    unfocusedBorderColor = Color(0xFF1F385C)
                )
            )

            Spacer(Modifier.height(10.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { picker.launch("image/*") },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1C3554))
                ) {
                    Text(if (pickedUri != null) "✓ Photo Ready" else "📁 Pick Photo", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                if (pickedUri != null) {
                    TextButton(onClick = { pickedUri = null; statusMsg = "Selected photo hata di." }) {
                        Text("Clear", color = Color(0xFFFF7A90), fontSize = 12.sp)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Button(
                enabled = !busy && prompt.isNotBlank(),
                onClick = {
                    busy = true
                    statusMsg = "Photo ban rahi hai... ruk jao Boss!"
                    scope.launch {
                        val res = withContext(Dispatchers.IO) {
                            JarvisPhotoStudio.generateOrEdit(ctx, prompt, pickedUri)
                        }
                        busy = false
                        statusMsg = res.message
                        if (res.bitmap != null) resultBmp = res.bitmap
                        onSpeakStatus(res.message)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF))
            ) {
                if (busy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.Black, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    if (busy) "Generating..." else if (pickedUri != null) "✨ Cinematic Edit & Save" else "✨ Generate Photo & Save",
                    color = Color.Black,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(10.dp))
            Text(statusMsg, color = Color(0xFFD6E6FA), fontSize = 12.sp)

            resultBmp?.let { bmp ->
                Spacer(Modifier.height(12.dp))
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Generated AI Photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.5.dp, Color(0xFF00E5FF), RoundedCornerShape(14.dp))
                )
            }
        }
    }
}
