package com.pkwalker.mobile.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pkwalker.mobile.data.CompanionState
import com.pkwalker.shared.catalog.BattleDataCatalog
import com.pkwalker.shared.catalog.CourseCatalog
import com.pkwalker.shared.engine.PkWalkerEngine
import com.pkwalker.shared.engine.RouteBattleEngine
import com.pkwalker.shared.engine.RouteBattleMode
import com.pkwalker.shared.engine.RouteBattleState
import com.pkwalker.shared.model.DisplayTheme
import com.pkwalker.shared.model.PokemonType
import com.pkwalker.shared.model.WalkerPokemon
import kotlinx.coroutines.launch

private enum class BattleCommandMenu {
    ROOT,
    MOVES,
    SWITCH
}

@Composable
fun RouteBattleScreen(
    state: CompanionState,
    onDeductWatts: suspend (Int) -> Boolean,
    onBattleFinished: suspend (RouteBattleState) -> Unit,
    onOpenHandheldEncounter: () -> Unit,
    onOpenHandheldWalker: () -> Unit,
    onGoToBox: () -> Unit,
    onOpenCourseDrawer: () -> Unit,
    onSpeciesSeen: (Int, String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val course = remember(state.selectedCourseId, state.watchSession.courseId) {
        CourseCatalog.findById(state.watchSession.courseId.ifBlank { state.selectedCourseId })
    }
    val selectedTeam = remember(state.pcBox, state.battleTeamIds) {
        val byId = state.pcBox.associateBy { it.id }
        state.battleTeamIds.mapNotNull { byId[it] }.take(3)
    }
    val maxVisitors = PkWalkerEngine.maxVisitorsFor(state.watchSession)
    val visitorBagFull = state.watchSession.caughtVisitors.size >= maxVisitors
    val hasActivePartner = state.watchSession.activePokemon != null

    var activeBattle by remember { mutableStateOf<RouteBattleState?>(null) }
    var commandMenu by remember { mutableStateOf(BattleCommandMenu.ROOT) }
    var outcomeCommitted by remember { mutableStateOf(false) }
    val reportedEnemyIds = remember { mutableSetOf<String>() }

    val battle = activeBattle
    if (battle == null) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Route Battles (3v3)", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Route: ${course.name} • ${course.weatherBonusType.name} affinity",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = "${state.watchSession.watts}W",
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        Text(
                            text = "Opposing squads scale dynamically to your current strolling zone and team level.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedButton(onClick = onOpenCourseDrawer) {
                            Text("Change Stroll Route (${course.name})")
                        }
                    }
                }
            }

            // Selected 3v3 Team
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Your 3v3 Team (${selectedTeam.size}/3)", fontWeight = FontWeight.Bold)
                            OutlinedButton(onClick = onGoToBox) { Text("Pick Team in Box") }
                        }
                        if (selectedTeam.isEmpty()) {
                            Text(
                                text = "No companions assigned to your 3v3 team (0/3). Pick 1–3 companions from your Box to battle.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                selectedTeam.forEach { member ->
                                    val sprite = remember(member.id, member.speciesId, member.isShiny, state.spritePackVersion, state.theme) {
                                        ParkSpriteRenderer.renderParkSprite(
                                            context = context,
                                            pokemon = member,
                                            outputSizePx = 80,
                                            lcdMonochrome = state.theme == DisplayTheme.LCD_MONOCHROME
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Image(
                                                bitmap = sprite.asImageBitmap(),
                                                contentDescription = member.nickname,
                                                filterQuality = FilterQuality.None,
                                                modifier = Modifier.size(44.dp)
                                            )
                                            Text(
                                                text = member.nickname,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "Lv.${member.level}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Free Entry Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Free Entry Practice Battle", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Entry Terms: Free & unlimited (0W). Rewards reduced XP (50%), no Watt payout, and no bonus handheld encounter.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilledTonalButton(
                            enabled = selectedTeam.isNotEmpty(),
                            onClick = {
                                val next = RouteBattleEngine.startBattle(
                                    course = course,
                                    playerTeam = selectedTeam,
                                    mode = RouteBattleMode.FREE_PRACTICE,
                                    trainerOtName = state.trainerOtName,
                                    trainerTid = state.trainerTid,
                                    trainerSid = state.trainerSid,
                                    canReceiveVisitor = hasActivePartner && !visitorBagFull,
                                    incenseSpeciesId = state.watchSession.activeIncenseSpeciesId,
                                    incenseCourseId = state.watchSession.activeIncenseCourseId
                                )
                                outcomeCommitted = false
                                reportedEnemyIds.clear()
                                commandMenu = BattleCommandMenu.ROOT
                                activeBattle = next
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Start Free Battle (0W • Reduced XP)")
                        }
                    }
                }
            }

            // Boosted 15W Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Watt-Boosted Route Battle", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Entry Terms: Costs 15W per battle. Victory grants full 100% XP, +3–8W return, and a chance for your active companion to trigger a Handheld Walker route encounter (with a 1% shiny chance).",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (!hasActivePartner) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "No companion is currently strolling in your Walker. You can battle for XP & Watts, but bonus route visitor encounters require an active strolling partner.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    OutlinedButton(onClick = onGoToBox) {
                                        Text("Pick Strolling Partner in Box")
                                    }
                                }
                            }
                        } else if (visitorBagFull) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Notice: Walker visitor slots are full (${state.watchSession.caughtVisitors.size}/$maxVisitors). You cannot receive a visitor reward from battling until you return from stroll first.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        fontWeight = FontWeight.Medium
                                    )
                                    OutlinedButton(onClick = onOpenHandheldWalker) {
                                        Text("Go to Handheld Walker")
                                    }
                                }
                            }
                        }
                        Button(
                            enabled = selectedTeam.isNotEmpty() && state.watchSession.watts >= 15,
                            onClick = {
                                scope.launch {
                                    if (onDeductWatts(15)) {
                                        val next = RouteBattleEngine.startBattle(
                                            course = course,
                                            playerTeam = selectedTeam,
                                            mode = RouteBattleMode.WATT_BOOSTED,
                                            trainerOtName = state.trainerOtName,
                                            trainerTid = state.trainerTid,
                                            trainerSid = state.trainerSid,
                                            canReceiveVisitor = hasActivePartner && !visitorBagFull,
                                            incenseSpeciesId = state.watchSession.activeIncenseSpeciesId,
                                            incenseCourseId = state.watchSession.activeIncenseCourseId
                                        )
                                        outcomeCommitted = false
                                        reportedEnemyIds.clear()
                                        commandMenu = BattleCommandMenu.ROOT
                                        activeBattle = next
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (state.watchSession.watts >= 15) {
                                    "Start Boosted Battle (15W • Full Rewards)"
                                } else {
                                    "Need 15W (Have ${state.watchSession.watts}W)"
                                }
                            )
                        }
                    }
                }
            }

            if (state.pendingRouteEncounter != null) {
                val activePartner = state.watchSession.activePokemon
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (activePartner != null) {
                                    "Oh! ${activePartner.nickname} has found someone?"
                                } else {
                                    "A wild route visitor is waiting!"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (activePartner != null) {
                                    "A wild route visitor appeared near your Handheld Walker!"
                                } else {
                                    "Send a companion from your Box to your Walker first so they can meet this visitor."
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (activePartner != null) {
                                Button(onClick = onOpenHandheldEncounter) {
                                    Text("Meet Visitor on Handheld Walker")
                                }
                            } else {
                                Button(onClick = onGoToBox) {
                                    Text("Pick Strolling Partner in Box")
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    // Commit finished battle rewards once
    LaunchedEffect(battle.finished) {
        if (battle.finished && !outcomeCommitted) {
            outcomeCommitted = true
            onBattleFinished(battle)
        }
    }

    // Record each opponent species as Seen as soon as it enters battle
    LaunchedEffect(battle.activeEnemy.pokemon.id) {
        val enemyMon = battle.activeEnemy.pokemon
        if (reportedEnemyIds.add(enemyMon.id)) {
            onSpeciesSeen(enemyMon.speciesId, "${course.name} (Battle)")
        }
    }

    // Active 3v3 Battle UI
    val pulseTransition = rememberInfiniteTransition(label = "battleBob")
    val idleBob by pulseTransition.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bobOffset"
    )
    val hitAnim = remember { Animatable(0f) }
    LaunchedEffect(battle.turnNumber) {
        if (battle.turnNumber > 0) {
            hitAnim.snapTo(1f)
            hitAnim.animateTo(0f, animationSpec = tween(420))
        }
    }

    val effectColor = remember(battle.lastHitType) { battleTypeColor(battle.lastHitType ?: PokemonType.NORMAL) }
    val arenaTopColor = remember(battle.routeElement) { battleTypeColor(battle.routeElement).copy(alpha = 0.28f) }
    val arenaGroundColor = remember(battle.routeElement) { battleTypeColor(battle.routeElement).copy(alpha = 0.45f) }
    val playerMon = battle.activePlayer.pokemon
    val enemyMon = battle.activeEnemy.pokemon
    val playerSprite = remember(playerMon.id, playerMon.speciesId, playerMon.isShiny, state.spritePackVersion, state.theme) {
        ParkSpriteRenderer.renderParkSprite(
            context = context,
            pokemon = playerMon,
            outputSizePx = 128,
            lcdMonochrome = state.theme == DisplayTheme.LCD_MONOCHROME
        )
    }
    val enemySprite = remember(enemyMon.id, enemyMon.speciesId, enemyMon.isShiny, state.spritePackVersion, state.theme) {
        ParkSpriteRenderer.renderParkSprite(
            context = context,
            pokemon = enemyMon,
            outputSizePx = 128,
            lcdMonochrome = state.theme == DisplayTheme.LCD_MONOCHROME
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Battle Arena Card (100% procedural graphics + sprites)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF0F172A), arenaTopColor, Color(0xFF1E293B))
                        )
                    )
                    .padding(12.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    // Opponent platform ellipse
                    drawOval(
                        color = arenaGroundColor,
                        topLeft = Offset(w * 0.56f, h * 0.42f),
                        size = androidx.compose.ui.geometry.Size(w * 0.38f, h * 0.16f)
                    )
                    // Player platform ellipse
                    drawOval(
                        color = arenaGroundColor,
                        topLeft = Offset(w * 0.06f, h * 0.78f),
                        size = androidx.compose.ui.geometry.Size(w * 0.42f, h * 0.18f)
                    )
                    // Procedural attack slash & burst ring
                    val p = hitAnim.value
                    if (p > 0.05f) {
                        val hitCenter = if (battle.lastHitTargetIsEnemy == false) {
                    Offset(w * 0.24f, h * 0.68f)
                } else {
                    Offset(w * 0.74f, h * 0.34f)
                }
                        drawCircle(
                            color = effectColor.copy(alpha = p * 0.65f),
                            radius = (1f - p) * 58f + 16f,
                            center = hitCenter,
                            style = Stroke(width = 6f)
                        )
                        drawLine(
                            color = effectColor.copy(alpha = p),
                            start = hitCenter + Offset(-34f * p, -28f * p),
                            end = hitCenter + Offset(34f * p, 28f * p),
                            strokeWidth = 7f
                        )
                    }
                }

                // Opponent HUD top-left
                val enemyAlreadyCaught = state.discoveredDex[enemyMon.speciesId]?.caught == true
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth(0.56f)
                        .background(Color(0xB30F172A), RoundedCornerShape(10.dp))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${battle.trainerTitle} ${battle.trainerName} • ${enemyMon.speciesName} Lv.${enemyMon.level}",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (enemyAlreadyCaught) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Already caught",
                                tint = Color(0xFF4ADE80),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    val enemyFrac = (battle.activeEnemy.currentHp.toFloat() / battle.activeEnemy.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { enemyFrac },
                        color = hpBarColor(enemyFrac),
                        trackColor = Color(0xFF334155),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        battle.enemyTeam.forEach { slot ->
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (slot.isFainted) Color(0xFF475569) else Color(0xFF22C55E))
                            )
                        }
                    }
                }

                // Opponent Sprite top-right
                Image(
                    bitmap = enemySprite.asImageBitmap(),
                    contentDescription = enemyMon.speciesName,
                    filterQuality = FilterQuality.None,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 24.dp, end = 18.dp)
                        .size(84.dp)
                        .graphicsLayer { translationY = -idleBob }
                )

                // Player Sprite bottom-left (flipped horizontally so companion faces enemy)
                Image(
                    bitmap = playerSprite.asImageBitmap(),
                    contentDescription = playerMon.nickname,
                    filterQuality = FilterQuality.None,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 18.dp, bottom = 10.dp)
                        .size(92.dp)
                        .graphicsLayer {
                            scaleX = -1f
                            translationY = idleBob
                        }
                )

                // Player HUD bottom-right
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .fillMaxWidth(0.56f)
                        .background(Color(0xB30F172A), RoundedCornerShape(10.dp))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${playerMon.nickname} Lv.${playerMon.level}",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!playerMon.heldItemName.isNullOrBlank()) {
                        Text(
                            text = if (battle.activePlayer.heldItemConsumed) {
                                "Item: ${playerMon.heldItemName} (used)"
                            } else {
                                "Item: ${playerMon.heldItemName}"
                            },
                            color = Color(0xFF94A3B8),
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val playerFrac = (battle.activePlayer.currentHp.toFloat() / battle.activePlayer.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { playerFrac },
                        color = hpBarColor(playerFrac),
                        trackColor = Color(0xFF334155),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${battle.activePlayer.currentHp}/${battle.activePlayer.maxHp} HP",
                            color = Color(0xFFCBD5E1),
                            fontSize = 10.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            battle.playerTeam.forEach { slot ->
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (slot.isFainted) Color(0xFF475569) else Color(0xFF38BDF8))
                                )
                            }
                        }
                    }
                }
            }
        }

        // Turn log
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                battle.turnLog.takeLast(3).forEach { line ->
                    Text(line, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // Controls
        if (battle.finished) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (battle.playerWon) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    }
                )
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (battle.playerWon) "Victory!" else "Defeated!",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = buildString {
                            val totalXp = battle.xpGainedById.values.sum()
                            append("Total XP Earned: +$totalXp")
                            if (battle.wattsBonusEarned > 0) append(" • +${battle.wattsBonusEarned}W returned")
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (battle.triggeredEncounter != null) {
                        val activeName = state.watchSession.activePokemon?.nickname ?: "Your companion"
                        Text(
                            text = "Oh! $activeName has found someone?",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (battle.triggeredEncounter != null) {
                            Button(
                                onClick = {
                                    activeBattle = null
                                    onOpenHandheldEncounter()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Open Handheld")
                            }
                        }
                        OutlinedButton(
                            onClick = { activeBattle = null },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Back to Lobby")
                        }
                    }
                }
            }
        } else {
            val effectiveMenu = if (battle.mustSwitch || battle.activePlayer.isFainted) BattleCommandMenu.SWITCH else commandMenu
            when (effectiveMenu) {
                BattleCommandMenu.ROOT -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { commandMenu = BattleCommandMenu.MOVES },
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                        ) {
                            Text("Moves", fontWeight = FontWeight.Bold)
                        }
                        FilledTonalButton(
                            onClick = { commandMenu = BattleCommandMenu.SWITCH },
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                        ) {
                            Text("Switch", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                BattleCommandMenu.MOVES -> {
                    val lockedMove = battle.activePlayer.lockedMoveName
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (lockedMove != null) {
                            Text(
                                text = "Choice Locked on $lockedMove (Switch to reset)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        val moves = battle.activePlayer.pokemon.moves.take(4)
                        val rows = moves.chunked(2)
                        rows.forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { moveName ->
                                    val moveDef = BattleDataCatalog.findMove(moveName)
                                    val ppLeft = battle.activePlayer.movePps[moveName] ?: (moveDef?.maxPp ?: 15)
                                    val maxPp = moveDef?.maxPp ?: 15
                                    val moveAllowed = ppLeft > 0 && (lockedMove == null || lockedMove == moveName)
                                    OutlinedButton(
                                        enabled = moveAllowed,
                                        onClick = {
                                            activeBattle = RouteBattleEngine.executeMove(battle, moveName)
                                            commandMenu = BattleCommandMenu.ROOT
                                        },
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                                    ) {
                                        Column(horizontalAlignment = Alignment.Start, modifier = Modifier.fillMaxWidth()) {
                                            Text(
                                                text = moveName,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${moveDef?.type?.name ?: "NORMAL"} • Pwr ${moveDef?.power ?: 40} • PP $ppLeft/$maxPp",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                        OutlinedButton(
                            onClick = { commandMenu = BattleCommandMenu.ROOT },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Back") }
                    }
                }

                BattleCommandMenu.SWITCH -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (battle.activePlayer.isFainted) {
                                "Companion fainted! Choose next companion:"
                            } else {
                                "Switch active companion:"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        battle.playerTeam.forEachIndexed { idx, slot ->
                            val isCurrent = idx == battle.activePlayerIndex
                            val canSwitch = !slot.isFainted && !isCurrent
                            OutlinedButton(
                                enabled = canSwitch,
                                onClick = {
                                    activeBattle = RouteBattleEngine.switchActiveCompanion(battle, idx)
                                    commandMenu = BattleCommandMenu.ROOT
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${slot.pokemon.nickname} (Lv.${slot.pokemon.level})",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = when {
                                            slot.isFainted -> "FAINTED"
                                            isCurrent -> "ACTIVE (${slot.currentHp}/${slot.maxHp})"
                                            else -> "${slot.currentHp}/${slot.maxHp} HP"
                                        },
                                        color = if (slot.isFainted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        if (!battle.activePlayer.isFainted) {
                            OutlinedButton(
                                onClick = { commandMenu = BattleCommandMenu.ROOT },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Back") }
                        }
                    }
                }
            }
        }
    }
}

private fun hpBarColor(fraction: Float): Color = when {
    fraction > 0.5f -> Color(0xFF22C55E)
    fraction > 0.22f -> Color(0xFFF59E0B)
    else -> Color(0xFFEF4444)
}

private fun battleTypeColor(type: PokemonType): Color = when (type) {
    PokemonType.FIRE -> Color(0xFFEF4444)
    PokemonType.WATER -> Color(0xFF3B82F6)
    PokemonType.GRASS -> Color(0xFF22C55E)
    PokemonType.ELECTRIC -> Color(0xFFEAB308)
    PokemonType.ICE -> Color(0xFF06B6D4)
    PokemonType.FIGHTING -> Color(0xFFDC2626)
    PokemonType.POISON -> Color(0xFFA855F7)
    PokemonType.GROUND -> Color(0xFFD97706)
    PokemonType.FLYING -> Color(0xFF818CF8)
    PokemonType.PSYCHIC -> Color(0xFFEC4899)
    PokemonType.BUG -> Color(0xFF84CC16)
    PokemonType.ROCK -> Color(0xFFB45309)
    PokemonType.GHOST -> Color(0xFF7C3AED)
    PokemonType.DRAGON -> Color(0xFF6366F1)
    PokemonType.DARK -> Color(0xFF78716C)
    PokemonType.STEEL -> Color(0xFF64748B)
    PokemonType.FAIRY -> Color(0xFFF472B6)
    PokemonType.NORMAL -> Color(0xFF94A3B8)
}
