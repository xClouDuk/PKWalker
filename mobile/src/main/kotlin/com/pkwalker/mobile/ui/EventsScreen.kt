package com.pkwalker.mobile.ui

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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pkwalker.mobile.data.CompanionState
import com.pkwalker.shared.catalog.NationalDexCatalog
import com.pkwalker.shared.events.EventEngine
import com.pkwalker.shared.events.EventPassDefinition
import com.pkwalker.shared.events.EventPassStatus
import com.pkwalker.shared.events.EventProgressState
import com.pkwalker.shared.events.EventRewardKind
import com.pkwalker.shared.events.EventTierDefinition
import com.pkwalker.shared.model.DisplayTheme
import com.pkwalker.shared.model.WalkerPokemon
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EventsScreen(
    state: CompanionState,
    eventsBusy: Boolean,
    onCheckEvents: () -> Unit,
    onActivateEvent: (String) -> Unit,
    onClaimTier: (String, Int) -> Unit
) {
    val events = remember(state.cachedEvents) {
        state.cachedEvents.ifEmpty { EventEngine.bundledManifest().events }
    }
    val activeEvent = remember(events, state.activeEventId) {
        events.firstOrNull { it.id == state.activeEventId }
            ?: events.firstOrNull { EventEngine.isPlayable(it) }
    }
    val otherEvents = remember(events, activeEvent?.id) {
        events.filterNot { it.id == activeEvent?.id }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Seasonal & Free Event Passes",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Zero FOMO: switch between current & archived passes anytime and keep every point.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    FilledTonalButton(
                        enabled = !eventsBusy,
                        onClick = onCheckEvents
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (eventsBusy) "Syncing" else "Check", maxLines = 1)
                    }
                }
            }
        }

        if (activeEvent != null) {
            val activeProgress = state.eventProgressById[activeEvent.id]
                ?: EventProgressState(eventId = activeEvent.id)
            val maxPts = EventEngine.maxPoints(activeEvent).coerceAtLeast(1)
            val progressFrac = (activeProgress.points.toFloat() / maxPts.toFloat()).coerceIn(0f, 1f)
            val claimedCount = activeProgress.claimedTiers.size
            val totalTiers = activeEvent.tiers.size

            item(key = "hero_${activeEvent.id}") {
                EventScenicHeroCard(
                    event = activeEvent,
                    progress = activeProgress,
                    progressFrac = progressFrac,
                    claimedCount = claimedCount,
                    totalTiers = totalTiers,
                    maxPts = maxPts,
                    spritePackVersion = state.spritePackVersion,
                    theme = state.theme
                )
            }

            item(key = "how_ep_${activeEvent.id}") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "How to Earn Event Points (EP)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "100 Steps = +${EventEngine.EP_PER_100_STEPS} EP • Dowsing = +${EventEngine.EP_DOWSING_FOUND} EP • Gift = +${EventEngine.EP_GIFT_CHECKED} EP • Catch Visitor = +${EventEngine.EP_VISITOR_CAUGHT} EP • Route Win = +${EventEngine.EP_ROUTE_BATTLE_WIN} EP • Boosted Win = +${EventEngine.EP_BOOSTED_BATTLE_WIN} EP • Evolve = +${EventEngine.EP_EVOLUTION} EP",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            items(activeEvent.tiers, key = { "${activeEvent.id}_t_${it.tier}" }) { tier ->
                EventTierCard(
                    tier = tier,
                    currentPoints = activeProgress.points,
                    claimed = tier.tier in activeProgress.claimedTiers,
                    accentColor = Color(activeEvent.accentHex),
                    spritePackVersion = state.spritePackVersion,
                    theme = state.theme,
                    onClaim = { onClaimTier(activeEvent.id, tier.tier) }
                )
            }
        }

        if (otherEvents.isNotEmpty()) {
            item {
                Text(
                    text = "More & Upcoming Events",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(otherEvents, key = { "other_${it.id}" }) { ev ->
                OtherEventCard(
                    event = ev,
                    progress = state.eventProgressById[ev.id] ?: EventProgressState(ev.id),
                    spritePackVersion = state.spritePackVersion,
                    theme = state.theme,
                    onActivate = { onActivateEvent(ev.id) }
                )
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun EventScenicHeroCard(
    event: EventPassDefinition,
    progress: EventProgressState,
    progressFrac: Float,
    claimedCount: Int,
    totalTiers: Int,
    maxPts: Int,
    spritePackVersion: Int,
    theme: DisplayTheme
) {
    val context = LocalContext.current
    val anim = rememberInfiniteTransition(label = "event_scenic_${event.id}")
    val phase by anim.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9_000, easing = LinearEasing), RepeatMode.Restart),
        label = "particles"
    )
    val bob by anim.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(tween(1_100, easing = LinearEasing), RepeatMode.Reverse),
        label = "sprite_bob"
    )

    val featuredMon = remember(event.featuredSpeciesId, event.featuredShiny) {
        val meta = NationalDexCatalog.lookup(event.featuredSpeciesId.coerceIn(1, NationalDexCatalog.MAX_DEX))
        WalkerPokemon(
            id = "event_preview_${event.id}_${meta.dexNumber}",
            speciesId = meta.dexNumber,
            speciesName = meta.name,
            nickname = meta.name,
            level = 30,
            experience = 0L,
            isShiny = event.featuredShiny,
            types = meta.types,
            generation = meta.generation
        )
    }
    val featuredBmp = remember(featuredMon.speciesId, featuredMon.isShiny, spritePackVersion, theme) {
        ParkSpriteRenderer.renderParkSprite(
            context = context,
            pokemon = featuredMon,
            animationFrame = 0,
            outputSizePx = 144,
            lcdMonochrome = theme == DisplayTheme.LCD_MONOCHROME
        )
    }

    val accent = Color(event.accentHex)
    Card(
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
            ) {
                EventScenicArtworkCanvas(
                    themeKey = event.artworkTheme,
                    primaryColor = Color(event.primaryHex),
                    secondaryColor = Color(event.secondaryHex),
                    accentColor = accent,
                    phase = phase,
                    modifier = Modifier.fillMaxSize()
                )

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.8f))
                        ) {
                            Text(
                                text = "${event.seasonTag} • ACTIVE PASS",
                                color = accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = event.title,
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = event.subtitle,
                            color = Color.White.copy(alpha = 0.90f),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (event.featuredCaption.isNotBlank()) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.38f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = event.featuredCaption,
                                    color = Color(0xFFFFF8E1),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.width(8.dp))

                    // Showcase pedestal for the event's grand prize companion (custom or procedural sprite)
                    Surface(
                        color = Color.Black.copy(alpha = 0.34f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.75f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Image(
                                bitmap = featuredBmp.asImageBitmap(),
                                contentDescription = featuredMon.speciesName,
                                filterQuality = FilterQuality.None,
                                modifier = Modifier
                                    .size(86.dp)
                                    .offset { IntOffset(0, bob.roundToInt()) }
                            )
                            Text(
                                text = (if (event.featuredShiny) "★ " else "") + featuredMon.speciesName,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = event.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${progress.points} / $maxPts EP",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "$claimedCount / $totalTiers Tiers Claimed",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                LinearProgressIndicator(
                    progress = { progressFrac },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EventTierCard(
    tier: EventTierDefinition,
    currentPoints: Int,
    claimed: Boolean,
    accentColor: Color,
    spritePackVersion: Int,
    theme: DisplayTheme,
    onClaim: () -> Unit
) {
    val context = LocalContext.current
    val unlocked = currentPoints >= tier.requiredPoints
    Surface(
        color = when {
            claimed -> MaterialTheme.colorScheme.surfaceContainerLow
            unlocked -> MaterialTheme.colorScheme.surfaceContainerHigh
            else -> MaterialTheme.colorScheme.surfaceContainerLowest
        },
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (unlocked && !claimed) 1.5.dp else 1.dp,
            color = when {
                unlocked && !claimed -> accentColor
                claimed -> Color(0xFF2E7D32).copy(alpha = 0.55f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = if (unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        shape = CircleShape,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = tier.tier.toString(),
                                color = if (unlocked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp
                            )
                        }
                    }
                    Column {
                        Text(
                            text = tier.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${tier.requiredPoints} EP required",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                when {
                    claimed -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Claimed",
                                tint = Color(0xFF2E7D32),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Claimed",
                                color = Color(0xFF2E7D32),
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                    unlocked -> {
                        Button(
                            onClick = onClaim,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text("Claim", maxLines = 1)
                        }
                    }
                    else -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "${(tier.requiredPoints - currentPoints).coerceAtLeast(0)} EP left",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tier.rewards.forEach { reward ->
                    if (reward.kind == EventRewardKind.COMPANION && reward.speciesId > 0) {
                        val mon = remember(reward.speciesId, reward.isShiny) {
                            val meta = NationalDexCatalog.lookup(reward.speciesId)
                            WalkerPokemon(
                                id = "tier_preview_${tier.tier}_${reward.speciesId}",
                                speciesId = meta.dexNumber,
                                speciesName = meta.name,
                                nickname = meta.name,
                                level = reward.speciesLevel,
                                experience = 0L,
                                isShiny = reward.isShiny,
                                types = meta.types,
                                generation = meta.generation
                            )
                        }
                        val bmp = remember(mon.speciesId, mon.isShiny, spritePackVersion, theme) {
                            ParkSpriteRenderer.renderParkSprite(
                                context = context,
                                pokemon = mon,
                                outputSizePx = 96,
                                lcdMonochrome = theme == DisplayTheme.LCD_MONOCHROME
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = mon.speciesName,
                                    filterQuality = FilterQuality.None,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = reward.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                when (reward.kind) {
                                    EventRewardKind.PARK_HABITAT -> Icon(
                                        Icons.Filled.Park,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    EventRewardKind.BADGE -> Icon(
                                        Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                        tint = Color(0xFFFFB300)
                                    )
                                    else -> Unit
                                }
                                Text(
                                    text = reward.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OtherEventCard(
    event: EventPassDefinition,
    progress: EventProgressState,
    spritePackVersion: Int,
    theme: DisplayTheme,
    onActivate: () -> Unit
) {
    val context = LocalContext.current
    val isUpcoming = event.status == EventPassStatus.UPCOMING
    val anim = rememberInfiniteTransition(label = "other_event_${event.id}")
    val phase by anim.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(11_000, easing = LinearEasing), RepeatMode.Restart),
        label = "other_phase"
    )
    val teaserMon = remember(event.featuredSpeciesId, event.featuredShiny) {
        val meta = NationalDexCatalog.lookup(event.featuredSpeciesId.coerceIn(1, NationalDexCatalog.MAX_DEX))
        WalkerPokemon(
            id = "teaser_${event.id}",
            speciesId = meta.dexNumber,
            speciesName = meta.name,
            nickname = meta.name,
            level = 25,
            experience = 0L,
            isShiny = event.featuredShiny,
            types = meta.types,
            generation = meta.generation
        )
    }
    val bmp = remember(teaserMon.speciesId, teaserMon.isShiny, spritePackVersion, theme) {
        ParkSpriteRenderer.renderParkSprite(
            context = context,
            pokemon = teaserMon,
            outputSizePx = 96,
            lcdMonochrome = theme == DisplayTheme.LCD_MONOCHROME
        )
    }
    val accent = Color(event.accentHex)

    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
            ) {
                EventScenicArtworkCanvas(
                    themeKey = event.artworkTheme,
                    primaryColor = Color(event.primaryHex),
                    secondaryColor = Color(event.secondaryHex),
                    accentColor = accent,
                    phase = phase,
                    modifier = Modifier.fillMaxSize()
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isUpcoming) Icons.Filled.Schedule else Icons.Filled.EventAvailable,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = event.seasonTag,
                                    color = accent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            text = event.title,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = event.featuredCaption.ifBlank { event.subtitle },
                            color = Color.White.copy(alpha = 0.9f),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = teaserMon.speciesName,
                        filterQuality = FilterQuality.None,
                        modifier = Modifier.size(64.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = event.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isUpcoming) {
                    OutlinedButton(
                        enabled = false,
                        onClick = {},
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors()
                    ) {
                        Text("Coming Soon — Upcoming Event Teaser")
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${progress.points} EP earned • ${progress.claimedTiers.size}/${event.tiers.size} tiers",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Button(onClick = onActivate) {
                            Text("Activate Pass")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EventScenicArtworkCanvas(
    themeKey: String,
    primaryColor: Color,
    secondaryColor: Color,
    accentColor: Color,
    phase: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(primaryColor, secondaryColor, primaryColor.copy(alpha = 0.9f))
            )
        )

        if (themeKey == "blossom_breeze") {
            // Soft spring hills + cherry blossom trees + drifting pink petals
            val moonPos = Offset(w * 0.80f, h * 0.24f)
            drawCircle(Color(0xFFFFF1F2).copy(alpha = 0.22f), radius = 36f, center = moonPos)
            drawCircle(Color(0xFFFFE4E6).copy(alpha = 0.85f), radius = 16f, center = moonPos)

            val hillPath = Path().apply {
                moveTo(0f, h * 0.82f)
                cubicTo(w * 0.28f, h * 0.60f, w * 0.62f, h * 0.92f, w, h * 0.72f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(hillPath, color = Color(0xFF3F6244).copy(alpha = 0.75f))

            listOf(0.14f, 0.42f, 0.90f).forEach { xf ->
                val bx = w * xf
                drawRect(Color(0xFF4A2C2A), Offset(bx - 5f, h * 0.56f), androidx.compose.ui.geometry.Size(10f, h * 0.30f))
                drawCircle(Color(0xFFF472B6).copy(alpha = 0.85f), radius = 26f, center = Offset(bx, h * 0.52f))
                drawCircle(Color(0xFFFBCFE8).copy(alpha = 0.80f), radius = 18f, center = Offset(bx - 14f, h * 0.58f))
                drawCircle(Color(0xFFFBCFE8).copy(alpha = 0.80f), radius = 18f, center = Offset(bx + 14f, h * 0.56f))
            }

            // Drifting blossom petals
            for (i in 0 until 20) {
                val px = ((i * 67 + phase * w * 1.15f) % (w + 24f)) - 12f
                val py = ((i * 43 + phase * h * 1.3f + sin(phase * 2 * PI + i).toFloat() * 14f) % (h + 16f)) - 8f
                drawCircle(
                    color = if (i % 2 == 0) Color(0xFFFBCFE8).copy(alpha = 0.85f) else Color(0xFFF472B6).copy(alpha = 0.75f),
                    radius = 2.8f + (i % 3),
                    center = Offset(px.toFloat(), py.toFloat())
                )
            }
        } else {
            // Winter Solstice / default starry aurora + snow-capped pines + lantern glow + falling snow
            for (s in 0 until 18) {
                val sx = ((s * 97 + 19) % w.toInt().coerceAtLeast(1)).toFloat()
                val sy = ((s * 41 + 11) % (h * 0.52f).toInt().coerceAtLeast(1)).toFloat()
                val twinkle = 0.4f + 0.5f * kotlin.math.abs(sin((phase * 2f * PI + s).toDouble())).toFloat()
                drawCircle(Color.White.copy(alpha = twinkle), radius = 1.6f + (s % 2), center = Offset(sx, sy))
            }

            // Aurora ribbon
            val auroraPath = Path().apply {
                moveTo(0f, h * 0.36f)
                cubicTo(w * 0.25f, h * 0.14f, w * 0.60f, h * 0.46f, w, h * 0.22f)
                lineTo(w, h * 0.38f)
                cubicTo(w * 0.58f, h * 0.58f, w * 0.28f, h * 0.28f, 0f, h * 0.50f)
                close()
            }
            drawPath(
                auroraPath,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.24f),
                        Color(0xFF34D399).copy(alpha = 0.22f),
                        accentColor.copy(alpha = 0.26f)
                    )
                )
            )

            // Snowy evergreen tree silhouettes
            listOf(0.08f to 0.50f, 0.22f to 0.58f, 0.36f to 0.54f, 0.54f to 0.60f, 0.88f to 0.52f).forEach { (xf, topFrac) ->
                val cx = w * xf
                val topY = h * topFrac
                val pine = Path().apply {
                    moveTo(cx, topY)
                    lineTo(cx - 24f, h)
                    lineTo(cx + 24f, h)
                    close()
                }
                drawPath(pine, color = Color(0xFF0D2C3A))
                val snowCap = Path().apply {
                    moveTo(cx, topY)
                    lineTo(cx - 11f, topY + 18f)
                    lineTo(cx + 11f, topY + 18f)
                    close()
                }
                drawPath(snowCap, color = Color(0xFFE0F2FE).copy(alpha = 0.85f))
            }

            // Snowy ground ridge + warm golden lantern glow
            drawRect(Color(0xFFE0F2FE).copy(alpha = 0.22f), Offset(0f, h * 0.84f), androidx.compose.ui.geometry.Size(w, h * 0.16f))
            drawCircle(Color(0xFFFDE68A).copy(alpha = 0.25f), radius = 30f, center = Offset(w * 0.64f, h * 0.82f))
            drawCircle(Color(0xFFFBBF24), radius = 6f, center = Offset(w * 0.64f, h * 0.82f))

            // Gentle falling snowflakes
            for (i in 0 until 24) {
                val fx = (i * 53 + sin((phase * 2 * PI + i).toDouble()).toFloat() * 14f) % w
                val fy = (i * 39 + phase * h * 1.4f) % h
                drawCircle(
                    color = Color.White.copy(alpha = 0.78f),
                    radius = 1.8f + (i % 3),
                    center = Offset(fx.coerceIn(0f, w), fy)
                )
            }
        }
    }
}
