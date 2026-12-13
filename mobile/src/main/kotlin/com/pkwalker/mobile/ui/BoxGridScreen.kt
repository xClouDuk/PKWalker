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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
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
import com.pkwalker.shared.catalog.FormAndGenderCatalog
import com.pkwalker.shared.model.DisplayTheme
import com.pkwalker.shared.model.PokemonType
import com.pkwalker.shared.model.WalkerPokemon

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

    var selectedId by remember { mutableStateOf<String?>(null) }
    var renameDialogTarget by remember { mutableStateOf<WalkerPokemon?>(null) }
    var releaseConfirmTarget by remember { mutableStateOf<WalkerPokemon?>(null) }
    var movePickerSlot by remember { mutableIntStateOf(-1) }

    val selectedMon = remember(selectedId, state.pcBox) {
        selectedId?.let { id -> state.pcBox.firstOrNull { it.id == id } }
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 104.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    .clickable { selectedId = mon.id },
                border = when {
                    teamIdx >= 0 -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                    isStrolling -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.tertiary)
                    else -> null
                }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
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
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Lv.${mon.level}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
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
                    InfoPairRow("Held Item", mon.heldItemName ?: "None")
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
