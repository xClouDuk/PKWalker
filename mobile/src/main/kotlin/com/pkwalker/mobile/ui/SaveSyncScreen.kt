package com.pkwalker.mobile.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pkwalker.mobile.data.CompanionState
import com.pkwalker.mobile.transfer.LinkedSaveProfile
import com.pkwalker.mobile.transfer.LoadedLocalSave
import com.pkwalker.mobile.transfer.SaveBackupRecord
import com.pkwalker.shared.model.WalkerPokemon
import com.pkwalker.shared.transfer.SaveEditAction
import com.pkwalker.shared.transfer.SaveSlotEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SlotPickerMode {
    DEPOSIT_EMPTY,
    SWAP_OCCUPIED
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SaveSyncSection(
    state: CompanionState,
    loadedSave: LoadedLocalSave?,
    stagedEdits: List<SaveEditAction>,
    saveBusy: Boolean,
    saveErrorMessage: String?,
    backups: List<SaveBackupRecord>,
    embeddedInCollapsible: Boolean = false,
    onLinkSaveFile: () -> Unit,
    onSelectLinkedSave: (String) -> Unit,
    onUnlinkSave: (String) -> Unit,
    onReloadActiveSave: () -> Unit,
    onCopySlotToPkWalker: (WalkerPokemon) -> Unit,
    onStageEdit: (SaveEditAction) -> Unit,
    onCancelSlotEdit: (Int, Int) -> Unit,
    onClearStagedEdits: () -> Unit,
    onCommitStagedEdits: () -> Unit,
    onCreateManualBackup: () -> Unit,
    onRefreshBackups: () -> Unit,
    onRestoreBackup: (SaveBackupRecord) -> Unit
) {
    var selectedBoxIndex by remember(loadedSave?.uriString) { mutableIntStateOf(0) }
    var inspectedSlot by remember { mutableStateOf<SaveSlotEntry?>(null) }
    var pkWalkerPickerTarget by remember { mutableStateOf<Pair<SaveSlotEntry, SlotPickerMode>?>(null) }
    var showCommitConfirmDialog by remember { mutableStateOf(false) }
    var showBackupsDialog by remember { mutableStateOf(false) }
    var unlinkCandidate by remember { mutableStateOf<LinkedSaveProfile?>(null) }

    val snapshot = loadedSave?.snapshot
    val safeBoxIdx = if (snapshot != null && snapshot.boxCount > 0) {
        selectedBoxIndex.coerceIn(0, snapshot.boxCount - 1)
    } else {
        0
    }

    val bodyContent: @Composable () -> Unit = {
        Column(
            modifier = if (embeddedInCollapsible) Modifier.fillMaxWidth() else Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (!embeddedInCollapsible) {
                        Text(
                            text = "Visual Save-Sync Bridge",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Inspect GB/GBC (.sav/.srm), GBA (.sav/.srm), DS (.sav/.dsv), 3DS (main/.dat/.bin/.sav), and PKSM (.bnk) saves visually with automatic checksum verification & backups.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                IconButton(
                    onClick = {
                        onRefreshBackups()
                        showBackupsDialog = true
                    }
                ) {
                    Icon(Icons.Filled.Backup, contentDescription = "Save Backups")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    enabled = !saveBusy,
                    onClick = onLinkSaveFile,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Link Save File", maxLines = 1)
                }
                if (state.activeLinkedSaveUri != null) {
                    FilledTonalButton(
                        enabled = !saveBusy,
                        onClick = onReloadActiveSave
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (saveBusy) "Reading..." else "Reload")
                    }
                }
            }

            if (state.linkedSaves.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    state.linkedSaves.forEach { profile ->
                        val selected = profile.uriString == state.activeLinkedSaveUri
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectLinkedSave(profile.uriString) },
                            label = {
                                Text(
                                    text = profile.displayName,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Unlink ${profile.displayName}",
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable(enabled = !saveBusy) { unlinkCandidate = profile }
                                )
                            }
                        )
                    }
                }
            }

            if (saveErrorMessage != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Text(
                            text = saveErrorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            if (snapshot != null && loadedSave != null) {
                val safetyColor = when {
                    !snapshot.canWriteSafely -> MaterialTheme.colorScheme.errorContainer
                    loadedSave.recentlyModified -> MaterialTheme.colorScheme.tertiaryContainer
                    else -> MaterialTheme.colorScheme.primaryContainer
                }
                val safetyTextColor = when {
                    !snapshot.canWriteSafely -> MaterialTheme.colorScheme.onErrorContainer
                    loadedSave.recentlyModified -> MaterialTheme.colorScheme.onTertiaryContainer
                    else -> MaterialTheme.colorScheme.onPrimaryContainer
                }
                val safetyText = when {
                    !snapshot.canWriteSafely ->
                        "Read-Only Safety Mode: ${snapshot.checksumSummary}"
                    loadedSave.recentlyModified ->
                        "Verified (${snapshot.format.displayName}) • Modified <5s ago — close emulator before committing changes"
                    else ->
                        "Verified • Safe 2-Way Sync (${snapshot.format.displayName})"
                }

                Surface(
                    color = safetyColor,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (snapshot.canWriteSafely && !loadedSave.recentlyModified) {
                                Icons.Filled.CheckCircle
                            } else {
                                Icons.Filled.Warning
                            },
                            contentDescription = null,
                            tint = safetyTextColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(safetyText, style = MaterialTheme.typography.labelMedium, color = safetyTextColor, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "Party: ${snapshot.partyCount}/6 • Boxed: ${snapshot.totalStoredCount} • SHA: ${snapshot.sha256.take(10)}…",
                                style = MaterialTheme.typography.labelSmall,
                                color = safetyTextColor.copy(alpha = 0.85f)
                            )
                        }
                        TextButton(enabled = !saveBusy, onClick = onCreateManualBackup) {
                            Text("Backup")
                        }
                    }
                }

                // Party Strip (if supported)
                if (snapshot.format.supportsParty && snapshot.party.isNotEmpty()) {
                    Text("In-Game Party (${snapshot.partyCount}/6)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        snapshot.party.forEach { slot ->
                            val stagedHere = findStagedForSlot(stagedEdits, slot.boxIndex, slot.slotIndex)
                            SaveSlotTile(
                                entry = slot,
                                stagedAction = stagedHere,
                                spritePackVersion = state.spritePackVersion,
                                modifier = Modifier.weight(1f),
                                onClick = { inspectedSlot = slot }
                            )
                        }
                    }
                }

                // PC Box Header + Switcher
                if (snapshot.boxes.isNotEmpty()) {
                    val boxSlots = snapshot.boxes[safeBoxIdx]
                    val boxOccupied = boxSlots.count { it.pokemon != null }
                    val boxName = snapshot.boxNames.getOrNull(safeBoxIdx) ?: "Box ${safeBoxIdx + 1}"

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                selectedBoxIndex = if (safeBoxIdx > 0) safeBoxIdx - 1 else snapshot.boxCount - 1
                            }
                        ) {
                            Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous Box")
                        }
                        Text(
                            text = "$boxName ($boxOccupied/${boxSlots.size}) • ${safeBoxIdx + 1}/${snapshot.boxCount}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(
                            onClick = {
                                selectedBoxIndex = if (safeBoxIdx + 1 < snapshot.boxCount) safeBoxIdx + 1 else 0
                            }
                        ) {
                            Icon(Icons.Filled.ChevronRight, contentDescription = "Next Box")
                        }
                    }

                    // 5 columns (20-slot GB/GBC boxes) or 6 columns (30-slot GBA/DS/3DS/PKSM boxes)
                    val boxColumns = if (boxSlots.size <= 20) 5 else 6
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        boxSlots.chunked(boxColumns).forEach { rowSlots ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowSlots.forEach { slot ->
                                    val stagedHere = findStagedForSlot(stagedEdits, slot.boxIndex, slot.slotIndex)
                                    SaveSlotTile(
                                        entry = slot,
                                        stagedAction = stagedHere,
                                        spritePackVersion = state.spritePackVersion,
                                        modifier = Modifier.weight(1f),
                                        onClick = { inspectedSlot = slot }
                                    )
                                }
                            }
                        }
                    }
                }

                // Pending Staged Actions Bar
                if (stagedEdits.isNotEmpty()) {
                    HorizontalDivider()
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${stagedEdits.size} staged transfer(s) ready to write",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Nothing touches your save file until you confirm below. A verified pre-write backup is created automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    enabled = !saveBusy,
                                    onClick = onClearStagedEdits,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Clear (${stagedEdits.size})")
                                }
                                Button(
                                    enabled = !saveBusy && snapshot.canWriteSafely,
                                    onClick = { showCommitConfirmDialog = true },
                                    modifier = Modifier.weight(1.4f)
                                ) {
                                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Commit Changes")
                                }
                            }
                        }
                    }
                }
            } else if (state.activeLinkedSaveUri == null) {
                Text(
                    text = "Tap Link Save File above to select a GB/GBC (.sav/.srm), GBA (.sav/.srm), DS/DSi (.sav/.dsv), 3DS (main/.dat/.bin/.sav), or PKSM (.bnk) file. Only saves whose checksums verify cleanly allow writes; active/unverified files stay read-only.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (embeddedInCollapsible) {
        bodyContent()
    } else {
        Card(modifier = Modifier.fillMaxWidth()) {
            bodyContent()
        }
    }

    val pendingUnlink = unlinkCandidate
    if (pendingUnlink != null) {
        AlertDialog(
            onDismissRequest = { unlinkCandidate = null },
            title = { Text("Unlink Save File?") },
            text = {
                Text(
                    "Unlink \"${pendingUnlink.displayName}\" from PKWalker? Your original save file on disk and all automatic backups will NOT be deleted or modified."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUnlinkSave(pendingUnlink.uriString)
                        unlinkCandidate = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Unlink")
                }
            },
            dismissButton = {
                TextButton(onClick = { unlinkCandidate = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Slot Action Dialog
    val activeSlot = inspectedSlot
    if (activeSlot != null && snapshot != null) {
        val stagedForThisSlot = findStagedForSlot(stagedEdits, activeSlot.boxIndex, activeSlot.slotIndex)
        val displayedMon = effectivePreviewPokemon(activeSlot, stagedEdits)
        val effectivePartyEntries = snapshot.party.mapNotNull { entry ->
            when (val act = findStagedForSlot(stagedEdits, entry.boxIndex, entry.slotIndex)) {
                is SaveEditAction.WithdrawToPkWalker -> null
                is SaveEditAction.DepositFromPkWalker -> act.pokemon to false
                is SaveEditAction.SwapWithPkWalker -> act.incomingPokemon to false
                null -> entry.pokemon?.let { it to entry.isEgg }
            }
        }
        val effectivePartyCount = effectivePartyEntries.size
        val effectivePlayableCount = effectivePartyEntries.count { !it.second }
        val activeSlotIsEggNow = when (stagedForThisSlot) {
            is SaveEditAction.DepositFromPkWalker, is SaveEditAction.SwapWithPkWalker -> false
            is SaveEditAction.WithdrawToPkWalker -> false
            null -> activeSlot.isEgg
        }
        val blocksLastPlayablePartyWithdraw = activeSlot.isParty && displayedMon != null && (
            effectivePartyCount <= 1 ||
                (!activeSlotIsEggNow && snapshot.playablePartyCount >= 1 && effectivePlayableCount <= 1)
            )

        AlertDialog(
            onDismissRequest = { inspectedSlot = null },
            title = {
                val place = if (activeSlot.isParty) {
                    "Party Slot ${activeSlot.slotIndex + 1}"
                } else {
                    "Box ${activeSlot.boxIndex + 1} • Slot ${activeSlot.slotIndex + 1}"
                }
                Text(displayedMon?.let { "${it.nickname} ($place)" } ?: "Empty $place")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (displayedMon != null) {
                        Text(
                            "${displayedMon.speciesName} (#${displayedMon.speciesId}) • Lv.${displayedMon.level}" +
                                (if (displayedMon.isShiny) " ★ Shiny" else "") +
                                (if (activeSlotIsEggNow) " (Egg)" else ""),
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Nature: ${displayedMon.nature} • OT: ${displayedMon.otName.ifBlank { "Unknown" }}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (blocksLastPlayablePartyWithdraw) {
                            Text(
                                "Your in-game Party must always keep at least 1 active companion so your save stays playable.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    } else {
                        Text(
                            "Empty slot in ${snapshot.format.displayName} (Dex #1–#${snapshot.format.maxSpeciesId}).",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                val slotPokemon = activeSlot.pokemon
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    if (stagedForThisSlot != null) {
                        OutlinedButton(
                            onClick = {
                                onCancelSlotEdit(activeSlot.boxIndex, activeSlot.slotIndex)
                                inspectedSlot = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Cancel Staged Change for This Slot")
                        }
                    }
                    if (slotPokemon != null) {
                        Button(
                            onClick = {
                                onCopySlotToPkWalker(slotPokemon)
                                inspectedSlot = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Copy to PKWalker Box (Read-Only)")
                        }
                        if (snapshot.canWriteSafely) {
                            FilledTonalButton(
                                enabled = !blocksLastPlayablePartyWithdraw && stagedForThisSlot !is SaveEditAction.WithdrawToPkWalker,
                                onClick = {
                                    onStageEdit(SaveEditAction.WithdrawToPkWalker(activeSlot.boxIndex, activeSlot.slotIndex))
                                    inspectedSlot = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Stage Move to PKWalker (Remove from Save)")
                            }
                            OutlinedButton(
                                onClick = {
                                    pkWalkerPickerTarget = activeSlot to SlotPickerMode.SWAP_OCCUPIED
                                    inspectedSlot = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Stage Swap with PKWalker Companion")
                            }
                        }
                    } else if (snapshot.canWriteSafely) {
                        Button(
                            onClick = {
                                pkWalkerPickerTarget = activeSlot to SlotPickerMode.DEPOSIT_EMPTY
                                inspectedSlot = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Stage Deposit from PKWalker Box")
                        }
                    }
                    TextButton(
                        onClick = { inspectedSlot = null },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Close")
                    }
                }
            }
        )
    }

    // PKWalker Box Companion Picker for Deposit / Swap
    val picker = pkWalkerPickerTarget
    if (picker != null && snapshot != null) {
        val (targetSlot, mode) = picker
        val alreadyStagedIds = stagedEdits.mapNotNull {
            when (it) {
                is SaveEditAction.DepositFromPkWalker -> it.pokemon.id
                is SaveEditAction.SwapWithPkWalker -> it.incomingPokemon.id
                else -> null
            }
        }.toSet()
        val sortedBox = remember(state.pcBox) {
            state.pcBox.sortedWith(compareBy<WalkerPokemon> { it.speciesId }.thenByDescending { it.level })
        }

        AlertDialog(
            onDismissRequest = { pkWalkerPickerTarget = null },
            title = {
                val place = if (targetSlot.isParty) "Party ${targetSlot.slotIndex + 1}" else "Box ${targetSlot.boxIndex + 1} Slot ${targetSlot.slotIndex + 1}"
                Text(if (mode == SlotPickerMode.SWAP_OCCUPIED) "Swap into $place" else "Deposit into $place")
            },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(sortedBox, key = { it.id }) { mon ->
                        val withinDexCap = mon.speciesId in 1..snapshot.format.maxSpeciesId
                        val inActiveStroll = mon.id == state.watchSession.activePokemon?.id
                        val alreadyStaged = mon.id in alreadyStagedIds
                        val selectable = withinDexCap && !inActiveStroll && !alreadyStaged

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(if (selectable) 1f else 0.45f)
                                .clickable(enabled = selectable) {
                                    val action = if (mode == SlotPickerMode.SWAP_OCCUPIED) {
                                        SaveEditAction.SwapWithPkWalker(targetSlot.boxIndex, targetSlot.slotIndex, mon)
                                    } else {
                                        SaveEditAction.DepositFromPkWalker(targetSlot.boxIndex, targetSlot.slotIndex, mon)
                                    }
                                    onStageEdit(action)
                                    pkWalkerPickerTarget = null
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SaveSpriteThumb(mon, state.spritePackVersion, sizeDp = 40)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${mon.nickname}${if (mon.isShiny) " ★" else ""} (Lv.${mon.level})",
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val reason = when {
                                        !withinDexCap -> "Incompatible (${snapshot.format.displayName} supports #1–#${snapshot.format.maxSpeciesId})"
                                        inActiveStroll -> "Currently strolling on Walker"
                                        alreadyStaged -> "Already staged in this batch"
                                        else -> "#${mon.speciesId} ${mon.speciesName} • ${mon.nature}"
                                    }
                                    Text(reason, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pkWalkerPickerTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Commit Confirmation Dialog
    if (showCommitConfirmDialog && snapshot != null) {
        AlertDialog(
            onDismissRequest = { showCommitConfirmDialog = false },
            title = { Text("Confirm Safe Save Write") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Make sure any emulator using ${snapshot.fileName} is completely closed (not just paused in the background) so emulator RAM cannot overwrite these changes.",
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Safety checks active:\n" +
                            "• Live SHA-256 race check before writing\n" +
                            "• Verified pre-write backup saved to PKWalker backups\n" +
                            "• Re-parsed checksum & companion count check\n" +
                            "• Post-write SHA-256 read-back verification",
                        style = MaterialTheme.typography.bodySmall
                    )
                    HorizontalDivider()
                    Text("Staged actions (${stagedEdits.size}):", style = MaterialTheme.typography.labelLarge)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        stagedEdits.take(6).forEach { act ->
                            Text("• ${describeSaveAction(act)}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (stagedEdits.size > 6) {
                            Text("• ...and ${stagedEdits.size - 6} more", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !saveBusy,
                    onClick = {
                        showCommitConfirmDialog = false
                        onCommitStagedEdits()
                    }
                ) {
                    Text("Backup & Write Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCommitConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Backups & Restore Dialog
    if (showBackupsDialog) {
        val formatter = remember { SimpleDateFormat("MMM d, HH:mm:ss", Locale.getDefault()) }
        AlertDialog(
            onDismissRequest = { showBackupsDialog = false },
            title = { Text("Save Backups (${backups.size})") },
            text = {
                if (backups.isEmpty()) {
                    Text(
                        "No backups recorded yet. PKWalker automatically saves a verified backup before every save write, or when you tap Backup.",
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(backups, key = { it.fileName }) { bk ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(bk.originalSaveName, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "${formatter.format(Date(bk.createdAtEpochMs))} • ${bk.byteSize / 1024} KB",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            "SHA: ${bk.sha256.take(12)}…",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                    if (state.activeLinkedSaveUri != null) {
                                        OutlinedButton(
                                            enabled = !saveBusy,
                                            colors = ButtonDefaults.outlinedButtonColors(),
                                            onClick = {
                                                onRestoreBackup(bk)
                                                showBackupsDialog = false
                                            }
                                        ) {
                                            Text("Restore")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBackupsDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun SaveSlotTile(
    entry: SaveSlotEntry,
    stagedAction: SaveEditAction?,
    spritePackVersion: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val previewMon = when (stagedAction) {
        is SaveEditAction.WithdrawToPkWalker -> null
        is SaveEditAction.DepositFromPkWalker -> stagedAction.pokemon
        is SaveEditAction.SwapWithPkWalker -> stagedAction.incomingPokemon
        null -> entry.pokemon
    }
    val borderColor = if (stagedAction != null) {
        MaterialTheme.colorScheme.primary
    } else if (previewMon != null) {
        MaterialTheme.colorScheme.outlineVariant
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    }

    Card(
        modifier = modifier
            .height(62.dp)
            .clickable(onClick = onClick),
        border = BorderStroke(if (stagedAction != null) 2.dp else 1.dp, borderColor),
        colors = CardDefaults.cardColors(
            containerColor = if (previewMon != null) {
                MaterialTheme.colorScheme.surfaceVariant
            } else {
                MaterialTheme.colorScheme.surface
            }
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .padding(2.dp),
            contentAlignment = Alignment.Center
        ) {
            if (previewMon != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    SaveSpriteThumb(previewMon, spritePackVersion, sizeDp = 36)
                    Text(
                        text = "${if (previewMon.isShiny) "★" else ""}${previewMon.level}",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            } else {
                Text(
                    text = if (stagedAction != null) "↗" else "·",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
            }
        }
    }
}

@Composable
private fun SaveSpriteThumb(
    pokemon: WalkerPokemon,
    spritePackVersion: Int,
    sizeDp: Int
) {
    val context = LocalContext.current
    val bmp = remember(pokemon.speciesId, pokemon.isShiny, spritePackVersion) {
        ParkSpriteRenderer.renderParkSprite(
            context = context,
            pokemon = pokemon,
            animationFrame = 0,
            outputSizePx = 72
        ).asImageBitmap()
    }
    Image(
        bitmap = bmp,
        contentDescription = pokemon.speciesName,
        filterQuality = FilterQuality.None,
        modifier = Modifier.size(sizeDp.dp)
    )
}

private fun findStagedForSlot(
    edits: List<SaveEditAction>,
    boxIndex: Int,
    slotIndex: Int
): SaveEditAction? = edits.lastOrNull { act ->
    when (act) {
        is SaveEditAction.WithdrawToPkWalker -> act.boxIndex == boxIndex && act.slotIndex == slotIndex
        is SaveEditAction.DepositFromPkWalker -> act.boxIndex == boxIndex && act.slotIndex == slotIndex
        is SaveEditAction.SwapWithPkWalker -> act.boxIndex == boxIndex && act.slotIndex == slotIndex
    }
}

private fun effectivePreviewPokemon(slot: SaveSlotEntry, edits: List<SaveEditAction>): WalkerPokemon? {
    return when (val act = findStagedForSlot(edits, slot.boxIndex, slot.slotIndex)) {
        is SaveEditAction.WithdrawToPkWalker -> null
        is SaveEditAction.DepositFromPkWalker -> act.pokemon
        is SaveEditAction.SwapWithPkWalker -> act.incomingPokemon
        null -> slot.pokemon
    }
}

private fun describeSaveAction(action: SaveEditAction): String {
    fun loc(box: Int, slot: Int) = if (box < 0) "Party ${slot + 1}" else "Box ${box + 1} Slot ${slot + 1}"
    return when (action) {
        is SaveEditAction.WithdrawToPkWalker -> "Withdraw ${loc(action.boxIndex, action.slotIndex)} -> PKWalker Box"
        is SaveEditAction.DepositFromPkWalker -> "Deposit ${action.pokemon.nickname} -> ${loc(action.boxIndex, action.slotIndex)}"
        is SaveEditAction.SwapWithPkWalker -> "Swap ${action.incomingPokemon.nickname} <-> ${loc(action.boxIndex, action.slotIndex)}"
    }
}
