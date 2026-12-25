package com.shubhamrevatkar.jarvis.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shubhamrevatkar.jarvis.core.JarvisPrefs
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.random.Random

/**
 * V26.0 ULTIMATE — 2-Player Arcade Hub (YOU vs JARVIS / LISA!)
 * All 5 games have REAL active AI opponents that actually play back, defend, attack, and react!
 *   1. Quick Chess 6×6 (White You vs Black AI with captures & tactical evaluation)
 *   2. Tic-Tac-Toe Pro (Smart Minimax AI)
 *   3. Connect 4 (6×7 grid with smart blocking/winning AI)
 *   4. Rock Paper Scissors Bo5 (Adaptive pattern AI)
 *   5. Number Mind Duel 1–100 (Race against AI using Binary Search!)
 */
@Composable
fun JarvisGamesDialog(
    initialGame: Int = 0,
    onSpeak: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val isLisa = JarvisPrefs.isLisa(ctx)
    val aiName = if (isLisa) "LISA" else "JARVIS"
    val accent = if (isLisa) Color(0xFFFF66B2) else Color(0xFF00E5FF)
    var activeTab by remember { mutableStateOf(initialGame.coerceIn(0, 4)) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF040914))
                .padding(12.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("🎮 ARCADE: YOU vs $aiName", color = accent, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                TextButton(onClick = onDismiss) { Text("✕", color = Color(0xFFFF4F70), fontSize = 18.sp) }
            }

            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("♟ Chess 6×6", "❌⭕ Tic-Tac-Toe", "🔴 Connect 4", "✊ RPS Bo5", "🔢 Mind Duel").forEachIndexed { i, label ->
                    val sel = activeTab == i
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (sel) accent.copy(alpha = 0.22f) else Color(0xFF0D1A2E))
                            .border(1.dp, if (sel) accent else Color(0xFF1F385C), RoundedCornerShape(10.dp))
                            .clickable { activeTab = i }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(label, color = if (sel) Color.White else Color(0xFF9AC2DF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            when (activeTab) {
                0 -> QuickChessGame(aiName, isLisa, accent, onSpeak)
                1 -> TicTacToeGame(aiName, isLisa, accent, onSpeak)
                2 -> Connect4Game(aiName, isLisa, accent, onSpeak)
                3 -> RpsBo5Game(aiName, isLisa, accent, onSpeak)
                4 -> NumberDuelGame(aiName, isLisa, accent, onSpeak)
            }
        }
    }
}

// ======================= 1. QUICK CHESS 6×6 (YOU vs AI) =======================
private fun initMiniChess(): Array<Array<Char>> = arrayOf(
    arrayOf('r', 'n', 'q', 'k', 'b', 'r'), // AI (Black - lowercase)
    arrayOf('p', 'p', 'p', 'p', 'p', 'p'),
    arrayOf('.', '.', '.', '.', '.', '.'),
    arrayOf('.', '.', '.', '.', '.', '.'),
    arrayOf('P', 'P', 'P', 'P', 'P', 'P'), // User (White - uppercase)
    arrayOf('R', 'N', 'Q', 'K', 'B', 'R')
)

private fun pieceGlyph(c: Char): String = when (c) {
    'K' -> "♔"; 'Q' -> "♕"; 'R' -> "♖"; 'B' -> "♗"; 'N' -> "♘"; 'P' -> "♙"
    'k' -> "♚"; 'q' -> "♛"; 'r' -> "♜"; 'b' -> "♝"; 'n' -> "♞"; 'p' -> "♟"
    else -> ""
}

private fun pieceVal(c: Char): Int = when (c.lowercaseChar()) {
    'p' -> 10; 'n' -> 30; 'b' -> 32; 'r' -> 50; 'q' -> 90; 'k' -> 900; else -> 0
}

private fun genLegalMoves(b: Array<Array<Char>>, white: Boolean): List<IntArray> {
    val moves = mutableListOf<IntArray>()
    for (r in 0..5) for (c in 0..5) {
        val p = b[r][c]
        if (p == '.') continue
        if (white && !p.isUpperCase()) continue
        if (!white && !p.isLowerCase()) continue
        fun isEnemy(t: Char) = t != '.' && (if (white) t.isLowerCase() else t.isUpperCase())
        fun isEmptyOrEnemy(t: Char) = t == '.' || isEnemy(t)
        fun slide(dirs: List<Pair<Int, Int>>) {
            for ((dr, dc) in dirs) {
                var nr = r + dr; var nc = c + dc
                while (nr in 0..5 && nc in 0..5) {
                    val t = b[nr][nc]
                    if (t == '.') moves.add(intArrayOf(r, c, nr, nc))
                    else { if (isEnemy(t)) moves.add(intArrayOf(r, c, nr, nc)); break }
                    nr += dr; nc += dc
                }
            }
        }
        when (p.lowercaseChar()) {
            'p' -> {
                val dir = if (white) -1 else 1
                val nr = r + dir
                if (nr in 0..5) {
                    if (b[nr][c] == '.') moves.add(intArrayOf(r, c, nr, c))
                    if (c - 1 >= 0 && isEnemy(b[nr][c - 1])) moves.add(intArrayOf(r, c, nr, c - 1))
                    if (c + 1 <= 5 && isEnemy(b[nr][c + 1])) moves.add(intArrayOf(r, c, nr, c + 1))
                }
            }
            'n' -> listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1).forEach { (dr, dc) ->
                val nr = r + dr; val nc = c + dc
                if (nr in 0..5 && nc in 0..5 && isEmptyOrEnemy(b[nr][nc])) moves.add(intArrayOf(r, c, nr, nc))
            }
            'b' -> slide(listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1))
            'r' -> slide(listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1))
            'q' -> slide(listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1, -1 to 0, 1 to 0, 0 to -1, 0 to 1))
            'k' -> for (dr in -1..1) for (dc in -1..1) {
                if (dr == 0 && dc == 0) continue
                val nr = r + dr; val nc = c + dc
                if (nr in 0..5 && nc in 0..5 && isEmptyOrEnemy(b[nr][nc])) moves.add(intArrayOf(r, c, nr, nc))
            }
        }
    }
    return moves
}

@Composable
private fun QuickChessGame(aiName: String, isLisa: Boolean, accent: Color, onSpeak: (String) -> Unit) {
    var board by remember { mutableStateOf(initMiniChess()) }
    var selected by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var userTurn by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("Tumhari chaal (White ♔) — piece tap karo!") }
    var gameOver by remember { mutableStateOf(false) }

    fun cloneBoard(b: Array<Array<Char>>): Array<Array<Char>> = Array(6) { r -> b[r].clone() }

    LaunchedEffect(userTurn, gameOver) {
        if (!userTurn && !gameOver) {
            delay(500)
            val aiMoves = genLegalMoves(board, white = false)
            if (aiMoves.isEmpty()) {
                status = "🎉 Tum jeet gaye! $aiName ke paas koi chaal nahi!"
                gameOver = true
                return@LaunchedEffect
            }
            val best = aiMoves.maxByOrNull { mv ->
                val target = board[mv[2]][mv[3]]
                val centerBonus = if (mv[2] in 2..3 && mv[3] in 2..3) 4 else 0
                pieceVal(target) * 3 + centerBonus + Random.nextInt(0, 6)
            }!!
            val next = cloneBoard(board)
            val cap = next[best[2]][best[3]]
            var moved = next[best[0]][best[1]]
            if (moved == 'p' && best[2] == 5) moved = 'q'
            next[best[2]][best[3]] = moved
            next[best[0]][best[1]] = '.'
            board = next
            if (cap == 'K') {
                status = "😎 $aiName ne King capture kar liya! Dobara khelein?"
                gameOver = true
                onSpeak(if (isLisa) "Haha boss, main jeet gayi! Rematch?" else "Checkmate boss. Rematch?")
            } else {
                status = if (cap != '.') "$aiName ne tumhara ${pieceGlyph(cap)} kaat diya! Tumhari chaal." else "$aiName ne chaal chal di — tumhari turn!"
                userTurn = true
            }
        }
    }

    val targets = remember(selected, board) {
        val s = selected ?: return@remember emptySet<Pair<Int, Int>>()
        genLegalMoves(board, white = true).filter { it[0] == s.first && it[1] == s.second }.map { it[2] to it[3] }.toSet()
    }

    Text(status, color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center)
    Spacer(Modifier.height(8.dp))
    Column(Modifier.border(2.dp, accent, RoundedCornerShape(6.dp))) {
        for (r in 0..5) Row {
            for (c in 0..5) {
                val isLight = (r + c) % 2 == 0
                val isSel = selected == (r to c)
                val isTgt = (r to c) in targets
                val bg = when {
                    isSel -> Color(0xFFFFD54F).copy(alpha = 0.7f)
                    isTgt -> Color(0xFF00E676).copy(alpha = 0.45f)
                    isLight -> Color(0xFF1D3354)
                    else -> Color(0xFF0B1628)
                }
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .background(bg)
                        .clickable(enabled = userTurn && !gameOver) {
                            val p = board[r][c]
                            val s = selected
                            if (s != null && (r to c) in targets) {
                                val next = cloneBoard(board)
                                val cap = next[r][c]
                                var moved = next[s.first][s.second]
                                if (moved == 'P' && r == 0) moved = 'Q'
                                next[r][c] = moved
                                next[s.first][s.second] = '.'
                                board = next
                                selected = null
                                if (cap == 'k') {
                                    status = "🏆 Shabaash Boss! Tumne $aiName ko hara diya!"
                                    gameOver = true
                                    onSpeak(if (isLisa) "Wah boss, hara diya mujhe!" else "Well played boss, you beat me.")
                                } else {
                                    status = "$aiName soch ${if (isLisa) "rahi" else "raha"} hai..."
                                    userTurn = false
                                }
                            } else if (p != '.' && p.isUpperCase()) {
                                selected = r to c
                            } else {
                                selected = null
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val p = board[r][c]
                    if (p != '.') {
                        Text(
                            pieceGlyph(p),
                            fontSize = 28.sp,
                            color = if (p.isUpperCase()) Color(0xFFEAFBFF) else Color(0xFFFFB74D)
                        )
                    } else if (isTgt) {
                        Box(Modifier.size(12.dp).clip(CircleShape).background(Color(0xFF00E676)))
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    Button(onClick = { board = initMiniChess(); selected = null; userTurn = true; gameOver = false; status = "Naya match shuru! White ♔ tumhari turn." }) {
        Text("Restart Chess")
    }
}

// ======================= 2. TIC-TAC-TOE PRO (MINIMAX AI) =======================
@Composable
private fun TicTacToeGame(aiName: String, isLisa: Boolean, accent: Color, onSpeak: (String) -> Unit) {
    var b by remember { mutableStateOf(List(9) { "" }) }
    var userScore by remember { mutableStateOf(0) }
    var aiScore by remember { mutableStateOf(0) }
    var status by remember { mutableStateOf("Tumhari turn (X) — $aiName (O) ready hai!") }
    var locked by remember { mutableStateOf(false) }

    fun winner(s: List<String>): String? {
        val lines = listOf(
            listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8),
            listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8),
            listOf(0, 4, 8), listOf(2, 4, 6)
        )
        for (l in lines) if (s[l[0]].isNotEmpty() && s[l[0]] == s[l[1]] && s[l[1]] == s[l[2]]) return s[l[0]]
        return if (s.none { it.isEmpty() }) "DRAW" else null
    }

    fun minimax(s: MutableList<String>, isMax: Boolean): Int {
        when (winner(s)) { "O" -> return 10; "X" -> return -10; "DRAW" -> return 0 }
        var best = if (isMax) -100 else 100
        for (i in 0..8) if (s[i].isEmpty()) {
            s[i] = if (isMax) "O" else "X"
            val score = minimax(s, !isMax)
            s[i] = ""
            best = if (isMax) maxOf(best, score) else minOf(best, score)
        }
        return best
    }

    LaunchedEffect(locked) {
        if (locked && winner(b) == null) {
            delay(350)
            val mut = b.toMutableList()
            var bestMove = -1; var bestVal = -999
            for (i in 0..8) if (mut[i].isEmpty()) {
                mut[i] = "O"
                val v = minimax(mut, false) + if (Random.nextInt(10) == 0) 2 else 0
                mut[i] = ""
                if (v > bestVal) { bestVal = v; bestMove = i }
            }
            if (bestMove >= 0) {
                val nb = b.toMutableList().apply { this[bestMove] = "O" }
                b = nb
                when (winner(nb)) {
                    "O" -> { aiScore++; status = "😎 $aiName jeet ${if (isLisa) "gayi" else "gaya"}!"; onSpeak(if (isLisa) "Main jeet gayi boss!" else "I win this round, boss.") }
                    "DRAW" -> status = "🤝 Match Draw!"
                    else -> status = "Tumhari turn (X)"
                }
            }
            locked = false
        }
    }

    Text("YOU: $userScore  |  $aiName: $aiScore", color = accent, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    Text(status, color = Color.White, fontSize = 13.sp)
    Spacer(Modifier.height(10.dp))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (r in 0..2) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (c in 0..2) {
                val idx = r * 3 + c
                val cell = b[idx]
                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF0D1A2E))
                        .border(2.dp, if (cell == "X") accent else if (cell == "O") Color(0xFFFFD54F) else Color(0xFF1F385C), RoundedCornerShape(14.dp))
                        .clickable(enabled = !locked && cell.isEmpty() && winner(b) == null) {
                            val nb = b.toMutableList().apply { this[idx] = "X" }
                            b = nb
                            when (winner(nb)) {
                                "X" -> { userScore++; status = "🏆 Tum jeet gaye boss!" }
                                "DRAW" -> status = "🤝 Match Draw!"
                                else -> { status = "$aiName chal ${if (isLisa) "rahi" else "raha"} hai..."; locked = true }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(cell, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, color = if (cell == "X") accent else Color(0xFFFFD54F))
                }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    Button(onClick = { b = List(9) { "" }; locked = false; status = "Tumhari turn (X)" }) { Text("New Round") }
}

// ======================= 3. CONNECT 4 (SMART AI) =======================
@Composable
private fun Connect4Game(aiName: String, isLisa: Boolean, accent: Color, onSpeak: (String) -> Unit) {
    val rows = 6; val cols = 7
    var g by remember { mutableStateOf(Array(rows) { IntArray(cols) }) } // 0 empty, 1 user, 2 AI
    var status by remember { mutableStateOf("Column tap karke Cyan coin daalo!") }
    var aiThinking by remember { mutableStateOf(false) }
    var gameOver by remember { mutableStateOf(false) }

    fun dropRow(grid: Array<IntArray>, col: Int): Int {
        for (r in rows - 1 downTo 0) if (grid[r][col] == 0) return r
        return -1
    }

    fun checkWin(grid: Array<IntArray>, p: Int): Boolean {
        val dirs = listOf(0 to 1, 1 to 0, 1 to 1, 1 to -1)
        for (r in 0 until rows) for (c in 0 until cols) if (grid[r][c] == p) {
            for ((dr, dc) in dirs) {
                var ok = true
                for (k in 1..3) {
                    val nr = r + dr * k; val nc = c + dc * k
                    if (nr !in 0 until rows || nc !in 0 until cols || grid[nr][nc] != p) { ok = false; break }
                }
                if (ok) return true
            }
        }
        return false
    }

    LaunchedEffect(aiThinking) {
        if (aiThinking && !gameOver) {
            delay(400)
            val valid = (0 until cols).filter { dropRow(g, it) >= 0 }
            if (valid.isEmpty()) { status = "Draw!"; gameOver = true; aiThinking = false; return@LaunchedEffect }
            var pick = -1
            // 1. Win now if possible
            for (c in valid) {
                val r = dropRow(g, c); val ng = Array(rows) { g[it].clone() }; ng[r][c] = 2
                if (checkWin(ng, 2)) { pick = c; break }
            }
            // 2. Block user win
            if (pick < 0) for (c in valid) {
                val r = dropRow(g, c); val ng = Array(rows) { g[it].clone() }; ng[r][c] = 1
                if (checkWin(ng, 1)) { pick = c; break }
            }
            if (pick < 0) pick = if (3 in valid && Random.nextBoolean()) 3 else valid.random()
            val r = dropRow(g, pick)
            val ng = Array(rows) { g[it].clone() }
            ng[r][pick] = 2
            g = ng
            if (checkWin(ng, 2)) {
                status = "😎 $aiName ne 4 line bana li!"
                gameOver = true
                onSpeak(if (isLisa) "Connect 4 me main jeet gayi!" else "Four in a row. I win, boss.")
            } else {
                status = "Tumhari turn — column tap karo!"
            }
            aiThinking = false
        }
    }

    Text(status, color = Color.White, fontSize = 13.sp)
    Spacer(Modifier.height(8.dp))
    Column(
        Modifier.background(Color(0xFF0A1D3A), RoundedCornerShape(12.dp)).padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        for (r in 0 until rows) Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            for (c in 0 until cols) {
                val v = g[r][c]
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(when (v) { 1 -> accent; 2 -> Color(0xFFFFD54F); else -> Color(0xFF040914) })
                        .clickable(enabled = !aiThinking && !gameOver) {
                            val dr = dropRow(g, c)
                            if (dr >= 0) {
                                val ng = Array(rows) { g[it].clone() }
                                ng[dr][c] = 1
                                g = ng
                                if (checkWin(ng, 1)) {
                                    status = "🏆 Shabaash Boss! Tum jeet gaye!"
                                    gameOver = true
                                } else {
                                    status = "$aiName coin daal ${if (isLisa) "rahi" else "raha"} hai..."
                                    aiThinking = true
                                }
                            }
                        }
                )
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    Button(onClick = { g = Array(rows) { IntArray(cols) }; gameOver = false; aiThinking = false; status = "Naya Connect 4 match!" }) { Text("Restart") }
}

// ======================= 4. ROCK PAPER SCISSORS Bo5 =======================
@Composable
private fun RpsBo5Game(aiName: String, isLisa: Boolean, accent: Color, onSpeak: (String) -> Unit) {
    val opts = listOf("✊ Rock", "✋ Paper", "✌️ Scissors")
    var you by remember { mutableStateOf(0) }
    var ai by remember { mutableStateOf(0) }
    var last by remember { mutableStateOf("First to 3 wins! Apni move chuno.") }
    var history by remember { mutableStateOf(listOf<Int>()) }

    Text("YOU: $you  |  $aiName: $ai  (Best of 5)", color = accent, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    Spacer(Modifier.height(8.dp))
    Text(last, color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center)
    Spacer(Modifier.height(14.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        opts.forEachIndexed { idx, label ->
            Button(enabled = you < 3 && ai < 3, onClick = {
                // Smart pattern counter: predicts user's most frequent choice 40% of the time
                val aiPick = if (history.size >= 2 && Random.nextInt(10) < 4) {
                    val freq = history.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: 0
                    (freq + 1) % 3
                } else Random.nextInt(3)
                history = history + idx
                val res = when {
                    idx == aiPick -> "Draw!"
                    (idx == 0 && aiPick == 2) || (idx == 1 && aiPick == 0) || (idx == 2 && aiPick == 1) -> { you++; "Tum jeete! 🎉" }
                    else -> { ai++; "$aiName jeet ${if (isLisa) "gayi" else "gaya"}! 😎" }
                }
                last = "You: ${opts[idx]}  vs  $aiName: ${opts[aiPick]}\n$res"
                if (you == 3) onSpeak(if (isLisa) "Arey waah boss, match tum jeet gaye!" else "Match won, boss.")
                else if (ai == 3) onSpeak(if (isLisa) "Haha main jeet gayi boss!" else "I took the match, boss.")
            }) { Text(label, fontSize = 12.sp) }
        }
    }
    Spacer(Modifier.height(14.dp))
    Button(onClick = { you = 0; ai = 0; history = emptyList(); last = "New Best-of-5 started!" }) { Text("Reset Match") }
}

// ======================= 5. NUMBER MIND DUEL 1–100 =======================
@Composable
private fun NumberDuelGame(aiName: String, isLisa: Boolean, accent: Color, onSpeak: (String) -> Unit) {
    var aiSecret by remember { mutableStateOf(Random.nextInt(1, 101)) }
    var guessInput by remember { mutableStateOf("") }
    var aiLow by remember { mutableStateOf(1) }
    var aiHigh by remember { mutableStateOf(100) }
    var aiLastGuess by remember { mutableStateOf<Int?>(null) }
    var log by remember { mutableStateOf("1 se 100 ke beech ek number socho — aur $aiName ka secret bhi crack karo!") }
    var done by remember { mutableStateOf(false) }

    Text(log, color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center)
    Spacer(Modifier.height(10.dp))
    OutlinedTextField(
        value = guessInput,
        onValueChange = { guessInput = it.filter { ch -> ch.isDigit() }.take(3) },
        label = { Text("Tumhara guess (1-100)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(0.75f)
    )
    Spacer(Modifier.height(8.dp))
    Button(enabled = !done, onClick = {
        val g = guessInput.toIntOrNull() ?: return@Button
        guessInput = ""
        if (g == aiSecret) {
            log = "🏆 Boom! Tumne $aiName ka number ($aiSecret) crack kar liya!"
            done = true
            onSpeak(if (isLisa) "Genius ho boss, number pakad liya!" else "Correct guess, boss.")
            return@Button
        }
        val hint = if (g < aiSecret) "zyada (HIGHER ↑)" else "kam (LOWER ↓)"
        val aiGuess = (aiLow + aiHigh) / 2
        aiLastGuess = aiGuess
        log = "Tumne $g try kiya — mera number isse $hint hai!\n\nAb $aiName ka guess: **$aiGuess**\nNiche batao tumhara number isse kam hai, zyada, ya sahi!"
    }) { Text("Guess Submit Karo") }

    if (aiLastGuess != null && !done) {
        Spacer(Modifier.height(10.dp))
        Text("Tumhara number $aiLastGuess se:", color = accent, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { aiHigh = (aiLastGuess!! - 1).coerceAtLeast(aiLow); log = "$aiName ne note kiya (chhota hai). Tumhari turn!" }) { Text("Kam ↓") }
            Button(onClick = { aiLow = (aiLastGuess!! + 1).coerceAtMost(aiHigh); log = "$aiName ne note kiya (bada hai). Tumhari turn!" }) { Text("Zyada ↑") }
            Button(onClick = { log = "😎 $aiName ne pehle crack kar liya ($aiLastGuess)!"; done = true }) { Text("Sahi! ✓") }
        }
    }
    Spacer(Modifier.height(12.dp))
    Button(onClick = {
        aiSecret = Random.nextInt(1, 101); aiLow = 1; aiHigh = 100; aiLastGuess = null; done = false; guessInput = ""
        log = "Naya Mind Duel shuru! 1–100 guess karo."
    }) { Text("New Duel") }
}
