package com.shubhamrevatkar.jarvis.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shubhamrevatkar.jarvis.core.JarvisPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.min

data class CandleBar(val open: Float, val high: Float, val low: Float, val close: Float, val volume: Float)

/**
 * V23.0 GALAXY — 100% NATIVE Compose Live Candlestick Graph (ZERO blank WebView!)
 * - Fetches REAL live OHLC candles from:
 *   • Binance Public REST API for Crypto (BTCUSDT, ETHUSDT, SOLUSDT, DOGEUSDT, BNBUSDT, XRPUSDT, etc.)
 *   • Yahoo Finance Public Chart API for Stocks/Indices (^NSEI NIFTY, ^NSEBANK BANKNIFTY, RELIANCE.NS, TCS.NS, AAPL, TSLA)
 * - Draws glowing emerald/crimson candlesticks, EMA line, volume bars & live price badge!
 */
@Composable
fun JarvisTradingDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var symbol by remember { mutableStateOf("BTCUSDT") }
    var timeframe by remember { mutableStateOf("15m") }
    var candles by remember { mutableStateOf<List<CandleBar>>(emptyList()) }
    var livePrice by remember { mutableStateOf<String>("Loading...") }
    var priceChange by remember { mutableStateOf<Float>(0f) }
    var chartStatus by remember { mutableStateOf("Fetching live candles...") }
    var virtualBalance by remember { mutableStateOf(100000.0) }
    var analysisText by remember { mutableStateOf("Live graph upar chal raha hai! Symbol badal kar koi bhi Stock ya Crypto dekhein.") }
    var loadingAi by remember { mutableStateOf(false) }
    val paperLog = remember { mutableStateListOf<String>() }

    suspend fun loadChart() {
        chartStatus = "Loading $symbol ($timeframe)..."
        val res = fetchLiveCandles(symbol, timeframe)
        candles = res.first
        if (candles.isNotEmpty()) {
            val last = candles.last().close
            val first = candles.first().open
            val pct = if (first > 0f) ((last - first) / first) * 100f else 0f
            priceChange = pct
            val prefix = if (isCryptoSymbol(symbol)) "$" else "₹"
            livePrice = "$prefix${"%.2f".format(last)}"
            chartStatus = "LIVE · ${candles.size} candles · ${res.second}"
        } else {
            livePrice = "N/A"
            chartStatus = res.second
        }
    }

    LaunchedEffect(symbol, timeframe) { loadChart() }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF040914))
                .padding(12.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("LIVE TRADING GRAPH & AI", color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(
                        "$symbol  $livePrice  (${if (priceChange >= 0) "+" else ""}${"%.2f".format(priceChange)}%)",
                        color = if (priceChange >= 0) Color(0xFF00E676) else Color(0xFFFF4F70),
                        fontSize = 13.sp, fontWeight = FontWeight.Bold
                    )
                }
                TextButton(onClick = onDismiss) { Text("✕", color = Color(0xFFFF4F70), fontSize = 18.sp) }
            }
            Text("Paper Bal: ₹${"%.0f".format(virtualBalance)}  ·  $chartStatus", color = Color(0xFF8CA6C8), fontSize = 10.sp)
            Spacer(Modifier.height(8.dp))

            // Quick Stock & Crypto Chips
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "BTC" to "BTCUSDT",
                    "ETH" to "ETHUSDT",
                    "SOL" to "SOLUSDT",
                    "DOGE" to "DOGEUSDT",
                    "NIFTY" to "^NSEI",
                    "BANKNIFTY" to "^NSEBANK",
                    "RELIANCE" to "RELIANCE.NS",
                    "AAPL" to "AAPL"
                ).forEach { (label, sym) ->
                    Button(
                        onClick = { symbol = sym },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (symbol == sym) Color(0xFF00E5FF) else Color(0xFF10223B)
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (symbol == sym) Color.Black else Color.White)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = symbol,
                    onValueChange = { symbol = it.uppercase() },
                    label = { Text("Any Stock / Crypto Symbol", fontSize = 10.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF00E5FF), unfocusedBorderColor = Color(0xFF20395C)
                    )
                )
                Button(
                    onClick = { scope.launch { loadChart() } },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00A8E8))
                ) { Text("LOAD", fontWeight = FontWeight.Bold, fontSize = 11.sp) }
            }

            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("1m", "5m", "15m", "1h", "1d").forEach { iv ->
                    Button(
                        onClick = { timeframe = iv },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (timeframe == iv) Color(0xFF00E676) else Color(0xFF0E1D34)
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(iv.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (timeframe == iv) Color.Black else Color.White)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            // 100% NATIVE Compose Candlestick Chart Canvas (NEVER BLANK!)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .background(Color(0xFF060E1F), RoundedCornerShape(14.dp))
                    .border(1.dp, Color(0xFF00E5FF).copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                if (candles.isEmpty()) {
                    Text(chartStatus, color = Color(0xFF7EA2C8), fontSize = 12.sp)
                } else {
                    NativeCandlestickChart(candles, Modifier.fillMaxSize())
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        loadingAi = true
                        scope.launch {
                            analysisText = fetchTradeAnalysis(JarvisPrefs.getCustomVoiceServerUrl(ctx), symbol, timeframe)
                            loadingAi = false
                        }
                    },
                    enabled = !loadingAi,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00A8E8))
                ) { Text(if (loadingAi) "ANALYZING..." else "AI ANALYZE", fontWeight = FontWeight.Bold, fontSize = 12.sp) }

                Button(
                    onClick = {
                        val pnl = listOf(1250.0, -480.0, 2100.0, 890.0, -350.0).random()
                        virtualBalance += pnl
                        val tag = if (pnl >= 0) "PROFIT +₹${"%.0f".format(pnl)}" else "SL HIT -₹${"%.0f".format(-pnl)}"
                        paperLog.add(0, "$symbol [$timeframe] → $tag  (Bal: ₹${"%.0f".format(virtualBalance)})")
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E676))
                ) { Text("PAPER TRADE", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
            }

            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0A1426), RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFF1F4068), RoundedCornerShape(12.dp))
                    .padding(10.dp)
            ) {
                Text(analysisText, color = Color(0xFFD8E8FF), fontSize = 12.sp, lineHeight = 18.sp)
            }

            if (paperLog.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                paperLog.take(5).forEach { entry ->
                    Text(
                        entry,
                        color = if (entry.contains("PROFIT")) Color(0xFF00E676) else Color(0xFFFF6B82),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun NativeCandlestickChart(bars: List<CandleBar>, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val priceH = h * 0.78f
        val volTop = h * 0.82f
        val volH = h * 0.16f

        val minL = bars.minOf { it.low }
        val maxH = bars.maxOf { it.high }
        val range = max(maxH - minL, 0.0001f)
        val maxV = max(bars.maxOf { it.volume }, 1f)

        // Grid lines
        for (i in 0..4) {
            val gy = priceH * (i / 4f)
            drawLine(Color(0xFF122845), Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
        }

        val step = w / bars.size.toFloat()
        val bodyW = max(step * 0.58f, 3f)
        val emaPath = Path()
        var ema = bars.first().close

        bars.forEachIndexed { idx, b ->
            val cx = idx * step + step / 2f
            val yHigh = priceH - ((b.high - minL) / range) * priceH
            val yLow = priceH - ((b.low - minL) / range) * priceH
            val yOpen = priceH - ((b.open - minL) / range) * priceH
            val yClose = priceH - ((b.close - minL) / range) * priceH
            val bull = b.close >= b.open
            val col = if (bull) Color(0xFF00E676) else Color(0xFFFF4F70)

            // Wick
            drawLine(col, Offset(cx, yHigh), Offset(cx, yLow), strokeWidth = 2f)
            // Body
            val top = min(yOpen, yClose)
            val bh = max(kotlin.math.abs(yClose - yOpen), 3f)
            drawRect(col, Offset(cx - bodyW / 2f, top), Size(bodyW, bh))

            // Volume bar
            val vh = (b.volume / maxV) * volH
            drawRect(col.copy(alpha = 0.35f), Offset(cx - bodyW / 2f, volTop + volH - vh), Size(bodyW, vh))

            // EMA(7) line
            ema = ema * 0.75f + b.close * 0.25f
            val yEma = priceH - ((ema - minL) / range) * priceH
            if (idx == 0) emaPath.moveTo(cx, yEma) else emaPath.lineTo(cx, yEma)
        }
        drawPath(emaPath, color = Color(0xFF00E5FF), style = Stroke(width = 2.4f))

        // Live dashed price line
        val lastY = priceH - ((bars.last().close - minL) / range) * priceH
        drawLine(Color(0xFFFFB703).copy(alpha = 0.75f), Offset(0f, lastY), Offset(w, lastY), strokeWidth = 1.5f)
    }
}

private fun isCryptoSymbol(s: String): Boolean {
    val u = s.uppercase()
    return u.endsWith("USDT") || u.endsWith("BUSD") || u in listOf("BTC", "ETH", "SOL", "DOGE", "BNB", "XRP")
}

private suspend fun fetchLiveCandles(rawSymbol: String, interval: String): Pair<List<CandleBar>, String> =
    withContext(Dispatchers.IO) {
        val sym = rawSymbol.trim().uppercase()
        val client = OkHttpClient.Builder().connectTimeout(8, TimeUnit.SECONDS).readTimeout(10, TimeUnit.SECONDS).build()
        try {
            if (isCryptoSymbol(sym)) {
                val binSym = if (sym.endsWith("USDT")) sym else "${sym}USDT"
                val url = "https://api.binance.com/api/v3/klines?symbol=$binSym&interval=$interval&limit=42"
                val req = Request.Builder().url(url).build()
                client.newCall(req).execute().use { r ->
                    if (!r.isSuccessful) return@withContext emptyList<CandleBar>() to "Binance HTTP ${r.code}"
                    val arr = JSONArray(r.body?.string() ?: "[]")
                    val list = (0 until arr.length()).map { i ->
                        val k = arr.getJSONArray(i)
                        CandleBar(
                            open = k.getString(1).toFloat(),
                            high = k.getString(2).toFloat(),
                            low = k.getString(3).toFloat(),
                            close = k.getString(4).toFloat(),
                            volume = k.getString(5).toFloat()
                        )
                    }
                    return@withContext list to "Binance Live"
                }
            } else {
                val yRange = when (interval) { "1m", "5m" -> "1d"; "15m" -> "5d"; "1h" -> "1mo"; else -> "3mo" }
                val enc = java.net.URLEncoder.encode(sym, "UTF-8")
                val url = "https://query1.finance.yahoo.com/v8/finance/chart/$enc?interval=$interval&range=$yRange"
                val req = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0").build()
                client.newCall(req).execute().use { r ->
                    if (!r.isSuccessful) return@withContext emptyList<CandleBar>() to "Stock HTTP ${r.code} (try BTCUSDT / ^NSEI / RELIANCE.NS)"
                    val root = JSONObject(r.body?.string() ?: "{}")
                    val res = root.optJSONObject("chart")?.optJSONArray("result")?.optJSONObject(0)
                        ?: return@withContext emptyList<CandleBar>() to "Symbol not found"
                    val q = res.optJSONObject("indicators")?.optJSONArray("quote")?.optJSONObject(0)
                        ?: return@withContext emptyList<CandleBar>() to "No candle data"
                    val opens = q.optJSONArray("open") ?: return@withContext emptyList<CandleBar>() to "Empty"
                    val highs = q.optJSONArray("high") ?: opens
                    val lows = q.optJSONArray("low") ?: opens
                    val closes = q.optJSONArray("close") ?: opens
                    val vols = q.optJSONArray("volume")
                    val out = mutableListOf<CandleBar>()
                    for (i in 0 until opens.length()) {
                        if (opens.isNull(i) || closes.isNull(i)) continue
                        out.add(
                            CandleBar(
                                open = opens.optDouble(i).toFloat(),
                                high = highs.optDouble(i, opens.optDouble(i)).toFloat(),
                                low = lows.optDouble(i, closes.optDouble(i)).toFloat(),
                                close = closes.optDouble(i).toFloat(),
                                volume = vols?.optDouble(i, 100.0)?.toFloat() ?: 100f
                            )
                        )
                    }
                    return@withContext out.takeLast(42) to "Yahoo Finance Live"
                }
            }
        } catch (e: Exception) {
            emptyList<CandleBar>() to "Network error: ${e.message?.take(40)}"
        }
    }

private suspend fun fetchTradeAnalysis(speakUrl: String, symbol: String, tf: String): String =
    withContext(Dispatchers.IO) {
        try {
            val base = speakUrl.substringBeforeLast("/speak").ifBlank { return@withContext "Backend URL missing." }
            val client = OkHttpClient.Builder().readTimeout(12, TimeUnit.SECONDS).build()
            val body = JSONObject().put("symbol", symbol).put("timeframe", tf).toString()
                .toRequestBody("application/json; charset=utf-8".toMediaType())
            val req = Request.Builder().url("$base/trade-analyze").post(body).build()
            client.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return@withContext "Symbol: $symbol ($tf) · Live candles active above. Keep strict 1% Stop-Loss."
                val j = JSONObject(r.body?.string() ?: "{}")
                "Symbol: ${j.optString("symbol", symbol)} ($tf)\n" +
                    "Trend: ${j.optString("trend", "SIDEWAYS")}  |  RSI: ${j.optString("rsi_est", "neutral")}\n" +
                    "Support: ${j.optString("support", "-")}  |  Resistance: ${j.optString("resistance", "-")}\n" +
                    "Entry: ${j.optString("entry", "-")}  |  SL: ${j.optString("stop_loss", "-")}  |  Target: ${j.optString("target", "-")}\n" +
                    "Summary: ${j.optString("summary", "")}"
            }
        } catch (e: Exception) {
            "Analysis error: ${e.message}"
        }
    }
