package com.shubhamrevatkar.jarvis.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shubhamrevatkar.jarvis.core.JarvisLocationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.math.*

private data class GeoPin(
    val name: String,
    val lat: Double,
    val lon: Double,
    val color: Color = Color(0xFF00E5FF)
)

private data class StateRegion(
    val name: String,
    val code: String,
    val lat: Double,
    val lon: Double,
    val cities: List<GeoPin>
)

/**
 * V24.0 FINAL — High-Detail 3D Earth Globe (India + New Zealand + Interactive Drill-Down Zoom!)
 * - Proper right-handed geographic projection (NO mirror flip, India dead-center by default!).
 * - High-detail recognizable outlines: India (Emerald), Sri Lanka, New Zealand (N & S Islands),
 *   Australia, Asia, Africa, Europe, North & South America.
 * - Drill-Down Zoom: World -> India -> State -> City -> Live GPS Street Map & Navigation!
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun JarvisMapGlobeDialog(
    initialQuery: String = "",
    initialTab: Int = 1, // 0 = Route Map, 1 = 3D Globe
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    var activeTab by remember { mutableStateOf(initialTab) }
    var zoomLevel by remember { mutableIntStateOf(0) } // 0 = World, 1 = India, 2 = State
    var selectedState by remember { mutableStateOf<StateRegion?>(null) }

    var gpsLat by remember { mutableStateOf<Double?>(null) }
    var gpsLon by remember { mutableStateOf<Double?>(null) }
    var gpsLabel by remember { mutableStateOf("Locating GPS...") }

    val parsedPair = remember(initialQuery) {
        val q = initialQuery.trim()
        val parts = q.split(Regex("""\s+(to|se|से|तक|->|—)\s+""", RegexOption.IGNORE_CASE))
        if (parts.size >= 2) parts[0].trim() to parts.last().trim()
        else "" to if (q.equals("My Location", true)) "" else q
    }

    var fromPlace by remember { mutableStateOf(parsedPair.first) }
    var toPlace by remember { mutableStateOf(parsedPair.second) }
    var triggerKey by remember { mutableIntStateOf(0) }

    var ptA by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var ptB by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var routeInfo by remember { mutableStateOf("Live GPS ready — tap India, New Zealand, State or City!") }

    val indianStates = remember {
        listOf(
            StateRegion(
                "Madhya Pradesh", "MP", 22.97, 78.65,
                listOf(
                    GeoPin("Sausar", 21.64, 78.74, Color(0xFF00E676)),
                    GeoPin("Mohgaon", 21.66, 78.72, Color(0xFF00E676)),
                    GeoPin("Chhindwara", 22.06, 78.94),
                    GeoPin("Bhopal", 23.26, 77.41, Color(0xFFFFB703)),
                    GeoPin("Indore", 22.72, 75.86),
                    GeoPin("Jabalpur", 23.18, 79.98),
                    GeoPin("Gwalior", 26.22, 78.18)
                )
            ),
            StateRegion(
                "Maharashtra", "MH", 19.75, 75.71,
                listOf(
                    GeoPin("Nagpur", 21.15, 79.09, Color(0xFF00E676)),
                    GeoPin("Mumbai", 19.08, 72.88, Color(0xFFFFB703)),
                    GeoPin("Pune", 18.52, 73.86),
                    GeoPin("Nashik", 20.00, 73.79),
                    GeoPin("Wardha", 20.75, 78.60)
                )
            ),
            StateRegion(
                "Delhi", "DL", 28.61, 77.21,
                listOf(
                    GeoPin("New Delhi", 28.61, 77.21, Color(0xFFFFB703)),
                    GeoPin("Noida", 28.54, 77.39),
                    GeoPin("Gurugram", 28.46, 77.03)
                )
            ),
            StateRegion(
                "Uttar Pradesh", "UP", 26.85, 80.95,
                listOf(
                    GeoPin("Lucknow", 26.85, 80.95, Color(0xFFFFB703)),
                    GeoPin("Varanasi", 25.32, 82.97),
                    GeoPin("Agra", 27.18, 78.01),
                    GeoPin("Kanpur", 26.45, 80.33)
                )
            ),
            StateRegion(
                "Gujarat", "GJ", 22.26, 71.19,
                listOf(
                    GeoPin("Ahmedabad", 23.02, 72.57, Color(0xFFFFB703)),
                    GeoPin("Surat", 21.17, 72.83),
                    GeoPin("Rajkot", 22.30, 70.80)
                )
            ),
            StateRegion(
                "Rajasthan", "RJ", 27.02, 74.22,
                listOf(
                    GeoPin("Jaipur", 26.91, 75.79, Color(0xFFFFB703)),
                    GeoPin("Udaipur", 24.59, 73.71),
                    GeoPin("Jodhpur", 26.24, 73.02)
                )
            ),
            StateRegion(
                "Karnataka", "KA", 15.32, 75.71,
                listOf(
                    GeoPin("Bengaluru", 12.97, 77.59, Color(0xFFFFB703)),
                    GeoPin("Mysuru", 12.30, 76.64),
                    GeoPin("Mangaluru", 12.91, 74.86)
                )
            ),
            StateRegion(
                "Tamil Nadu", "TN", 11.13, 78.66,
                listOf(
                    GeoPin("Chennai", 13.08, 80.27, Color(0xFFFFB703)),
                    GeoPin("Coimbatore", 11.02, 76.96),
                    GeoPin("Madurai", 9.93, 78.12)
                )
            )
        )
    }

    LaunchedEffect(Unit) {
        val loc = JarvisLocationHelper.fetchLiveLocation(ctx)
        if (loc != null) {
            gpsLat = loc.latitude
            gpsLon = loc.longitude
            val name = JarvisLocationHelper.reverseGeocode(ctx, loc.latitude, loc.longitude)
            gpsLabel = name
            ptA = loc.latitude to loc.longitude
            if (fromPlace.isBlank()) fromPlace = name
            routeInfo = "Live GPS: $name (${"%.4f".format(loc.latitude)}, ${"%.4f".format(loc.longitude)})"
            triggerKey++
        } else {
            gpsLabel = "GPS OFF"
            routeInfo = "Turn on phone Location/GPS for live tracking!"
        }
    }

    // Native Kotlin smart geocoding + closest-pair distance calculation
    LaunchedEffect(triggerKey) {
        if (triggerKey == 0) return@LaunchedEffect
        val gps = if (gpsLat != null && gpsLon != null) gpsLat!! to gpsLon!! else null
        val isFromGps = fromPlace.isBlank() || fromPlace.equals("GPS OFF", true) ||
            fromPlace.equals("My Location", true) || fromPlace.equals(gpsLabel, true)
        val aList = if (isFromGps && gps != null) listOf(gps) else fetchGeoCandidates(fromPlace)
        val bList = if (toPlace.isNotBlank()) fetchGeoCandidates(toPlace) else emptyList()
        val (bestA, bestB) = pickSmartPair(aList, bList, gps)
        ptA = bestA ?: gps
        ptB = bestB
        if (ptA != null && ptB != null) {
            val road = fetchRoadDistanceAndTime(ptA!!, ptB!!)
            if (road != null) {
                routeInfo = "$fromPlace → $toPlace · Road: ${"%.1f".format(road.first)} km · ${road.second}"
            } else {
                val km = haversineKm(ptA!!.first, ptA!!.second, ptB!!.first, ptB!!.second)
                routeInfo = "$fromPlace → $toPlace · Approx: ${"%.1f".format(km)} km (offline)"
            }
        } else if (ptA != null) {
            routeInfo = "Live GPS: $gpsLabel (${"%.4f".format(ptA!!.first)}, ${"%.4f".format(ptA!!.second)})"
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF040914))
                .padding(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (activeTab == 0) "LIVE GPS ROUTE MAP" else "3D EARTH GLOBE V24",
                    color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold, fontSize = 15.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { activeTab = 0 }) {
                        Text("Route", color = if (activeTab == 0) Color(0xFF00E676) else Color.Gray, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = { activeTab = 1 }) {
                        Text("3D Globe", color = if (activeTab == 1) Color(0xFF00E676) else Color.Gray, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = onDismiss) { Text("✕", color = Color(0xFFFF4F70), fontSize = 18.sp) }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = fromPlace, onValueChange = { fromPlace = it },
                    label = { Text("From", fontSize = 11.sp) }, singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF00E5FF), unfocusedBorderColor = Color(0xFF1F385C)
                    )
                )
                OutlinedTextField(
                    value = toPlace, onValueChange = { toPlace = it },
                    label = { Text("To (Any city/village)", fontSize = 11.sp) }, singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF00E5FF), unfocusedBorderColor = Color(0xFF1F385C)
                    )
                )
                Button(
                    onClick = { triggerKey++ },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.align(Alignment.CenterVertically).height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00A8E8))
                ) { Text("GO", fontWeight = FontWeight.Bold) }
            }

            Spacer(Modifier.height(6.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF081428), RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFF00E5FF).copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text(routeInfo, color = Color(0xFFD9F3FF), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }

            if (activeTab == 1) {
                Spacer(Modifier.height(6.dp))
                // Drill-Down Zoom Chips: World -> India -> State -> City -> Street Map
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GlobeZoomChip("🌍 World", zoomLevel == 0, Color(0xFF00E5FF)) {
                        zoomLevel = 0; selectedState = null
                        routeInfo = "World View — Drag globe or tap India / New Zealand!"
                    }
                    GlobeZoomChip("🇮🇳 India", zoomLevel == 1, Color(0xFF00E676)) {
                        zoomLevel = 1; selectedState = null
                        routeInfo = "India Zoom — Tap any State below to zoom inside!"
                    }
                    if (selectedState != null) {
                        GlobeZoomChip("📍 ${selectedState!!.code}", zoomLevel == 2, Color(0xFFFFB703)) {
                            zoomLevel = 2
                        }
                    }
                    indianStates.take(if (zoomLevel == 1) indianStates.size else 2).forEach { st ->
                        if (selectedState?.name != st.name) {
                            GlobeZoomChip(st.code, false, Color(0xFF38BDF8)) {
                                selectedState = st
                                zoomLevel = 2
                                routeInfo = "${st.name} Zoom — Tap a city to open Live Street Map!"
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (activeTab == 1) {
                    when {
                        zoomLevel == 2 && selectedState != null -> {
                            StateDetailCanvas(
                                state = selectedState!!,
                                onBackToIndia = { zoomLevel = 1; selectedState = null },
                                onSelectCity = { city ->
                                    toPlace = "${city.name}, ${selectedState!!.name}"
                                    ptB = city.lat to city.lon
                                    activeTab = 0
                                    triggerKey++
                                }
                            )
                        }
                        zoomLevel == 1 -> {
                            IndiaDrillDownCanvas(
                                states = indianStates,
                                gpsLat = gpsLat,
                                gpsLon = gpsLon,
                                onBackToWorld = { zoomLevel = 0 },
                                onSelectState = { st ->
                                    selectedState = st
                                    zoomLevel = 2
                                    routeInfo = "${st.name} Zoom — Tap any city pin!"
                                }
                            )
                        }
                        else -> {
                            Native3DEarthGlobe(
                                ptA = ptA,
                                ptB = ptB,
                                onTapIndia = {
                                    zoomLevel = 1
                                    routeInfo = "India Zoom — Tap any State (MP, MH, DL, UP, GJ, RJ, KA, TN)!"
                                },
                                onFocusText = { txt -> routeInfo = txt },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                } else {
                    val mapHtml = remember(ptA, ptB, fromPlace, toPlace) { buildLeafletHtml(ptA, ptB, fromPlace, toPlace) }
                    AndroidView(
                        factory = { c ->
                            WebView(c).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                webViewClient = WebViewClient()
                                setBackgroundColor(android.graphics.Color.parseColor("#040914"))
                            }
                        },
                        update = { wv -> wv.loadDataWithBaseURL("https://unpkg.com/", mapHtml, "text/html", "utf-8", null) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (gpsLat != null) "GPS: ${"%.4f".format(gpsLat)}, ${"%.4f".format(gpsLon)}" else "GPS OFF",
                    color = if (gpsLat != null) Color(0xFF00E676) else Color(0xFFFFB703), fontSize = 11.sp
                )
                Button(
                    onClick = {
                        val dest = if (toPlace.isBlank()) gpsLabel else toPlace
                        val navUri = Uri.parse("google.navigation:q=${Uri.encode(dest)}")
                        val fallback = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(dest)}&travelmode=driving")
                        try {
                            ctx.startActivity(Intent(Intent.ACTION_VIEW, navUri).setPackage("com.google.android.apps.maps").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        } catch (_: Exception) {
                            runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, fallback).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C853)),
                    shape = RoundedCornerShape(10.dp)
                ) { Text("Start Navigation →", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun GlobeZoomChip(label: String, selected: Boolean, color: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .background(if (selected) color.copy(alpha = 0.28f) else Color(0xFF0A192E), RoundedCornerShape(10.dp))
            .border(1.dp, if (selected) color else color.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(label, color = if (selected) Color.White else color, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Native3DEarthGlobe(
    ptA: Pair<Double, Double>?,
    ptB: Pair<Double, Double>?,
    onTapIndia: () -> Unit,
    onFocusText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    // Centered on INDIA (21.6°N, 78.7°E) — NO mirror flip!
    var centerLon by remember { mutableFloatStateOf(78.7f) }
    var centerLat by remember { mutableFloatStateOf(20.0f) }
    var dragging by remember { mutableStateOf(false) }
    var autoSpin by remember { mutableStateOf(false) } // Stay locked on India until user drags or enables spin!

    val inf = rememberInfiniteTransition(label = "globe")
    val spinTick by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(4000, easing = LinearEasing)), label = "spin")
    val pulse by inf.animateFloat(0.65f, 1.45f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "pulse")

    LaunchedEffect(spinTick) {
        if (autoSpin && !dragging) {
            centerLon = ((centerLon - 0.35f + 540f) % 360f) - 180f
        }
    }

    // High-detail continent polygons (lat, lon)
    val continents = remember {
        listOf(
            // North America
            listOf(70 to -162, 71 to -135, 68 to -110, 62 to -92, 54 to -79, 49 to -64, 44 to -66, 40 to -74, 32 to -81, 25 to -80, 29 to -90, 26 to -97, 19 to -96, 21 to -87, 14 to -84, 8 to -78, 15 to -93, 21 to -105, 31 to -114, 34 to -120, 42 to -124, 49 to -125, 58 to -136, 61 to -150, 56 to -162, 64 to -165, 70 to -162),
            // Greenland
            listOf(82 to -30, 77 to -18, 69 to -23, 60 to -44, 65 to -53, 73 to -56, 80 to -60, 82 to -30),
            // South America
            listOf(11 to -74, 10 to -62, 5 to -52, 0 to -49, -6 to -35, -14 to -39, -23 to -42, -30 to -50, -38 to -58, -46 to -66, -54 to -68, -50 to -75, -38 to -73, -24 to -70, -14 to -76, -5 to -81, 4 to -77, 11 to -74),
            // Europe
            listOf(36 to -9, 43 to -9, 44 to -2, 48 to -4, 51 to 2, 54 to 9, 57 to 10, 59 to 5, 64 to 10, 70 to 20, 70 to 30, 66 to 40, 68 to 60, 56 to 60, 47 to 42, 43 to 40, 45 to 30, 41 to 29, 38 to 24, 40 to 19, 44 to 14, 40 to 18, 38 to 15, 44 to 9, 41 to 2, 36 to -5, 36 to -9),
            // UK
            listOf(50 to -5, 54 to -3, 58 to -5, 58 to -2, 53 to 1, 51 to 1, 50 to -5),
            // Africa
            listOf(35 to -6, 37 to 10, 32 to 15, 31 to 25, 31 to 32, 22 to 37, 12 to 44, 11 to 51, 2 to 45, -5 to 39, -15 to 40, -25 to 35, -34 to 25, -34 to 18, -26 to 15, -16 to 12, -6 to 12, 4 to 9, 5 to -4, 5 to -10, 14 to -17, 23 to -16, 30 to -10, 35 to -6),
            // Madagascar
            listOf(-12 to 49, -17 to 50, -25 to 47, -24 to 44, -15 to 46, -12 to 49),
            // Asia (excluding detailed India cutout so India shines on top in Emerald)
            listOf(41 to 29, 42 to 41, 47 to 42, 56 to 60, 68 to 60, 72 to 85, 75 to 110, 72 to 140, 67 to 170, 60 to 165, 55 to 142, 46 to 138, 40 to 129, 35 to 126, 39 to 121, 31 to 122, 23 to 117, 20 to 110, 16 to 109, 10 to 106, 13 to 100, 3 to 103, 1 to 104, 6 to 100, 14 to 98, 22 to 92, 26 to 95, 29 to 88, 32 to 79, 36 to 74, 34 to 68, 25 to 66, 25 to 57, 29 to 49, 24 to 56, 15 to 51, 12 to 44, 21 to 40, 30 to 35, 36 to 36, 37 to 27, 41 to 29),
            // Japan
            listOf(31 to 130, 35 to 136, 38 to 141, 43 to 145, 43 to 141, 36 to 135, 31 to 130),
            // Indonesia (Sumatra + Java + Borneo)
            listOf(5 to 95, -5 to 105, -6 to 104, 3 to 96, 5 to 95),
            listOf(-6 to 106, -7 to 114, -8 to 114, -7 to 106, -6 to 106),
            listOf(6 to 117, 2 to 118, -3 to 116, -2 to 110, 4 to 113, 6 to 117),
            // Australia
            listOf(-12 to 131, -12 to 137, -15 to 140, -11 to 143, -18 to 146, -25 to 153, -33 to 152, -38 to 147, -38 to 140, -35 to 136, -32 to 129, -34 to 115, -26 to 113, -20 to 119, -15 to 125, -12 to 131),
            // Tasmania
            listOf(-41 to 145, -41 to 148, -43 to 147, -43 to 145, -41 to 145)
        )
    }
    // Detailed India outline (Emerald!)
    val india = remember {
        listOf(
            35 to 74, 36 to 76, 34 to 79, 32 to 79, 30 to 81, 28 to 84, 27 to 88, 28 to 92,
            28 to 96, 26 to 95, 24 to 94, 22 to 92, 23 to 90, 22 to 89, 20 to 86, 17 to 83,
            13 to 80, 10 to 79, 8 to 77, 10 to 76, 13 to 75, 16 to 73, 19 to 73, 21 to 72,
            21 to 70, 23 to 69, 24 to 71, 27 to 70, 29 to 73, 32 to 74, 35 to 74
        )
    }
    val sriLanka = remember {
        listOf(9.8 to 80.1, 8.5 to 81.2, 6.0 to 81.2, 6.0 to 80.1, 7.8 to 79.8, 9.8 to 80.1)
    }
    // New Zealand (North Island + South Island!)
    val newZealandNorth = remember {
        listOf(-35.2 to 173.1, -36.8 to 174.8, -37.8 to 176.2, -37.7 to 178.4, -39.5 to 177.2, -41.3 to 174.8, -39.3 to 173.8, -37.0 to 174.4, -35.2 to 173.1)
    }
    val newZealandSouth = remember {
        listOf(-40.8 to 172.7, -41.3 to 174.2, -43.5 to 172.8, -45.9 to 170.5, -46.6 to 168.4, -45.5 to 166.9, -43.6 to 169.5, -41.8 to 171.6, -40.8 to 172.7)
    }

    fun proj(lat: Double, lon: Double, cx: Float, cy: Float, r: Float): Triple<Float, Float, Double> {
        val phi = lat * PI / 180.0
        val lam = (lon - centerLon.toDouble()) * PI / 180.0
        val x = cos(phi) * sin(lam) // East = RIGHT
        val y = sin(phi)            // North = UP
        val z = cos(phi) * cos(lam) // Front = +z
        val pitchRad = centerLat.toDouble() * PI / 180.0
        val cp = cos(pitchRad)
        val sp = sin(pitchRad)
        val y2 = y * cp - z * sp
        val z2 = y * sp + z * cp
        return Triple(cx + (x * r).toFloat(), cy - (y2 * r).toFloat(), z2)
    }

    Box(
        modifier = modifier
            .background(Color(0xFF020712), RoundedCornerShape(16.dp))
            .border(1.dp, Color(0xFF00E5FF).copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                    onDrag = { _, dragAmount ->
                        centerLon = ((centerLon - dragAmount.x * 0.35f + 540f) % 360f) - 180f
                        centerLat = (centerLat + dragAmount.y * 0.35f).coerceIn(-75f, 75f)
                    }
                )
            }
            .pointerInput(Unit) {
                detectTapGestures { pos ->
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val r = min(size.width, size.height) * 0.41f
                    val (ix, iy, iz) = proj(21.6, 78.7, cx, cy, r)
                    if (iz > 0.2 && hypot((pos.x - ix).toDouble(), (pos.y - iy).toDouble()) < 65.0) {
                        onTapIndia()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val r = min(size.width, size.height) * 0.41f

            // Outer atmosphere glow
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0x5500E5FF), Color.Transparent), center = Offset(cx, cy), radius = r * 1.24f),
                radius = r * 1.24f, center = Offset(cx, cy)
            )
            // Deep ocean sphere
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0xFF0E538C), Color(0xFF062140), Color(0xFF020B1A)), center = Offset(cx - r * 0.22f, cy - r * 0.22f), radius = r),
                radius = r, center = Offset(cx, cy)
            )
            // Lat/Lon grid
            for (lat in -60..60 step 20) {
                val path = Path()
                var started = false
                for (lon in -180..180 step 6) {
                    val (px, py, z) = proj(lat.toDouble(), lon.toDouble(), cx, cy, r)
                    if (z > 0) {
                        if (!started) { path.moveTo(px, py); started = true } else path.lineTo(px, py)
                    } else started = false
                }
                drawPath(path, Color(0x2600E5FF), style = Stroke(1.0f))
            }
            for (lon in -180 until 180 step 30) {
                val path = Path()
                var started = false
                for (lat in -80..80 step 6) {
                    val (px, py, z) = proj(lat.toDouble(), lon.toDouble(), cx, cy, r)
                    if (z > 0) {
                        if (!started) { path.moveTo(px, py); started = true } else path.lineTo(px, py)
                    } else started = false
                }
                drawPath(path, Color(0x2200E5FF), style = Stroke(1.0f))
            }

            fun drawPoly(pts: List<Pair<Number, Number>>, stroke: Color, fill: Color, w: Float) {
                val path = Path()
                var started = false
                var vis = 0
                for ((latN, lonN) in pts) {
                    val (px, py, z) = proj(latN.toDouble(), lonN.toDouble(), cx, cy, r)
                    if (z > -0.02) {
                        vis++
                        if (!started) { path.moveTo(px, py); started = true } else path.lineTo(px, py)
                    }
                }
                if (vis >= 3) {
                    drawPath(path, fill)
                    drawPath(path, stroke, style = Stroke(w))
                }
            }

            continents.forEach { drawPoly(it, Color(0xBB00E5FF), Color(0x660E6C8E), 2.0f) }
            drawPoly(sriLanka, Color(0xFF00E5FF), Color(0x8800B8D4), 1.8f)
            drawPoly(india, Color(0xFF00E676), Color(0x8800C853), 3.4f)
            // Highlight New Zealand clearly!
            drawPoly(newZealandNorth, Color(0xFFFFD54F), Color(0x99FFB703), 2.8f)
            drawPoly(newZealandSouth, Color(0xFFFFD54F), Color(0x99FFB703), 2.8f)

            // Pulsing Live GPS Pin A
            if (ptA != null) {
                val (ax, ay, az) = proj(ptA.first, ptA.second, cx, cy, r)
                if (az > 0.0) {
                    drawCircle(Color(0x6600E676), radius = 14f * pulse, center = Offset(ax, ay), style = Stroke(2.5f))
                    drawCircle(Color(0xFF00E676), radius = 7.5f, center = Offset(ax, ay))
                }
            }
            // Destination Pin B + Great Circle Arc
            if (ptA != null && ptB != null) {
                val arc = Path()
                var started = false
                for (i in 0..32) {
                    val t = i / 32.0
                    val lat = ptA.first + (ptB.first - ptA.first) * t
                    val lon = ptA.second + (ptB.second - ptA.second) * t
                    val (px, py, z) = proj(lat, lon, cx, cy, r)
                    val lift = (sin(t * PI) * r * 0.22).toFloat()
                    if (z > -0.05) {
                        if (!started) { arc.moveTo(px, py - lift); started = true } else arc.lineTo(px, py - lift)
                    } else started = false
                }
                drawPath(arc, Color(0xFF00E676), style = Stroke(3.2f))
                val (bx, by, bz) = proj(ptB.first, ptB.second, cx, cy, r)
                if (bz > 0.0) drawCircle(Color(0xFFFF4F70), radius = 8f, center = Offset(bx, by))
            }

            // NZ Beacon dot
            val (nzx, nzy, nzz) = proj(-41.0, 174.0, cx, cy, r)
            if (nzz > 0.05) {
                drawCircle(Color(0xFFFFD54F), radius = 5f * pulse, center = Offset(nzx, nzy), style = Stroke(2f))
            }

            drawCircle(Color(0x8800E5FF), radius = r, center = Offset(cx, cy), style = Stroke(2.5f))
        }

        // Quick-focus buttons on top of the Globe!
        Row(
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlobeZoomChip("India", false, Color(0xFF00E676)) {
                centerLat = 21.6f; centerLon = 78.7f; autoSpin = false
                onTapIndia()
            }
            GlobeZoomChip("New Zealand", false, Color(0xFFFFD54F)) {
                centerLat = -41.0f; centerLon = 174.0f; autoSpin = false
                onFocusText("Focused on New Zealand (North & South Islands highlighted in Gold!)")
            }
            GlobeZoomChip(if (autoSpin) "Pause Spin" else "Auto Spin", autoSpin, Color(0xFF00E5FF)) {
                autoSpin = !autoSpin
            }
        }

        Text(
            "Tap INDIA (Emerald) to Zoom In · Gold = New Zealand · Drag to Spin 360°",
            color = Color(0xFF8FB4D1), fontSize = 10.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp)
        )
    }
}

@Composable
private fun IndiaDrillDownCanvas(
    states: List<StateRegion>,
    gpsLat: Double?,
    gpsLon: Double?,
    onBackToWorld: () -> Unit,
    onSelectState: (StateRegion) -> Unit
) {
    val indiaOutline = remember {
        listOf(
            35.0 to 74.0, 36.2 to 76.0, 34.0 to 79.0, 32.0 to 79.0, 30.0 to 81.0,
            28.0 to 84.0, 27.3 to 88.4, 28.0 to 92.0, 28.2 to 96.2, 26.0 to 95.2,
            24.0 to 94.0, 22.0 to 92.6, 23.0 to 90.0, 22.0 to 88.8, 20.0 to 86.4,
            17.0 to 82.8, 13.0 to 80.3, 10.0 to 79.8, 8.1 to 77.5, 10.0 to 76.2,
            13.0 to 74.8, 16.0 to 73.4, 19.0 to 72.8, 21.0 to 72.6, 20.8 to 70.0,
            22.8 to 68.8, 24.4 to 71.0, 27.0 to 69.8, 29.5 to 73.0, 32.2 to 74.4, 35.0 to 74.0
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF030B18), RoundedCornerShape(16.dp))
            .border(1.dp, Color(0xFF00E676).copy(alpha = 0.5f), RoundedCornerShape(16.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pad = 34f
            val minLat = 6.0; val maxLat = 37.5
            val minLon = 67.5; val maxLon = 97.5
            fun sx(lon: Double) = pad + ((lon - minLon) / (maxLon - minLon)).toFloat() * (size.width - pad * 2)
            fun sy(lat: Double) = size.height - pad - ((lat - minLat) / (maxLat - minLat)).toFloat() * (size.height - pad * 2)

            val path = Path()
            indiaOutline.forEachIndexed { idx, (la, lo) ->
                if (idx == 0) path.moveTo(sx(lo), sy(la)) else path.lineTo(sx(lo), sy(la))
            }
            path.close()
            drawPath(path, Color(0x4400E676))
            drawPath(path, Color(0xFF00E676), style = Stroke(3.5f))

            if (gpsLat != null && gpsLon != null && gpsLat in minLat..maxLat && gpsLon in minLon..maxLon) {
                drawCircle(Color(0x5500E5FF), 22f, Offset(sx(gpsLon), sy(gpsLat)))
                drawCircle(Color(0xFF00E5FF), 8f, Offset(sx(gpsLon), sy(gpsLat)))
            }
        }

        // Interactive tappable State pins
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val w = constraints.maxWidth.toFloat()
            val h = constraints.maxHeight.toFloat()
            val pad = 34f
            val minLat = 6.0; val maxLat = 37.5
            val minLon = 67.5; val maxLon = 97.5
            states.forEach { st ->
                val x = pad + ((st.lon - minLon) / (maxLon - minLon)).toFloat() * (w - pad * 2)
                val y = h - pad - ((st.lat - minLat) / (maxLat - minLat)).toFloat() * (h - pad * 2)
                Box(
                    modifier = Modifier
                        .offset { androidx.compose.ui.unit.IntOffset((x - 42f).roundToInt(), (y - 20f).roundToInt()) }
                        .background(Color(0xDD061A2E), RoundedCornerShape(10.dp))
                        .border(1.dp, Color(0xFFFFB703), RoundedCornerShape(10.dp))
                        .clickable { onSelectState(st) }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(st.code, color = Color(0xFFFFD54F), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        GlobeZoomChip("← World", false, Color(0xFF00E5FF)) { onBackToWorld() }
        Text(
            "🇮🇳 Tap any State (MP, MH, DL, UP, GJ, RJ, KA, TN) to zoom into Cities!",
            color = Color(0xFF00E676), fontSize = 10.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp)
        )
    }
}

@Composable
private fun StateDetailCanvas(
    state: StateRegion,
    onBackToIndia: () -> Unit,
    onSelectCity: (GeoPin) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF040F1F), RoundedCornerShape(16.dp))
            .border(1.dp, Color(0xFFFFB703).copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("📍 ${state.name} (${state.code})", color = Color(0xFFFFD54F), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
            GlobeZoomChip("← India", false, Color(0xFF00E676)) { onBackToIndia() }
        }
        Text("Tap any City below to zoom into Live GPS Street Map & Directions:", color = Color(0xFFB8DAF5), fontSize = 11.sp)

        state.cities.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { city ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(Color(0xFF091B33), RoundedCornerShape(12.dp))
                            .border(1.dp, city.color.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                            .clickable { onSelectCity(city) }
                            .padding(12.dp)
                    ) {
                        Text("🏙 ${city.name}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("${"%.2f".format(city.lat)}, ${"%.2f".format(city.lon)}", color = city.color, fontSize = 10.sp)
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val dLat = (lat2 - lat1) * PI / 180.0
    val dLon = (lon2 - lon1) * PI / 180.0
    val a = sin(dLat / 2).pow(2) + cos(lat1 * PI / 180.0) * cos(lat2 * PI / 180.0) * sin(dLon / 2).pow(2)
    return 6371.0 * 2.0 * atan2(sqrt(a), sqrt(1.0 - a))
}

private suspend fun fetchGeoCandidates(query: String): List<Pair<Double, Double>> = withContext(Dispatchers.IO) {
    if (query.isBlank()) return@withContext emptyList()
    val client = OkHttpClient.Builder().connectTimeout(6, TimeUnit.SECONDS).readTimeout(8, TimeUnit.SECONDS).build()
    val out = mutableListOf<Pair<Double, Double>>()
    try {
        val q = URLEncoder.encode(query, "UTF-8")
        val req = Request.Builder()
            .url("https://nominatim.openstreetmap.org/search?format=json&limit=8&q=$q")
            .header("User-Agent", "JarvisLisaAI/24.0")
            .build()
        client.newCall(req).execute().use { resp ->
            val arr = JSONArray(resp.body?.string() ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val la = o.optString("lat").toDoubleOrNull()
                val lo = o.optString("lon").toDoubleOrNull()
                if (la != null && lo != null) out.add(la to lo)
            }
        }
    } catch (_: Exception) {}
    out
}

private fun pickSmartPair(
    aList: List<Pair<Double, Double>>,
    bList: List<Pair<Double, Double>>,
    gps: Pair<Double, Double>?
): Pair<Pair<Double, Double>?, Pair<Double, Double>?> {
    if (aList.isNotEmpty() && bList.isNotEmpty()) {
        var bestA = aList.first(); var bestB = bList.first(); var bestD = Double.MAX_VALUE
        for (a in aList) for (b in bList) {
            val d = haversineKm(a.first, a.second, b.first, b.second)
            if (d < bestD) { bestD = d; bestA = a; bestB = b }
        }
        return bestA to bestB
    }
    if (bList.isNotEmpty()) {
        val b = if (gps != null) bList.minByOrNull { haversineKm(gps.first, gps.second, it.first, it.second) } else bList.first()
        return gps to b
    }
    return (aList.firstOrNull() ?: gps) to null
}

private fun buildLeafletHtml(
    ptA: Pair<Double, Double>?,
    ptB: Pair<Double, Double>?,
    fromPlace: String,
    toPlace: String
): String {
    val cLat = ptB?.first ?: ptA?.first ?: 21.64
    val cLon = ptB?.second ?: ptA?.second ?: 78.74
    val aJs = if (ptA != null) "L.marker([${ptA.first}, ${ptA.second}]).addTo(map).bindPopup('${fromPlace.replace("'", "")}');" else ""
    val bJs = if (ptB != null) "L.marker([${ptB.first}, ${ptB.second}]).addTo(map).bindPopup('${toPlace.replace("'", "")}');" else ""
    val lineJs = if (ptA != null && ptB != null) {
        """
        fetch('https://router.project-osrm.org/route/v1/driving/${ptA.second},${ptA.first};${ptB.second},${ptB.first}?overview=full&geometries=geojson')
          .then(function(r){ return r.json(); })
          .then(function(d){
            if (d && d.routes && d.routes.length > 0) {
              var coords = d.routes[0].geometry.coordinates.map(function(c){ return [c[1], c[0]]; });
              var road = L.polyline(coords, {color:'#00e676', weight:5, opacity:0.92}).addTo(map);
              map.fitBounds(road.getBounds(), {padding:[40,40]});
            } else {
              var ln = L.polyline([[${ptA.first}, ${ptA.second}], [${ptB.first}, ${ptB.second}]], {color:'#00e5ff', weight:4, dashArray:'6,6'}).addTo(map);
              map.fitBounds(ln.getBounds(), {padding:[40,40]});
            }
          })
          .catch(function(){
            var ln = L.polyline([[${ptA.first}, ${ptA.second}], [${ptB.first}, ${ptB.second}]], {color:'#00e5ff', weight:4, dashArray:'6,6'}).addTo(map);
            map.fitBounds(ln.getBounds(), {padding:[40,40]});
          });
        """.trimIndent()
    } else ""
    return """
<!DOCTYPE html>
<html>
<head>
<meta name="viewport" content="width=device-width,initial-scale=1.0">
<link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css"/>
<script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
<style>html,body,#map{margin:0;padding:0;width:100%;height:100%;background:#040914;}</style>
</head>
<body>
<div id="map"></div>
<script>
  var map = L.map('map').setView([$cLat, $cLon], 13);
  L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', { maxZoom: 19 }).addTo(map);
  $aJs
  $bJs
  $lineJs
</script>
</body>
</html>
""".trimIndent()
}


private suspend fun fetchRoadDistanceAndTime(
    a: Pair<Double, Double>,
    b: Pair<Double, Double>
): Pair<Double, String>? = withContext(Dispatchers.IO) {
    try {
        val client = OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
        val url = "https://router.project-osrm.org/route/v1/driving/${a.second},${a.first};${b.second},${b.first}?overview=false"
        val req = Request.Builder().url(url).header("User-Agent", "JarvisLisaAI/27.5").build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext null
            val obj = org.json.JSONObject(resp.body?.string() ?: "{}")
            val routes = obj.optJSONArray("routes") ?: return@withContext null
            if (routes.length() == 0) return@withContext null
            val r0 = routes.getJSONObject(0)
            val km = r0.optDouble("distance", 0.0) / 1000.0
            val mins = (r0.optDouble("duration", 0.0) / 60.0).toInt().coerceAtLeast(1)
            val eta = if (mins >= 60) "${mins / 60}h ${mins % 60}m" else "$mins min"
            if (km > 0.0) km to eta else null
        }
    } catch (_: Exception) {
        null
    }
}
