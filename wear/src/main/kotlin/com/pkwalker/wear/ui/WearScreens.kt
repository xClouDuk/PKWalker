package com.pkwalker.wear.ui

import android.graphics.Bitmap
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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.TimeTextDefaults
import androidx.wear.compose.material.ToggleChip
import androidx.wear.compose.material.ToggleChipDefaults
import com.pkwalker.shared.catalog.CourseCatalog
import com.pkwalker.shared.engine.DowsingState
import com.pkwalker.shared.engine.PkWalkerEngine
import com.pkwalker.shared.engine.PokeRadarBattleState
import com.pkwalker.shared.engine.RadarBattleAction
import com.pkwalker.shared.engine.WakeGiftResult
import com.pkwalker.shared.model.DisplayTheme
import com.pkwalker.shared.model.StepTrackingSource
import com.pkwalker.shared.model.StrollSession
import com.pkwalker.shared.model.SyncPerformanceMode
import com.pkwalker.shared.model.TemperatureFormatter
import com.pkwalker.shared.model.TemperatureUnit
import com.pkwalker.wear.BuildConfig
import com.pkwalker.wear.graphics.PixelSpriteRenderer
import com.pkwalker.wear.ui.theme.PkWalkerPalettes
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
private fun rememberLiveAnimFrame(enabled: Boolean): Int {
    var frame by remember { mutableIntStateOf(0) }
    LaunchedEffect(enabled) {
        if (!enabled) {
            frame = 0
            return@LaunchedEffect
        }
        while (true) {
            delay(450L)
            frame = (frame + 1) % 2
        }
    }
    return frame
}

@Composable
fun StrollHomeScreen(
    session: StrollSession,
    isAmbient: Boolean,
    onCheckPartner: () -> Unit,
    onOpenRadar: () -> Unit,
    onOpenDowsing: () -> Unit,
    onOpenBag: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val palette = PkWalkerPalettes.forTheme(session.theme, isAmbient)
    val context = LocalContext.current
    val course = remember(session.courseId) { CourseCatalog.findById(session.courseId) }
    val animFrame = rememberLiveAnimFrame(enabled = !isAmbient)
    val spriteRevision by PixelSpriteRenderer.spriteRevisionFlow.collectAsState()
    var nowTickMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(isAmbient) {
        while (true) {
            nowTickMs = System.currentTimeMillis()
            delay(30_000L)
        }
    }
    val giftReady = remember(
        session.activePokemon?.id,
        session.lastGiftOrBoredEpochMs,
        session.strollStartedAtEpochMs,
        nowTickMs
    ) {
        PkWalkerEngine.isGiftCheckReady(session, nowTickMs)
    }
    val maxCap = PkWalkerEngine.maxVisitorsFor(session)

    val infiniteTransition = rememberInfiniteTransition(label = "partner_bounce")
    val bouncePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hop"
    )
    val swayPhase by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sway"
    )

    val spriteBitmap: Bitmap = remember(
        session.activePokemon?.speciesId,
        session.activePokemon?.isShiny,
        session.theme,
        session.mood,
        isAmbient,
        animFrame,
        spriteRevision
    ) {
        PixelSpriteRenderer.renderPokemonBitmap(
            context = context,
            pokemon = session.activePokemon,
            theme = session.theme,
            mood = session.mood,
            outputSizePx = 128,
            ambientMode = isAmbient,
            animationFrame = animFrame,
            showMoodBadge = false
        )
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        timeText = {
            TimeText(
                timeTextStyle = TimeTextDefaults.timeTextStyle(
                    color = palette.primaryText,
                    fontSize = 13.sp
                ).copy(fontWeight = FontWeight.Bold)
            )
        }
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background),
            contentAlignment = Alignment.Center
        ) {
            val diameter = min(maxWidth, maxHeight)
            val topSafe = diameter * 0.145f
            val bottomSafe = diameter * 0.085f
            val sideSafe = diameter * 0.10f
            val lcdBoxWidth = (diameter * 0.72f).coerceIn(132.dp, 184.dp)
            val spriteSize = (diameter * 0.21f).coerceIn(36.dp, 48.dp)
            val row1BtnWidth = (diameter * 0.34f).coerceIn(60.dp, 84.dp)
            val row2BtnWidth = (diameter * 0.29f).coerceIn(54.dp, 74.dp)
            val btnHeight = (diameter * 0.13f).coerceIn(24.dp, 29.dp)

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = topSafe,
                        bottom = bottomSafe,
                        start = sideSafe,
                        end = sideSafe
                    )
            ) {
                val headerText = if (session.weather.enabled) {
                    "${course.name} • ${TemperatureFormatter.formatBadge(session.weather, session.temperatureUnit)}"
                } else {
                    course.name
                }
                Text(
                    text = headerText,
                    color = palette.secondaryText,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(0.86f)
                )

                // Photo-3 inspired handheld matte LCD window (clean pure black in AOD)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(lcdBoxWidth)
                        .then(
                            if (isAmbient) {
                                Modifier.background(Color.Black)
                            } else {
                                Modifier
                                    .border(BorderStroke(2.dp, palette.border), RoundedCornerShape(8.dp))
                                    .background(palette.lcdScreen, RoundedCornerShape(8.dp))
                                    .clickable(onClick = onCheckPartner)
                            }
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    val bounceY = if (isAmbient) 0 else -(abs(bouncePhase) * 6f).roundToInt()
                    val swayX = if (isAmbient) 0 else (swayPhase * 4f).roundToInt()
                    Box(contentAlignment = Alignment.Center) {
                        Image(
                            bitmap = spriteBitmap.asImageBitmap(),
                            contentDescription = session.activePokemon?.nickname ?: "PKWalker",
                            filterQuality = FilterQuality.None,
                            modifier = Modifier
                                .size(spriteSize)
                                .offset { IntOffset(swayX, bounceY) }
                        )
                        if (giftReady && !isAmbient && session.activePokemon != null) {
                            val heartColor = if (session.theme == DisplayTheme.LCD_MONOCHROME) {
                                Color(0xFF0F380F)
                            } else {
                                Color(0xFFE53935)
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 8.dp, y = (-2).dp)
                                    .size(16.dp)
                                    .background(Color.White.copy(alpha = 0.9f), CircleShape)
                            ) {
                                WearHeartIcon(
                                    color = heartColor,
                                    modifier = Modifier.size(10.dp)
                                )
                            }
                        }
                    }
                    val partnerLabel = session.activePokemon?.let {
                        val shiny = if (it.isShiny) "★" else ""
                        "${it.nickname}$shiny Lv.${it.level}"
                    } ?: "No Partner"
                    Text(
                        text = partnerLabel,
                        color = palette.lcdText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${session.stepsThisStroll} STP • ${session.watts}W • +${session.xpEarnedThisStroll}XP",
                        color = if (isAmbient) palette.secondaryText else palette.lcdText.copy(alpha = 0.85f),
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!isAmbient) {
                    Text(
                        text = session.lastEventText,
                        color = palette.primaryText,
                        fontSize = 9.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(0.88f)
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WalkerActionButton("Radar 10W", palette.accent, palette.background, row1BtnWidth, btnHeight, onOpenRadar)
                        WalkerActionButton("Dowse 3W", palette.accent, palette.background, row1BtnWidth, btnHeight, onOpenDowsing)
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WalkerActionButton("Bag ${session.caughtVisitors.size}/$maxCap", palette.surface, palette.primaryText, row2BtnWidth, btnHeight, onOpenBag)
                        WalkerActionButton("Config ⚙", palette.surface, palette.primaryText, row2BtnWidth, btnHeight, onOpenSettings)
                    }
                } else {
                    Text(
                        text = "${session.caughtVisitors.size}/$maxCap visitors • ${session.foundItems.size}/$maxCap items",
                        color = palette.secondaryText,
                        fontSize = 9.5.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun WalkerActionButton(
    label: String,
    bgColor: Color,
    fgColor: Color,
    width: Dp,
    height: Dp,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(backgroundColor = bgColor, contentColor = fgColor),
        modifier = Modifier
            .width(width)
            .height(height)
    ) {
        Text(
            text = label,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RetroHpBar(current: Int, max: Int, fg: Color) {
    val filled = "■".repeat(current.coerceIn(0, max))
    val empty = "□".repeat((max - current).coerceAtLeast(0))
    Text(
        text = "$filled$empty",
        color = fg,
        fontSize = 10.sp,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp
    )
}

@Composable
fun PokeRadarScreen(
    session: StrollSession,
    battle: PokeRadarBattleState?,
    errorMessage: String?,
    onAction: (RadarBattleAction) -> Unit,
    onFinish: () -> Unit
) {
    val palette = PkWalkerPalettes.forTheme(session.theme, isAmbient = false)
    val context = LocalContext.current
    val animFrame = rememberLiveAnimFrame(enabled = battle != null && !battle.finished)
    val spriteRevision by PixelSpriteRenderer.spriteRevisionFlow.collectAsState()

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        timeText = {
            TimeText(
                timeTextStyle = TimeTextDefaults.timeTextStyle(
                    color = palette.primaryText,
                    fontSize = 12.sp
                )
            )
        }
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background),
            contentAlignment = Alignment.Center
        ) {
            val diameter = min(maxWidth, maxHeight)
            val lcdW = (diameter * 0.74f).coerceIn(136.dp, 188.dp)
            val spriteSize = (diameter * 0.21f).coerceIn(38.dp, 48.dp)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = diameter * 0.145f,
                        bottom = diameter * 0.09f,
                        start = diameter * 0.10f,
                        end = diameter * 0.10f
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (battle == null) {
                    Text(
                        text = errorMessage ?: "Scanning grass...",
                        color = palette.primaryText,
                        textAlign = TextAlign.Center,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(onClick = onFinish, modifier = Modifier.height(28.dp)) {
                        Text("Back", fontSize = 10.sp)
                    }
                } else {
                    val wildBmp = remember(
                        battle.wildPokemon.speciesId,
                        battle.wildPokemon.isShiny,
                        session.theme,
                        animFrame,
                        spriteRevision
                    ) {
                        PixelSpriteRenderer.renderPokemonBitmap(
                            context = context,
                            pokemon = battle.wildPokemon,
                            theme = session.theme,
                            outputSizePx = 96,
                            animationFrame = animFrame,
                            showMoodBadge = false
                        )
                    }
                    val partnerBmp = remember(
                        session.activePokemon?.speciesId,
                        session.activePokemon?.isShiny,
                        session.theme,
                        animFrame,
                        spriteRevision
                    ) {
                        PixelSpriteRenderer.renderPokemonBitmap(
                            context = context,
                            pokemon = session.activePokemon,
                            theme = session.theme,
                            outputSizePx = 96,
                            animationFrame = (animFrame + 1) % 2,
                            showMoodBadge = false
                        )
                    }

                    // Photo-3 inspired dual-sprite LCD battle window + dialogue box
                    Column(
                        modifier = Modifier
                            .width(lcdW)
                            .border(BorderStroke(2.dp, palette.border), RoundedCornerShape(8.dp))
                            .background(palette.lcdScreen, RoundedCornerShape(8.dp))
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Partner (left — flipped to face right toward opponent)
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Image(
                                    bitmap = partnerBmp.asImageBitmap(),
                                    contentDescription = "Partner",
                                    filterQuality = FilterQuality.None,
                                    modifier = Modifier
                                        .size(spriteSize)
                                        .graphicsLayer(scaleX = -1f)
                                )
                                RetroHpBar(battle.partnerHp, battle.maxPartnerHp, palette.lcdText)
                            }
                            // Wild visitor (right — shows Caught green checkmark badge if already caught)
                            val wildAlreadyCaught = battle.wildPokemon.speciesId in session.caughtCourseSpeciesIds
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    RetroHpBar(battle.wildHp, battle.maxWildHp, palette.lcdText)
                                    if (wildAlreadyCaught) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(13.dp)
                                                .background(Color(0xFF2E7D32), CircleShape)
                                                .border(1.dp, Color.White, CircleShape)
                                        ) {
                                            Text(
                                                text = "✓",
                                                color = Color.White,
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                    }
                                }
                                Image(
                                    bitmap = wildBmp.asImageBitmap(),
                                    contentDescription = battle.wildPokemon.speciesName,
                                    filterQuality = FilterQuality.None,
                                    modifier = Modifier.size(spriteSize)
                                )
                            }
                        }

                        // Framed Retro Dialogue Box
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(BorderStroke(1.5.dp, palette.lcdText), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = battle.message.uppercase(),
                                color = palette.lcdText,
                                fontSize = 8.5.sp,
                                lineHeight = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(end = 10.dp)
                            )
                            Text(
                                text = "▼",
                                color = palette.lcdText,
                                fontSize = 8.sp,
                                modifier = Modifier.align(Alignment.BottomEnd)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(5.dp))

                    if (!battle.finished) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth(0.84f)
                        ) {
                            Button(
                                onClick = { onAction(RadarBattleAction.ATTACK) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(26.dp)
                            ) { Text("Hit", fontSize = 9.sp) }
                            Button(
                                onClick = { onAction(RadarBattleAction.EVADE) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(26.dp)
                            ) { Text("Evade", fontSize = 9.sp) }
                            Button(
                                onClick = { onAction(RadarBattleAction.THROW_BALL) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(26.dp)
                            ) { Text("Catch", fontSize = 9.sp) }
                        }
                    } else {
                        Button(onClick = onFinish, modifier = Modifier.height(28.dp)) {
                            Text(if (battle.caught) "Keep Visitor!" else "Back", fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DowsingScreen(
    session: StrollSession,
    state: DowsingState?,
    errorMessage: String?,
    onPickPatch: (Int) -> Unit,
    onFinish: () -> Unit
) {
    val palette = PkWalkerPalettes.forTheme(session.theme, isAmbient = false)

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        timeText = {
            TimeText(
                timeTextStyle = TimeTextDefaults.timeTextStyle(
                    color = palette.primaryText,
                    fontSize = 12.sp
                )
            )
        }
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background),
            contentAlignment = Alignment.Center
        ) {
            val diameter = min(maxWidth, maxHeight)
            val lcdW = (diameter * 0.74f).coerceIn(136.dp, 186.dp)
            val patchW = (diameter * 0.21f).coerceIn(36.dp, 46.dp)
            val patchH = (diameter * 0.135f).coerceIn(24.dp, 30.dp)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = diameter * 0.15f,
                        bottom = diameter * 0.10f,
                        start = diameter * 0.10f,
                        end = diameter * 0.10f
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (state == null) {
                    Text(
                        text = errorMessage ?: "Starting Dowsing...",
                        color = palette.primaryText,
                        textAlign = TextAlign.Center,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = onFinish, modifier = Modifier.height(28.dp)) {
                        Text("Back", fontSize = 10.sp)
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(lcdW)
                            .border(BorderStroke(2.dp, palette.border), RoundedCornerShape(8.dp))
                            .background(palette.lcdScreen, RoundedCornerShape(8.dp))
                            .padding(6.dp)
                    ) {
                        Text(
                            text = "DOWSING • ${state.triesRemaining} TRIES",
                            color = palette.lcdText,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                        Text(
                            text = state.feedback.uppercase(),
                            color = palette.lcdText,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))

                    if (!state.finished) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            for (row in 0..1) {
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    for (col in 0..2) {
                                        val idx = row * 3 + col
                                        Button(
                                            onClick = { onPickPatch(idx) },
                                            modifier = Modifier.size(width = patchW, height = patchH)
                                        ) {
                                            Text("🌿${idx + 1}", fontSize = 9.sp)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Button(onClick = onFinish, modifier = Modifier.height(28.dp)) {
                            Text(if (state.won) "Collect!" else "Done", fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BagAndCourseScreen(
    session: StrollSession,
    onSelectCourse: (String) -> Unit,
    onReturnStrollToPhone: () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit
) {
    val palette = PkWalkerPalettes.forTheme(session.theme, isAmbient = false)
    ScalingLazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item {
            Text("Stroll Bag", color = palette.primaryText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        item {
            Text(
                text = "Visitors: ${session.caughtVisitors.joinToString { it.speciesName }.ifBlank { "None" }}",
                color = palette.secondaryText,
                fontSize = 11.sp
            )
        }
        item {
            Text(
                text = "Items: ${session.foundItems.joinToString { it.name }.ifBlank { "None" }}",
                color = palette.secondaryText,
                fontSize = 11.sp
            )
        }
        item {
            Chip(
                onClick = onReturnStrollToPhone,
                label = { Text("Return Stroll to Phone", fontSize = 11.sp) },
                colors = ChipDefaults.primaryChipColors(backgroundColor = palette.accent)
            )
        }
        item {
            Chip(
                onClick = onOpenSettings,
                label = { Text("PKWalker Config", fontSize = 11.sp) },
                secondaryLabel = {
                    Text(
                        if (BuildConfig.DEBUG) "Theme, \u00B0C/\u00B0F, XP & test steps" else "Theme, \u00B0C/\u00B0F & XP cap",
                        fontSize = 9.sp
                    )
                },
                colors = ChipDefaults.secondaryChipColors(backgroundColor = palette.surface)
            )
        }
        item {
            Text("Select Course", color = palette.primaryText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
        items(CourseCatalog.allCourses) { course ->
            val unlocked = session.unlockAllCourses || session.lifetimeWatts >= course.minWattsToUnlock
            Chip(
                onClick = { if (unlocked) onSelectCourse(course.id) },
                enabled = unlocked,
                label = {
                    val mark = if (course.id == session.courseId) "✓ " else ""
                    Text("$mark${course.name}", fontSize = 11.sp)
                },
                secondaryLabel = {
                    Text(
                        if (unlocked) "${course.category.label} • ${course.regionTag}" else "Unlock: ${course.minWattsToUnlock}W",
                        fontSize = 9.sp
                    )
                },
                colors = ChipDefaults.secondaryChipColors(backgroundColor = palette.surface)
            )
        }
        item {
            Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text("Back", fontSize = 11.sp)
            }
        }
    }
}

@Composable
fun WearSettingsScreen(
    session: StrollSession,
    onToggleTheme: (DisplayTheme) -> Unit,
    onToggleUncappedXp: (Boolean) -> Unit,
    onToggleWatchFaceDailySteps: (Boolean) -> Unit,
    onToggleTemperatureUnit: (TemperatureUnit) -> Unit,
    onToggleSyncPerformanceMode: (SyncPerformanceMode) -> Unit,
    onToggleStepTrackingSource: (StepTrackingSource) -> Unit,
    onAddTestSteps: () -> Unit,
    onBack: () -> Unit
) {
    val palette = PkWalkerPalettes.forTheme(session.theme, isAmbient = false)
    ScalingLazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item {
            Text("PKWalker Config", color = palette.primaryText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        item {
            val isColor = session.theme == DisplayTheme.FULL_COLOR
            ToggleChip(
                checked = isColor,
                onCheckedChange = { checked ->
                    onToggleTheme(if (checked) DisplayTheme.FULL_COLOR else DisplayTheme.LCD_MONOCHROME)
                },
                label = { Text("Classic Capsule Theme", fontSize = 11.sp) },
                secondaryLabel = { Text(if (isColor) "Red/White Capsule" else "4-Shade LCD", fontSize = 9.sp) },
                toggleControl = { androidx.wear.compose.material.Switch(checked = isColor) },
                colors = ToggleChipDefaults.toggleChipColors(
                    checkedStartBackgroundColor = palette.surface,
                    uncheckedStartBackgroundColor = palette.surface
                )
            )
        }
        item {
            ToggleChip(
                checked = session.uncappedXpMode,
                onCheckedChange = onToggleUncappedXp,
                label = { Text("Uncapped XP Mode", fontSize = 11.sp) },
                secondaryLabel = { Text(if (session.uncappedXpMode) "Multi-level strolls" else "Classic +1 Lv/stroll", fontSize = 9.sp) },
                toggleControl = { androidx.wear.compose.material.Switch(checked = session.uncappedXpMode) },
                colors = ToggleChipDefaults.toggleChipColors(
                    checkedStartBackgroundColor = palette.surface,
                    uncheckedStartBackgroundColor = palette.surface
                )
            )
        }
        item {
            ToggleChip(
                checked = session.showDailyStepsOnWatchFace,
                onCheckedChange = onToggleWatchFaceDailySteps,
                label = { Text("Face: Daily Steps", fontSize = 11.sp) },
                secondaryLabel = {
                    Text(
                        if (session.showDailyStepsOnWatchFace) "Showing today's steps" else "Showing stroll steps (1:1)",
                        fontSize = 9.sp
                    )
                },
                toggleControl = { androidx.wear.compose.material.Switch(checked = session.showDailyStepsOnWatchFace) },
                colors = ToggleChipDefaults.toggleChipColors(
                    checkedStartBackgroundColor = palette.surface,
                    uncheckedStartBackgroundColor = palette.surface
                )
            )
        }
        item {
            val isFahrenheit = session.temperatureUnit == TemperatureUnit.FAHRENHEIT
            ToggleChip(
                checked = isFahrenheit,
                onCheckedChange = { checked ->
                    onToggleTemperatureUnit(if (checked) TemperatureUnit.FAHRENHEIT else TemperatureUnit.CELSIUS)
                },
                label = { Text("Temp Unit: ${session.temperatureUnit.symbol}", fontSize = 11.sp) },
                secondaryLabel = {
                    Text(
                        if (isFahrenheit) "Fahrenheit (\u00B0F) • Synced" else "Celsius (\u00B0C) • Synced",
                        fontSize = 9.sp
                    )
                },
                toggleControl = { androidx.wear.compose.material.Switch(checked = isFahrenheit) },
                colors = ToggleChipDefaults.toggleChipColors(
                    checkedStartBackgroundColor = palette.surface,
                    uncheckedStartBackgroundColor = palette.surface
                )
            )
        }
        item {
            val isBatterySaver = session.syncPerformanceMode == SyncPerformanceMode.BATTERY_SAVER
            ToggleChip(
                checked = isBatterySaver,
                onCheckedChange = { checked ->
                    onToggleSyncPerformanceMode(
                        if (checked) SyncPerformanceMode.BATTERY_SAVER else SyncPerformanceMode.BALANCED_RESPONSIVE
                    )
                },
                label = { Text("Battery Saver Sync", fontSize = 11.sp) },
                secondaryLabel = {
                    Text(
                        if (isBatterySaver) "Eco: batched sync, longer battery" else "Fast: responsive watch-phone sync",
                        fontSize = 9.sp
                    )
                },
                toggleControl = { androidx.wear.compose.material.Switch(checked = isBatterySaver) },
                colors = ToggleChipDefaults.toggleChipColors(
                    checkedStartBackgroundColor = palette.surface,
                    uncheckedStartBackgroundColor = palette.surface
                )
            )
        }
        item {
            val isHealthApp = session.stepTrackingSource == StepTrackingSource.HEALTH_APP
            ToggleChip(
                checked = isHealthApp,
                onCheckedChange = { checked ->
                    onToggleStepTrackingSource(
                        if (checked) StepTrackingSource.HEALTH_APP else StepTrackingSource.BUILT_IN_SENSOR
                    )
                },
                label = { Text("Health App Steps", fontSize = 11.sp) },
                secondaryLabel = {
                    Text(
                        if (isHealthApp) "Health Services / Health Connect" else "Built-in step sensor",
                        fontSize = 9.sp
                    )
                },
                toggleControl = { androidx.wear.compose.material.Switch(checked = isHealthApp) },
                colors = ToggleChipDefaults.toggleChipColors(
                    checkedStartBackgroundColor = palette.surface,
                    uncheckedStartBackgroundColor = palette.surface
                )
            )
        }
        if (BuildConfig.DEBUG) {
            item {
                Chip(
                    onClick = onAddTestSteps,
                    label = { Text("+100 Test Steps", fontSize = 11.sp) },
                    secondaryLabel = { Text("Test Watts, XP & AOD sync", fontSize = 9.sp) },
                    colors = ChipDefaults.secondaryChipColors(backgroundColor = palette.surface)
                )
            }
        }
        item {
            Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text("Back", fontSize = 11.sp)
            }
        }
    }
}

@Composable
fun WatchGiftRevealOverlay(
    session: StrollSession,
    gift: WakeGiftResult,
    onDismiss: () -> Unit
) {
    val palette = PkWalkerPalettes.forTheme(session.theme, isAmbient = false)
    val context = LocalContext.current
    val partner = session.activePokemon
    val spriteBitmap = remember(partner?.speciesId, partner?.isShiny, session.theme) {
        PixelSpriteRenderer.renderPokemonBitmap(
            context = context,
            pokemon = partner,
            theme = session.theme,
            outputSizePx = 96,
            ambientMode = false,
            animationFrame = 1,
            showMoodBadge = false
        )
    }
    val isPositiveGift = gift is WakeGiftResult.ItemGift || gift is WakeGiftResult.WattsGift
    val headline = when (gift) {
        is WakeGiftResult.ItemGift -> "Gift Received!"
        is WakeGiftResult.WattsGift -> "Watts Shared!"
        is WakeGiftResult.BoredComment -> "Partner Mood"
        is WakeGiftResult.NoEvent -> "No Gift Found"
        else -> "Partner Update"
    }
    val subCaption = if (isPositiveGift) {
        "${partner?.nickname ?: "Partner"} gave you:"
    } else {
        "Next check in 60m"
    }
    val detail = when (gift) {
        is WakeGiftResult.ItemGift -> gift.item.name
        is WakeGiftResult.WattsGift -> "+${gift.wattsAwarded} W"
        is WakeGiftResult.BoredComment -> gift.message
        is WakeGiftResult.NoEvent -> gift.message.ifBlank { "No gift this hour." }
        else -> ""
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background.copy(alpha = 0.96f))
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (isPositiveGift) {
                    WearHeartIcon(
                        color = Color(0xFFE53935),
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = headline,
                    color = palette.primaryText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
            Image(
                bitmap = spriteBitmap.asImageBitmap(),
                contentDescription = partner?.nickname ?: "Partner",
                filterQuality = FilterQuality.None,
                modifier = Modifier.size(46.dp)
            )
            Text(
                text = subCaption,
                color = palette.secondaryText,
                fontSize = 10.sp
            )
            Text(
                text = detail,
                color = if (isPositiveGift) palette.accent else palette.primaryText,
                fontWeight = FontWeight.Bold,
                fontSize = if (isPositiveGift) 14.sp else 10.5.sp,
                lineHeight = 13.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onDismiss,
                modifier = Modifier.height(30.dp)
            ) {
                Text(if (isPositiveGift) "Collect!" else "OK", fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun WearHeartIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.50f, h * 0.88f)
            cubicTo(w * 0.08f, h * 0.58f, w * 0.02f, h * 0.28f, w * 0.25f, h * 0.16f)
            cubicTo(w * 0.38f, h * 0.09f, w * 0.48f, h * 0.18f, w * 0.50f, h * 0.28f)
            cubicTo(w * 0.52f, h * 0.18f, w * 0.62f, h * 0.09f, w * 0.75f, h * 0.16f)
            cubicTo(w * 0.98f, h * 0.28f, w * 0.92f, h * 0.58f, w * 0.50f, h * 0.88f)
            close()
        }
        drawPath(path = path, color = color)
    }
}
