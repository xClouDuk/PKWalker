package com.pkwalker.mobile.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pkwalker.mobile.data.CompanionState
import com.pkwalker.shared.achievements.AchievementCatalog
import com.pkwalker.shared.achievements.AchievementCategory
import com.pkwalker.shared.achievements.AchievementDefinition
import com.pkwalker.shared.achievements.AchievementProgressRecord
import com.pkwalker.shared.achievements.AchievementRarity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
fun AchievementsScreen(state: CompanionState) {
    var selectedCategory by remember { mutableStateOf<AchievementCategory?>(null) }

    val allDefs = AchievementCatalog.allAchievements
    val records = state.achievements
    val unlockedCount = allDefs.count { records[it.id]?.isUnlocked == true }
    val pendingPlayGamesCount = allDefs.count {
        val r = records[it.id]
        r != null && r.isUnlocked && !r.syncedToPlayGames
    }
    val completionFraction = if (allDefs.isEmpty()) 0f else unlockedCount.toFloat() / allDefs.size.toFloat()

    val filteredDefs = remember(selectedCategory, records) {
        val base = if (selectedCategory == null) allDefs else allDefs.filter { it.category == selectedCategory }
        // Show unlocked awards first, then highest progress
        base.sortedWith(
            compareByDescending<AchievementDefinition> { records[it.id]?.isUnlocked == true }
                .thenByDescending {
                    val cur = records[it.id]?.currentProgress ?: 0L
                    cur.toFloat() / it.targetProgress.coerceAtLeast(1L).toFloat()
                }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Summary Hub Header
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
                                text = "$unlockedCount / ${allDefs.size} Unlocked • Syncs with Pixel Watch 3",
                                style = MaterialTheme.typography.bodySmall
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
                            text = "Play Games Sync: Offline Local Hub ($pendingPlayGamesCount unlock(s) queued for future retroactive sync)",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Category Filter Chips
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
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = def.title,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f)
                            )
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
    }
}
