package com.shubhamrevatkar.jarvis.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.json.JSONArray
import org.json.JSONObject

data class BoardTask(val id: Long, val title: String, val done: Boolean)

object JarvisWhiteboardStore {
    private const val PREF = "jarvis_v22_whiteboard"
    private const val KEY = "tasks_json"

    fun load(ctx: Context): List<BoardTask> {
        val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                BoardTask(o.getLong("id"), o.getString("t"), o.optBoolean("d", false))
            }
        } catch (_: Throwable) { emptyList() }
    }

    fun save(ctx: Context, items: List<BoardTask>) {
        val arr = JSONArray()
        items.forEach { t ->
            arr.put(JSONObject().put("id", t.id).put("t", t.title).put("d", t.done))
        }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }

    fun addTask(ctx: Context, title: String) {
        val clean = title.trim()
        if (clean.isBlank()) return
        val list = load(ctx).toMutableList()
        list.add(0, BoardTask(System.currentTimeMillis(), clean, false))
        save(ctx, list)
    }

    /**
     * Selective bulk mark-done: "<keepKeyword> ko chhodkar baaki sab done kar do" (Link #25!)
     */
    fun markAllDoneExcept(ctx: Context, keepKeyword: String): Int {
        val kw = keepKeyword.trim().lowercase()
        var marked = 0
        val updated = load(ctx).map { t ->
            if (!t.done && (kw.isBlank() || !t.title.lowercase().contains(kw))) {
                marked++
                t.copy(done = true)
            } else t
        }
        save(ctx, updated)
        return marked
    }
}

/**
 * Link #25 (WMn3UKLlBlE) — Visual Whiteboard for Pending Tasks & Reminders
 */
@Composable
fun JarvisWhiteboardDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var tasks by remember { mutableStateOf(JarvisWhiteboardStore.load(ctx)) }
    var draft by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF040914))
                .padding(14.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("WHITEBOARD · TASKS & REMINDERS", color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    val pending = tasks.count { !it.done }
                    Text("Pending: $pending · Total: ${tasks.size}", color = Color(0xFF8CA5C5), fontSize = 12.sp)
                }
                TextButton(onClick = onDismiss) { Text("✕", color = Color(0xFFFF4F70), fontSize = 18.sp) }
            }

            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text("Naya task / reminder likhein") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF00E5FF), unfocusedBorderColor = Color(0xFF1F385C)
                    )
                )
                Button(
                    onClick = {
                        if (draft.isNotBlank()) {
                            JarvisWhiteboardStore.addTask(ctx, draft)
                            tasks = JarvisWhiteboardStore.load(ctx)
                            draft = ""
                        }
                    },
                    modifier = Modifier.align(Alignment.CenterVertically).height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E676))
                ) { Text("ADD", color = Color.Black, fontWeight = FontWeight.Bold) }
            }

            Spacer(Modifier.height(10.dp))
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFF0A1424), RoundedCornerShape(14.dp))
                    .border(1.dp, Color(0xFF1B3A5E), RoundedCornerShape(14.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (tasks.isEmpty()) {
                    item {
                        Text(
                            "Whiteboard khali hai! Upar naya task add karein ya bolein: 'Whiteboard pe likho YouTube upload'",
                            color = Color(0xFF6B85AA),
                            fontSize = 13.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                items(tasks, key = { it.id }) { t ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (t.done) Color(0xFF0D201A) else Color(0xFF0E1D34), RoundedCornerShape(10.dp))
                            .border(1.dp, if (t.done) Color(0xFF00E676).copy(alpha = 0.45f) else Color(0xFF214068), RoundedCornerShape(10.dp))
                            .clickable {
                                tasks = tasks.map { if (it.id == t.id) it.copy(done = !it.done) else it }
                                JarvisWhiteboardStore.save(ctx, tasks)
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            if (t.done) "✓  ${t.title}" else "○  ${t.title}",
                            color = if (t.done) Color(0xFF00E676) else Color.White,
                            textDecoration = if (t.done) TextDecoration.LineThrough else TextDecoration.None,
                            fontSize = 14.sp,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            tasks = tasks.filterNot { it.id == t.id }
                            JarvisWhiteboardStore.save(ctx, tasks)
                        }) { Text("✕", color = Color(0xFFFF4F70)) }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        JarvisWhiteboardStore.markAllDoneExcept(ctx, "")
                        tasks = JarvisWhiteboardStore.load(ctx)
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00A8E8))
                ) { Text("Mark All Done", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                Button(
                    onClick = {
                        tasks = tasks.filterNot { it.done }
                        JarvisWhiteboardStore.save(ctx, tasks)
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3A1E2E))
                ) { Text("Clear Done", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFF8AA0)) }
            }
        }
    }
}
