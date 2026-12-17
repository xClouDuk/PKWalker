package com.pkwalker.mobile.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pkwalker.mobile.BuildConfig
import com.pkwalker.mobile.data.AppColorSchemeMode
import com.pkwalker.mobile.data.CompanionRepository
import com.pkwalker.mobile.data.CompanionState
import com.pkwalker.mobile.health.HealthConnectAvailability
import com.pkwalker.mobile.transfer.ConsoleConnectionProfile
import com.pkwalker.mobile.transfer.ConsolePreset
import com.pkwalker.mobile.transfer.LoadedLocalSave
import com.pkwalker.mobile.transfer.RemoteEntryInfo
import com.pkwalker.mobile.transfer.SaveBackupRecord
import com.pkwalker.shared.catalog.CourseCatalog
import com.pkwalker.shared.catalog.NationalDexCatalog
import com.pkwalker.shared.engine.PkWalkerEngine
import com.pkwalker.shared.events.EventEngine
import com.pkwalker.shared.events.EventProgressState
import com.pkwalker.shared.model.DisplayTheme
import com.pkwalker.shared.model.StepTrackingSource
import com.pkwalker.shared.model.SyncPerformanceMode
import com.pkwalker.shared.model.TemperatureFormatter
import com.pkwalker.shared.model.TemperatureUnit
import kotlin.math.roundToInt
import com.pkwalker.shared.model.WalkerPokemon
import com.pkwalker.shared.progression.EmblemCatalog
import com.pkwalker.shared.transfer.SaveEditAction

@Composable
fun WalkerDashboardScreen(
    state: CompanionState,
    connectedWatches: List<String>,
    healthConnectAvailability: HealthConnectAvailability,
    hasHealthConnectPermission: Boolean,
    onChangeColorScheme: (AppColorSchemeMode) -> Unit,
    onToggleTheme: (DisplayTheme) -> Unit,
    onTogglePhoneWalkerMode: (Boolean) -> Unit,
    onToggleWatchFaceDailySteps: (Boolean) -> Unit,
    onSelectSyncPerformanceMode: (SyncPerformanceMode) -> Unit,
    onSelectStepTrackingSource: (StepTrackingSource) -> Unit,
    onSelectHealthOrigin: (String?) -> Unit,
    onRequestHealthConnectPermission: () -> Unit,
    onSyncHealthConnectNow: () -> Unit,
    onOpenHandheldWalker: () -> Unit,
    onOpenCourseDrawer: () -> Unit,
    onToggleWeather: (Boolean) -> Unit,
    onSelectTemperatureUnit: (TemperatureUnit) -> Unit,
    onRefreshWeather: () -> Unit,
    onRefreshWatchNodes: () -> Unit,
    onOpenEmblems: () -> Unit = {},
    onOpenPkDex: () -> Unit = {},
    onOpenEvents: () -> Unit = {}
) {
    val activeCourse = remember(state.selectedCourseId) { CourseCatalog.findById(state.selectedCourseId) }
    val lcdMode = state.theme == DisplayTheme.LCD_MONOCHROME
    val maxCap = PkWalkerEngine.maxVisitorsFor(state.watchSession)
    val emblemProgress = remember(state) {
        EmblemCatalog.evaluate(CompanionRepository.buildHubMetrics(state))
    }
    val unlockedEmblemsCount = emblemProgress.count { it.unlocked }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (lcdMode) Color(0xFF9BBC0F) else Color(0xFF1F2A38)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        2.dp,
                        if (lcdMode) Color(0xFF0F380F) else Color(0xFFD32F2F),
                        RoundedCornerShape(16.dp)
                    )
            ) {
                val fg = if (lcdMode) Color(0xFF0F380F) else Color(0xFFF5F7FA)
                val sub = if (lcdMode) Color(0xFF306230) else Color(0xFFB0BEC5)
                val statusHeader = when {
                    state.phoneWalkerModeEnabled && connectedWatches.isNotEmpty() ->
                        "PHONE + WATCH • SYNCED"
                    state.phoneWalkerModeEnabled ->
                        "PHONE WALKER • STANDALONE"
                    connectedWatches.isNotEmpty() ->
                        "${connectedWatches.first().uppercase()} • LIVE PKWALKER"
                    else ->
                        "PKWALKER • COMPANION"
                }
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = statusHeader,
                        color = sub,
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(Modifier.height(6.dp))
                    val partner = state.watchSession.activePokemon
                    Text(
                        text = partner?.let {
                            val shiny = if (it.isShiny) " ★" else ""
                            "${it.nickname}$shiny (Lv.${it.level} • #${it.speciesId})"
                        } ?: "No active companion strolling",
                        color = fg,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Steps: ${state.watchSession.stepsThisStroll}  •  Watts: ${state.watchSession.watts}W  •  +XP: ${state.watchSession.xpEarnedThisStroll}",
                        color = fg,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "Course: ${activeCourse.name} (${activeCourse.regionTag})",
                        color = sub
                    )
                    Text(
                        text = "Visitors: ${state.watchSession.caughtVisitors.size}/$maxCap  •  Items: ${state.watchSession.foundItems.size}/$maxCap",
                        color = sub
                    )
                    val activeIncenseName = if (
                        state.watchSession.activeIncenseSpeciesId != null &&
                        state.watchSession.activeIncenseCourseId == state.watchSession.courseId
                    ) {
                        NationalDexCatalog.lookup(state.watchSession.activeIncenseSpeciesId!!).name
                    } else {
                        null
                    }
                    if (activeIncenseName != null) {
                        Text(
                            text = "Route Incense Active: $activeIncenseName (60%)",
                            color = if (lcdMode) fg else Color(0xFF81C784),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    FilledTonalButton(onClick = onOpenHandheldWalker) {
                        Text("Open Handheld PKWalker")
                    }
                }
            }
        }

        // Quick PKDex + Active Event Pass Strips (compact, discoverable, non-intrusive)
        item {
            val caughtCount = remember(state.discoveredDex) { state.discoveredDex.values.count { it.caught } }
            val seenCount = state.discoveredDex.size
            val eventsList = state.cachedEvents.ifEmpty { EventEngine.bundledManifest().events }
            val activeEv = eventsList.firstOrNull { it.id == state.activeEventId }
            val evProg = activeEv?.let { state.eventProgressById[it.id] ?: EventProgressState(it.id) }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenPkDex)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("PKDex Encyclopedia", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = "$caughtCount Caught • $seenCount Seen / ${NationalDexCatalog.MAX_DEX}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Text(
                            text = "Open PKDex ›",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (activeEv != null && evProg != null) {
                    val maxPts = EventEngine.maxPoints(activeEv).coerceAtLeast(1)
                    val claimReadyCount = EventEngine.unclaimedTiers(activeEv, evProg).size
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenEvents)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${activeEv.title} • Tier ${evProg.claimedTiers.size}/${activeEv.tiers.size}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = if (claimReadyCount > 0) "$claimReadyCount Ready!" else "${evProg.points}/$maxPts EP ›",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (claimReadyCount > 0) Color(0xFF2E7D32) else MaterialTheme.colorScheme.primary
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (evProg.points.toFloat() / maxPts.toFloat()).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenEmblems)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Emblem Case ($unlockedEmblemsCount/8)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Max $maxCap Visitors & Items ›",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        emblemProgress.forEach { ep ->
                            EmblemCrestIcon(
                                definition = ep.definition,
                                unlocked = ep.unlocked,
                                size = 32.dp
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Watch Connection", fontWeight = FontWeight.SemiBold)
                            val connectionText = when {
                                connectedWatches.isNotEmpty() ->
                                    "Wear OS Connected: ${connectedWatches.joinToString()}"
                                state.watchSession.stepTrackingSource == StepTrackingSource.HEALTH_APP &&
                                    state.detectedHealthConnectSources.isNotEmpty() -> {
                                    val activeSourceLabel = state.healthConnectOriginFilter?.let { pkg ->
                                        state.detectedHealthConnectSources[pkg] ?: pkg
                                    } ?: state.detectedHealthConnectSources.values.joinToString()
                                    "Step-Only Watch / Tracker via Health Connect: $activeSourceLabel"
                                }
                                else ->
                                    "No Wear OS watch detected (switch Step Source to Health App for non-Wear watches, or use Phone Walker Mode)"
                            }
                            Text(
                                text = connectionText,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        OutlinedButton(onClick = onRefreshWatchNodes) {
                            Text("Check")
                        }
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Phone Walker Mode (Standalone)", fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "For walking without a smartwatch. Leave OFF while wearing your paired watch so steps aren't counted twice.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(
                            checked = state.phoneWalkerModeEnabled,
                            onCheckedChange = onTogglePhoneWalkerMode
                        )
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Watch Face: Daily Steps", fontWeight = FontWeight.SemiBold)
                            Text(
                                text = if (state.watchSession.showDailyStepsOnWatchFace) {
                                    "ON: watch face shows Today's Daily Steps."
                                } else {
                                    "OFF (default): watch face shows PKWalker Stroll Steps (matches app 1:1)."
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(
                            checked = state.watchSession.showDailyStepsOnWatchFace,
                            onCheckedChange = onToggleWatchFaceDailySteps
                        )
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Full-Color Pixel Theme", fontWeight = FontWeight.SemiBold)
                            Text(
                                if (lcdMode) "Currently Authentic 4-Shade LCD" else "Currently Full-Color Edition",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(
                            checked = !lcdMode,
                            onCheckedChange = { checked ->
                                onToggleTheme(if (checked) DisplayTheme.FULL_COLOR else DisplayTheme.LCD_MONOCHROME)
                            }
                        )
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenCourseDrawer)
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RouteBiomeArt(course = activeCourse, size = 44.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Stroll Route", fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "${activeCourse.name} • ${activeCourse.regionTag}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        FilledTonalButton(onClick = onOpenCourseDrawer) {
                            Text("Browse")
                        }
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Real-World Weather Sync", fontWeight = FontWeight.SemiBold)
                            val unit = state.watchSession.temperatureUnit
                            val formattedTemp = TemperatureFormatter.formatRounded(state.weather.temperatureC, unit)
                                ?: "--${unit.symbol}"
                            Text(
                                if (state.weather.enabled) {
                                    "ON: ${state.weather.condition.label} ($formattedTemp)"
                                } else {
                                    "OFF by default. Uses coarse location + Open-Meteo when enabled."
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(
                            checked = state.weather.enabled,
                            onCheckedChange = onToggleWeather
                        )
                    }

                    if (state.weather.enabled) {
                        OutlinedButton(onClick = onRefreshWeather) {
                            Text("Sync Weather Now")
                        }
                    }

                    HorizontalDivider()

                    SyncModeRow(
                        current = state.watchSession.syncPerformanceMode,
                        onSelect = onSelectSyncPerformanceMode
                    )

                    HorizontalDivider()

                    StepSourceRow(
                        current = state.watchSession.stepTrackingSource,
                        availability = healthConnectAvailability,
                        hasPermission = hasHealthConnectPermission,
                        detectedSources = state.detectedHealthConnectSources,
                        selectedOrigin = state.healthConnectOriginFilter,
                        onSelect = onSelectStepTrackingSource,
                        onSelectOrigin = onSelectHealthOrigin,
                        onRequestPermission = onRequestHealthConnectPermission,
                        onSyncNow = onSyncHealthConnectNow
                    )

                    HorizontalDivider()

                    TemperatureUnitRow(
                        current = state.watchSession.temperatureUnit,
                        manuallySet = state.watchSession.temperatureUnitManuallySet,
                        onSelect = onSelectTemperatureUnit
                    )

                    HorizontalDivider()

                    AppAppearanceRow(
                        current = state.appColorSchemeMode,
                        onSelect = onChangeColorScheme
                    )
                }
            }
        }

        if (state.bagItems.isNotEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Collected Items (${state.bagItems.size})", fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        state.bagItems.forEach { item ->
                            Text("• ${item.name} x${item.quantity} (${item.category})", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PokemonBoxScreen(
    state: CompanionState,
    hasConnectedWatch: Boolean,
    onSendToWatch: (WalkerPokemon) -> Unit,
    onToggleParkResident: (WalkerPokemon) -> Unit,
    onExportPkFile: (WalkerPokemon) -> Unit,
    onCopyShowdown: (WalkerPokemon) -> Unit,
    onDelete: (WalkerPokemon) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = "PKWalker Box (${state.pcBox.size} Companions • Gen 1–9)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        items(state.pcBox, key = { it.id }) { mon ->
            val inPark = mon.id in state.parkResidentIds
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val shiny = if (mon.isShiny) " ★" else ""
                        Text(
                            text = "${mon.nickname}$shiny — #${mon.speciesId} ${mon.speciesName}",
                            fontWeight = FontWeight.Bold
                        )
                        Text("Gen ${mon.generation} • Lv.${mon.level}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        text = "Types: ${mon.types.joinToString("/")} • Friendship: ${mon.friendship} • Origin: ${mon.originSource}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = { onSendToWatch(mon) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    if (hasConnectedWatch) "Send to Watch" else "Start Stroll",
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            FilledTonalButton(
                                onClick = { onToggleParkResident(mon) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    if (inPark) "In PKPark ✓" else "Send to PKPark",
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FilledTonalButton(
                                onClick = { onExportPkFile(mon) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Export .pk*", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = { onCopyShowdown(mon) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Showdown", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = { onDelete(mon) },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Release", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TransfersScreen(
    state: CompanionState,
    remoteFiles: List<RemoteEntryInfo>,
    ftpBusy: Boolean,
    loadedSave: LoadedLocalSave?,
    stagedSaveEdits: List<SaveEditAction>,
    saveBusy: Boolean,
    saveErrorMessage: String?,
    saveBackups: List<SaveBackupRecord>,
    onLinkSaveFile: () -> Unit,
    onSelectLinkedSave: (String) -> Unit,
    onUnlinkSave: (String) -> Unit,
    onReloadActiveSave: () -> Unit,
    onCopySlotToPkWalker: (WalkerPokemon) -> Unit,
    onStageSaveEdit: (SaveEditAction) -> Unit,
    onCancelSlotSaveEdit: (Int, Int) -> Unit,
    onClearStagedSaveEdits: () -> Unit,
    onCommitStagedSaveEdits: () -> Unit,
    onCreateManualSaveBackup: () -> Unit,
    onRefreshSaveBackups: () -> Unit,
    onRestoreSaveBackup: (SaveBackupRecord) -> Unit,
    onImportLocalFile: () -> Unit,
    onExportBoxAsBank: () -> Unit,
    onImportShowdownText: (String) -> Unit,
    onUpdateProfile: (ConsoleConnectionProfile) -> Unit,
    onTestFtp: () -> Unit,
    onPullRemoteFile: (RemoteEntryInfo) -> Unit,
    onPushBoxToConsoleFtp: () -> Unit,
    onPingSwitchSysBotBase: (String) -> Unit,
    onPullSwitchSysBotBase: (String) -> Unit
) {
    var showdownInput by remember { mutableStateOf("") }
    var saveSyncExpanded by remember { mutableStateOf(false) }
    var lastAutoExpandedUri by remember { mutableStateOf(loadedSave?.uriString) }
    LaunchedEffect(loadedSave?.uriString) {
        val currentUri = loadedSave?.uriString
        if (currentUri != null && currentUri != lastAutoExpandedUri) {
            saveSyncExpanded = true
        }
        lastAutoExpandedUri = currentUri
    }
    val profile = state.ftpProfile

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 0. Visual Local Save-Sync Bridge (GB/GBC/GBA/DS/3DS/PKSM)
        item {
            val saveSyncSubtitle = when {
                loadedSave != null ->
                    "${loadedSave.displayName} • Party ${loadedSave.snapshot.partyCount}/6, Boxed ${loadedSave.snapshot.totalStoredCount}"
                state.linkedSaves.isNotEmpty() ->
                    "${state.linkedSaves.size} linked save(s) • Tap to open"
                else ->
                    "GB/GBC, GBA, DS, 3DS & PKSM visual save manager"
            }
            CollapsibleSettingsCard(
                title = "Visual Save-Sync Bridge",
                subtitle = saveSyncSubtitle,
                expanded = saveSyncExpanded,
                onToggle = { saveSyncExpanded = !saveSyncExpanded }
            ) {
                SaveSyncSection(
                    state = state,
                    loadedSave = loadedSave,
                    stagedEdits = stagedSaveEdits,
                    saveBusy = saveBusy,
                    saveErrorMessage = saveErrorMessage,
                    backups = saveBackups,
                    embeddedInCollapsible = true,
                    onLinkSaveFile = onLinkSaveFile,
                    onSelectLinkedSave = onSelectLinkedSave,
                    onUnlinkSave = onUnlinkSave,
                    onReloadActiveSave = onReloadActiveSave,
                    onCopySlotToPkWalker = onCopySlotToPkWalker,
                    onStageEdit = onStageSaveEdit,
                    onCancelSlotEdit = onCancelSlotSaveEdit,
                    onClearStagedEdits = onClearStagedSaveEdits,
                    onCommitStagedEdits = onCommitStagedSaveEdits,
                    onCreateManualBackup = onCreateManualSaveBackup,
                    onRefreshBackups = onRefreshSaveBackups,
                    onRestoreBackup = onRestoreSaveBackup
                )
            }
        }

        // 1. PKForge & Local File Interop
        item {
            CollapsibleSettingsCard(
                title = "PKForge & Local Save Interop",
                subtitle = "Import .pk4–.pk9, PKSM .bnk banks, or Showdown sets",
                initiallyExpanded = false
            ) {
                Text(
                    text = "Works with official PKForge (github.com/sofianeelhor/PKForge). Import .pk4–.pk9, PKSM .bnk banks, or Showdown pastes.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "Legality Reminder: If you swapped a companion's moves in PKWalker, verify its moveset is legal for the target game before transferring back.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.Medium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onImportLocalFile) { Text("Import .pk* / .bnk") }
                    FilledTonalButton(onClick = onExportBoxAsBank) { Text("Export Box (.bnk)") }
                }
                OutlinedTextField(
                    value = showdownInput,
                    onValueChange = { showdownInput = it },
                    label = { Text("Paste PKForge / Showdown Set") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        if (showdownInput.isNotBlank()) {
                            onImportShowdownText(showdownInput)
                            showdownInput = ""
                        }
                    }
                ) { Text("Import Showdown Text") }
            }
        }

        // 2. Modded 3DS / DSi / Switch Wi-Fi FTP Bridge
        item {
            val wifiSubtitle = if (remoteFiles.isNotEmpty()) {
                "${profile.preset.name.removePrefix("NINTENDO_")} • ${remoteFiles.size} remote item(s)"
            } else {
                "${profile.preset.name.removePrefix("NINTENDO_")} • ${profile.host.ifBlank { "Tap to configure" }}"
            }
            CollapsibleSettingsCard(
                title = "Console Wi-Fi Bridge (3DS / DSi / Switch)",
                subtitle = wifiSubtitle,
                initiallyExpanded = false
            ) {
                Text(
                    text = "Before pushing back to 3DS, DSi, or Switch saves, double-check any moves modified in PKWalker for game legality.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.Medium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ConsolePreset.entries.forEach { preset ->
                        val selected = profile.preset == preset
                        if (selected) {
                            Button(onClick = {}) { Text(preset.name.removePrefix("NINTENDO_")) }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    onUpdateProfile(
                                        profile.copy(
                                            preset = preset,
                                            port = preset.defaultPort,
                                            remoteDirectory = preset.defaultRemoteDir
                                        )
                                    )
                                }
                            ) { Text(preset.name.removePrefix("NINTENDO_")) }
                        }
                    }
                }
                Text(profile.preset.helpNotes, style = MaterialTheme.typography.bodySmall)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = profile.host,
                        onValueChange = { onUpdateProfile(profile.copy(host = it)) },
                        label = { Text("Console IP") },
                        modifier = Modifier.weight(2f)
                    )
                    OutlinedTextField(
                        value = profile.port.toString(),
                        onValueChange = {
                            val p = it.toIntOrNull() ?: profile.port
                            onUpdateProfile(profile.copy(port = p))
                        },
                        label = { Text("FTP Port") },
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = profile.remoteDirectory,
                    onValueChange = { onUpdateProfile(profile.copy(remoteDirectory = it)) },
                    label = { Text("Remote Folder") },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !ftpBusy, onClick = onTestFtp) {
                        Text(if (ftpBusy) "Connecting..." else "Connect & List")
                    }
                    FilledTonalButton(enabled = !ftpBusy, onClick = onPushBoxToConsoleFtp) {
                        Text("Push Box .bnk")
                    }
                }

                if (profile.preset == ConsolePreset.NINTENDO_SWITCH) {
                    HorizontalDivider()
                    Text("Optional Live Switch RAM (sys-botbase :6000)", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onPingSwitchSysBotBase(profile.host) }) {
                            Text("Ping :6000")
                        }
                        OutlinedButton(onClick = { onPullSwitchSysBotBase(profile.host) }) {
                            Text("Peek Slot 1")
                        }
                    }
                }

                if (remoteFiles.isNotEmpty()) {
                    HorizontalDivider()
                    Text("Remote Files in ${profile.remoteDirectory}", fontWeight = FontWeight.Bold)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        remoteFiles.forEach { entry ->
                            Surface(
                                tonalElevation = 2.dp,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text((if (entry.isDirectory) "📁 " else "📄 ") + entry.name, fontWeight = FontWeight.Medium)
                                        if (!entry.isDirectory) {
                                            Text("${entry.sizeBytes} bytes", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                    if (entry.isDirectory) {
                                        OutlinedButton(
                                            onClick = {
                                                val nextDir = profile.remoteDirectory.trimEnd('/') + "/" + entry.name
                                                onUpdateProfile(profile.copy(remoteDirectory = nextDir))
                                                onTestFtp()
                                            }
                                        ) { Text("Open") }
                                    } else {
                                        Button(onClick = { onPullRemoteFile(entry) }) { Text("Pull") }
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

@Composable
fun SpritesAndSettingsScreen(
    state: CompanionState,
    spriteBusy: Boolean,
    updateBusy: Boolean,
    updateStatusText: String?,
    healthConnectAvailability: HealthConnectAvailability,
    hasHealthConnectPermission: Boolean,
    hasBundledWatchApks: Boolean,
    onUpdateTrainerOt: (String) -> Unit,
    onChangeColorScheme: (AppColorSchemeMode) -> Unit,
    onChangeUiScalePercent: (Int) -> Unit = {},
    onSelectTemperatureUnit: (TemperatureUnit) -> Unit,
    onSelectSyncPerformanceMode: (SyncPerformanceMode) -> Unit,
    onSelectStepTrackingSource: (StepTrackingSource) -> Unit,
    onSelectHealthOrigin: (String?) -> Unit,
    onRequestHealthConnectPermission: () -> Unit,
    onSyncHealthConnectNow: () -> Unit,
    onToggleUnlockAllCourses: (Boolean) -> Unit,
    onToggleAutoCheckUpdates: (Boolean) -> Unit,
    onToggleOptInAutoUpdate: (Boolean) -> Unit,
    onToggleOptInPushWatchUpdates: (Boolean) -> Unit,
    onToggleSaveSync: (Boolean) -> Unit,
    onLinkSaveFile: () -> Unit,
    onRemoveLinkedSave: (String) -> Unit,
    onOpenWatchUpdateDialog: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onOpenReleasesPage: () -> Unit,
    onImportSpritePack: () -> Unit,
    onClearCustomSprites: () -> Unit,
    onOpenSupportUrl: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            var otDraft by remember(state.trainerOtName) { mutableStateOf(state.trainerOtName) }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Original Trainer (OT)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Current OT: ${state.trainerOtName.ifBlank { "Unset" }} (ID #${state.trainerTid.toString().padStart(5, '0')}). Changing your OT name applies only to newly caught companions.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = otDraft,
                            onValueChange = { if (it.length <= 12) otDraft = it },
                            label = { Text("Trainer OT (max 12 chars)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            enabled = otDraft.trim().isNotEmpty() && otDraft.trim() != state.trainerOtName,
                            onClick = { onUpdateTrainerOt(otDraft) }
                        ) {
                            Text("Save OT")
                        }
                    }
                }
            }
        }
        item {
            CollapsibleSettingsCard(
                title = "App Appearance & Tracking",
                subtitle = "${state.appColorSchemeMode.label} • ${state.uiScalePercent}% Scale • ${state.watchSession.temperatureUnit.symbol} • ${state.watchSession.stepTrackingSource.label}"
            ) {
                Text(
                    text = "Dark mode is enabled by default. Switch to Light or follow your phone's system setting.",
                    style = MaterialTheme.typography.bodySmall
                )
                AppAppearanceRow(
                    current = state.appColorSchemeMode,
                    onSelect = onChangeColorScheme
                )
                HorizontalDivider()
                UiScaleSliderRow(
                    currentPercent = state.uiScalePercent,
                    onChangePercent = onChangeUiScalePercent
                )
                HorizontalDivider()
                TemperatureUnitRow(
                    current = state.watchSession.temperatureUnit,
                    manuallySet = state.watchSession.temperatureUnitManuallySet,
                    onSelect = onSelectTemperatureUnit
                )
                HorizontalDivider()
                SyncModeRow(
                    current = state.watchSession.syncPerformanceMode,
                    onSelect = onSelectSyncPerformanceMode
                )
                HorizontalDivider()
                StepSourceRow(
                    current = state.watchSession.stepTrackingSource,
                    availability = healthConnectAvailability,
                    hasPermission = hasHealthConnectPermission,
                    detectedSources = state.detectedHealthConnectSources,
                    selectedOrigin = state.healthConnectOriginFilter,
                    onSelect = onSelectStepTrackingSource,
                    onSelectOrigin = onSelectHealthOrigin,
                    onRequestPermission = onRequestHealthConnectPermission,
                    onSyncNow = onSyncHealthConnectNow
                )
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Unlock All 32 Routes", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Lets you pick Pre-National, Post-National, Special, and Gen 5–9 courses immediately on your watch.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(
                        checked = state.unlockAllCourses,
                        onCheckedChange = onToggleUnlockAllCourses
                    )
                }
            }
        }
        item {
            CollapsibleSettingsCard(
                title = "Local Save-Sync",
                subtitle = if (state.saveSyncEnabled) {
                    "Auto-read ON • ${state.linkedSaves.size} linked save(s)"
                } else {
                    "Off • ${state.linkedSaves.size} linked save(s)"
                }
            ) {
                Text(
                    text = "When enabled, PKWalker performs a read-only checksum-verified scan of your active linked save whenever you open the app so Transfers is ready right away. Saves are never written until you explicitly commit staged transfers.",
                    style = MaterialTheme.typography.bodySmall
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-Read Save on App Open", fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "Strictly read-only with live file-stability checks.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(
                        checked = state.saveSyncEnabled,
                        onCheckedChange = onToggleSaveSync
                    )
                }
                Button(
                    onClick = onLinkSaveFile,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Link Save (GB/GBC/GBA/DS/3DS/BNK)")
                }
                if (state.linkedSaves.isNotEmpty()) {
                    HorizontalDivider()
                    state.linkedSaves.forEach { prof ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(prof.displayName, fontWeight = FontWeight.SemiBold)
                                Text(prof.formatLabel, style = MaterialTheme.typography.bodySmall)
                            }
                            OutlinedButton(
                                onClick = { onRemoveLinkedSave(prof.uriString) },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                )
                            ) {
                                Text("Unlink")
                            }
                        }
                    }
                }
            }
        }
        item {
            CollapsibleSettingsCard(
                title = "Custom Sprite Packs",
                subtitle = "${state.importedSpriteCount} custom sprite(s) imported"
            ) {
                Text(
                    text = "PKWalker ships with built-in procedural retro pixel sprites so no copyrighted assets are bundled. You can import a PNG or ZIP pack with normal (0025.png) and shiny (0025_shiny.png) sprites and sync them cleanly to your watch.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text("Imported custom sprites: ${state.importedSpriteCount}", fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onImportSpritePack,
                        enabled = !spriteBusy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            if (spriteBusy) "Importing..." else "Import PNG / ZIP Pack",
                            maxLines = 1
                        )
                    }
                    OutlinedButton(
                        onClick = onClearCustomSprites,
                        enabled = !spriteBusy && state.importedSpriteCount > 0,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Remove Custom Sprites", maxLines = 1)
                    }
                }
            }
        }
        item {
            CollapsibleSettingsCard(
                title = "Watch Face & Always-On Display Guide",
                subtitle = "Setup, shell themes & burn-in protection"
            ) {
                Text(
                    text = "1. Long-press your Pixel Watch 3 watch face -> Add -> select PKWalker.\n" +
                        "2. Tap Customize on the watch face to switch between Authentic 4-Shade LCD and Full-Color Edition.\n" +
                        "3. Always-On Display automatically shifts elements slightly each minute for burn-in protection while keeping Time, Steps, Battery %, Watts, Weather, and your Partner Companion crisp.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("About PKWalker & Updates", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    val watchVer = state.watchVersionInfo
                    val watchSummary = when {
                        watchVer != null -> {
                            val wfPart = watchVer.watchFaceVersionName?.let { " • Watch Face v$it" } ?: ""
                            "Phone v${BuildConfig.VERSION_NAME} • Watch App v${watchVer.watchAppVersionName}$wfPart"
                        }
                        state.watchLastContactEpochMs > 0L ->
                            "Phone v${BuildConfig.VERSION_NAME} • Watch v1.3.1 or earlier (update recommended)"
                        else -> "Installed Phone version: v${BuildConfig.VERSION_NAME}"
                    }
                    Text(
                        text = "$watchSummary (free, open-source, and ad-free).",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-check GitHub for Updates", fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "Checks GitHub Releases on launch (max once per 12h).",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(
                            checked = state.autoCheckUpdates,
                            onCheckedChange = onToggleAutoCheckUpdates
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Opt-in Automatic Updating", fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "Automatically downloads new Phone APKs via DownloadManager and prompts Android PackageInstaller when a GitHub update appears.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(
                            checked = state.optInAutoUpdate,
                            onCheckedChange = onToggleOptInAutoUpdate
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Built-In Wireless ADB Watch Updater", fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "Use PKWalker's built-in Wireless ADB installer to push Watch App & Watch Face APKs from your phone over Wi-Fi without needing a PC.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(
                            checked = state.optInPushWatchUpdates,
                            onCheckedChange = onToggleOptInPushWatchUpdates
                        )
                    }
                    state.watchUpdateStatus?.let { wStatus ->
                        Text(
                            text = "Watch Update (${wStatus.target}): ${wStatus.message}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (!updateStatusText.isNullOrBlank()) {
                        Text(
                            text = updateStatusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Button(
                        onClick = onCheckForUpdates,
                        enabled = !updateBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (updateBusy) "Checking..." else "Check for Updates", maxLines = 1)
                    }
                    if (hasBundledWatchApks || state.optInPushWatchUpdates) {
                        FilledTonalButton(
                            onClick = onOpenWatchUpdateDialog,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Update Watch via Wireless ADB (v${BuildConfig.VERSION_NAME})", maxLines = 1)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenReleasesPage,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("GitHub Releases", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onOpenSupportUrl,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Support on Ko-fi", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CollapsibleSettingsCard(
    title: String,
    subtitle: String,
    initiallyExpanded: Boolean = false,
    expanded: Boolean? = null,
    onToggle: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    var internalExpanded by remember { mutableStateOf(initiallyExpanded) }
    val isExpanded = expanded ?: internalExpanded
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (onToggle != null) {
                            onToggle()
                        } else {
                            internalExpanded = !internalExpanded
                        }
                    }
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (isExpanded) "Collapse" else "Expand"
                )
            }
            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider()
                    content()
                }
            }
        }
    }
}

@Composable
private fun SyncModeRow(
    current: SyncPerformanceMode,
    onSelect: (SyncPerformanceMode) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Sync Mode (Performance vs Battery)", fontWeight = FontWeight.SemiBold)
        Text(
            text = if (current == SyncPerformanceMode.BATTERY_SAVER) {
                "Battery Saver: 60s batch interval, non-urgent background sync, longer battery life."
            } else {
                "Responsive Sync: 5s sync + 3s trailing flush + urgent watch-phone step updates."
            },
            style = MaterialTheme.typography.bodySmall
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SyncPerformanceMode.entries.forEach { mode ->
                val selected = current == mode
                if (selected) {
                    Button(onClick = {}, modifier = Modifier.weight(1f)) {
                        Text(mode.label, maxLines = 1)
                    }
                } else {
                    OutlinedButton(
                        onClick = { onSelect(mode) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(mode.label, maxLines = 1)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepSourceRow(
    current: StepTrackingSource,
    availability: HealthConnectAvailability,
    hasPermission: Boolean,
    detectedSources: Map<String, String>,
    selectedOrigin: String?,
    onSelect: (StepTrackingSource) -> Unit,
    onSelectOrigin: (String?) -> Unit,
    onRequestPermission: () -> Unit,
    onSyncNow: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Step Tracking Source", fontWeight = FontWeight.SemiBold)
        val subtitle = when (current) {
            StepTrackingSource.BUILT_IN_SENSOR ->
                "Built-in Sensor: counts raw device hardware steps (works offline on every phone/watch)."
            StepTrackingSource.HEALTH_APP -> when {
                availability == HealthConnectAvailability.UNAVAILABLE ->
                    "Health App: Watch uses Health Services; Health Connect is unavailable on this phone."
                availability == HealthConnectAvailability.UPDATE_REQUIRED ->
                    "Health App: Health Connect update required on phone to sync filtered Health steps."
                !hasPermission ->
                    "Health App: grant Health Connect access to pull steps from Samsung Health, Fitbit, Zepp/Amazfit, Mi Fitness, or Health Sync (Garmin/Huawei)."
                else ->
                    "Health App: pulls steps from Health Connect & Watch Health Services (supports step-only watches via companion apps without needing a watch APK)."
            }
        }
        Text(text = subtitle, style = MaterialTheme.typography.bodySmall)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StepTrackingSource.entries.forEach { source ->
                val selected = current == source
                if (selected) {
                    Button(onClick = {}, modifier = Modifier.weight(1f)) {
                        Text(source.label, maxLines = 1)
                    }
                } else {
                    OutlinedButton(
                        onClick = { onSelect(source) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(source.label, maxLines = 1)
                    }
                }
            }
        }
        if (current == StepTrackingSource.HEALTH_APP && availability == HealthConnectAvailability.AVAILABLE) {
            if (!hasPermission) {
                Button(onClick = onRequestPermission) {
                    Text("Grant Health Connect Steps Access")
                }
            } else {
                Text(
                    text = "Health Connect Source Filter",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (detectedSources.isEmpty()) {
                    Text(
                        text = "No Health Connect step contributors detected in the last 7 days yet — tap Sync below after walking with your watch or fitness app.",
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = selectedOrigin == null,
                            onClick = { onSelectOrigin(null) },
                            label = { Text("All Sources (Merged)") }
                        )
                        detectedSources.forEach { (pkg, label) ->
                            FilterChip(
                                selected = selectedOrigin == pkg,
                                onClick = { onSelectOrigin(pkg) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
                OutlinedButton(onClick = onSyncNow) {
                    Text("Sync Health Steps Now")
                }
            }
        }
    }
}

@Composable
private fun TemperatureUnitRow(
    current: TemperatureUnit,
    manuallySet: Boolean,
    onSelect: (TemperatureUnit) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Temperature Unit", fontWeight = FontWeight.SemiBold)
        Text(
            text = if (manuallySet) {
                "Synced between Watch & Phone"
            } else {
                "Synced between Watch & Phone • Auto-detected from region"
            },
            style = MaterialTheme.typography.bodySmall
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TemperatureUnit.entries.forEach { unit ->
                val selected = current == unit
                if (selected) {
                    Button(onClick = {}, modifier = Modifier.weight(1f)) {
                        Text(unit.label, maxLines = 1)
                    }
                } else {
                    OutlinedButton(
                        onClick = { onSelect(unit) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(unit.label, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppAppearanceRow(
    current: AppColorSchemeMode,
    onSelect: (AppColorSchemeMode) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Phone App Theme", fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppColorSchemeMode.entries.forEach { mode ->
                val selected = current == mode
                if (selected) {
                    Button(onClick = {}, modifier = Modifier.weight(1f)) {
                        Text(mode.label, maxLines = 1)
                    }
                } else {
                    OutlinedButton(
                        onClick = { onSelect(mode) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(mode.label, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun UiScaleSliderRow(
    currentPercent: Int,
    onChangePercent: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Display & UI Scale", fontWeight = FontWeight.SemiBold)
            Text(
                text = "${currentPercent}%",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Text(
            text = "Adjust overall text and layout zoom if screens look too large or cramped on your phone.",
            style = MaterialTheme.typography.bodySmall
        )
        Slider(
            value = currentPercent.toFloat(),
            onValueChange = { raw ->
                val snapped = ((raw / 5f).roundToInt() * 5).coerceIn(75, 120)
                if (snapped != currentPercent) onChangePercent(snapped)
            },
            valueRange = 75f..120f,
            steps = 8
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(85 to "Compact", 100 to "Default", 115 to "Large").forEach { (pct, label) ->
                FilterChip(
                    selected = currentPercent == pct,
                    onClick = { onChangePercent(pct) },
                    label = { Text("$label ($pct%)", maxLines = 1) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
