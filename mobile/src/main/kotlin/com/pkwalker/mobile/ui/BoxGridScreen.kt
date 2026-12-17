package com.pkwalker.mobile.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.pkwalker.mobile.data.CompanionState
import com.pkwalker.shared.catalog.BattleDataCatalog
import com.pkwalker.shared.catalog.CourseCatalog
import com.pkwalker.shared.catalog.EvolutionCandidate
import com.pkwalker.shared.catalog.EvolutionCatalog
import com.pkwalker.shared.catalog.FormAndGenderCatalog
import com.pkwalker.shared.catalog.ItemCatalog
import com.pkwalker.shared.catalog.ItemGroup
import com.pkwalker.shared.catalog.NationalDexCatalog
import com.pkwalker.shared.catalog.TmHmCatalog
import com.pkwalker.shared.model.DisplayTheme
import com.pkwalker.shared.model.PokemonType
import com.pkwalker.shared.model.WalkerPokemon
import java.time.LocalTime

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BoxGridScreen(
    state: CompanionState,
    hasConnectedWatch: Boolean,
    onSendToWatch: (WalkerPokemon) -> Unit,
    onToggleParkResident: (WalkerPokemon) -> Unit,
    onToggleBattleTeam: (WalkerPokemon) -> Unit,
    onRenameCompanion: (WalkerPokemon, String) -> Unit,
    onSwapMove: (WalkerPokemon, Int, String) -> Unit,
    onEvolveCompanion: (WalkerPokemon, Int, String?) -> Unit,
    onUseRareCandy: (WalkerPokemon) -> Unit,
    onGiveHeldItem: (WalkerPokemon, String) -> Unit,
    onTakeHeldItem: (WalkerPokemon) -> Unit,
    onTeachTmHm: (WalkerPokemon, Int, String) -> Unit = { _, _, _ -> },
    onUseNatureMint: (WalkerPokemon, String) -> Unit = { _, _ -> },
    onUseEvVitamin: (WalkerPokemon, String) -> Unit = { _, _ -> },
    onUseAbilityModifier: (WalkerPokemon, String, String) -> Unit = { _, _, _ -> },
    onActivateIncense: (Int) -> Unit = {},
    onExportPkFile: (WalkerPokemon) -> Unit,
    onCopyShowdown: (WalkerPokemon) -> Unit,
    onDelete: (WalkerPokemon) -> Unit
) {
    val context = LocalContext.current
    val sortedBox = remember(state.pcBox) {
        state.pcBox.sortedWith(
            compareBy<WalkerPokemon> { it.speciesId }
                .thenByDescending { it.level }
                .thenBy { it.nickname }
        )
    }
    val teamIds = state.battleTeamIds
    val teamMembers = remember(state.pcBox, teamIds) {
        teamIds.mapNotNull { id -> state.pcBox.firstOrNull { it.id == id } }
    }
    val totalBagQty = remember(state.bagItems) { state.bagItems.sumOf { it.quantity } }

    var showBagView by remember { mutableStateOf(false) }
    var selectedBagGroup by remember { mutableStateOf<ItemGroup?>(null) }
    var pendingBagUseItem by remember { mutableStateOf<String?>(null) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var renameDialogTarget by remember { mutableStateOf<WalkerPokemon?>(null) }
    var releaseConfirmTarget by remember { mutableStateOf<WalkerPokemon?>(null) }
    var heldItemPickerTarget by remember { mutableStateOf<WalkerPokemon?>(null) }
    var evoChoiceTarget by remember { mutableStateOf<Pair<WalkerPokemon, List<EvolutionCandidate>>?>(null) }
    var tmTeachTarget by remember { mutableStateOf<Pair<WalkerPokemon, String>?>(null) }
    var abilityChoiceTarget by remember { mutableStateOf<Pair<WalkerPokemon, String>?>(null) }
    var showIncenseDialog by remember { mutableStateOf(false) }
    var movePickerSlot by remember { mutableIntStateOf(-1) }

    val activeBagUseItem = remember(pendingBagUseItem, state.bagItems) {
        pendingBagUseItem?.takeIf { itemName ->
            state.bagItems.any { it.name.equals(itemName, ignoreCase = true) && it.quantity > 0 }
        }
    }
    val bagUseIsRareCandy = remember(activeBagUseItem) {
        activeBagUseItem != null && ItemCatalog.isRareCandy(activeBagUseItem)
    }
    val bagUseTmDef = remember(activeBagUseItem) {
        activeBagUseItem?.let { TmHmCatalog.findByItemName(it) }
    }
    val bagUseIsTmHm = bagUseTmDef != null
    val bagUseMintTarget = remember(activeBagUseItem) {
        activeBagUseItem?.let { ItemCatalog.mintTargetNature(it) }
    }
    val bagUseVitaminStat = remember(activeBagUseItem) {
        activeBagUseItem?.let { ItemCatalog.vitaminStatKey(it) }
    }
    val bagUseIsAbilityMod = remember(activeBagUseItem) {
        activeBagUseItem != null && ItemCatalog.isAbilityModifier(activeBagUseItem)
    }
    val bagUseEvosByMonId: Map<String, List<EvolutionCandidate>> = remember(
        activeBagUseItem,
        bagUseIsRareCandy,
        bagUseIsTmHm,
        bagUseMintTarget,
        bagUseVitaminStat,
        bagUseIsAbilityMod,
        sortedBox,
        state.bagItems,
        state.weather
    ) {
        if (
            activeBagUseItem == null ||
            bagUseIsRareCandy ||
            bagUseIsTmHm ||
            bagUseMintTarget != null ||
            bagUseVitaminStat != null ||
            bagUseIsAbilityMod
        ) {
            emptyMap()
        } else {
            val hourNow = LocalTime.now().hour
            sortedBox.associate { mon ->
                val matches = EvolutionCatalog.evaluateEvolutions(
                    pokemon = mon,
                    bagItems = state.bagItems,
                    weather = state.weather,
                    currentHourOfDay = hourNow
                ).filter { cand ->
                    cand.isEligible && cand.rule.requiredItem.equals(activeBagUseItem, ignoreCase = true)
                }.distinctBy { it.rule.toDex }
                mon.id to matches
            }
        }
    }

    val selectedMon = remember(selectedId, state.pcBox) {
        selectedId?.let { id -> state.pcBox.firstOrNull { it.id == id } }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!showBagView) {
                Button(onClick = {}, modifier = Modifier.weight(1f)) {
                    Text("Storage Box (${sortedBox.size})", maxLines = 1)
                }
                OutlinedButton(onClick = { showBagView = true }, modifier = Modifier.weight(1f)) {
                    Text("Item Bag ($totalBagQty)", maxLines = 1)
                }
            } else {
                OutlinedButton(onClick = { showBagView = false }, modifier = Modifier.weight(1f)) {
                    Text("Storage Box (${sortedBox.size})", maxLines = 1)
                }
                Button(onClick = {}, modifier = Modifier.weight(1f)) {
                    Text("Item Bag ($totalBagQty)", maxLines = 1)
                }
            }
        }

        if (showBagView) {
            val groupedBag = remember(state.bagItems) {
                state.bagItems
                    .filter { it.quantity > 0 }
                    .groupBy { ItemCatalog.groupFor(it.name, it.category) }
            }
            Column(modifier = Modifier.fillMaxSize()) {
                if (state.bagItems.any { it.quantity > 0 }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedBagGroup == null,
                            onClick = { selectedBagGroup = null },
                            label = { Text("All ($totalBagQty)") }
                        )
                        ItemGroup.entries.forEach { grp ->
                            val qty = groupedBag[grp]?.sumOf { it.quantity } ?: 0
                            if (qty > 0) {
                                FilterChip(
                                    selected = selectedBagGroup == grp,
                                    onClick = { selectedBagGroup = grp },
                                    label = { Text("${grp.label} ($qty)") }
                                )
                            }
                        }
                    }
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (state.bagItems.none { it.quantity > 0 }) {
                        item {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("Your Bag Is Empty", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "Use Dowsing (3W), PKShop, or collect Wake Gifts on your watch or Handheld Walker to discover Evolution Stones, Berries, Held Items, and TMs & HMs.",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    } else {
                        val groupsToShow = selectedBagGroup?.let { listOf(it) } ?: ItemGroup.entries
                        groupsToShow.forEach { group ->
                            val itemsInGroup = groupedBag[group].orEmpty().sortedBy { it.name }
                            if (itemsInGroup.isNotEmpty()) {
                                item(key = "header_${group.name}") {
                                    Text(
                                        text = group.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                items(itemsInGroup, key = { "${group.name}_${it.name}" }) { item ->
                                    Card(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(item.name, fontWeight = FontWeight.Bold)
                                                Text(
                                                    text = ItemCatalog.describe(item.name),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.primaryContainer,
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    Text(
                                                        text = if (ItemCatalog.isHm(item.name)) "HM" else "x${item.quantity}",
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                                    )
                                                }
                                                if (ItemCatalog.isUsableFromBag(item.name)) {
                                                    FilledTonalButton(
                                                        onClick = {
                                                            if (ItemCatalog.isIncense(item.name)) {
                                                                showIncenseDialog = true
                                                            } else {
                                                                pendingBagUseItem = item.name
                                                                selectedId = null
                                                                showBagView = false
                                                            }
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                                    ) {
                                                        Text("Use", maxLines = 1)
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
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 104.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (activeBagUseItem != null) {
                    val eligibleCount = sortedBox.count { mon ->
                        when {
                            bagUseIsRareCandy -> mon.level < 100
                            bagUseTmDef != null -> mon.moves.none { it.equals(bagUseTmDef.moveName, ignoreCase = true) }
                            bagUseMintTarget != null -> !mon.nature.equals(bagUseMintTarget, ignoreCase = true)
                            bagUseVitaminStat != null -> {
                                val total = mon.evs.hp + mon.evs.atk + mon.evs.def + mon.evs.spAtk + mon.evs.spDef + mon.evs.speed
                                val statVal = when (bagUseVitaminStat) {
                                    "hp" -> mon.evs.hp
                                    "atk" -> mon.evs.atk
                                    "def" -> mon.evs.def
                                    "spAtk" -> mon.evs.spAtk
                                    "spDef" -> mon.evs.spDef
                                    else -> mon.evs.speed
                                }
                                total < 510 && statVal < 252
                            }
                            bagUseIsAbilityMod -> true
                            else -> bagUseEvosByMonId[mon.id].orEmpty().isNotEmpty()
                        }
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Using $activeBagUseItem",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = when {
                                        eligibleCount == 0 && bagUseTmDef != null ->
                                            "Every companion in Storage Box already knows ${bagUseTmDef.moveName}."
                                        eligibleCount == 0 ->
                                            "No companions in Storage Box can use $activeBagUseItem right now."
                                        bagUseIsRareCandy ->
                                            "Tap any highlighted companion below to grant +1 Level ($eligibleCount ready)."
                                        bagUseTmDef != null ->
                                            "Select a companion to teach ${bagUseTmDef.moveName} ($eligibleCount able)."
                                        bagUseMintTarget != null ->
                                            "Tap a highlighted companion below to set Nature to $bagUseMintTarget ($eligibleCount ready)."
                                        bagUseVitaminStat != null ->
                                            "Tap a highlighted companion below to grant +10 EVs ($eligibleCount ready)."
                                        bagUseIsAbilityMod ->
                                            "Tap any companion below to choose a new Ability."
                                        else ->
                                            "Tap a highlighted companion below to evolve with $activeBagUseItem ($eligibleCount ready)."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            TextButton(onClick = { pendingBagUseItem = null }) {
                                Text("Cancel")
                            }
                        }
                    }
                }
                Text(
                    text = "Companion Storage (${sortedBox.size} • National Index Order)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "3v3 Route Battle Team (${teamMembers.size}/3)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (teamMembers.isEmpty()) {
                            Text(
                                text = "Select any companion below and add up to 3 to your battle squad.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                for (slot in 0 until 3) {
                                    val member = teamMembers.getOrNull(slot)
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable(enabled = member != null) {
                                                member?.let { selectedId = it.id }
                                            }
                                    ) {
                                        if (member != null) {
                                            val sprite = remember(member.id, member.speciesId, member.isShiny, state.spritePackVersion) {
                                                ParkSpriteRenderer.renderParkSprite(
                                                    context = context,
                                                    pokemon = member,
                                                    outputSizePx = 72,
                                                    lcdMonochrome = state.theme == DisplayTheme.LCD_MONOCHROME
                                                )
                                            }
                                            Row(
                                                modifier = Modifier.padding(6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Image(
                                                    bitmap = sprite.asImageBitmap(),
                                                    contentDescription = member.nickname,
                                                    filterQuality = FilterQuality.None,
                                                    modifier = Modifier.size(32.dp)
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = member.nickname,
                                                        style = MaterialTheme.typography.labelSmall,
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
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 12.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "Slot ${slot + 1}",
                                                    style = MaterialTheme.typography.labelSmall,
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

        items(sortedBox, key = { it.id }) { mon ->
            val teamIdx = teamIds.indexOf(mon.id)
            val isStrolling = state.watchSession.activePokemon?.id == mon.id
            val isParkResident = mon.id in state.parkResidentIds
            val bagUseEvos = bagUseEvosByMonId[mon.id].orEmpty()
            val alreadyKnowsTm = bagUseTmDef != null && mon.moves.any { it.equals(bagUseTmDef.moveName, ignoreCase = true) }
            val canReceiveVitamin = bagUseVitaminStat != null && run {
                val total = mon.evs.hp + mon.evs.atk + mon.evs.def + mon.evs.spAtk + mon.evs.spDef + mon.evs.speed
                val statVal = when (bagUseVitaminStat) {
                    "hp" -> mon.evs.hp
                    "atk" -> mon.evs.atk
                    "def" -> mon.evs.def
                    "spAtk" -> mon.evs.spAtk
                    "spDef" -> mon.evs.spDef
                    else -> mon.evs.speed
                }
                total < 510 && statVal < 252
            }
            val isEligibleForBagItem = when {
                activeBagUseItem == null -> true
                bagUseIsRareCandy -> mon.level < 100
                bagUseTmDef != null -> !alreadyKnowsTm
                bagUseMintTarget != null -> !mon.nature.equals(bagUseMintTarget, ignoreCase = true)
                bagUseVitaminStat != null -> canReceiveVitamin
                bagUseIsAbilityMod -> true
                else -> bagUseEvos.isNotEmpty()
            }
            val sprite = remember(mon.id, mon.speciesId, mon.isShiny, state.spritePackVersion, state.theme) {
                ParkSpriteRenderer.renderParkSprite(
                    context = context,
                    pokemon = mon,
                    outputSizePx = 96,
                    lcdMonochrome = state.theme == DisplayTheme.LCD_MONOCHROME
                )
            }
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(136.dp)
                    .alpha(if (activeBagUseItem != null && !isEligibleForBagItem) 0.42f else 1f)
                    .clickable(enabled = activeBagUseItem == null || isEligibleForBagItem) {
                        if (activeBagUseItem != null) {
                            when {
                                bagUseIsRareCandy -> {
                                    onUseRareCandy(mon)
                                    pendingBagUseItem = null
                                }
                                bagUseTmDef != null -> {
                                    tmTeachTarget = mon to activeBagUseItem
                                }
                                bagUseMintTarget != null -> {
                                    onUseNatureMint(mon, activeBagUseItem)
                                    pendingBagUseItem = null
                                }
                                bagUseVitaminStat != null -> {
                                    onUseEvVitamin(mon, activeBagUseItem)
                                    pendingBagUseItem = null
                                }
                                bagUseIsAbilityMod -> {
                                    abilityChoiceTarget = mon to activeBagUseItem
                                }
                                bagUseEvos.isNotEmpty() -> {
                                    evoChoiceTarget = mon to bagUseEvos
                                }
                            }
                        } else {
                            selectedId = mon.id
                        }
                    },
                border = when {
                    activeBagUseItem != null && isEligibleForBagItem ->
                        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                    teamIdx >= 0 -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                    isStrolling -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.tertiary)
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
                            text = "#${mon.speciesId.toString().padStart(3, '0')}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 10.sp
                        )
                        val badge = when {
                            activeBagUseItem != null && bagUseTmDef != null && alreadyKnowsTm -> "KNOWN"
                            activeBagUseItem != null && isEligibleForBagItem ->
                                when {
                                    bagUseIsRareCandy -> "USE"
                                    bagUseTmDef != null -> "TEACH"
                                    bagUseMintTarget != null -> "MINT"
                                    bagUseVitaminStat != null -> "BOOST"
                                    bagUseIsAbilityMod -> "ABILITY"
                                    else -> "EVOLVE"
                                }
                            teamIdx >= 0 -> "T${teamIdx + 1}"
                            isStrolling -> "WALK"
                            isParkResident -> "PARK"
                            mon.isShiny -> "★"
                            else -> ""
                        }
                        if (badge.isNotEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = badge,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    Image(
                        bitmap = sprite.asImageBitmap(),
                        contentDescription = mon.nickname,
                        filterQuality = FilterQuality.None,
                        modifier = Modifier.size(62.dp)
                    )

                    Text(
                        text = mon.nickname + mon.gender.symbol + if (mon.isShiny) " ★" else "",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Lv.${mon.level}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
            }
        }
    }

    if (selectedMon != null) {
        val mon = selectedMon
        val inTeam = mon.id in teamIds
        val isParkResident = mon.id in state.parkResidentIds
        val sprite = remember(mon.id, mon.speciesId, mon.isShiny, state.spritePackVersion, state.theme) {
            ParkSpriteRenderer.renderParkSprite(
                context = context,
                pokemon = mon,
                outputSizePx = 128,
                lcdMonochrome = state.theme == DisplayTheme.LCD_MONOCHROME
            )
        }
        val natureDef = remember(mon.nature) { BattleDataCatalog.findNature(mon.nature) }

        Dialog(onDismissRequest = {
            selectedId = null
            movePickerSlot = -1
        }) {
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
                            bitmap = sprite.asImageBitmap(),
                            contentDescription = mon.nickname,
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.size(68.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = mon.nickname + mon.gender.symbol + if (mon.isShiny) " ★" else "",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                IconButton(
                                    onClick = { renameDialogTarget = mon },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Edit,
                                        contentDescription = "Rename",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = buildString {
                                    append(mon.speciesName)
                                    if (!mon.formName.isNullOrBlank()) append(" (${mon.formName})")
                                    append(" • #${mon.speciesId.toString().padStart(4, '0')} • Lv.${mon.level}")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                mon.types.forEach { t ->
                                    Surface(
                                        color = typePillColor(t).copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = t.name,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = typePillColor(t)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider()

                    // Core info rows
                    val genderDiffNote = FormAndGenderCatalog.genderDifferenceNote(mon.speciesId, mon.gender)
                    InfoPairRow("Steps Walked With", "${mon.stepsWalkedWith} steps")
                    InfoPairRow("Gender", "${mon.gender.label}${if (mon.gender.symbol.isNotBlank()) " (${mon.gender.symbol})" else ""}")
                    if (!genderDiffNote.isNullOrBlank()) {
                        Text(
                            text = genderDiffNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (!mon.formName.isNullOrBlank()) {
                        InfoPairRow("Form / Variation", mon.formName!!)
                    }
                    InfoPairRow(
                        "OT / ID",
                        "${mon.otName.ifBlank { state.trainerOtName.ifBlank { "Walker" } }} (#${mon.otId.toString().padStart(5, '0')})"
                    )
                    InfoPairRow("Friendship", "${EvolutionCatalog.effectiveFriendship(mon)} / 255")
                    InfoPairRow("Held Item", mon.heldItemName ?: "None")
                    if (!mon.heldItemName.isNullOrBlank()) {
                        Text(
                            text = ItemCatalog.describe(mon.heldItemName!!),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val hasHoldables = state.bagItems.any { it.quantity > 0 && ItemCatalog.isHoldable(it.name) }
                        OutlinedButton(
                            enabled = hasHoldables,
                            onClick = { heldItemPickerTarget = mon },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                if (mon.heldItemName.isNullOrBlank()) "Give Item" else "Swap Item",
                                maxLines = 1
                            )
                        }
                        if (!mon.heldItemName.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = { onTakeHeldItem(mon) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Take Item", maxLines = 1)
                            }
                        }
                    }

                    val evoCandidates = remember(
                        mon.speciesId,
                        mon.level,
                        mon.friendship,
                        mon.stepsWalkedWith,
                        mon.moves,
                        mon.gender,
                        state.bagItems,
                        state.weather
                    ) {
                        EvolutionCatalog.evaluateEvolutions(
                            pokemon = mon,
                            bagItems = state.bagItems,
                            weather = state.weather,
                            currentHourOfDay = LocalTime.now().hour
                        )
                    }
                    if (evoCandidates.isNotEmpty()) {
                        val eligibleEvos = evoCandidates
                            .filter { it.isEligible }
                            .sortedBy { it.rule.requiredItem != null }
                            .distinctBy { it.rule.toDex }
                        val eligibleDexSet = eligibleEvos.map { it.rule.toDex }.toSet()
                        val lockedEvos = evoCandidates
                            .filter { !it.isEligible && it.rule.toDex !in eligibleDexSet }
                            .distinctBy { it.rule.toDex }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Evolution", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                when {
                                    eligibleEvos.size > 1 -> {
                                        Button(
                                            onClick = { evoChoiceTarget = mon to eligibleEvos },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Evolve — Choose Path (${eligibleEvos.size} Ready)")
                                        }
                                        Text(
                                            text = "Ready: ${eligibleEvos.joinToString(", ") { it.targetSpeciesName }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    eligibleEvos.size == 1 -> {
                                        val cand = eligibleEvos.first()
                                        Button(
                                            onClick = { evoChoiceTarget = mon to eligibleEvos },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            val itemNote = cand.rule.requiredItem?.let { " (Uses $it)" } ?: ""
                                            Text("Evolve -> ${cand.targetSpeciesName}$itemNote")
                                        }
                                    }
                                }
                                lockedEvos.forEach { cand ->
                                    Text(
                                        text = "${cand.targetSpeciesName}: ${cand.missingReason ?: cand.summary}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    InfoPairRow(
                        "Nature",
                        buildString {
                            append(mon.nature)
                            if (natureDef.boostedStat != null && natureDef.loweredStat != null) {
                                append(" (+${natureDef.boostedStat} / -${natureDef.loweredStat})")
                            } else {
                                append(" (Balanced)")
                            }
                        }
                    )
                    InfoPairRow("Ability", mon.ability)

                    // IVs & EVs
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("IVs & EVs", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = "IVs: HP ${mon.ivs.hp} / Atk ${mon.ivs.atk} / Def ${mon.ivs.def} / SpA ${mon.ivs.spAtk} / SpD ${mon.ivs.spDef} / Spe ${mon.ivs.speed}",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            )
                            Text(
                                text = "EVs: HP ${mon.evs.hp} / Atk ${mon.evs.atk} / Def ${mon.evs.def} / SpA ${mon.evs.spAtk} / SpD ${mon.evs.spDef} / Spe ${mon.evs.speed}",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            )
                        }
                    }

                    // Move Swapper
                    Text(
                        text = "Moves (Tap to swap Gen IX / latest legal level-up moves)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (mon.customMovesModified) {
                        Text(
                            text = "Reminder: Moveset edited in PKWalker — verify compatibility before exporting back to console games.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (slot in 0 until 4) {
                            val moveName = mon.moves.getOrNull(slot)
                            val moveDef = moveName?.let { BattleDataCatalog.findMove(it) }
                            OutlinedButton(
                                onClick = { movePickerSlot = slot },
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = moveName ?: "+ Assign Move (Slot ${slot + 1})",
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (moveDef != null) {
                                        Text(
                                            text = "${moveDef.type.name} • Pwr ${moveDef.power}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider()

                    // Actions
                    Button(
                        onClick = {
                            selectedId = null
                            movePickerSlot = -1
                            onSendToWatch(mon)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (hasConnectedWatch) "Send to Watch & Phone Walker" else "Walk on Phone Handheld")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { onToggleBattleTeam(mon) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (inTeam) "Remove Team" else "Add 3v3 Team", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onToggleParkResident(mon) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (isParkResident) "In PKPark" else "PKPark", maxLines = 1)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onExportPkFile(mon) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Export .pk9", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onCopyShowdown(mon) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Showdown", maxLines = 1)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        OutlinedButton(
                            onClick = { releaseConfirmTarget = mon },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text("Release")
                        }
                        TextButton(onClick = { selectedId = null }) {
                            Text("Close")
                        }
                    }
                }
            }
        }
    }

    // Evolution Branch Choice Dialog (supports Eevee & all branching lines + Bag Stone use)
    val evoPair = evoChoiceTarget
    if (evoPair != null) {
        val (evoMon, evoOptions) = evoPair
        Dialog(onDismissRequest = { evoChoiceTarget = null }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (evoOptions.size > 1) {
                            "Choose Evolution for ${evoMon.nickname}"
                        } else {
                            "Confirm Evolution"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (evoOptions.size > 1) {
                            "Multiple evolution paths are ready for ${evoMon.speciesName}. Pick the form you want:"
                        } else {
                            "Evolve ${evoMon.nickname} (${evoMon.speciesName})?"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(
                        modifier = Modifier
                            .height(if (evoOptions.size > 3) 300.dp else 220.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        evoOptions.forEach { cand ->
                            val previewMon = remember(evoMon.id, cand.rule.toDex, evoMon.isShiny) {
                                evoMon.copy(speciesId = cand.rule.toDex, speciesName = cand.targetSpeciesName)
                            }
                            val previewSprite = remember(previewMon.speciesId, previewMon.isShiny, state.spritePackVersion, state.theme) {
                                ParkSpriteRenderer.renderParkSprite(
                                    context = context,
                                    pokemon = previewMon,
                                    outputSizePx = 80,
                                    lcdMonochrome = state.theme == DisplayTheme.LCD_MONOCHROME
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onEvolveCompanion(evoMon, cand.rule.toDex, cand.rule.requiredItem)
                                        evoChoiceTarget = null
                                        pendingBagUseItem = null
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Image(
                                        bitmap = previewSprite.asImageBitmap(),
                                        contentDescription = cand.targetSpeciesName,
                                        filterQuality = FilterQuality.None,
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${cand.targetSpeciesName} (#${cand.rule.toDex.toString().padStart(4, '0')})",
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = cand.rule.requiredItem?.let {
                                                "Consumes 1x $it from Bag"
                                            } ?: "${cand.summary} (No item consumed)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (cand.rule.requiredItem != null) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { evoChoiceTarget = null }) { Text("Cancel") }
                    }
                }
            }
        }
    }

    // Release Confirmation Dialog
    val releaseTarget = releaseConfirmTarget
    if (releaseTarget != null) {
        AlertDialog(
            onDismissRequest = { releaseConfirmTarget = null },
            title = { Text("Release Companion?") },
            text = {
                Text(
                    text = "Are you sure you want to release ${releaseTarget.nickname} (Lv.${releaseTarget.level} ${releaseTarget.speciesName}) back into the wild? This cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDelete(releaseTarget)
                        releaseConfirmTarget = null
                        selectedId = null
                        movePickerSlot = -1
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Release")
                }
            },
            dismissButton = {
                TextButton(onClick = { releaseConfirmTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Give / Swap Held Item Dialog
    val itemTarget = heldItemPickerTarget
    if (itemTarget != null) {
        val holdableItems = remember(state.bagItems) {
            state.bagItems
                .filter { it.quantity > 0 && ItemCatalog.isHoldable(it.name) }
                .sortedBy { it.name }
        }
        Dialog(onDismissRequest = { heldItemPickerTarget = null }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Give Held Item to ${itemTarget.nickname}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (holdableItems.isEmpty()) {
                        Text(
                            text = "No holdable items in Bag yet. Try Dowsing (3W) on any route!",
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .height(280.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            holdableItems.forEach { bagItem ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onGiveHeldItem(itemTarget, bagItem.name)
                                            heldItemPickerTarget = null
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(bagItem.name, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                text = ItemCatalog.describe(bagItem.name),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "x${bagItem.quantity}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { heldItemPickerTarget = null }) { Text("Cancel") }
                    }
                }
            }
        }
    }

    // Rename Dialog
    val renameTarget = renameDialogTarget
    if (renameTarget != null) {
        var draft by remember(renameTarget.id) { mutableStateOf(renameTarget.nickname) }
        AlertDialog(
            onDismissRequest = { renameDialogTarget = null },
            title = { Text("Rename Companion") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter a new nickname for ${renameTarget.speciesName} (max 12 characters). Leave blank to restore species name.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { if (it.length <= 12) draft = it },
                        label = { Text("Nickname") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onRenameCompanion(renameTarget, draft)
                    renameDialogTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameDialogTarget = null }) { Text("Cancel") }
            }
        )
    }

    // Legal Move Swapper Dialog
    if (selectedMon != null && movePickerSlot >= 0) {
        val mon = selectedMon
        val learnset = remember(mon.speciesId) { BattleDataCatalog.fullLearnsetFor(mon.speciesId) }
        Dialog(onDismissRequest = { movePickerSlot = -1 }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Swap Move (Slot ${movePickerSlot + 1})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${mon.speciesName} Lv.${mon.level} • Moves above Lv.${mon.level} stay locked until leveled up.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(
                        modifier = Modifier
                            .height(340.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        learnset.forEach { entry ->
                            val unlocked = entry.learnLevel <= mon.level
                            val move = BattleDataCatalog.findMove(entry.moveName)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (unlocked) {
                                    MaterialTheme.colorScheme.surfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .alpha(if (unlocked) 1f else 0.58f)
                                    .clickable(enabled = unlocked) {
                                        onSwapMove(mon, movePickerSlot, entry.moveName)
                                        movePickerSlot = -1
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.moveName,
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        val meta = if (move != null) {
                                            "${move.type.name} • ${move.category.name} • Pwr ${move.power} • Acc ${move.accuracy}%"
                                        } else ""
                                        Text(
                                            text = meta,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (!unlocked) {
                                            Icon(
                                                Icons.Filled.Lock,
                                                contentDescription = "Locked",
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .padding(end = 4.dp)
                                            )
                                        }
                                        Text(
                                            text = if (entry.learnLevel <= 1) "Lv.1" else "Lv.${entry.learnLevel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { movePickerSlot = -1 }) { Text("Cancel") }
                    }
                }
            }
        }
    }

    // TM / HM Teach Move Dialog
    val tmPair = tmTeachTarget
    if (tmPair != null) {
        val (targetMon, tmItemName) = tmPair
        val tmDef = remember(tmItemName) { TmHmCatalog.findByItemName(tmItemName) }
        val moveDef = remember(tmDef) { tmDef?.let { BattleDataCatalog.findMove(it.moveName) } }
        Dialog(onDismissRequest = { tmTeachTarget = null }) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Teach ${tmDef?.code ?: ""} ${tmDef?.moveName ?: tmItemName}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (moveDef != null && tmDef != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "${moveDef.type.name} • ${moveDef.category.name} • Pwr ${moveDef.power} • Acc ${moveDef.accuracy}% • PP ${moveDef.maxPp}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = if (tmDef.isHm) {
                                        "Reusable HM — stays in your Bag after teaching."
                                    } else {
                                        "Single-use TM — consumes 1x ${tmDef.itemName} from your Bag."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                    Text(
                        text = "Select an empty move slot for ${targetMon.nickname}, or choose an existing move to replace:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (slot in 0 until 4) {
                            val existingMove = targetMon.moves.getOrNull(slot)
                            val existingDef = existingMove?.let { BattleDataCatalog.findMove(it) }
                            val isEmpty = existingMove == null
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isEmpty) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                border = if (isEmpty) {
                                    BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                } else {
                                    null
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onTeachTmHm(targetMon, slot, tmItemName)
                                        tmTeachTarget = null
                                        pendingBagUseItem = null
                                    }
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
                                            text = if (isEmpty) {
                                                "+ Empty Slot ${slot + 1} (Teach here)"
                                            } else {
                                                "Replace: $existingMove"
                                            },
                                            fontWeight = FontWeight.Bold,
                                            color = if (isEmpty) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                        if (existingDef != null) {
                                            Text(
                                                text = "${existingDef.type.name} • ${existingDef.category.name} • Pwr ${existingDef.power}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (isEmpty) "LEARN" else "SWAP",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { tmTeachTarget = null }) { Text("Cancel") }
                    }
                }
            }
        }
    }

    // Ability Capsule / Ability Patch Picker Dialog
    val abilityPair = abilityChoiceTarget
    if (abilityPair != null) {
        val (targetMon, modItemName) = abilityPair
        val includeHidden = ItemCatalog.isAbilityPatch(modItemName)
        val abilityOptions = remember(targetMon.id, targetMon.speciesId, includeHidden) {
            BattleDataCatalog.selectableAbilitiesFor(
                speciesId = targetMon.speciesId,
                primaryType = targetMon.types.firstOrNull() ?: PokemonType.NORMAL,
                secondaryType = targetMon.types.getOrNull(1),
                includeHidden = includeHidden
            )
        }
        Dialog(onDismissRequest = { abilityChoiceTarget = null }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (includeHidden) "Ability Patch" else "Ability Capsule",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Choose a new Ability for ${targetMon.nickname} (Current: ${targetMon.ability})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(
                        modifier = Modifier
                            .height(260.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        abilityOptions.forEach { ab ->
                            val isCurrent = ab.name.equals(targetMon.ability, ignoreCase = true)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isCurrent) {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isCurrent) {
                                        onUseAbilityModifier(targetMon, modItemName, ab.name)
                                        abilityChoiceTarget = null
                                        pendingBagUseItem = null
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = ab.name,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = if (isCurrent) "ACTIVE" else "SELECT",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isCurrent) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        }
                                    )
                                }
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { abilityChoiceTarget = null }) { Text("Cancel") }
                    }
                }
            }
        }
    }

    // Route Incense PKDex-style Species Picker Dialog
    if (showIncenseDialog) {
        val activeCourseId = state.watchSession.courseId.ifBlank { state.selectedCourseId }
        val activeCourse = remember(activeCourseId) { CourseCatalog.findById(activeCourseId) }
        val routePool = remember(activeCourseId) {
            CourseCatalog.effectiveWildPool(activeCourse)
                .distinctBy { it.speciesId }
                .sortedBy { it.speciesId }
        }
        var incenseSearch by remember { mutableStateOf("") }
        var pickedSpeciesId by remember(activeCourseId) {
            mutableIntStateOf(
                state.watchSession.activeIncenseSpeciesId
                    ?: routePool.firstOrNull()?.speciesId
                    ?: 25
            )
        }
        val filteredPool = remember(routePool, incenseSearch) {
            val q = incenseSearch.trim().lowercase()
            if (q.isEmpty()) routePool else routePool.filter { enc ->
                val meta = NationalDexCatalog.lookup(enc.speciesId)
                meta.name.lowercase().contains(q) || enc.speciesId.toString().contains(q.removePrefix("#"))
            }
        }

        Dialog(onDismissRequest = { showIncenseDialog = false }) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Route Incense • ${activeCourse.name}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Pick 1 species from ${activeCourse.name} (${routePool.size} available) to give PK Radar & Route Battle encounters a 60% chance of spawning it.\n• Lasts through failed catches or fleeing.\n• Ends once you catch the chosen species on this route, or if you switch routes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    OutlinedTextField(
                        value = incenseSearch,
                        onValueChange = { incenseSearch = it },
                        placeholder = { Text("Search route species...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (incenseSearch.isNotEmpty()) {
                                IconButton(onClick = { incenseSearch = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(270.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredPool, key = { it.speciesId }) { enc ->
                            val meta = NationalDexCatalog.lookup(enc.speciesId)
                            val isSelected = pickedSpeciesId == enc.speciesId
                            val isCaught = state.discoveredDex[enc.speciesId]?.caught == true
                            val previewMon = remember(enc.speciesId) {
                                WalkerPokemon(
                                    id = "incense_${enc.speciesId}",
                                    speciesId = meta.dexNumber,
                                    speciesName = meta.name,
                                    nickname = meta.name,
                                    level = enc.level,
                                    experience = 0L,
                                    types = meta.types,
                                    generation = meta.generation
                                )
                            }
                            val bmp = remember(enc.speciesId, state.spritePackVersion, state.theme) {
                                ParkSpriteRenderer.renderParkSprite(
                                    context = context,
                                    pokemon = previewMon,
                                    outputSizePx = 80,
                                    lcdMonochrome = state.theme == DisplayTheme.LCD_MONOCHROME
                                )
                            }
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { pickedSpeciesId = enc.speciesId },
                                border = if (isSelected) {
                                    BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                                } else {
                                    null
                                },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    }
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "#${enc.speciesId}",
                                            fontSize = 9.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (isCaught) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = "Caught",
                                                tint = Color(0xFF2E7D32),
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = meta.name,
                                        filterQuality = FilterQuality.None,
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Text(
                                        text = meta.name,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    val pickedMeta = remember(pickedSpeciesId) { NationalDexCatalog.lookup(pickedSpeciesId) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { showIncenseDialog = false }) { Text("Cancel") }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onActivateIncense(pickedSpeciesId)
                                showIncenseDialog = false
                            }
                        ) {
                            Text("Boost ${pickedMeta.name} (60%)")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoPairRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
}

private fun typePillColor(type: PokemonType): Color = when (type) {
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
