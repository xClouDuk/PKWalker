package com.pkwalker.mobile.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.pkwalker.mobile.data.CompanionState
import com.pkwalker.shared.catalog.CourseCatalog
import com.pkwalker.shared.catalog.NationalDexCatalog
import com.pkwalker.shared.catalog.PkDexEntryCatalog
import com.pkwalker.shared.model.DisplayTheme
import com.pkwalker.shared.model.PokemonType
import com.pkwalker.shared.model.WalkerPokemon

private enum class DexFilterMode {
    SEEN,
    CAUGHT,
    ALL
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PkDexScreen(state: CompanionState) {
    val context = LocalContext.current
    val allSpecies = remember { NationalDexCatalog.allSpecies() }

    var filterMode by remember { mutableStateOf(DexFilterMode.SEEN) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedGen by remember { mutableIntStateOf(0) }
    var detailDexId by remember { mutableStateOf<Int?>(null) }

    val silhouetteTint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    val silhouetteFilter = remember(silhouetteTint) {
        ColorFilter.tint(silhouetteTint, BlendMode.SrcIn)
    }

    val seenCount = state.discoveredDex.size
    val caughtCount = remember(state.discoveredDex) { state.discoveredDex.values.count { it.caught } }
    val seenOnlyCount = (seenCount - caughtCount).coerceAtLeast(0)
    val completedGens = remember(state.discoveredDex) {
        PkDexEntryCatalog.completedGenerationsCount(state.discoveredDex.keys)
    }

    val visibleList = remember(allSpecies, state.discoveredDex, filterMode, searchQuery, selectedGen) {
        val query = searchQuery.trim().lowercase()
        allSpecies.filter { meta ->
            val discovery = state.discoveredDex[meta.dexNumber]
            val tabMatch = when (filterMode) {
                DexFilterMode.SEEN -> discovery != null
                DexFilterMode.CAUGHT -> discovery?.caught == true
                DexFilterMode.ALL -> true
            }
            val genMatch = selectedGen == 0 || meta.generation == selectedGen
            val queryMatch = query.isEmpty() ||
                meta.name.lowercase().contains(query) ||
                meta.dexNumber.toString().contains(query.removePrefix("#"))
            tabMatch && genMatch && queryMatch
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
    ) {
        Spacer(Modifier.height(8.dp))

        // Summary Header
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PKDex Index",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Caught: $caughtCount • Seen: $seenCount / ${NationalDexCatalog.MAX_DEX}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                LinearProgressIndicator(
                    progress = { (caughtCount.toFloat() / NationalDexCatalog.MAX_DEX.toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = buildString {
                        append("$caughtCount Caught • $seenOnlyCount Seen only")
                        if (completedGens > 0) {
                            append(" • $completedGens full gen(s)")
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Seen / Caught / All toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                DexFilterMode.SEEN to "Seen ($seenCount)",
                DexFilterMode.CAUGHT to "Caught ($caughtCount)",
                DexFilterMode.ALL to "All (${NationalDexCatalog.MAX_DEX})"
            ).forEach { (mode, label) ->
                FilterChip(
                    selected = filterMode == mode,
                    onClick = { filterMode = mode },
                    label = { Text(label, maxLines = 1, fontSize = 12.sp) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Search input
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search name or #number...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        // Generation Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = selectedGen == 0,
                onClick = { selectedGen = 0 },
                label = { Text("All Gens") }
            )
            for (gen in 1..9) {
                FilterChip(
                    selected = selectedGen == gen,
                    onClick = { selectedGen = gen },
                    label = { Text("Gen $gen") }
                )
            }
        }

        if (visibleList.isEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("No Matching Species", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = when {
                            filterMode == DexFilterMode.CAUGHT && caughtCount == 0 ->
                                "No caught species recorded yet. Catch wild visitors or transfer companions to register them as Caught!"
                            filterMode == DexFilterMode.SEEN && seenCount == 0 ->
                                "No species seen yet. Battle trainers, use PK Radar, or switch to All to preview every companion!"
                            else -> "Try clearing your search or switching to the All tab."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 104.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(visibleList, key = { it.dexNumber }) { meta ->
                    val discovery = state.discoveredDex[meta.dexNumber]
                    val isDiscovered = discovery != null
                    val isCaught = discovery?.caught == true
                    val previewMon = remember(meta.dexNumber) {
                        WalkerPokemon(
                            id = "pkdex_${meta.dexNumber}",
                            speciesId = meta.dexNumber,
                            speciesName = meta.name,
                            nickname = meta.name,
                            level = 1,
                            experience = 0L,
                            types = meta.types,
                            generation = meta.generation
                        )
                    }
                    val sprite = remember(meta.dexNumber, state.spritePackVersion, state.theme) {
                        ParkSpriteRenderer.renderParkSprite(
                            context = context,
                            pokemon = previewMon,
                            outputSizePx = 96,
                            lcdMonochrome = state.theme == DisplayTheme.LCD_MONOCHROME
                        )
                    }
                    val primaryHint = remember(meta.dexNumber) {
                        CourseCatalog.habitatsForSpecies(meta.dexNumber).firstOrNull()?.courseName
                            ?: "Evolution / Link"
                    }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(136.dp)
                            .clickable { detailDexId = meta.dexNumber },
                        border = when {
                            isCaught -> BorderStroke(1.5.dp, Color(0xFF2E7D32))
                            isDiscovered -> BorderStroke(1.dp, Color(0xFFD97706).copy(alpha = 0.7f))
                            else -> null
                        }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(18.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "#${meta.dexNumber.toString().padStart(3, '0')}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 10.sp
                                )
                                Surface(
                                    color = when {
                                        isCaught -> Color(0xFF2E7D32)
                                        isDiscovered -> Color(0xFFD97706)
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = when {
                                            isCaught -> "✓ CAUGHT"
                                            isDiscovered -> "SEEN"
                                            else -> "???"
                                        },
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDiscovered) {
                                            Color.White
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }

                            Image(
                                bitmap = sprite.asImageBitmap(),
                                contentDescription = meta.name,
                                filterQuality = FilterQuality.None,
                                colorFilter = if (isDiscovered) null else silhouetteFilter,
                                modifier = Modifier
                                    .size(62.dp)
                                    .alpha(if (isDiscovered && !isCaught) 0.85f else 1f)
                            )

                            Text(
                                text = meta.name,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isDiscovered) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )

                            Text(
                                text = discovery?.discoveredRouteName ?: primaryHint,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = when {
                                    isCaught -> Color(0xFF2E7D32)
                                    isDiscovered -> Color(0xFFD97706)
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    // General PKDex Entry Detail Dialog
    val activeDex = detailDexId
    if (activeDex != null) {
        val entry = remember(activeDex) { PkDexEntryCatalog.entryFor(activeDex) }
        val discovery = state.discoveredDex[activeDex]
        val isDiscovered = discovery != null
        val previewMon = remember(activeDex) {
            WalkerPokemon(
                id = "pkdex_detail_$activeDex",
                speciesId = entry.dexNumber,
                speciesName = entry.speciesName,
                nickname = entry.speciesName,
                level = 1,
                experience = 0L,
                types = entry.types,
                generation = entry.generation
            )
        }
        val detailSprite = remember(activeDex, state.spritePackVersion, state.theme) {
            ParkSpriteRenderer.renderParkSprite(
                context = context,
                pokemon = previewMon,
                outputSizePx = 128,
                lcdMonochrome = state.theme == DisplayTheme.LCD_MONOCHROME
            )
        }

        Dialog(onDismissRequest = { detailDexId = null }) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            bitmap = detailSprite.asImageBitmap(),
                            contentDescription = entry.speciesName,
                            filterQuality = FilterQuality.None,
                            colorFilter = if (isDiscovered) null else silhouetteFilter,
                            modifier = Modifier.size(68.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.speciesName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "#${entry.dexNumber.toString().padStart(4, '0')} • Generation ${entry.generation}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                entry.types.forEach { t ->
                                    Surface(
                                        color = dexTypeColor(t).copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = t.name,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = dexTypeColor(t)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider()

                    // Discovery Status or Hint Card
                    val isCaughtDetail = discovery?.caught == true
                    Surface(
                        color = when {
                            isCaughtDetail -> Color(0xFF2E7D32).copy(alpha = 0.14f)
                            isDiscovered -> Color(0xFFD97706).copy(alpha = 0.14f)
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            when {
                                discovery != null && discovery.caught -> {
                                    Text(
                                        text = "✓ Caught & Registered",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF2E7D32)
                                    )
                                    Text(
                                        text = "First registered at: ${discovery.discoveredRouteName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Times encountered: ${discovery.timesSeen}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                discovery != null -> {
                                    Text(
                                        text = "Seen Only (Not Yet Caught)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFD97706)
                                    )
                                    Text(
                                        text = "Spotted at: ${discovery.discoveredRouteName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Times sighted: ${discovery.timesSeen}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = PkDexEntryCatalog.bestLocationHint(entry.dexNumber),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                else -> {
                                    Text(
                                        text = "Not Yet Seen",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = PkDexEntryCatalog.bestLocationHint(entry.dexNumber),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    // General Encyclopedia Metadata
                    DexInfoRow("Evolution Stage", entry.stageLabel)
                    DexInfoRow("Growth Rate", entry.growthRateLabel)

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Field Notes",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = entry.fieldNotes,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    // Habitat Routes
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Known PKWalker Habitats",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (entry.habitats.isEmpty()) {
                                Text(
                                    text = "No wild trails — evolve from a pre-evolution or transfer in via PKForge / Console Bridge.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                entry.habitats.forEach { spot ->
                                    val unlockText = if (spot.minWattsToUnlock == 0) "0W" else "${spot.minWattsToUnlock}W unlock"
                                    val stepText = if (spot.minSteps == 0) "0+ steps" else "${spot.minSteps}+ steps"
                                    Text(
                                        text = "• ${spot.courseName} ($unlockText • $stepText • ~Lv.${spot.level})",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }

                    // Evolution Family Links
                    if (entry.evolvesFrom.isNotEmpty() || entry.evolvesTo.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Evolution Family",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                entry.evolvesFrom.forEach { (fromDex, desc) ->
                                    Text(
                                        text = "<- From #$fromDex $desc",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.clickable { detailDexId = fromDex }
                                    )
                                }
                                entry.evolvesTo.forEach { (toDex, desc) ->
                                    Text(
                                        text = "-> Into #$toDex $desc",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.clickable { detailDexId = toDex }
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { detailDexId = null }) {
                            Text("Close")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DexInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
}

private fun dexTypeColor(type: PokemonType): Color = when (type) {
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
