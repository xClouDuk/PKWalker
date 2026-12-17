package com.pkwalker.mobile.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.pkwalker.mobile.data.CompanionState
import com.pkwalker.shared.catalog.CourseCatalog
import com.pkwalker.shared.catalog.ItemCatalog
import com.pkwalker.shared.catalog.NationalDexCatalog
import com.pkwalker.shared.engine.DowsingState
import com.pkwalker.shared.engine.PkWalkerEngine
import com.pkwalker.shared.engine.PokeRadarBattleState
import com.pkwalker.shared.engine.RadarBattleAction
import com.pkwalker.shared.engine.WakeGiftResult
import com.pkwalker.shared.model.DisplayTheme
import com.pkwalker.shared.model.TemperatureFormatter
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun PhoneWalkerScreen(
    state: CompanionState,
    connectedWatches: List<String>,
    hasHardwareStepCounter: Boolean,
    radarBattle: PokeRadarBattleState?,
    dowsingState: DowsingState?,
    onTogglePhoneWalkerMode: (Boolean) -> Unit,
    onOpenCourseDrawer: () -> Unit,
    onCheckGift: () -> Unit,
    onStartRadar: () -> Unit,
    onRadarAction: (RadarBattleAction) -> Unit,
    onFinishRadar: () -> Unit,
    onStartDowsing: () -> Unit,
    onPickDowsingPatch: (Int) -> Unit,
    onFinishDowsing: () -> Unit,
    onToggleUncappedXp: (Boolean) -> Unit,
    onReturnStroll: () -> Unit,
    onGoToBox: () -> Unit,
    onOpenPendingRouteEncounter: () -> Unit = {},
    latestGiftReveal: WakeGiftResult? = null,
    onDismissGiftReveal: () -> Unit = {}
) {
    val context = LocalContext.current
    val session = state.watchSession
    val course = remember(session.courseId, state.selectedCourseId) {
        CourseCatalog.findById(session.courseId.ifBlank { state.selectedCourseId })
    }
    val isLcd = state.theme == DisplayTheme.LCD_MONOCHROME
    val maxCap = PkWalkerEngine.maxVisitorsFor(session)

    var animFrame by remember { mutableIntStateOf(0) }
    var clockMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(450L)
            animFrame = (animFrame + 1) % 2
        }
    }
    LaunchedEffect(session.lastGiftOrBoredEpochMs, session.strollStartedAtEpochMs, session.activePokemon?.id) {
        while (true) {
            clockMs = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    val giftReady = remember(
        session.activePokemon?.id,
        session.lastGiftOrBoredEpochMs,
        session.strollStartedAtEpochMs,
        clockMs
    ) {
        PkWalkerEngine.isGiftCheckReady(session, clockMs)
    }
    val giftCooldownMins = remember(
        session.activePokemon?.id,
        session.lastGiftOrBoredEpochMs,
        session.strollStartedAtEpochMs,
        clockMs
    ) {
        PkWalkerEngine.giftCooldownRemainingMinutes(session, clockMs)
    }

    val infiniteTransition = rememberInfiniteTransition(label = "phone_walker_bounce")
    val bouncePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "phone_hop"
    )
    val swayPhase by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "phone_sway"
    )
    val heartPulse by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gift_heart_pulse"
    )

    val shellBorder = if (isLcd) Color(0xFF0F380F) else Color(0xFFB71C1C)
    val shellBg = if (isLcd) Color(0xFF8BAC0F) else Color(0xFF1F2A38)
    val lcdBg = if (isLcd) Color(0xFF9BBC0F) else Color(0xFFD0D4C2)
    val lcdInk = if (isLcd) Color(0xFF0F380F) else Color(0xFF182418)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Step Source & Sync Status
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Phone Step Tracking (Standalone)", fontWeight = FontWeight.Bold)
                        val syncSummary = when {
                            connectedWatches.isNotEmpty() && state.phoneWalkerModeEnabled ->
                                "Active on Phone + synced to ${connectedWatches.joinToString()} (turn OFF while wearing watch to avoid double-counting)"
                            connectedWatches.isNotEmpty() ->
                                "Using ${connectedWatches.joinToString()} as primary pedometer (enable only when walking without your watch)"
                            state.phoneWalkerModeEnabled ->
                                "Standalone Phone Mode active — no smartwatch required"
                            else ->
                                "No watch detected — toggle ON to track steps directly on your phone"
                        }
                        Text(syncSummary, style = MaterialTheme.typography.bodySmall)
                        if (!hasHardwareStepCounter) {
                            Text(
                                text = "Hardware step sensor unavailable on this device; minigames, routes & gifts still work.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    Switch(
                        checked = state.phoneWalkerModeEnabled,
                        onCheckedChange = onTogglePhoneWalkerMode
                    )
                }
            }
        }

        if (state.pendingRouteEncounter != null && radarBattle == null) {
            item {
                val activePartner = session.activePokemon
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (activePartner != null) {
                                    "Oh! ${activePartner.nickname} has found someone?"
                                } else {
                                    "Wild visitor waiting nearby!"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (activePartner != null) {
                                    "A wild route visitor appeared near your Handheld Walker!"
                                } else {
                                    "Send a companion from your Box to your Walker first so they can greet this visitor."
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Spacer(Modifier.size(8.dp))
                        if (activePartner != null) {
                            Button(onClick = onOpenPendingRouteEncounter) {
                                Text("Meet Visitor!")
                            }
                        } else {
                            Button(onClick = onGoToBox) {
                                Text("Pick Partner")
                            }
                        }
                    }
                }
            }
        }

        // 2. Retro Handheld PKWalker Unit
        item {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .border(3.dp, shellBorder, RoundedCornerShape(24.dp))
                    .background(shellBg)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Top Capsule Header Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isLcd) "PKWALKER • 4-SHADE LCD" else "PKWALKER • HANDHELD",
                        color = if (isLcd) Color(0xFF0F380F) else Color(0xFFF5F7FA),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                    Surface(
                        color = if (isLcd) Color(0xFF306230) else Color(0xFFD32F2F),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable(onClick = onOpenCourseDrawer)
                    ) {
                        Text(
                            text = "${course.name} ▾",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                // Matte Retro LCD Viewport
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(2.dp, lcdInk, RoundedCornerShape(10.dp))
                        .background(lcdBg, RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Weather + Active Incense + Watts Mini Status Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val wxText = TemperatureFormatter.formatBadge(session.weather, session.temperatureUnit)
                        val incenseSpecies = if (
                            session.activeIncenseSpeciesId != null &&
                            session.activeIncenseCourseId == session.courseId
                        ) {
                            NationalDexCatalog.lookup(session.activeIncenseSpeciesId!!).name
                        } else {
                            null
                        }
                        Text(
                            text = if (incenseSpecies != null) "$wxText • INCENSE: $incenseSpecies" else wxText,
                            color = lcdInk.copy(alpha = 0.85f),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${session.watts}W",
                            color = lcdInk,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }

                    when {
                        radarBattle != null && session.activePokemon != null -> {
                            val partner = session.activePokemon
                            val partnerBmp = remember(
                                partner?.speciesId,
                                partner?.isShiny,
                                isLcd,
                                animFrame,
                                state.spritePackVersion
                            ) {
                                partner?.let {
                                    ParkSpriteRenderer.renderParkSprite(
                                        context = context,
                                        pokemon = it,
                                        animationFrame = (animFrame + 1) % 2,
                                        outputSizePx = 112,
                                        lcdMonochrome = isLcd
                                    )
                                }
                            }
                            val wildBmp = remember(
                                radarBattle.wildPokemon.speciesId,
                                radarBattle.wildPokemon.isShiny,
                                isLcd,
                                animFrame,
                                state.spritePackVersion
                            ) {
                                ParkSpriteRenderer.renderParkSprite(
                                    context = context,
                                    pokemon = radarBattle.wildPokemon,
                                    animationFrame = animFrame,
                                    outputSizePx = 112,
                                    lcdMonochrome = isLcd
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceAround,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    if (partnerBmp != null) {
                                        Image(
                                            bitmap = partnerBmp.asImageBitmap(),
                                            contentDescription = partner?.nickname ?: "Partner",
                                            filterQuality = FilterQuality.None,
                                            modifier = Modifier
                                                .size(64.dp)
                                                .graphicsLayer(scaleX = -1f)
                                        )
                                    }
                                    RetroSegmentBar(radarBattle.partnerHp, radarBattle.maxPartnerHp, lcdInk)
                                    Text(
                                        text = partner?.nickname ?: "PARTNER",
                                        color = lcdInk,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    RetroSegmentBar(radarBattle.wildHp, radarBattle.maxWildHp, lcdInk)
                                    Image(
                                        bitmap = wildBmp.asImageBitmap(),
                                        contentDescription = radarBattle.wildPokemon.speciesName,
                                        filterQuality = FilterQuality.None,
                                        modifier = Modifier.size(64.dp)
                                    )
                                    val wildAlreadyCaught = state.discoveredDex[radarBattle.wildPokemon.speciesId]?.caught == true
                                    val shinyTag = if (radarBattle.wildPokemon.isShiny) " ★" else ""
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "${radarBattle.wildPokemon.speciesName}$shinyTag",
                                            color = lcdInk,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (wildAlreadyCaught) {
                                            Surface(
                                                color = Color(0xFF2E7D32),
                                                shape = RoundedCornerShape(999.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.CheckCircle,
                                                        contentDescription = "Already caught",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(10.dp)
                                                    )
                                                    Text(
                                                        text = "Caught",
                                                        color = Color.White,
                                                        fontSize = 8.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            RetroDialogueBox(text = radarBattle.message, ink = lcdInk)
                        }

                        dowsingState != null -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "DOWSING MACHINE • ${dowsingState.triesRemaining} TRIES LEFT",
                                    color = lcdInk,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                RetroDialogueBox(text = dowsingState.feedback, ink = lcdInk)
                                if (!dowsingState.finished) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        for (row in 0..1) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                for (col in 0..2) {
                                                    val idx = row * 3 + col
                                                    OutlinedButton(
                                                        onClick = { onPickDowsingPatch(idx) },
                                                        border = BorderStroke(1.5.dp, lcdInk),
                                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = lcdInk),
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Text("Patch ${idx + 1}", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        else -> {
                            val partner = session.activePokemon
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (partner != null) {
                                    val partnerBmp = remember(
                                        partner.speciesId,
                                        partner.isShiny,
                                        isLcd,
                                        animFrame,
                                        state.spritePackVersion
                                    ) {
                                        ParkSpriteRenderer.renderParkSprite(
                                            context = context,
                                            pokemon = partner,
                                            animationFrame = animFrame,
                                            outputSizePx = 144,
                                            lcdMonochrome = isLcd
                                        )
                                    }
                                    val hopY = -(abs(bouncePhase) * 8f).roundToInt()
                                    val swayX = (swayPhase * 7f).roundToInt()
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(104.dp)
                                            .clickable(onClick = onCheckGift)
                                    ) {
                                        Image(
                                            bitmap = partnerBmp.asImageBitmap(),
                                            contentDescription = partner.nickname,
                                            filterQuality = FilterQuality.None,
                                            modifier = Modifier
                                                .size(84.dp)
                                                .offset { IntOffset(swayX, hopY) }
                                        )
                                        if (giftReady) {
                                            Surface(
                                                color = Color.White,
                                                shape = CircleShape,
                                                border = BorderStroke(1.5.dp, Color(0xFFE53935)),
                                                shadowElevation = 3.dp,
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(2.dp)
                                                    .size(28.dp)
                                                    .scale(heartPulse)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Favorite,
                                                        contentDescription = "Gift ready!",
                                                        tint = Color(0xFFE53935),
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (giftReady) {
                                        Surface(
                                            color = Color(0xFFE53935).copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(999.dp),
                                            border = BorderStroke(1.dp, Color(0xFFE53935).copy(alpha = 0.5f)),
                                            modifier = Modifier.clickable(onClick = onCheckGift)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Favorite,
                                                    contentDescription = null,
                                                    tint = Color(0xFFE53935),
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = "Tap ${partner.nickname} — Gift check ready!",
                                                    color = if (isLcd) lcdInk else Color(0xFFB71C1C),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                    val shinyStar = if (partner.isShiny) " ★" else ""
                                    Text(
                                        text = "${partner.nickname}$shinyStar  Lv.${partner.level}",
                                        color = lcdInk,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                    val pendingNote = if (session.pendingLevelUps > 0) " (+${session.pendingLevelUps} Lv ready)" else ""
                                    Text(
                                        text = "${session.stepsThisStroll} STP • +${session.xpEarnedThisStroll} XP$pendingNote",
                                        color = lcdInk.copy(alpha = 0.88f),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp
                                    )
                                    RetroDialogueBox(text = session.lastEventText, ink = lcdInk)
                                } else {
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "NO ACTIVE PARTNER",
                                        color = lcdInk,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        text = "Choose any companion from your Box to start a stroll right here on your phone.",
                                        color = lcdInk.copy(alpha = 0.85f),
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center
                                    )
                                    Button(onClick = onGoToBox) {
                                        Text("Pick Partner from Box")
                                    }
                                    Spacer(Modifier.height(6.dp))
                                }
                            }
                        }
                    }
                }

                // Minigame Action Strip or 3 Classic Pokéwalker Buttons
                when {
                    radarBattle != null -> {
                        if (!radarBattle.finished) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onRadarAction(RadarBattleAction.ATTACK) },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Hit") }
                                Button(
                                    onClick = { onRadarAction(RadarBattleAction.EVADE) },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Evade") }
                                Button(
                                    onClick = { onRadarAction(RadarBattleAction.THROW_BALL) },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Catch") }
                            }
                        } else {
                            Button(onClick = onFinishRadar, modifier = Modifier.fillMaxWidth()) {
                                Text(if (radarBattle.caught) "Keep Visitor!" else "Continue Stroll")
                            }
                        }
                    }

                    dowsingState != null && dowsingState.finished -> {
                        Button(onClick = onFinishDowsing, modifier = Modifier.fillMaxWidth()) {
                            Text(if (dowsingState.won) "Collect Item!" else "Back to Stroll")
                        }
                    }

                    else -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = onStartRadar,
                                enabled = dowsingState == null && session.activePokemon != null,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("◀ Radar 10W", maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
                            }
                            FilledTonalButton(
                                onClick = onStartDowsing,
                                enabled = dowsingState == null,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("● Dowse 3W", maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
                            }
                            FilledTonalButton(
                                onClick = onCheckGift,
                                enabled = dowsingState == null && session.activePokemon != null,
                                colors = if (giftReady) {
                                    ButtonDefaults.filledTonalButtonColors(
                                        containerColor = Color(0xFFFFEBEE),
                                        contentColor = Color(0xFFC62828)
                                    )
                                } else {
                                    ButtonDefaults.filledTonalButtonColors()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                if (giftReady) {
                                    Icon(
                                        imageVector = Icons.Filled.Favorite,
                                        contentDescription = null,
                                        tint = Color(0xFFE53935),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Gift!", maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                } else {
                                    val label = if (giftCooldownMins > 0) "Gift (${giftCooldownMins}m)" else "▶ Gift"
                                    Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Stroll Bag, XP Cap & Return Stroll Controls
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Current Stroll Bag", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    val visitorSummary = if (session.caughtVisitors.isEmpty()) {
                        "None (${session.caughtVisitors.size}/$maxCap)"
                    } else {
                        "${session.caughtVisitors.joinToString { it.speciesName + if (it.isShiny) " ★" else "" }} (${session.caughtVisitors.size}/$maxCap)"
                    }
                    val itemSummary = if (session.foundItems.isEmpty()) {
                        "None (${session.foundItems.size}/$maxCap)"
                    } else {
                        "${session.foundItems.joinToString { it.name }} (${session.foundItems.size}/$maxCap)"
                    }
                    Text("Visitors: $visitorSummary", style = MaterialTheme.typography.bodySmall)
                    Text("Items: $itemSummary", style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = "Lifetime: ${session.lifetimeSteps} steps • ${session.lifetimeWatts}W",
                        style = MaterialTheme.typography.bodySmall
                    )

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Uncapped XP Mode", fontWeight = FontWeight.SemiBold)
                            Text(
                                text = if (session.uncappedXpMode) "Multi-level gains allowed on return" else "Classic +1 level cap per stroll",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(
                            checked = session.uncappedXpMode,
                            onCheckedChange = onToggleUncappedXp
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onReturnStroll,
                            enabled = radarBattle == null && dowsingState == null && (session.activePokemon != null || session.caughtVisitors.isNotEmpty() || session.foundItems.isNotEmpty()),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Return Stroll to Box")
                        }
                        OutlinedButton(
                            onClick = onOpenCourseDrawer,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Change Route")
                        }
                    }
                }
            }
        }
    }

    if (latestGiftReveal != null && latestGiftReveal !is WakeGiftResult.Cooldown) {
        val partner = session.activePokemon
        val isPositiveGift = latestGiftReveal is WakeGiftResult.ItemGift || latestGiftReveal is WakeGiftResult.WattsGift
        val partnerBmp = remember(partner?.speciesId, partner?.isShiny, state.spritePackVersion, state.theme) {
            partner?.let {
                ParkSpriteRenderer.renderParkSprite(
                    context = context,
                    pokemon = it,
                    animationFrame = 1,
                    outputSizePx = 128,
                    lcdMonochrome = isLcd
                )
            }
        }
        Dialog(onDismissRequest = onDismissGiftReveal) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = 2.dp,
                    color = if (isPositiveGift) Color(0xFFE53935).copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant
                ),
                tonalElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isPositiveGift) {
                            Icon(
                                imageVector = Icons.Filled.Favorite,
                                contentDescription = null,
                                tint = Color(0xFFE53935),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Text(
                            text = when (latestGiftReveal) {
                                is WakeGiftResult.ItemGift, is WakeGiftResult.WattsGift ->
                                    "Gift from ${partner?.nickname ?: "Partner"}!"
                                is WakeGiftResult.BoredComment ->
                                    "${partner?.nickname ?: "Partner"} Checked In"
                                is WakeGiftResult.NoEvent -> "No Gift This Time"
                                else -> "Partner Update"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (isPositiveGift) {
                            Icon(
                                imageVector = Icons.Filled.Favorite,
                                contentDescription = null,
                                tint = Color(0xFFE53935),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    if (partnerBmp != null) {
                        Image(
                            bitmap = partnerBmp.asImageBitmap(),
                            contentDescription = partner?.nickname ?: "Partner",
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.size(84.dp)
                        )
                    }
                    when (latestGiftReveal) {
                        is WakeGiftResult.ItemGift -> {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = latestGiftReveal.item.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "${latestGiftReveal.item.category} • Added to Stroll Bag",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                    Text(
                                        text = ItemCatalog.describe(latestGiftReveal.item.name),
                                        style = MaterialTheme.typography.bodySmall,
                                        textAlign = TextAlign.Center,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                        is WakeGiftResult.WattsGift -> {
                            Surface(
                                color = Color(0xFFFFF8E1),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, Color(0xFFFFB300)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "+${latestGiftReveal.wattsAwarded} W",
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFE65100)
                                    )
                                    Text(
                                        text = if (latestGiftReveal.fromFullBagFallback) {
                                            "Your stroll item bag was full, so your partner found extra Watts instead!"
                                        } else {
                                            "Your bond with ${partner?.nickname ?: "your partner"} earned bonus Watts!"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        textAlign = TextAlign.Center,
                                        color = Color(0xFF4E342E)
                                    )
                                }
                            }
                        }
                        is WakeGiftResult.BoredComment -> {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = latestGiftReveal.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "Next gift check ready in 60 minutes.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        is WakeGiftResult.NoEvent -> {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = latestGiftReveal.message.ifBlank {
                                            "${partner?.nickname ?: "Your partner"} didn't find a gift this hour."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "Next gift check ready in 60 minutes.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        else -> Unit
                    }
                    Button(
                        onClick = onDismissGiftReveal,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isPositiveGift) "Awesome! Collect Gift" else "Got it")
                    }
                }
            }
        }
    }
}

@Composable
private fun RetroSegmentBar(current: Int, max: Int, ink: Color) {
    val filled = "■".repeat(current.coerceIn(0, max))
    val empty = "□".repeat((max - current).coerceAtLeast(0))
    Text(
        text = "$filled$empty",
        color = ink,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        letterSpacing = 1.sp
    )
}

@Composable
private fun RetroDialogueBox(text: String, ink: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, ink, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Text(
            text = text.uppercase(),
            color = ink,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            lineHeight = 13.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(end = 14.dp)
        )
        Text(
            text = "▼",
            color = ink,
            fontSize = 9.sp,
            modifier = Modifier.align(Alignment.BottomEnd)
        )
    }
}
