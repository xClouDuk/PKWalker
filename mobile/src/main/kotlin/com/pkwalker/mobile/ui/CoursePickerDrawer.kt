package com.pkwalker.mobile.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pkwalker.shared.catalog.CourseCatalog
import com.pkwalker.shared.model.Course
import com.pkwalker.shared.model.CourseCategory
import com.pkwalker.shared.model.PokemonType

private enum class BiomeTheme {
    MEADOW, FOREST, ELECTRIC_FOREST, BEACH, LAKE, CAVE, SNOW, VOLCANO, NIGHT_SKY, URBAN
}

private fun biomeForCourse(course: Course): BiomeTheme = when {
    course.id == "yellow_forest" -> BiomeTheme.ELECTRIC_FOREST
    course.id == "nights_skys_edge" -> BiomeTheme.NIGHT_SKY
    course.id == "icy_mountain_rd" -> BiomeTheme.SNOW
    course.id == "volcano_path" || course.id == "rugged_road" -> BiomeTheme.VOLCANO
    course.id.contains("beach") || course.id.contains("shore") || course.id == "beyond_the_sea" -> BiomeTheme.BEACH
    course.id.contains("lake") -> BiomeTheme.LAKE
    course.id.contains("cave") || course.id == "paldea_crater" -> BiomeTheme.CAVE
    course.id.contains("forest") || course.id == "treehouse" -> BiomeTheme.FOREST
    course.id in setOf("suburban_area", "town_outskirts", "resort", "rally", "sightseeing", "kalos_promenade") -> BiomeTheme.URBAN
    else -> BiomeTheme.MEADOW
}

private fun typeBadgeColor(type: PokemonType): Color = when (type) {
    PokemonType.GRASS -> Color(0xFF4CAF50)
    PokemonType.BUG -> Color(0xFF8BC34A)
    PokemonType.WATER -> Color(0xFF2196F3)
    PokemonType.ELECTRIC -> Color(0xFFFBC02D)
    PokemonType.FIRE -> Color(0xFFFF5722)
    PokemonType.ROCK -> Color(0xFF8D6E63)
    PokemonType.GHOST -> Color(0xFF7E57C2)
    PokemonType.PSYCHIC -> Color(0xFFEC407A)
    PokemonType.FAIRY -> Color(0xFFF48FB1)
    PokemonType.ICE -> Color(0xFF26C6DA)
    PokemonType.STEEL -> Color(0xFF78909C)
    PokemonType.DRAGON -> Color(0xFF5C6BC0)
    PokemonType.FIGHTING -> Color(0xFFD32F2F)
    else -> Color(0xFF757575)
}

@Composable
fun RouteBiomeArt(
    course: Course,
    size: Dp = 48.dp,
    modifier: Modifier = Modifier
) {
    val biome = remember(course.id) { biomeForCourse(course) }
    Canvas(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
    ) {
        val w = this.size.width
        val h = this.size.height

        when (biome) {
            BiomeTheme.MEADOW -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF5EB5F7), Color(0xFFB5E4FF))))
                drawCircle(Color(0xFFFFEB3B), radius = w * 0.14f, center = Offset(w * 0.78f, h * 0.24f))
                drawCircle(Color(0xFF43A047), radius = w * 0.65f, center = Offset(w * 0.25f, h * 1.05f))
                drawCircle(Color(0xFF66BB6A), radius = w * 0.65f, center = Offset(w * 0.85f, h * 1.12f))
                drawCircle(Color(0xFFFFF176), radius = w * 0.05f, center = Offset(w * 0.28f, h * 0.76f))
                drawCircle(Color(0xFFFF8A80), radius = w * 0.05f, center = Offset(w * 0.64f, h * 0.82f))
            }
            BiomeTheme.FOREST -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF2E7D32), Color(0xFF81C784))))
                drawCircle(Color(0xFF1B5E20), radius = w * 0.28f, center = Offset(w * 0.25f, h * 0.56f))
                drawCircle(Color(0xFF2E7D32), radius = w * 0.30f, center = Offset(w * 0.72f, h * 0.52f))
                drawCircle(Color(0xFF388E3C), radius = w * 0.32f, center = Offset(w * 0.50f, h * 0.66f))
                drawRect(Color(0xFF5D4037), Offset(w * 0.45f, h * 0.72f), Size(w * 0.10f, h * 0.28f))
            }
            BiomeTheme.ELECTRIC_FOREST -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF263238), Color(0xFF558B2F))))
                drawCircle(Color(0xFF33691E), radius = w * 0.32f, center = Offset(w * 0.25f, h * 0.70f))
                drawCircle(Color(0xFF33691E), radius = w * 0.32f, center = Offset(w * 0.75f, h * 0.70f))
                val bolt = Path().apply {
                    moveTo(w * 0.56f, h * 0.12f)
                    lineTo(w * 0.38f, h * 0.48f)
                    lineTo(w * 0.52f, h * 0.48f)
                    lineTo(w * 0.44f, h * 0.82f)
                    lineTo(w * 0.68f, h * 0.42f)
                    lineTo(w * 0.52f, h * 0.42f)
                    close()
                }
                drawPath(bolt, Color(0xFFFFD600))
            }
            BiomeTheme.BEACH -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF29B6F6), Color(0xFF81D4FA))))
                drawCircle(Color(0xFFFFCA28), radius = w * 0.16f, center = Offset(w * 0.24f, h * 0.25f))
                drawRect(Color(0xFF0288D1), Offset(0f, h * 0.50f), Size(w, h * 0.25f))
                drawRect(Color(0xFFFFE082), Offset(0f, h * 0.72f), Size(w, h * 0.28f))
                drawRoundRect(Color(0xB3FFFFFF), Offset(w * 0.18f, h * 0.66f), Size(w * 0.64f, h * 0.06f), CornerRadius(6f, 6f))
            }
            BiomeTheme.LAKE -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF4FC3F7), Color(0xFFB3E5FC))))
                drawCircle(Color(0xFF2E7D32), radius = w * 0.42f, center = Offset(w * 0.15f, h * 0.56f))
                drawCircle(Color(0xFF388E3C), radius = w * 0.42f, center = Offset(w * 0.85f, h * 0.56f))
                drawRect(Color(0xFF1565C0), Offset(0f, h * 0.58f), Size(w, h * 0.42f))
                drawRect(Color(0x88E1F5FE), Offset(w * 0.26f, h * 0.74f), Size(w * 0.48f, h * 0.05f))
            }
            BiomeTheme.CAVE -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF1F1B2E), Color(0xFF3D3456))))
                drawCircle(Color(0xFF5C4D7D), radius = w * 0.45f, center = Offset(w * 0.50f, h * 0.95f))
                val crystal = Path().apply {
                    moveTo(w * 0.34f, h * 0.82f)
                    lineTo(w * 0.44f, h * 0.32f)
                    lineTo(w * 0.56f, h * 0.82f)
                    close()
                }
                drawPath(crystal, Color(0xFFAB47BC))
                val crystal2 = Path().apply {
                    moveTo(w * 0.55f, h * 0.84f)
                    lineTo(w * 0.66f, h * 0.46f)
                    lineTo(w * 0.76f, h * 0.84f)
                    close()
                }
                drawPath(crystal2, Color(0xFF26C6DA))
            }
            BiomeTheme.SNOW -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF37474F), Color(0xFF90A4AE))))
                val peak = Path().apply {
                    moveTo(0f, h)
                    lineTo(w * 0.45f, h * 0.24f)
                    lineTo(w, h)
                    close()
                }
                drawPath(peak, Color(0xFFCFD8DC))
                val cap = Path().apply {
                    moveTo(w * 0.28f, h * 0.52f)
                    lineTo(w * 0.45f, h * 0.24f)
                    lineTo(w * 0.64f, h * 0.52f)
                    close()
                }
                drawPath(cap, Color.White)
                drawCircle(Color.White, w * 0.04f, Offset(w * 0.22f, h * 0.24f))
                drawCircle(Color.White, w * 0.04f, Offset(w * 0.78f, h * 0.32f))
            }
            BiomeTheme.VOLCANO -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF4E1E16), Color(0xFFBF360C))))
                val mountain = Path().apply {
                    moveTo(0f, h)
                    lineTo(w * 0.36f, h * 0.32f)
                    lineTo(w * 0.64f, h * 0.32f)
                    lineTo(w, h)
                    close()
                }
                drawPath(mountain, Color(0xFF3E2723))
                drawCircle(Color(0xFFFFAB00), radius = w * 0.14f, center = Offset(w * 0.50f, h * 0.32f))
                drawCircle(Color(0xFFFF6D00), radius = w * 0.06f, center = Offset(w * 0.34f, h * 0.18f))
            }
            BiomeTheme.NIGHT_SKY -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF0D1333), Color(0xFF283593))))
                drawCircle(Color(0xFFFFF59D), radius = w * 0.16f, center = Offset(w * 0.70f, h * 0.30f))
                drawCircle(Color(0xFF141D4C), radius = w * 0.14f, center = Offset(w * 0.76f, h * 0.26f))
                drawCircle(Color.White, w * 0.035f, Offset(w * 0.24f, h * 0.26f))
                drawCircle(Color.White, w * 0.03f, Offset(w * 0.42f, h * 0.44f))
                drawCircle(Color.White, w * 0.035f, Offset(w * 0.30f, h * 0.68f))
            }
            BiomeTheme.URBAN -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFFFB8C00), Color(0xFFFFCC80))))
                drawRect(Color(0xFF37474F), Offset(w * 0.10f, h * 0.42f), Size(w * 0.22f, h * 0.58f))
                drawRect(Color(0xFF455A64), Offset(w * 0.36f, h * 0.26f), Size(w * 0.26f, h * 0.74f))
                drawRect(Color(0xFF263238), Offset(w * 0.66f, h * 0.48f), Size(w * 0.24f, h * 0.52f))
                drawRect(Color(0xFFFFF59D), Offset(w * 0.43f, h * 0.38f), Size(w * 0.06f, h * 0.08f))
                drawRect(Color(0xFFFFF59D), Offset(w * 0.52f, h * 0.52f), Size(w * 0.06f, h * 0.08f))
            }
        }
    }
}

@Composable
fun CoursePickerDrawer(
    visible: Boolean,
    selectedCourseId: String,
    lifetimeWatts: Long,
    unlockAllCourses: Boolean,
    onSelectCourse: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var activeCategory by remember { mutableStateOf<CourseCategory?>(null) }

    val filteredCourses = remember(activeCategory) {
        if (activeCategory == null) {
            CourseCatalog.allCourses
        } else {
            CourseCatalog.allCourses.filter { it.category == activeCategory }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.52f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInHorizontally(initialOffsetX = { it }),
            exit = slideOutHorizontally(targetOffsetX = { it }),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 8.dp,
                shadowElevation = 16.dp,
                shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp),
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.88f)
                    .widthIn(max = 420.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Drawer Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 8.dp, top = 18.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Stroll Routes",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${CourseCatalog.allCourses.size} scenic trails • Gen 1–9",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = "Close route drawer")
                        }
                    }

                    // Category Filter Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = activeCategory == null,
                            onClick = { activeCategory = null },
                            label = { Text("All (${CourseCatalog.allCourses.size})") }
                        )
                        CourseCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = activeCategory == cat,
                                onClick = { activeCategory = cat },
                                label = { Text(cat.label) }
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(top = 4.dp))

                    // Scenic Route Cards
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredCourses, key = { it.id }) { course ->
                            val isSelected = course.id == selectedCourseId
                            val unlocked = unlockAllCourses || lifetimeWatts >= course.minWattsToUnlock
                            val badgeColor = typeBadgeColor(course.weatherBonusType)

                            Surface(
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                shape = RoundedCornerShape(16.dp),
                                border = if (isSelected) {
                                    BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                } else {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(enabled = unlocked) {
                                        onSelectCourse(course.id)
                                        onDismiss()
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    RouteBiomeArt(course = course, size = 48.dp)

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = course.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(3.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .background(badgeColor.copy(alpha = 0.22f), RoundedCornerShape(6.dp))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = course.weatherBonusType.name,
                                                    color = badgeColor,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Text(
                                                text = "${course.regionTag} • ${CourseCatalog.effectiveWildPool(course).size} species",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .background(Color(0xFF2E7D32), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = "Selected",
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else if (!unlocked) {
                                        Column(horizontalAlignment = Alignment.End) {
                                            Icon(
                                                imageVector = Icons.Filled.Lock,
                                                contentDescription = "Locked",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "${course.minWattsToUnlock}W",
                                                fontSize = 10.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
