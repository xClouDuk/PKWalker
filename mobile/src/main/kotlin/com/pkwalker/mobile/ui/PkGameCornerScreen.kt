package com.pkwalker.mobile.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pkwalker.mobile.data.CompanionState
import com.pkwalker.shared.catalog.NationalDexCatalog
import com.pkwalker.shared.gamecorner.PkSlotsEngine
import com.pkwalker.shared.gamecorner.SlotSymbol
import com.pkwalker.shared.gamecorner.VoltorbFlipBoardState
import com.pkwalker.shared.gamecorner.VoltorbFlipEngine
import com.pkwalker.shared.gamecorner.VoltorbFlipStatus
import com.pkwalker.shared.gamecorner.VoltorbMemoMark
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class GameCornerMode(val label: String) {
    VOLTORB_FLIP("Voltorb Flip"),
    PK_SLOTS("PKSlots")
}

@Composable
fun PkGameCornerScreen(
    state: CompanionState,
    onAnswerAgeCheck: (Boolean) -> Unit,
    onSaveVoltorbState: (board: VoltorbFlipBoardState?, nextLevel: Int, nextStreak: Int, wattsDelta: Int, banner: String?) -> Unit,
    onApplySlotWatts: suspend (wattsDelta: Int, banner: String?) -> Boolean
) {
    val ageVerified = state.gameCornerAgeVerified
    if (ageVerified == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            AlertDialog(
                onDismissRequest = {},
                title = { Text("PKGameCorner Age Check") },
                text = {
                    Text(
                        text = "Are you above the age of 18?",
                        style = MaterialTheme.typography.bodyLarge
                    )
                },
                confirmButton = {
                    Button(onClick = { onAnswerAgeCheck(true) }) {
                        Text("Yes")
                    }
                },
                dismissButton = {
                    OutlinedButton(onClick = { onAnswerAgeCheck(false) }) {
                        Text("No")
                    }
                }
            )
        }
        return
    }

    var activeGame by remember(ageVerified) { mutableStateOf(GameCornerMode.VOLTORB_FLIP) }

    Column(modifier = Modifier.fillMaxSize()) {
        if (ageVerified) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GameCornerMode.entries.forEach { mode ->
                    val selected = activeGame == mode
                    if (selected) {
                        Button(onClick = {}, modifier = Modifier.weight(1f)) {
                            Text(mode.label, maxLines = 1)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { activeGame = mode },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(mode.label, maxLines = 1)
                        }
                    }
                }
            }
        } else {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "PKGameCorner • Voltorb Flip",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            when (activeGame) {
                GameCornerMode.VOLTORB_FLIP -> VoltorbFlipGameView(
                    state = state,
                    onSaveVoltorbState = onSaveVoltorbState
                )
                GameCornerMode.PK_SLOTS -> if (ageVerified) {
                    PkSlotsMachineView(
                        state = state,
                        onApplySlotWatts = onApplySlotWatts
                    )
                }
            }
        }
    }
}

@Composable
private fun VoltorbFlipGameView(
    state: CompanionState,
    onSaveVoltorbState: (board: VoltorbFlipBoardState?, nextLevel: Int, nextStreak: Int, wattsDelta: Int, banner: String?) -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current

    val voltorbSprite = remember(state.spritePackVersion) {
        val voltorb = NationalDexCatalog.createPokemon(100, level = 15)
        ParkSpriteRenderer.renderParkSprite(
            context = context,
            pokemon = voltorb,
            animationFrame = 0,
            outputSizePx = 72,
            lcdMonochrome = false
        )
    }

    var board by remember(state.activeVoltorbBoard) {
        mutableStateOf(
            state.activeVoltorbBoard ?: VoltorbFlipEngine.newBoard(
                level = state.voltorbFlipLevel,
                consecutiveHighWins = state.voltorbFlipConsecutiveHighWins
            )
        )
    }
    var memoOpen by remember { mutableStateOf(false) }
    var activeMemoMark by remember { mutableStateOf(VoltorbMemoMark.VOLTORB) }

    val currentPointsDisplay = remember(board.currentPoints, board.currentWatts) {
        if (board.currentPoints > 0) board.currentPoints else board.currentWatts
    }
    val pendingNextLevel = remember(board.status, board.level, board.cardsFlipped, board.consecutiveHighWins, state.voltorbFlipLevel) {
        if (board.status == VoltorbFlipStatus.PLAYING) {
            state.voltorbFlipLevel
        } else {
            VoltorbFlipEngine.nextLevelAfterRound(board)
        }
    }
    val pendingNextStreak = remember(board.status, board.consecutiveHighWins, state.voltorbFlipConsecutiveHighWins) {
        when (board.status) {
            VoltorbFlipStatus.PLAYING -> state.voltorbFlipConsecutiveHighWins
            VoltorbFlipStatus.WON -> board.consecutiveHighWins
            VoltorbFlipStatus.LOST, VoltorbFlipStatus.QUIT -> 0
        }
    }

    LaunchedEffect(state.activeVoltorbBoard == null) {
        if (state.activeVoltorbBoard == null) {
            onSaveVoltorbState(board, state.voltorbFlipLevel, state.voltorbFlipConsecutiveHighWins, 0, null)
        }
    }

    val laneColors = remember {
        listOf(
            Color(0xFFE0715B), // Coral
            Color(0xFF4AA85A), // Green
            Color(0xFFEB9838), // Orange
            Color(0xFF4D94DC), // Blue
            Color(0xFFA765D4)  // Purple
        )
    }

    val bgEmerald = Color(0xFF218653)
    val darkEmerald = Color(0xFF17663F)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgEmerald)
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Checkered Top Header (Faithful to HGSS Image 2)
        Surface(
            color = darkEmerald,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(2.dp, Color(0xFF0F4429)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "VOLTORB Flip Lv. ${board.level}",
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp
                )
                Text(
                    text = "Flip the Cards and Collect W!",
                    color = Color(0xFFD7F8E3),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp
                )
            }
        }

        // Multiplier & Game Over Legend
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF1D7A4B), RoundedCornerShape(8.dp))
                .border(1.5.dp, Color(0xFF0F4429), RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("1", "2", "3").forEach { num ->
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(24.dp)
                            .background(Color(0xFFD9C7A3), RoundedCornerShape(4.dp))
                            .border(1.5.dp, Color(0xFF6B5335), RoundedCornerShape(4.dp))
                    ) {
                        Text(
                            text = num,
                            color = Color(0xFF3E2B16),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "...x1! ...x2! ...x3!",
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(24.dp)
                        .background(Color(0xFFD9C7A3), RoundedCornerShape(4.dp))
                        .border(1.5.dp, Color(0xFF6B5335), RoundedCornerShape(4.dp))
                ) {
                    Image(
                        bitmap = voltorbSprite.asImageBitmap(),
                        contentDescription = "Voltorb",
                        filterQuality = FilterQuality.None,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = "Game Over! 0!  •  ${board.lastEventText}",
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Two Beveled White Counter Panels
        val otDisplay = state.trainerOtName.ifBlank { "Player" }
        VoltorbCounterPanel(
            label = "${otDisplay}'s Collected W",
            valueText = state.watchSession.watts.coerceIn(0, 99999).toString().padStart(5, '0')
        )
        VoltorbCounterPanel(
            label = "Current Pot (${currentPointsDisplay} pts • 10 pts = 1W)",
            valueText = "${board.currentWatts}W"
        )

        // 5x5 Board + Row/Col Summary Headers + Memo/Quit Column
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (row in 0 until VoltorbFlipEngine.GRID_SIZE) {
                    val (rowPts, rowVolts) = remember(board, row) { VoltorbFlipEngine.rowSummary(board, row) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (col in 0 until VoltorbFlipEngine.GRID_SIZE) {
                            val idx = row * VoltorbFlipEngine.GRID_SIZE + col
                            val tile = board.tiles[idx]
                            VoltorbTileCard(
                                tile = tile,
                                laneColor = laneColors[row],
                                voltorbBitmap = voltorbSprite,
                                enabled = board.status == VoltorbFlipStatus.PLAYING && !tile.revealed,
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f),
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (memoOpen) {
                                        val updated = VoltorbFlipEngine.toggleMemo(board, idx, activeMemoMark)
                                        board = updated
                                        onSaveVoltorbState(
                                            updated,
                                            state.voltorbFlipLevel,
                                            state.voltorbFlipConsecutiveHighWins,
                                            0,
                                            null
                                        )
                                    } else {
                                        val next = VoltorbFlipEngine.flipTile(board, idx)
                                        board = next
                                        when (next.status) {
                                            VoltorbFlipStatus.PLAYING -> {
                                                onSaveVoltorbState(
                                                    next,
                                                    state.voltorbFlipLevel,
                                                    state.voltorbFlipConsecutiveHighWins,
                                                    0,
                                                    null
                                                )
                                            }
                                            VoltorbFlipStatus.WON -> {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                val nextLvl = VoltorbFlipEngine.nextLevelAfterRound(next)
                                                val payout = next.currentWatts
                                                onSaveVoltorbState(
                                                    next,
                                                    nextLvl,
                                                    next.consecutiveHighWins,
                                                    payout,
                                                    "Voltorb Flip Clear! +${payout}W (Lv.$nextLvl unlocked!)"
                                                )
                                            }
                                            VoltorbFlipStatus.LOST -> {
                                                triggerExplosionHaptic(context, haptics)
                                                val nextLvl = VoltorbFlipEngine.nextLevelAfterRound(next)
                                                onSaveVoltorbState(
                                                    next,
                                                    nextLvl,
                                                    0,
                                                    0,
                                                    "Hit a Voltorb! 0W this round."
                                                )
                                            }
                                            VoltorbFlipStatus.QUIT -> Unit
                                        }
                                    }
                                }
                            )
                        }
                        VoltorbSummaryCard(
                            points = rowPts,
                            voltorbs = rowVolts,
                            bgColor = laneColors[row],
                            voltorbBitmap = voltorbSprite,
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                        )
                    }
                }
                // Bottom Column Summary Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (col in 0 until VoltorbFlipEngine.GRID_SIZE) {
                        val (colPts, colVolts) = remember(board, col) { VoltorbFlipEngine.colSummary(board, col) }
                        VoltorbSummaryCard(
                            points = colPts,
                            voltorbs = colVolts,
                            bgColor = laneColors[col],
                            voltorbBitmap = voltorbSprite,
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                }
            }

            // Right Side: Open Memo + Quit Controls
            Column(
                modifier = Modifier.width(86.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                VoltorbTactileButton(
                    text = if (memoOpen) "Close\nMemo" else "Open\nMemo",
                    bgColor = if (memoOpen) Color(0xFFFFD54F) else Color(0xFF53B877),
                    textColor = if (memoOpen) Color(0xFF3E2723) else Color.White,
                    borderColor = Color(0xFF144E31),
                    enabled = board.status == VoltorbFlipStatus.PLAYING,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(78.dp),
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        memoOpen = !memoOpen
                    }
                )

                if (memoOpen && board.status == VoltorbFlipStatus.PLAYING) {
                    Surface(
                        color = Color(0xFF17663F),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.5.dp, Color(0xFF0E3F27)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "MEMO",
                                color = Color.White,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                MemoStampButton(
                                    selected = activeMemoMark == VoltorbMemoMark.VOLTORB,
                                    onClick = { activeMemoMark = VoltorbMemoMark.VOLTORB }
                                ) {
                                    VoltorbMemoCoin(
                                        mark = VoltorbMemoMark.VOLTORB,
                                        voltorbBitmap = voltorbSprite,
                                        large = false,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                MemoStampButton(
                                    selected = activeMemoMark == VoltorbMemoMark.ONE,
                                    onClick = { activeMemoMark = VoltorbMemoMark.ONE }
                                ) {
                                    VoltorbMemoCoin(
                                        mark = VoltorbMemoMark.ONE,
                                        voltorbBitmap = voltorbSprite,
                                        large = false,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                MemoStampButton(
                                    selected = activeMemoMark == VoltorbMemoMark.TWO,
                                    onClick = { activeMemoMark = VoltorbMemoMark.TWO }
                                ) {
                                    VoltorbMemoCoin(
                                        mark = VoltorbMemoMark.TWO,
                                        voltorbBitmap = voltorbSprite,
                                        large = false,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                MemoStampButton(
                                    selected = activeMemoMark == VoltorbMemoMark.THREE,
                                    onClick = { activeMemoMark = VoltorbMemoMark.THREE }
                                ) {
                                    VoltorbMemoCoin(
                                        mark = VoltorbMemoMark.THREE,
                                        voltorbBitmap = voltorbSprite,
                                        large = false,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                VoltorbTactileButton(
                    text = if (board.status == VoltorbFlipStatus.PLAYING) {
                        if (board.currentWatts > 0) "Cash Out\n+${board.currentWatts}W" else "Quit\n(Lv.1)"
                    } else {
                        "Play\nLv.$pendingNextLevel"
                    },
                    bgColor = Color(0xFF3E83D8),
                    textColor = Color.White,
                    borderColor = Color(0xFF1E4C8A),
                    enabled = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (board.status == VoltorbFlipStatus.PLAYING) {
                            val (quitState, banked) = VoltorbFlipEngine.quitBoard(board)
                            board = quitState
                            memoOpen = false
                            onSaveVoltorbState(
                                quitState,
                                1,
                                0,
                                banked,
                                if (banked > 0) "Voltorb Flip: cashed out +${banked}W (reset to Lv.1)!" else "Voltorb Flip round reset to Lv.1."
                            )
                        } else {
                            val fresh = VoltorbFlipEngine.newBoard(
                                level = pendingNextLevel,
                                consecutiveHighWins = pendingNextStreak
                            )
                            board = fresh
                            memoOpen = false
                            onSaveVoltorbState(
                                fresh,
                                pendingNextLevel,
                                pendingNextStreak,
                                0,
                                null
                            )
                        }
                    }
                )
            }
        }

        if (board.status != VoltorbFlipStatus.PLAYING) {
            val won = board.status == VoltorbFlipStatus.WON
            val banked = board.status == VoltorbFlipStatus.QUIT && board.currentWatts > 0
            Surface(
                color = if (won || banked) Color(0xFFFFF8E1) else Color(0xFFFFEBEE),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(2.dp, if (won || banked) Color(0xFFFFB300) else Color(0xFFE53935)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                won -> "Board Cleared! +${board.currentWatts}W"
                                banked -> "Cashed Out! +${board.currentWatts}W"
                                board.status == VoltorbFlipStatus.QUIT -> "Quit Game (0W)"
                                else -> "Voltorb Detonated! 0W"
                            },
                            color = Color(0xFF1F2937),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = if (board.status == VoltorbFlipStatus.QUIT) {
                                "Next Round: Lv.1 (New Run)"
                            } else {
                                "Next Round: Lv.$pendingNextLevel"
                            },
                            color = Color(0xFF4B5563),
                            fontSize = 12.sp
                        )
                    }
                    Button(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            val fresh = VoltorbFlipEngine.newBoard(
                                level = pendingNextLevel,
                                consecutiveHighWins = pendingNextStreak
                            )
                            board = fresh
                            memoOpen = false
                            onSaveVoltorbState(
                                fresh,
                                pendingNextLevel,
                                pendingNextStreak,
                                0,
                                null
                            )
                        }
                    ) {
                        Text("Play Lv.$pendingNextLevel")
                    }
                }
            }
        }
    }
}

@Composable
private fun VoltorbCounterPanel(label: String, valueText: String) {
    Surface(
        color = Color(0xFFF6F6F6),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(2.dp, Color(0xFF2D5942)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = Color(0xFF333333),
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = valueText,
                color = Color(0xFF222222),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 20.sp,
                letterSpacing = 1.5.sp
            )
        }
    }
}

@Composable
private fun VoltorbTileCard(
    tile: com.pkwalker.shared.gamecorner.VoltorbFlipTile,
    laneColor: Color,
    voltorbBitmap: android.graphics.Bitmap,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.90f else 1f,
        animationSpec = tween(80),
        label = "tile_press"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(5.dp))
            .background(
                when {
                    !tile.revealed -> Color(0xFF1F7D4E)
                    tile.value == 0 -> Color(0xFFE05246)
                    else -> Color(0xFFE3D3B3)
                }
            )
            .border(
                width = 2.dp,
                color = if (!tile.revealed) Color(0xFF124A2E) else Color(0xFF6B5335),
                shape = RoundedCornerShape(5.dp)
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        if (!tile.revealed) {
            // 2x2 subtle green checkerboard pattern inside unflipped card
            Column(modifier = Modifier.fillMaxSize().padding(3.dp)) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Box(modifier = Modifier.weight(1f).fillMaxSize().background(Color(0xFF28965E)))
                    Box(modifier = Modifier.weight(1f).fillMaxSize().background(Color(0xFF1D7447)))
                }
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Box(modifier = Modifier.weight(1f).fillMaxSize().background(Color(0xFF1D7447)))
                    Box(modifier = Modifier.weight(1f).fillMaxSize().background(Color(0xFF28965E)))
                }
            }
            // Prominent Memo Coin / Token Overlay
            val activeMarks = remember(tile.memoVoltorb, tile.memoOne, tile.memoTwo, tile.memoThree) {
                buildList {
                    if (tile.memoVoltorb) add(VoltorbMemoMark.VOLTORB)
                    if (tile.memoOne) add(VoltorbMemoMark.ONE)
                    if (tile.memoTwo) add(VoltorbMemoMark.TWO)
                    if (tile.memoThree) add(VoltorbMemoMark.THREE)
                }
            }
            if (activeMarks.isNotEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.28f))
                        .border(1.5.dp, Color(0xFFFFD54F).copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                        .padding(2.dp)
                ) {
                    if (activeMarks.size == 1) {
                        VoltorbMemoCoin(
                            mark = activeMarks.first(),
                            voltorbBitmap = voltorbBitmap,
                            large = true,
                            modifier = Modifier.fillMaxSize(0.76f)
                        )
                    } else {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Row(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) {
                                    if (tile.memoVoltorb) {
                                        VoltorbMemoCoin(VoltorbMemoMark.VOLTORB, voltorbBitmap, large = false, modifier = Modifier.fillMaxSize(0.88f))
                                    }
                                }
                                Box(modifier = Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) {
                                    if (tile.memoOne) {
                                        VoltorbMemoCoin(VoltorbMemoMark.ONE, voltorbBitmap, large = false, modifier = Modifier.fillMaxSize(0.88f))
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) {
                                    if (tile.memoTwo) {
                                        VoltorbMemoCoin(VoltorbMemoMark.TWO, voltorbBitmap, large = false, modifier = Modifier.fillMaxSize(0.88f))
                                    }
                                }
                                Box(modifier = Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) {
                                    if (tile.memoThree) {
                                        VoltorbMemoCoin(VoltorbMemoMark.THREE, voltorbBitmap, large = false, modifier = Modifier.fillMaxSize(0.88f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else if (tile.value == 0) {
            Image(
                bitmap = voltorbBitmap.asImageBitmap(),
                contentDescription = "Voltorb",
                filterQuality = FilterQuality.None,
                modifier = Modifier.size(26.dp)
            )
        } else {
            Text(
                text = tile.value.toString(),
                color = if (tile.value > 1) Color(0xFF7B241C) else Color(0xFF3E2B16),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp
            )
        }
        // Subtle lane tint dot at edge when unrevealed
        if (!tile.revealed) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(2.dp)
                    .size(4.dp)
                    .background(laneColor.copy(alpha = 0.7f), CircleShape)
            )
        }
    }
}

@Composable
private fun VoltorbSummaryCard(
    points: Int,
    voltorbs: Int,
    bgColor: Color,
    voltorbBitmap: android.graphics.Bitmap,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(bgColor)
            .border(1.5.dp, Color(0xFF124A2E), RoundedCornerShape(5.dp))
            .padding(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = points.toString().padStart(2, '0'),
            color = Color(0xFF141414),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 12.sp,
            lineHeight = 12.sp
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.65f))
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Image(
                bitmap = voltorbBitmap.asImageBitmap(),
                contentDescription = null,
                filterQuality = FilterQuality.None,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = voltorbs.toString(),
                color = Color(0xFF141414),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.sp,
                lineHeight = 12.sp
            )
        }
    }
}

@Composable
private fun VoltorbTactileButton(
    text: String,
    bgColor: Color,
    textColor: Color,
    borderColor: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.94f else 1f,
        animationSpec = tween(80),
        label = "vflip_btn"
    )
    Surface(
        color = if (enabled) bgColor else bgColor.copy(alpha = 0.5f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(2.dp, borderColor),
        shadowElevation = if (pressed) 0.dp else 3.dp,
        modifier = modifier
            .scale(scale)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(4.dp)) {
            Text(
                text = text,
                color = textColor,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                lineHeight = 15.sp
            )
        }
    }
}

@Composable
private fun MemoStampButton(
    selected: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        color = if (selected) Color(0xFFFFD54F) else Color(0xFF28965E),
        contentColor = if (selected) Color(0xFF3E2723) else Color.White,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.5.dp, if (selected) Color.White else Color(0xFF0E3F27)),
        modifier = Modifier
            .size(32.dp)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
private fun VoltorbMemoCoin(
    mark: VoltorbMemoMark,
    voltorbBitmap: android.graphics.Bitmap,
    large: Boolean,
    modifier: Modifier = Modifier
) {
    val fillColor = when (mark) {
        VoltorbMemoMark.VOLTORB -> Color(0xFFFFFFFF)
        VoltorbMemoMark.ONE -> Color(0xFFF1F5F9)
        VoltorbMemoMark.TWO -> Color(0xFFFFD54F)
        VoltorbMemoMark.THREE -> Color(0xFFFF7043)
    }
    val rimColor = when (mark) {
        VoltorbMemoMark.VOLTORB -> Color(0xFFD32F2F)
        VoltorbMemoMark.ONE -> Color(0xFF334155)
        VoltorbMemoMark.TWO -> Color(0xFF795548)
        VoltorbMemoMark.THREE -> Color(0xFF4E342E)
    }
    val labelColor = when (mark) {
        VoltorbMemoMark.THREE -> Color.White
        else -> Color(0xFF1E293B)
    }
    Surface(
        shape = CircleShape,
        color = fillColor,
        border = BorderStroke(if (large) 2.5.dp else 1.5.dp, rimColor),
        shadowElevation = if (large) 3.dp else 1.dp,
        modifier = modifier.aspectRatio(1f)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            when (mark) {
                VoltorbMemoMark.VOLTORB -> Image(
                    bitmap = voltorbBitmap.asImageBitmap(),
                    contentDescription = "Voltorb Memo",
                    filterQuality = FilterQuality.None,
                    modifier = Modifier.fillMaxSize(0.78f)
                )
                VoltorbMemoMark.ONE -> Text(
                    text = "1",
                    color = labelColor,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (large) 16.sp else 9.sp,
                    lineHeight = if (large) 16.sp else 9.sp
                )
                VoltorbMemoMark.TWO -> Text(
                    text = "2",
                    color = labelColor,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (large) 16.sp else 9.sp,
                    lineHeight = if (large) 16.sp else 9.sp
                )
                VoltorbMemoMark.THREE -> Text(
                    text = "3",
                    color = labelColor,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (large) 16.sp else 9.sp,
                    lineHeight = if (large) 16.sp else 9.sp
                )
            }
        }
    }
}

private fun triggerExplosionHaptic(
    context: Context,
    fallback: androidx.compose.ui.hapticfeedback.HapticFeedback
) {
    val didVibrate = runCatching {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return@runCatching false

        if (!vibrator.hasVibrator()) return@runCatching false
        val timings = longArrayOf(0L, 75L, 45L, 165L)
        val effect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && vibrator.hasAmplitudeControl()) {
            VibrationEffect.createWaveform(timings, intArrayOf(0, 220, 0, 255), -1)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            VibrationEffect.createWaveform(timings, -1)
        } else {
            null
        }
        if (effect != null) {
            vibrator.vibrate(effect)
            true
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(timings, -1)
            true
        }
    }.getOrDefault(false)

    if (!didVibrate) {
        fallback.performHapticFeedback(HapticFeedbackType.LongPress)
    }
}

@Composable
private fun PkSlotsMachineView(
    state: CompanionState,
    onApplySlotWatts: suspend (wattsDelta: Int, banner: String?) -> Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    var wager by remember { mutableIntStateOf(PkSlotsEngine.WAGER_1_LINE) }
    var spinning by remember { mutableStateOf(false) }
    val reelPositions = remember {
        mutableStateListOf<Int>().apply { addAll(PkSlotsEngine.secureRandomStartOffsets()) }
    }
    val reelStopped = remember { mutableStateListOf(true, true, true) }
    var lastPayout by remember { mutableIntStateOf(0) }
    var winningLines by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var statusMessage by remember { mutableStateOf("Choose Wager (5W / 15W / 25W) and tap SPIN!") }
    var showCombosDialog by remember { mutableStateOf(false) }

    val pikachuBmp = remember(state.spritePackVersion) {
        ParkSpriteRenderer.renderParkSprite(context, NationalDexCatalog.createPokemon(25, 10), outputSizePx = 96)
    }
    val voltorbBmp = remember(state.spritePackVersion) {
        ParkSpriteRenderer.renderParkSprite(context, NationalDexCatalog.createPokemon(100, 10), outputSizePx = 96)
    }
    val slowpokeBmp = remember(state.spritePackVersion) {
        ParkSpriteRenderer.renderParkSprite(context, NationalDexCatalog.createPokemon(79, 10), outputSizePx = 96)
    }
    val staryuBmp = remember(state.spritePackVersion) {
        ParkSpriteRenderer.renderParkSprite(context, NationalDexCatalog.createPokemon(120, 10), outputSizePx = 96)
    }
    val clefairyBmp = remember(state.spritePackVersion) {
        ParkSpriteRenderer.renderParkSprite(context, NationalDexCatalog.createPokemon(35, 10), outputSizePx = 96)
    }

    val infiniteTransition = rememberInfiniteTransition(label = "slots_anim")
    val flashPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "lamp_flash"
    )
    val clefairyBounce by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(680, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "clefairy_hop"
    )

    // Advance spinning reels smoothly
    LaunchedEffect(spinning) {
        if (!spinning) return@LaunchedEffect
        while (spinning) {
            delay(85L)
            for (r in 0..2) {
                if (!reelStopped[r]) {
                    reelPositions[r] = (reelPositions[r] + 1) % PkSlotsEngine.REEL_LENGTH
                }
            }
        }
    }

    fun stopReel(reelIdx: Int) {
        if (!spinning || reelStopped[reelIdx]) return
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        reelStopped[reelIdx] = true
        if (reelStopped.all { it }) {
            spinning = false
            val eval = PkSlotsEngine.evaluateSpin(reelPositions.toList(), wager)
            lastPayout = eval.totalPayoutWatts
            winningLines = eval.lineWins.map { it.paylineIndex }.toSet()
            if (eval.totalPayoutWatts > 0) {
                val topLabel = eval.lineWins.maxByOrNull { it.payoutWatts }?.label ?: "Win!"
                statusMessage = if (eval.isJackpot) {
                    "JACKPOT! Won +${eval.totalPayoutWatts}W!"
                } else {
                    "$topLabel (Total +${eval.totalPayoutWatts}W)"
                }
                scope.launch {
                    onApplySlotWatts(
                        eval.totalPayoutWatts,
                        "PKSlots: Won +${eval.totalPayoutWatts}W!"
                    )
                }
            } else {
                statusMessage = "No match this spin. Try again!"
            }
        }
    }

    fun startSpin() {
        if (spinning) return
        if (state.watchSession.watts < wager) {
            statusMessage = "Need ${wager}W to spin! Lower wager or earn more W."
            return
        }
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch {
            val deducted = onApplySlotWatts(-wager, null)
            if (!deducted) {
                statusMessage = "Need ${wager}W to spin!"
                return@launch
            }
            val starts = PkSlotsEngine.secureRandomStartOffsets()
            for (i in 0..2) {
                reelPositions[i] = starts[i]
                reelStopped[i] = false
            }
            lastPayout = 0
            winningLines = emptySet()
            statusMessage = "Reels spinning! Tap the 3 STOP buttons!"
            spinning = true
        }
    }

    val activeLines = PkSlotsEngine.activeLineIndicesForWager(wager)
    val cabinetGreen = Color(0xFF72CA4E)
    val cabinetDarkGreen = Color(0xFF3E8C28)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Retro FRLG Slot Cabinet (Faithful to Image 1 without GBA button hint bar)
        Surface(
            color = cabinetGreen,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(3.dp, Color(0xFF265C17)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Top Marquee Lamps + CREDIT / PAYOUT 7-segment LED Counters
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MarqueeLamp(lit = (spinning || lastPayout > 0) && flashPhase > 0.5f)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SlotLedDisplay(label = "CREDIT", value = state.watchSession.watts)
                        SlotLedDisplay(label = "PAYOUT", value = lastPayout)
                    }
                    MarqueeLamp(lit = (spinning || lastPayout > 0) && flashPhase <= 0.5f)
                }

                // Payline Badges + 3 Reels
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Left payline indicators: 3, 2, 1, 2, 3
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        PaylineBadge("3", Color(0xFF2ECC71), active = 3 in activeLines, winning = 3 in winningLines)
                        PaylineBadge("2", Color(0xFFF1C40F), active = 1 in activeLines, winning = 1 in winningLines)
                        PaylineBadge("1", Color(0xFF38BDF8), active = 0 in activeLines, winning = 0 in winningLines)
                        PaylineBadge("2", Color(0xFFF1C40F), active = 2 in activeLines, winning = 2 in winningLines)
                        PaylineBadge("3", Color(0xFF2ECC71), active = 4 in activeLines, winning = 4 in winningLines)
                    }

                    // 3 Reel Windows
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .background(Color(0xFF2B681A), RoundedCornerShape(10.dp))
                            .padding(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (r in 0..2) {
                            val visible = PkSlotsEngine.visibleColumn(r, reelPositions[r])
                            val isSpinningThisReel = spinning && !reelStopped[r]
                            Surface(
                                color = Color(0xFFF3F6F4),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(
                                    width = 2.dp,
                                    color = if (isSpinningThisReel) Color(0xFFFFD54F) else Color(0xFF1E293B)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(enabled = isSpinningThisReel) { stopReel(r) }
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf(visible.first, visible.second, visible.third).forEachIndexed { rowIdx, sym ->
                                        val isCenterRow = rowIdx == 1
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(54.dp)
                                                .background(
                                                    if (isCenterRow && 0 in activeLines) {
                                                        Color(0xFFE0F2FE).copy(alpha = 0.65f)
                                                    } else {
                                                        Color.Transparent
                                                    }
                                                )
                                        ) {
                                            SlotSymbolView(
                                                symbol = sym,
                                                pikachuBmp = pikachuBmp,
                                                voltorbBmp = voltorbBmp,
                                                slowpokeBmp = slowpokeBmp,
                                                staryuBmp = staryuBmp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Right payline indicators: 3, 2, 1, 2, 3
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        PaylineBadge("3", Color(0xFF2ECC71), active = 4 in activeLines, winning = 4 in winningLines)
                        PaylineBadge("2", Color(0xFFF1C40F), active = 1 in activeLines, winning = 1 in winningLines)
                        PaylineBadge("1", Color(0xFF38BDF8), active = 0 in activeLines, winning = 0 in winningLines)
                        PaylineBadge("2", Color(0xFFF1C40F), active = 2 in activeLines, winning = 2 in winningLines)
                        PaylineBadge("3", Color(0xFF2ECC71), active = 3 in activeLines, winning = 3 in winningLines)
                    }
                }

                // Bottom Strip: Bouncing Clefairy Mascots + 3 Tactile Circular STOP Buttons
                val hopPx = -(abs(clefairyBounce) * 7f).roundToInt()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        bitmap = clefairyBmp.asImageBitmap(),
                        contentDescription = "Clefairy",
                        filterQuality = FilterQuality.None,
                        modifier = Modifier
                            .size(44.dp)
                            .offset { IntOffset(0, hopPx) }
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        for (r in 0..2) {
                            val canStop = spinning && !reelStopped[r]
                            SlotStopButton(
                                active = canStop,
                                stopped = reelStopped[r],
                                onClick = { stopReel(r) }
                            )
                        }
                    }

                    Image(
                        bitmap = clefairyBmp.asImageBitmap(),
                        contentDescription = "Clefairy",
                        filterQuality = FilterQuality.None,
                        modifier = Modifier
                            .size(44.dp)
                            .offset { IntOffset(0, hopPx) }
                    )
                }
            }
        }

        // Status Feedback Strip
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = statusMessage,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }

        // Touchscreen Wager + Spin / Stop Next + Combos Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                PkSlotsEngine.WAGER_1_LINE to "5W (1 Line)",
                PkSlotsEngine.WAGER_3_LINES to "15W (3 Lines)",
                PkSlotsEngine.WAGER_5_LINES to "25W (5 Lines)"
            ).forEach { (w, lbl) ->
                val selected = wager == w
                if (selected) {
                    Button(
                        enabled = !spinning,
                        onClick = {},
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(lbl, fontSize = 11.sp, maxLines = 1)
                    }
                } else {
                    OutlinedButton(
                        enabled = !spinning,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            wager = w
                        },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(lbl, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    if (spinning) {
                        val nextToStop = reelStopped.indexOfFirst { !it }
                        if (nextToStop >= 0) stopReel(nextToStop)
                    } else {
                        startSpin()
                    }
                },
                enabled = spinning || state.watchSession.watts >= wager,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (spinning) Color(0xFFD32F2F) else MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .weight(2f)
                    .height(48.dp)
            ) {
                Text(
                    text = if (spinning) "STOP NEXT REEL" else "SPIN (${wager}W)",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                )
            }
            OutlinedButton(
                onClick = { showCombosDialog = true },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Text("Combos", fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showCombosDialog) {
        AlertDialog(
            onDismissRequest = { showCombosDialog = false },
            title = { Text("PKSlots Payout Combos") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("• 7 - 7 - 7 : +1,500 W (Jackpot!)", fontWeight = FontWeight.Bold, color = Color(0xFFD32F2F))
                    Text("• Pikachu - Pikachu - Pikachu : +400 W", fontWeight = FontWeight.SemiBold)
                    Text("• Voltorb - Voltorb - Voltorb : +150 W", fontWeight = FontWeight.SemiBold)
                    Text("• Slowpoke - Slowpoke - Slowpoke : +75 W")
                    Text("• Staryu - Staryu - Staryu : +40 W")
                    Text("• Cherries x3 : +35 W")
                    Text("• Cherries x2 (left) : +15 W")
                    Text("• Cherries x1 (left) : +5 W")
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Wager 5W = Center Line • 15W = All 3 Rows • 25W = All 3 Rows + 2 Diagonals",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(onClick = { showCombosDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun MarqueeLamp(lit: Boolean) {
    Surface(
        color = if (lit) Color(0xFFFFB300) else Color(0xFFD86C28),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(2.dp, Color(0xFF4E2608)),
        modifier = Modifier.size(width = 48.dp, height = 22.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (lit) Color(0xFFFFF176).copy(alpha = 0.6f) else Color.Transparent)
        )
    }
}

@Composable
private fun SlotLedDisplay(label: String, value: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            color = Color(0xFF14330C),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 10.sp
        )
        Surface(
            color = Color(0xFF14181E),
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.5.dp, Color(0xFF2B681A))
        ) {
            Text(
                text = value.coerceIn(0, 99999).toString().padStart(5, '0'),
                color = Color(0xFFFFD54F),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp,
                letterSpacing = 1.5.sp,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun PaylineBadge(
    numberText: String,
    color: Color,
    active: Boolean,
    winning: Boolean
) {
    val bg = when {
        winning -> Color(0xFFFFFFFF)
        active -> color
        else -> color.copy(alpha = 0.28f)
    }
    val border = if (winning) Color(0xFFFFB300) else Color(0xFF1C3D12)
    Surface(
        color = bg,
        shape = CircleShape,
        border = BorderStroke(if (winning) 2.5.dp else 1.5.dp, border),
        modifier = Modifier.size(width = 26.dp, height = 20.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = numberText,
                color = if (winning) Color(0xFFD32F2F) else Color(0xFF111827),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun SlotStopButton(
    active: Boolean,
    stopped: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && active) 0.86f else 1f,
        animationSpec = tween(70),
        label = "stop_btn"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(if (active) Color(0xFF2E7D32) else Color(0xFF255B1C))
            .border(
                width = 2.5.dp,
                color = if (active) Color(0xFFFFF176) else Color(0xFF1A4312),
                shape = CircleShape
            )
            .clickable(
                enabled = active,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(
                    when {
                        active -> Color.White
                        stopped -> Color(0xFFCFD8DC)
                        else -> Color(0xFFE2E8F0)
                    }
                )
                .border(2.dp, Color(0xFF1E293B), CircleShape)
        ) {
            if (active) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(Color(0xFFD32F2F), CircleShape)
                )
            }
        }
    }
}

@Composable
private fun SlotSymbolView(
    symbol: SlotSymbol,
    pikachuBmp: android.graphics.Bitmap,
    voltorbBmp: android.graphics.Bitmap,
    slowpokeBmp: android.graphics.Bitmap,
    staryuBmp: android.graphics.Bitmap
) {
    when (symbol) {
        SlotSymbol.SEVEN -> SevenSymbolCanvas(modifier = Modifier.size(44.dp))
        SlotSymbol.CHERRIES -> CherriesSymbolCanvas(modifier = Modifier.size(44.dp))
        SlotSymbol.PIKACHU -> Image(
            bitmap = pikachuBmp.asImageBitmap(),
            contentDescription = "Pikachu",
            filterQuality = FilterQuality.None,
            modifier = Modifier.size(44.dp)
        )
        SlotSymbol.VOLTORB -> Image(
            bitmap = voltorbBmp.asImageBitmap(),
            contentDescription = "Voltorb",
            filterQuality = FilterQuality.None,
            modifier = Modifier.size(44.dp)
        )
        SlotSymbol.SLOWPOKE -> Image(
            bitmap = slowpokeBmp.asImageBitmap(),
            contentDescription = "Slowpoke",
            filterQuality = FilterQuality.None,
            modifier = Modifier.size(44.dp)
        )
        SlotSymbol.STARYU -> Image(
            bitmap = staryuBmp.asImageBitmap(),
            contentDescription = "Staryu",
            filterQuality = FilterQuality.None,
            modifier = Modifier.size(44.dp)
        )
    }
}

@Composable
private fun SevenSymbolCanvas(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.14f, h * 0.16f)
            lineTo(w * 0.86f, h * 0.16f)
            lineTo(w * 0.86f, h * 0.32f)
            lineTo(w * 0.50f, h * 0.86f)
            lineTo(w * 0.28f, h * 0.86f)
            lineTo(w * 0.62f, h * 0.34f)
            lineTo(w * 0.14f, h * 0.34f)
            close()
        }
        drawPath(path = path, color = Color(0xFFE53935))
        drawPath(
            path = path,
            color = Color(0xFFFFD54F),
            style = Stroke(width = w * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
private fun CherriesSymbolCanvas(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Stems
        drawLine(
            color = Color(0xFF2E7D32),
            start = Offset(w * 0.54f, h * 0.18f),
            end = Offset(w * 0.34f, h * 0.58f),
            strokeWidth = w * 0.08f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color(0xFF2E7D32),
            start = Offset(w * 0.54f, h * 0.18f),
            end = Offset(w * 0.68f, h * 0.64f),
            strokeWidth = w * 0.08f,
            cap = StrokeCap.Round
        )
        // Leaf
        drawOval(
            color = Color(0xFF4CAF50),
            topLeft = Offset(w * 0.52f, h * 0.12f),
            size = Size(w * 0.28f, h * 0.16f)
        )
        // Left berry
        drawCircle(
            color = Color(0xFFD32F2F),
            radius = w * 0.20f,
            center = Offset(w * 0.32f, h * 0.66f)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.7f),
            radius = w * 0.05f,
            center = Offset(w * 0.26f, h * 0.59f)
        )
        // Right berry
        drawCircle(
            color = Color(0xFFE53935),
            radius = w * 0.20f,
            center = Offset(w * 0.68f, h * 0.70f)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.7f),
            radius = w * 0.05f,
            center = Offset(w * 0.62f, h * 0.63f)
        )
    }
}
