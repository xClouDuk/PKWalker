package com.pkwalker.mobile.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pkwalker.mobile.data.CompanionRepository
import com.pkwalker.mobile.data.CompanionState
import com.pkwalker.shared.achievements.AchievementCatalog
import com.pkwalker.shared.achievements.AchievementCategory
import com.pkwalker.shared.achievements.AchievementDefinition
import com.pkwalker.shared.achievements.AchievementProgressRecord
import com.pkwalker.shared.achievements.AchievementRarity
import com.pkwalker.shared.progression.EmblemCatalog
import com.pkwalker.shared.progression.EmblemDefinition
import com.pkwalker.shared.progression.EmblemShape
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

enum class AwardsSubTab(val label: String) {
    EMBLEMS("Emblems"),
    ACHIEVEMENTS("Achievements")
}

private fun rarityColor(rarity: AchievementRarity): Color = when (rarity) {
    AchievementRarity.COMMON -> Color(0xFF78909C)
    AchievementRarity.UNCOMMON -> Color(0xFF4CAF50)
    AchievementRarity.RARE -> Color(0xFF2196F3)
    AchievementRarity.EPIC -> Color(0xFF9C27B0)
    AchievementRarity.LEGENDARY -> Color(0xFFFFB300)
}

private fun formatProgressValue(def: AchievementDefinition, value: Long): String {
    return if (def.category == AchievementCategory.BOND) {
        val hours = value / 3600L
        val targetHours = def.targetProgress / 3600L
        "${hours}h / ${targetHours}h"
    } else {
        "$value / ${def.targetProgress}"
    }
}

@Composable
fun EmblemCrestIcon(
    definition: EmblemDefinition,
    unlocked: Boolean,
    size: Dp = 44.dp
) {
    val accent = Color(definition.accentColorHex)
    val fill = if (unlocked) accent else Color(0xFF37474F)
    val rim = if (unlocked) Color(0xFFFFF8E1) else Color(0xFF607D8B)
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(w, h) * 0.42f

        val path = Path().apply {
            when (definition.shape) {
                EmblemShape.SHIELD -> {
                    moveTo(cx, cy - r)
                    lineTo(cx + r * 0.9f, cy - r * 0.55f)
                    lineTo(cx + r * 0.72f, cy + r * 0.45f)
                    lineTo(cx, cy + r)
                    lineTo(cx - r * 0.72f, cy + r * 0.45f)
                    lineTo(cx - r * 0.9f, cy - r * 0.55f)
                    close()
                }
                EmblemShape.COMPASS -> {
                    moveTo(cx, cy - r)
                    lineTo(cx + r * 0.35f, cy - r * 0.35f)
                    lineTo(cx + r, cy)
                    lineTo(cx + r * 0.35f, cy + r * 0.35f)
                    lineTo(cx, cy + r)
                    lineTo(cx - r * 0.35f, cy + r * 0.35f)
                    lineTo(cx - r, cy)
                    lineTo(cx - r * 0.35f, cy - r * 0.35f)
                    close()
                }
                EmblemShape.CRYSTAL -> {
                    moveTo(cx, cy - r)
                    lineTo(cx + r * 0.78f, cy)
                    lineTo(cx, cy + r)
                    lineTo(cx - r * 0.78f, cy)
                    close()
                }
                EmblemShape.LEAF_CREST -> {
                    moveTo(cx + r * 0.75f, cy - r * 0.75f)
                    quadraticTo(cx - r * 0.95f, cy - r * 0.65f, cx - r * 0.75f, cy + r * 0.75f)
                    quadraticTo(cx + r * 0.95f, cy + r * 0.65f, cx + r * 0.75f, cy - r * 0.75f)
                    close()
                }
                EmblemShape.STAR -> {
                    for (i in 0 until 10) {
                        val angle = -Math.PI / 2.0 + i * (Math.PI / 5.0)
                        val rad = if (i % 2 == 0) r else r * 0.46f
                        val px = cx + (rad * cos(angle)).toFloat()
                        val py = cy + (rad * sin(angle)).toFloat()
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }
                EmblemShape.HEXAGON -> {
                    for (i in 0 until 6) {
                        val angle = -Math.PI / 2.0 + i * (Math.PI / 3.0)
                        val px = cx + (r * cos(angle)).toFloat()
                        val py = cy + (r * sin(angle)).toFloat()
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }
                EmblemShape.DIAMOND -> {
                    moveTo(cx - r * 0.55f, cy - r * 0.8f)
                    lineTo(cx + r * 0.55f, cy - r * 0.8f)
                    lineTo(cx + r, cy - r * 0.15f)
                    lineTo(cx, cy + r * 0.95f)
                    lineTo(cx - r, cy - r * 0.15f)
                    close()
                }
                EmblemShape.CROWN -> {
                    moveTo(cx - r * 0.9f, cy + r * 0.65f)
                    lineTo(cx - r * 0.9f, cy - r * 0.45f)
                    lineTo(cx - r * 0.4f, cy + r * 0.05f)
                    lineTo(cx, cy - r * 0.85f)
                    lineTo(cx + r * 0.4f, cy + r * 0.05f)
                    lineTo(cx + r * 0.9f, cy - r * 0.45f)
                    lineTo(cx + r * 0.9f, cy + r * 0.65f)
                    close()
                }
            }
        }
        drawPath(path = path, color = fill.copy(alpha = if (unlocked) 1f else 0.45f))
        drawPath(
            path = path,
            color = rim,
            style = Stroke(width = w * 0.07f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        if (unlocked) {
            drawCircle(
                color = Color.White.copy(alpha = 0.45f),
                radius = r * 0.22f,
                center = Offset(cx - r * 0.2f, cy - r * 0.2f)
            )
        }
    }
}

@Composable
fun AchievementsScreen(
    state: CompanionState,
    initialTab: AwardsSubTab = AwardsSubTab.EMBLEMS
) {
    var activeSubTab by remember(initialTab) { mutableStateOf(initialTab) }
    var selectedCategory by remember { mutableStateOf<AchievementCategory?>(null) }

    val metrics = remember(
        state.pcBox,
        state.watchSession,
        state.watchMetricsSnapshot,
        state.parkResidentIds,
        state.routeBattlesWon,
        state.boostedBattlesWon,
        state.battleEncountersTriggered,
        state.evolutionsCompleted,
        state.discoveredDex,
        state.bagItems
    ) {
        CompanionRepository.buildHubMetrics(state)
    }
    val emblemProgress = remember(metrics) { EmblemCatalog.evaluate(metrics) }
    val unlockedEmblemsCount = emblemProgress.count { it.unlocked }
    val currentCapacity = EmblemCatalog.strollCapacityFor(unlockedEmblemsCount)

    val allDefs = AchievementCatalog.allAchievements
    val records = state.achievements
    val unlockedCount = allDefs.count { records[it.id]?.isUnlocked == true }
    val earnedWattsTotal = remember(records) {
        allDefs.sumOf { def ->
            if (records[def.id]?.isUnlocked == true) def.rarity.wattReward else 0
        }
    }
    val totalPossibleWatts = remember(allDefs) {
        allDefs.sumOf { it.rarity.wattReward }
    }
    val pendingPlayGamesCount = allDefs.count {
        val r = records[it.id]
        r != null && r.isUnlocked && !r.syncedToPlayGames
    }
    val completionFraction = if (allDefs.isEmpty()) 0f else unlockedCount.toFloat() / allDefs.size.toFloat()

    val filteredDefs = remember(selectedCategory, records) {
        val base = if (selectedCategory == null) allDefs else allDefs.filter { it.category == selectedCategory }
        base.sortedWith(
            compareByDescending<AchievementDefinition> { records[it.id]?.isUnlocked == true }
                .thenByDescending {
                    val cur = records[it.id]?.currentProgress ?: 0L
                    cur.toFloat() / it.targetProgress.coerceAtLeast(1L).toFloat()
                }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (activeSubTab == AwardsSubTab.EMBLEMS) {
                Button(onClick = {}, modifier = Modifier.weight(1f)) {
                    Text("Emblems ($unlockedEmblemsCount/${EmblemCatalog.MAX_EMBLEMS})", maxLines = 1)
                }
                OutlinedButton(onClick = { activeSubTab = AwardsSubTab.ACHIEVEMENTS }, modifier = Modifier.weight(1f)) {
                    Text("Awards ($unlockedCount/${allDefs.size})", maxLines = 1)
                }
            } else {
                OutlinedButton(onClick = { activeSubTab = AwardsSubTab.EMBLEMS }, modifier = Modifier.weight(1f)) {
                    Text("Emblems ($unlockedEmblemsCount/${EmblemCatalog.MAX_EMBLEMS})", maxLines = 1)
                }
                Button(onClick = {}, modifier = Modifier.weight(1f)) {
                    Text("Awards ($unlockedCount/${allDefs.size})", maxLines = 1)
                }
            }
        }

        if (activeSubTab == AwardsSubTab.EMBLEMS) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .background(Color(0xFFFFB300), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MilitaryTech,
                                        contentDescription = "Emblems",
                                        tint = Color(0xFF1E1E1E)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "PKWalker Emblem Case ($unlockedEmblemsCount / 8)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Stroll Capacity: $currentCapacity Visitors & $currentCapacity Items (Max 11)",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            LinearProgressIndicator(
                                progress = { unlockedEmblemsCount / EmblemCatalog.MAX_EMBLEMS.toFloat() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            Text(
                                text = "Each Emblem earned across walking, radar, dowsing, PKPark, evolution, PKDex, routes, and battles permanently adds +1 visitor and +1 item slot to every stroll.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                items(emblemProgress, key = { it.definition.id }) { ep ->
                    val def = ep.definition
                    val accent = Color(def.accentColorHex)
                    val fraction = ep.overallFraction
                    val tierNumerals = listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII")
                    val tierLabel = tierNumerals.getOrNull(def.tier - 1) ?: def.tier.toString()
                    val metCount = ep.requirements.count { it.met }
                    Surface(
                        color = if (ep.unlocked) {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            width = if (ep.unlocked) 1.5.dp else 1.dp,
                            color = if (ep.unlocked) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            EmblemCrestIcon(definition = def, unlocked = ep.unlocked, size = 48.dp)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "TIER $tierLabel • ${def.name}",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleSmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        color = accent.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = if (ep.unlocked) "+1/+1 ACTIVE" else def.areaLabel.uppercase(),
                                            color = accent,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = def.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LinearProgressIndicator(
                                    progress = { fraction },
                                    color = if (ep.unlocked) accent else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    ep.requirements.forEach { reqProg ->
                                        val req = reqProg.requirement
                                        val suffix = if (req.isHours) "h" else ""
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = (if (reqProg.met) "✓ " else "○ ") + req.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (reqProg.met) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontWeight = if (reqProg.met) FontWeight.SemiBold else FontWeight.Normal,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = "${reqProg.current}$suffix / ${req.target}$suffix",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (reqProg.met) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "$metCount / ${ep.requirements.size} checks met",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = if (ep.unlocked) "Earned! (+1 Visitor & +1 Item)" else "Reward: +1 Visitor & +1 Item",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (ep.unlocked) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(8.dp)) }
            }
            return
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(Color(0xFFFFB300), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.EmojiEvents,
                                    contentDescription = "Achievements",
                                    tint = Color(0xFF1E1E1E)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "PKWalker Awards Hub",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "$unlockedCount / ${allDefs.size} Unlocked • Earned ${earnedWattsTotal}W / ${totalPossibleWatts}W",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { completionFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )

                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "Play Games Sync: Offline Local Hub ($pendingPlayGamesCount unlock(s) queued)",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("All (${allDefs.size})") }
                    )
                    AchievementCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
            }

            items(filteredDefs, key = { it.id }) { def ->
                val rec = records[def.id] ?: AchievementProgressRecord(def.id)
                val unlocked = rec.isUnlocked
                val rarityClr = rarityColor(def.rarity)
                val progressFraction = (rec.currentProgress.toFloat() / def.targetProgress.coerceAtLeast(1L).toFloat())
                    .coerceIn(0f, 1f)
                val rewardWatts = def.rarity.wattReward

                Surface(
                    color = if (unlocked) {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        width = if (unlocked) 1.5.dp else 1.dp,
                        color = if (unlocked) rarityClr.copy(alpha = 0.75f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(
                                    color = if (unlocked) rarityClr else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (unlocked) Icons.Filled.EmojiEvents else Icons.Filled.Lock,
                                contentDescription = null,
                                tint = if (unlocked) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = def.title,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    color = if (unlocked) Color(0xFFFFB300).copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(6.dp),
                                    border = if (unlocked) BorderStroke(1.dp, Color(0xFFFFB300)) else null
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        if (unlocked) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = null,
                                                tint = Color(0xFFFFB300),
                                                modifier = Modifier.size(11.dp)
                                            )
                                        }
                                        Text(
                                            text = if (unlocked) "+${rewardWatts}W Earned" else "+${rewardWatts}W",
                                            color = if (unlocked) Color(0xFFE65100) else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .background(rarityClr.copy(alpha = 0.18f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = def.rarity.label.uppercase(),
                                        color = rarityClr,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Text(
                                text = def.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            LinearProgressIndicator(
                                progress = { progressFraction },
                                color = if (unlocked) rarityClr else MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = formatProgressValue(def, rec.currentProgress),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (unlocked && rec.unlockedAtEpochMs != null) {
                                    val dateStr = remember(rec.unlockedAtEpochMs) {
                                        SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
                                            .format(Date(rec.unlockedAtEpochMs!!))
                                    }
                                    Text(
                                        text = "Unlocked $dateStr",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = rarityClr,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}
