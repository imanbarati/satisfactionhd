package com.example.ui.screens

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.effect.EffectPanel
import com.example.ui.effect.EffectSectionHeader
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

private enum class BuiltInGame(val label: String) {
    ECHO_SIMON("Echo Simon"),
    PULSE_2048("Pulse 2048"),
    NEON_TTT("Tic-Tac-Toe AI"),
}

/**
 * 3 complete, 100% playable, blind/TalkBack & TV D-Pad accessible built-in arcade games.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BuiltInArcadeSuite(modifier: Modifier = Modifier) {
    var activeGame by remember { mutableStateOf(BuiltInGame.ECHO_SIMON) }
    val toneGen = remember { runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 78) }.getOrNull() }
    DisposableEffect(Unit) { onDispose { runCatching { toneGen?.release() } } }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        EffectPanel {
            EffectSectionHeader(
                title = "Built-In Playable Arcade",
                subtitle = "Instant offline games with audio tone cues, TalkBack announcements & TV D-Pad buttons.",
                badge = "3 GAMES"
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BuiltInGame.entries.forEach { game ->
                    FilterChip(
                        selected = activeGame == game,
                        onClick = { activeGame = game },
                        label = { Text(game.label, fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier.testTag("arcade_select_${game.name.lowercase()}")
                    )
                }
            }
        }

        when (activeGame) {
            BuiltInGame.ECHO_SIMON -> EchoSimonGameCard(toneGen)
            BuiltInGame.PULSE_2048 -> Pulse2048GameCard(toneGen)
            BuiltInGame.NEON_TTT -> NeonTicTacToeGameCard(toneGen)
        }
    }
}

@Composable
private fun EchoSimonGameCard(toneGen: ToneGenerator?) {
    val scope = rememberCoroutineScope()
    var sequence by remember { mutableStateOf<List<Int>>(emptyList()) }
    var userIdx by remember { mutableIntStateOf(0) }
    var activePad by remember { mutableIntStateOf(-1) }
    var score by remember { mutableIntStateOf(0) }
    var bestScore by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf("Tap Start Arcade to play Echo Simon (Audio + Visual)") }
    var isPlayingBack by remember { mutableStateOf(false) }

    val pads = remember {
        listOf(
            Triple("1 · Bass Amber", Color(0xFFFF9800), ToneGenerator.TONE_DTMF_1),
            Triple("2 · Synth Teal", Color(0xFF00BFA5), ToneGenerator.TONE_DTMF_4),
            Triple("3 · Pulse Coral", Color(0xFFFF5252), ToneGenerator.TONE_DTMF_7),
            Triple("4 · Orbit Violet", Color(0xFF7C4DFF), ToneGenerator.TONE_DTMF_9),
        )
    }

    fun playTone(idx: Int) { runCatching { toneGen?.startTone(pads[idx].third, 240) } }

    fun playSequence(seq: List<Int>) {
        scope.launch {
            isPlayingBack = true
            status = "Listen to ${seq.size} tones…"
            delay(350L)
            seq.forEach { pad ->
                activePad = pad; playTone(pad); delay(340L); activePad = -1; delay(160L)
            }
            isPlayingBack = false; userIdx = 0
            status = "Your turn! Repeat ${seq.size} tones."
        }
    }

    EffectPanel(
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f),
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    ) {
        EffectSectionHeader(
            title = "Echo Simon · Audio Memory",
            subtitle = status,
            badge = "SCORE $score · BEST $bestScore"
        )
        Spacer(Modifier.height(10.dp))
        listOf(listOf(0, 1), listOf(2, 3)).forEachIndexed { rowIdx, pair ->
            if (rowIdx > 0) Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { i ->
                    val (label, col, _) = pads[i]
                    Button(
                        onClick = {
                            if (isPlayingBack || sequence.isEmpty()) return@Button
                            playTone(i)
                            if (sequence[userIdx] == i) {
                                userIdx++
                                if (userIdx == sequence.size) {
                                    score++
                                    if (score > bestScore) bestScore = score
                                    val next = sequence + Random.nextInt(4)
                                    sequence = next
                                    playSequence(next)
                                }
                            } else {
                                runCatching { toneGen?.startTone(ToneGenerator.TONE_PROP_NACK, 260) }
                                status = "Game Over! Score $score (Best $bestScore). Tap Start to retry."
                                sequence = emptyList()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = if (activePad == i) col else col.copy(alpha = 0.72f)),
                        modifier = Modifier.weight(1f).height(56.dp).semantics { contentDescription = label }.testTag("arcade_pad_$i")
                    ) { Text(label, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { score = 0; val start = listOf(Random.nextInt(4)); sequence = start; playSequence(start) },
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("arcade_start_btn")
        ) {
            Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Start Echo Simon")
        }
    }
}

private enum class MoveDir { UP, DOWN, LEFT, RIGHT }

private fun new2048Board(): List<Int> {
    val cells = IntArray(16)
    spawnTile(cells)
    spawnTile(cells)
    return cells.toList()
}

private fun spawnTile(cells: IntArray) {
    val empty = cells.indices.filter { cells[it] == 0 }
    if (empty.isEmpty()) return
    val idx = empty[Random.nextInt(empty.size)]
    cells[idx] = if (Random.nextFloat() < 0.9f) 2 else 4
}

private fun slideLine(line: IntArray): Pair<IntArray, Int> {
    val nonZero = line.filter { it != 0 }
    val out = IntArray(4)
    var scoreGain = 0
    var writeIdx = 0
    var readIdx = 0
    while (readIdx < nonZero.size) {
        if (readIdx + 1 < nonZero.size && nonZero[readIdx] == nonZero[readIdx + 1]) {
            val merged = nonZero[readIdx] * 2
            out[writeIdx++] = merged
            scoreGain += merged
            readIdx += 2
        } else {
            out[writeIdx++] = nonZero[readIdx]
            readIdx += 1
        }
    }
    return out to scoreGain
}

private fun move2048(board: List<Int>, dir: MoveDir): Triple<List<Int>, Int, Boolean> {
    val grid = Array(4) { r -> IntArray(4) { c -> board[r * 4 + c] } }
    var gained = 0
    when (dir) {
        MoveDir.LEFT -> for (r in 0..3) {
            val (res, g) = slideLine(grid[r]); grid[r] = res; gained += g
        }
        MoveDir.RIGHT -> for (r in 0..3) {
            val (res, g) = slideLine(grid[r].reversedArray()); grid[r] = res.reversedArray(); gained += g
        }
        MoveDir.UP -> for (c in 0..3) {
            val col = IntArray(4) { r -> grid[r][c] }
            val (res, g) = slideLine(col); gained += g
            for (r in 0..3) grid[r][c] = res[r]
        }
        MoveDir.DOWN -> for (c in 0..3) {
            val col = IntArray(4) { r -> grid[3 - r][c] }
            val (res, g) = slideLine(col); gained += g
            for (r in 0..3) grid[3 - r][c] = res[r]
        }
    }
    val flat = IntArray(16) { i -> grid[i / 4][i % 4] }
    val moved = flat.indices.any { flat[it] != board[it] }
    if (moved) spawnTile(flat)
    return Triple(flat.toList(), gained, moved)
}

private fun hasMoves2048(board: List<Int>): Boolean {
    if (board.any { it == 0 }) return true
    for (r in 0..3) for (c in 0..3) {
        val v = board[r * 4 + c]
        if (c < 3 && board[r * 4 + c + 1] == v) return true
        if (r < 3 && board[(r + 1) * 4 + c] == v) return true
    }
    return false
}

@Composable
private fun Pulse2048GameCard(toneGen: ToneGenerator?) {
    var board by remember { mutableStateOf(new2048Board()) }
    var score by remember { mutableIntStateOf(0) }
    var bestScore by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf("Slide tiles to combine matching numbers toward 2048!") }

    fun applyMove(dir: MoveDir) {
        val (next, gained, moved) = move2048(board, dir)
        if (!moved) {
            runCatching { toneGen?.startTone(ToneGenerator.TONE_PROP_NACK, 80) }
            status = "No tiles moved ${dir.name.lowercase()}. Try another direction."
            return
        }
        board = next
        score += gained
        if (score > bestScore) bestScore = score
        runCatching {
            toneGen?.startTone(if (gained > 0) ToneGenerator.TONE_DTMF_9 else ToneGenerator.TONE_DTMF_2, 95)
        }
        val maxTile = next.maxOrNull() ?: 2
        status = when {
            !hasMoves2048(next) -> "Game Over! Final score $score · Highest tile $maxTile."
            maxTile >= 2048 -> "You reached $maxTile! Score $score — keep going!"
            gained > 0 -> "Moved ${dir.name.lowercase()}: +$gained points (High tile $maxTile)."
            else -> "Moved ${dir.name.lowercase()}. High tile $maxTile."
        }
    }

    EffectPanel(
        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.22f),
        borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
    ) {
        EffectSectionHeader(
            title = "Pulse 2048 · Tile Strategy",
            subtitle = status,
            badge = "SCORE $score · BEST $bestScore"
        )
        Spacer(Modifier.height(10.dp))

        // 4x4 Tile Grid
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (r in 0..3) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (c in 0..3) {
                        val value = board[r * 4 + c]
                        val bg = when (value) {
                            0 -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f)
                            2 -> Color(0xFF2B3548)
                            4 -> Color(0xFF334756)
                            8 -> Color(0xFFD97706)
                            16 -> Color(0xFFEA580C)
                            32 -> Color(0xFFDC2626)
                            64 -> Color(0xFFDB2777)
                            128 -> Color(0xFF7C3AED)
                            256 -> Color(0xFF4F46E5)
                            512 -> Color(0xFF0284C7)
                            1024 -> Color(0xFF0D9488)
                            else -> Color(0xFF16A34A)
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = bg,
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1.25f)
                                .semantics {
                                    contentDescription = "Row ${r + 1} Column ${c + 1}: ${if (value == 0) "empty" else value}"
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (value == 0) "" else value.toString(),
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = if (value >= 1024) 16.sp else 20.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Large Accessible Directional Controls (TalkBack & TV D-Pad Friendly)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilledTonalButton(
                onClick = { applyMove(MoveDir.LEFT) },
                modifier = Modifier.weight(1f).height(48.dp).testTag("game2048_left")
            ) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Slide Left") }
            FilledTonalButton(
                onClick = { applyMove(MoveDir.UP) },
                modifier = Modifier.weight(1f).height(48.dp).testTag("game2048_up")
            ) { Icon(Icons.Filled.KeyboardArrowUp, "Slide Up") }
            FilledTonalButton(
                onClick = { applyMove(MoveDir.DOWN) },
                modifier = Modifier.weight(1f).height(48.dp).testTag("game2048_down")
            ) { Icon(Icons.Filled.KeyboardArrowDown, "Slide Down") }
            FilledTonalButton(
                onClick = { applyMove(MoveDir.RIGHT) },
                modifier = Modifier.weight(1f).height(48.dp).testTag("game2048_right")
            ) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Slide Right") }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = { board = new2048Board(); score = 0; status = "New Pulse 2048 game started!" },
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("game2048_reset")
        ) {
            Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("New 2048 Game")
        }
    }
}

private val TTT_WIN_LINES = listOf(
    listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8),
    listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8),
    listOf(0, 4, 8), listOf(2, 4, 6),
)

private fun tttWinner(cells: List<String>): String? {
    for (line in TTT_WIN_LINES) {
        val a = cells[line[0]]
        if (a.isNotEmpty() && a == cells[line[1]] && a == cells[line[2]]) return a
    }
    return null
}

private fun bestAiMove(cells: List<String>, unbeatable: Boolean): Int {
    val empty = cells.indices.filter { cells[it].isEmpty() }
    if (empty.isEmpty()) return -1
    if (!unbeatable && Random.nextFloat() < 0.35f) return empty[Random.nextInt(empty.size)]

    fun minimax(board: MutableList<String>, isAiTurn: Boolean, depth: Int): Int {
        val w = tttWinner(board)
        if (w == "O") return 10 - depth
        if (w == "X") return depth - 10
        if (board.none { it.isEmpty() }) return 0
        return if (isAiTurn) {
            var best = Int.MIN_VALUE
            for (i in board.indices) if (board[i].isEmpty()) {
                board[i] = "O"
                best = maxOf(best, minimax(board, false, depth + 1))
                board[i] = ""
            }
            best
        } else {
            var best = Int.MAX_VALUE
            for (i in board.indices) if (board[i].isEmpty()) {
                board[i] = "X"
                best = minOf(best, minimax(board, true, depth + 1))
                board[i] = ""
            }
            best
        }
    }

    val copy = cells.toMutableList()
    var bestScore = Int.MIN_VALUE
    var move = empty.first()
    for (i in empty) {
        copy[i] = "O"
        val s = minimax(copy, false, 0)
        copy[i] = ""
        if (s > bestScore) { bestScore = s; move = i }
    }
    return move
}

@Composable
private fun NeonTicTacToeGameCard(toneGen: ToneGenerator?) {
    var cells by remember { mutableStateOf(List(9) { "" }) }
    var unbeatable by remember { mutableStateOf(false) }
    var wins by remember { mutableIntStateOf(0) }
    var losses by remember { mutableIntStateOf(0) }
    var draws by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf("You are X. Tap any square to challenge the AI.") }
    var roundOver by remember { mutableStateOf(false) }

    fun resetRound() {
        cells = List(9) { "" }
        roundOver = false
        status = "New round! You are X. Tap any square."
    }

    fun playCell(idx: Int) {
        if (roundOver || cells[idx].isNotEmpty()) return
        val afterPlayer = cells.toMutableList().also { it[idx] = "X" }
        runCatching { toneGen?.startTone(ToneGenerator.TONE_DTMF_5, 90) }
        val w1 = tttWinner(afterPlayer)
        if (w1 == "X") {
            cells = afterPlayer; wins++; roundOver = true
            runCatching { toneGen?.startTone(ToneGenerator.TONE_PROP_ACK, 220) }
            status = "You win! Score: You $wins · AI $losses · Draws $draws"
            return
        }
        if (afterPlayer.none { it.isEmpty() }) {
            cells = afterPlayer; draws++; roundOver = true
            status = "Draw! Score: You $wins · AI $losses · Draws $draws"
            return
        }
        val aiIdx = bestAiMove(afterPlayer, unbeatable)
        if (aiIdx >= 0) afterPlayer[aiIdx] = "O"
        cells = afterPlayer
        val w2 = tttWinner(afterPlayer)
        when {
            w2 == "O" -> {
                losses++; roundOver = true
                runCatching { toneGen?.startTone(ToneGenerator.TONE_PROP_NACK, 240) }
                status = "AI wins! Tap New Round to rematch."
            }
            afterPlayer.none { it.isEmpty() } -> {
                draws++; roundOver = true
                status = "Draw! Tap New Round to play again."
            }
            else -> {
                val aiR = aiIdx / 3 + 1; val aiC = aiIdx % 3 + 1
                status = "AI played Row $aiR Col $aiC. Your turn (X)!"
            }
        }
    }

    EffectPanel(
        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.22f),
        borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)
    ) {
        EffectSectionHeader(
            title = "Neon Tic-Tac-Toe · vs Minimax AI",
            subtitle = status,
            badge = "W$wins · L$losses · D$draws"
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !unbeatable, onClick = { unbeatable = false; resetRound() }, label = { Text("Casual AI") })
            FilterChip(selected = unbeatable, onClick = { unbeatable = true; resetRound() }, label = { Text("Unbeatable AI") })
        }
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (r in 0..2) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (c in 0..2) {
                        val idx = r * 3 + c
                        val mark = cells[idx]
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = when (mark) {
                                "X" -> MaterialTheme.colorScheme.primaryContainer
                                "O" -> MaterialTheme.colorScheme.secondaryContainer
                                else -> MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(64.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                                .clickable { playCell(idx) }
                                .semantics {
                                    contentDescription = "Row ${r + 1} Column ${c + 1}, ${mark.ifEmpty { "empty" }}"
                                }
                                .testTag("ttt_cell_$idx")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = mark,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = when (mark) {
                                        "X" -> MaterialTheme.colorScheme.primary
                                        "O" -> MaterialTheme.colorScheme.secondary
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = ::resetRound,
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("ttt_reset_btn")
        ) {
            Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("New Round")
        }
    }
}
