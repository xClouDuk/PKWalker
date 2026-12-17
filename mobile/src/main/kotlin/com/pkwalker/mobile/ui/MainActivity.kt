package com.pkwalker.mobile.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.lifecycleScope
import com.pkwalker.mobile.BuildConfig
import com.pkwalker.mobile.data.AppColorSchemeMode
import com.pkwalker.mobile.data.CompanionRepository
import com.pkwalker.mobile.data.CompanionState
import com.pkwalker.mobile.events.GitHubEventClient
import com.pkwalker.mobile.health.HealthConnectAvailability
import com.pkwalker.mobile.health.HealthConnectStepClient
import com.pkwalker.mobile.sensors.PhoneStepTracker
import com.pkwalker.mobile.sync.MobileWearSyncClient
import com.pkwalker.mobile.transfer.ConsoleFtpTransferBackend
import com.pkwalker.mobile.transfer.LinkedSaveProfile
import com.pkwalker.mobile.transfer.LoadedLocalSave
import com.pkwalker.mobile.transfer.PkForgeInteropManager
import com.pkwalker.mobile.transfer.RemoteEntryInfo
import com.pkwalker.mobile.transfer.SafeLocalSaveManager
import com.pkwalker.mobile.transfer.SaveBackupRecord
import com.pkwalker.mobile.transfer.SysBotBaseClient
import com.pkwalker.shared.transfer.SaveEditAction
import java.util.UUID
import com.pkwalker.mobile.update.BundledWatchApkHelper
import com.pkwalker.mobile.update.GitHubUpdateChecker
import com.pkwalker.mobile.update.ReleaseInfo
import com.pkwalker.mobile.update.UpdateCheckResult
import com.pkwalker.mobile.weather.OpenMeteoWeatherService
import com.pkwalker.shared.catalog.CourseCatalog
import com.pkwalker.shared.catalog.NationalDexCatalog
import com.pkwalker.shared.engine.DowsingStartResult
import com.pkwalker.shared.engine.DowsingState
import com.pkwalker.shared.engine.PkWalkerEngine
import com.pkwalker.shared.engine.PokeRadarBattleState
import com.pkwalker.shared.engine.RadarStartResult
import com.pkwalker.shared.engine.RouteBattleEngine
import com.pkwalker.shared.engine.RouteBattleMode
import com.pkwalker.shared.engine.RouteBattleState
import com.pkwalker.shared.engine.WakeGiftResult
import com.pkwalker.shared.model.StepTrackingSource
import com.pkwalker.shared.model.SyncPerformanceMode
import com.pkwalker.shared.model.TemperatureFormatter
import com.pkwalker.shared.model.TemperatureUnit
import com.pkwalker.shared.model.WalkerPokemon
import com.pkwalker.shared.model.WeatherState
import com.pkwalker.shared.sync.SendPokemonCommand
import com.pkwalker.shared.sync.WearSyncContract
import com.pkwalker.shared.transfer.ShowdownCodec
import com.pkwalker.shared.update.AppVersionComparator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private enum class MobileTab(val label: String, val icon: ImageVector, val showInBottomBar: Boolean = true) {
    WALKER("Walker", Icons.AutoMirrored.Filled.DirectionsWalk),
    BOX("Box", Icons.Filled.Inventory2),
    PLAY("Play", Icons.Filled.SportsEsports),
    PLAZA("Plaza", Icons.Filled.Storefront),
    TRANSFERS("Transfers", Icons.Filled.SwapHoriz),
    PKDEX("PKDex", Icons.Filled.MenuBook, showInBottomBar = false),
    AWARDS("Awards", Icons.Filled.EmojiEvents, showInBottomBar = false),
    SETTINGS("Settings", Icons.Filled.Settings, showInBottomBar = false)
}

private enum class WalkerSubMode(val label: String) {
    OVERVIEW("Overview"),
    HANDHELD("Handheld Walker")
}

private enum class PlaySubMode(val label: String) {
    BATTLES("Route Battles"),
    GAME_CORNER("PKGameCorner")
}

private enum class PlazaSubMode(val label: String) {
    SHOP("PKShop"),
    EVENTS("Events"),
    PARK("PKPark")
}

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_WIDGET_ACTION = "pkwalker_widget_action"
        const val WIDGET_ACTION_HANDHELD = "HANDHELD"
        const val WIDGET_ACTION_RADAR = "RADAR"
        const val WIDGET_ACTION_DOWSING = "DOWSING"
    }

    private lateinit var repository: CompanionRepository
    private lateinit var syncClient: MobileWearSyncClient
    private lateinit var pkForgeInterop: PkForgeInteropManager
    private lateinit var weatherService: OpenMeteoWeatherService
    private lateinit var phoneStepTracker: PhoneStepTracker
    private lateinit var updateChecker: GitHubUpdateChecker
    private lateinit var safeSaveManager: SafeLocalSaveManager

    private var pendingExportPokemon: WalkerPokemon? = null
    private var pendingExportBox: List<WalkerPokemon> = emptyList()
    private val resumeTick = mutableIntStateOf(0)
    private val spriteSyncBusy = mutableStateOf(false)
    private val widgetActionChannel = Channel<String>(Channel.BUFFERED)
    private val linkedSaveChannel = Channel<String>(Channel.BUFFERED)

    private val activityRecognitionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            phoneStepTracker.start()
        } else {
            lifecycleScope.launch {
                repository.update {
                    it.copy(lastStatusBanner = "Physical activity permission denied — minigames still work without auto step counting.")
                }
            }
        }
    }

    private val importFileLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) handleImportedUri(uri)
    }

    private val linkSaveLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            linkedSaveChannel.trySend(uri.toString())
        }
    }

    private val exportPkLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val mon = pendingExportPokemon
        if (uri != null && mon != null) {
            kotlinx.coroutines.MainScope().launch {
                val res = pkForgeInterop.exportPokemonToUri(uri, mon)
                if (res.isSuccess) {
                    repository.recordTransferEvent(listOf(mon), res.getOrNull())
                } else {
                    repository.update {
                        it.copy(lastStatusBanner = "Export failed: ${res.exceptionOrNull()?.message}")
                    }
                }
            }
        }
    }

    private val exportBankLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null && pendingExportBox.isNotEmpty()) {
            kotlinx.coroutines.MainScope().launch {
                val res = pkForgeInterop.exportBankToUri(uri, pendingExportBox)
                if (res.isSuccess) {
                    repository.recordTransferEvent(pendingExportBox, res.getOrNull())
                } else {
                    repository.update {
                        it.copy(lastStatusBanner = "Bank export failed: ${res.exceptionOrNull()?.message}")
                    }
                }
            }
        }
    }

    private val importSpriteLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            lifecycleScope.launch {
                spriteSyncBusy.value = true
                try {
                    val parsed = withContext(Dispatchers.IO) {
                        pkForgeInterop.importSpritePackFromUri(uri)
                    }
                    parsed.onSuccess { map ->
                        val normalCount = map.keys.count { !it.isShiny }
                        val shinyCount = map.keys.count { it.isShiny }
                        repository.update {
                            it.copy(lastStatusBanner = "Saving ${map.size} sprites ($normalCount normal, $shinyCount shiny)...")
                        }
                        val totalOnDisk = withContext(Dispatchers.IO) {
                            map.forEach { (key, pngBytes) ->
                                ParkSpriteRenderer.saveCustomSpritePng(
                                    applicationContext,
                                    key.dexId,
                                    pngBytes,
                                    key.isShiny
                                )
                            }
                            ParkSpriteRenderer.countCustomSprites(applicationContext)
                        }
                        val chunkRes = withContext(Dispatchers.IO) {
                            syncClient.pushSpritePackChunksToWatch(map) { done, total ->
                                repository.update {
                                    it.copy(lastStatusBanner = "Syncing sprite pack to watch ($done/$total batches)...")
                                }
                            }
                        }
                        val batchCount = chunkRes.getOrDefault(0)
                        repository.update {
                            it.copy(
                                importedSpriteCount = totalOnDisk,
                                spritePackVersion = it.spritePackVersion + 1,
                                lastStatusBanner = if (batchCount > 0) {
                                    "Imported $normalCount normal + $shinyCount shiny sprites ($batchCount batch(es) synced to watch)."
                                } else {
                                    "Imported $normalCount normal + $shinyCount shiny sprites on phone (watch sync skipped/failed)."
                                }
                            )
                        }
                    }.onFailure { err ->
                        repository.update { it.copy(lastStatusBanner = "Sprite import failed: ${err.message}") }
                    }
                } finally {
                    spriteSyncBusy.value = false
                }
            }
        }
    }

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            kotlinx.coroutines.MainScope().launch { refreshWeatherAndSync() }
        }
    }

    private val healthConnectPermissionLauncher = registerForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        lifecycleScope.launch {
            val allGranted = granted.containsAll(HealthConnectStepClient.REQUIRED_PERMISSIONS)
            resumeTick.intValue++
            if (allGranted) {
                syncHealthConnectStepsAndPush(forceBanner = true)
            } else {
                repository.update {
                    it.copy(lastStatusBanner = "Health Connect steps permission denied — switch back to Built-in Sensor or grant access.")
                }
            }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        repository = CompanionRepository(applicationContext)
        syncClient = MobileWearSyncClient(applicationContext)
        pkForgeInterop = PkForgeInteropManager(applicationContext)
        weatherService = OpenMeteoWeatherService(applicationContext)
        phoneStepTracker = PhoneStepTracker(applicationContext, repository, syncClient)
        updateChecker = GitHubUpdateChecker()
        safeSaveManager = SafeLocalSaveManager(applicationContext)

        handleIncomingIntent(intent)

        setContent {
            val state by repository.stateFlow.collectAsState(initial = CompanionState())
            val scope = rememberCoroutineScope()
            var activeTab by remember { mutableStateOf(MobileTab.WALKER) }
            var walkerSubMode by remember { mutableStateOf(WalkerSubMode.OVERVIEW) }
            var playSubMode by remember { mutableStateOf(PlaySubMode.BATTLES) }
            var plazaSubMode by remember { mutableStateOf(PlazaSubMode.SHOP) }
            var awardsInitialTab by remember { mutableStateOf(AwardsSubTab.EMBLEMS) }
            var returnToHandheldAfterBoxSend by remember { mutableStateOf(false) }
            var radarBattle by remember { mutableStateOf<PokeRadarBattleState?>(null) }
            var dowsingState by remember { mutableStateOf<DowsingState?>(null) }
            var latestGiftReveal by remember { mutableStateOf<WakeGiftResult?>(null) }
            var retroactiveGrantDialog by remember { mutableStateOf<Triple<Int, Int, Boolean>?>(null) }
            var connectedWatches by remember { mutableStateOf<List<String>>(emptyList()) }
            var remoteEntries by remember { mutableStateOf<List<RemoteEntryInfo>>(emptyList()) }
            var ftpBusy by remember { mutableStateOf(false) }
            var courseDrawerOpen by remember { mutableStateOf(false) }
            var pendingCourseSwitchWithIncense by remember { mutableStateOf<String?>(null) }
            var eventsBusy by remember { mutableStateOf(false) }
            var updateBusy by remember { mutableStateOf(false) }
            var updateDownloadBusy by remember { mutableStateOf(false) }
            var updateStatusText by remember { mutableStateOf<String?>(null) }
            var availableUpdate by remember { mutableStateOf<ReleaseInfo?>(null) }
            var showUpdateDialog by remember { mutableStateOf(false) }
            var showWatchUpdateDialog by remember { mutableStateOf(false) }
            val hasBundledWatchApks = remember { BundledWatchApkHelper.hasBundledWatchApks(applicationContext) }
            var dismissedMismatchWarning by remember { mutableStateOf(false) }
            var healthConnectAvailability by remember {
                mutableStateOf(HealthConnectStepClient.getAvailability(applicationContext))
            }
            var hasHealthConnectPermission by remember { mutableStateOf(false) }
            var loadedSave by remember { mutableStateOf<LoadedLocalSave?>(null) }
            var stagedSaveEdits by remember { mutableStateOf<List<SaveEditAction>>(emptyList()) }
            var saveBusy by remember { mutableStateOf(false) }
            var saveErrorMessage by remember { mutableStateOf<String?>(null) }
            var saveBackups by remember { mutableStateOf<List<SaveBackupRecord>>(emptyList()) }
            val currentResumeTick by resumeTick
            val isSpriteBusy by spriteSyncBusy
            var lastAutoLoadedUri by remember { mutableStateOf<String?>(null) }
            var lastAutoLoadedTick by remember { mutableIntStateOf(-1) }

            val handleUnlinkSave: (String) -> Unit = { uriStr ->
                scope.launch {
                    val profileName = state.linkedSaves.firstOrNull { it.uriString == uriStr }?.displayName ?: "save file"
                    repository.removeLinkedSave(uriStr)
                    runCatching {
                        contentResolver.releasePersistableUriPermission(
                            Uri.parse(uriStr),
                            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        )
                    }
                    if (loadedSave?.uriString == uriStr) {
                        loadedSave = null
                        stagedSaveEdits = emptyList()
                        saveErrorMessage = null
                        lastAutoLoadedUri = null
                    }
                    repository.update {
                        it.copy(lastStatusBanner = "Unlinked $profileName (original save file and backups untouched).")
                    }
                }
            }

            suspend fun loadSaveFromUri(uriStr: String, makeActive: Boolean, showBanner: Boolean) {
                saveBusy = true
                saveErrorMessage = null
                try {
                    val uri = Uri.parse(uriStr)
                    safeSaveManager.readStableSave(uri)
                        .onSuccess { loaded ->
                            val switchedOrDiskChanged = loadedSave?.uriString != loaded.uriString ||
                                loadedSave?.snapshot?.sha256 != loaded.snapshot.sha256
                            loadedSave = loaded
                            lastAutoLoadedUri = uriStr
                            lastAutoLoadedTick = currentResumeTick
                            if (switchedOrDiskChanged) {
                                stagedSaveEdits = emptyList()
                            }
                            repository.addOrUpdateLinkedSave(
                                LinkedSaveProfile(
                                    uriString = uriStr,
                                    displayName = loaded.displayName,
                                    formatLabel = loaded.snapshot.format.displayName,
                                    lastReadEpochMs = System.currentTimeMillis(),
                                    lastSha256 = loaded.snapshot.sha256
                                ),
                                makeActive = makeActive
                            )
                            saveBackups = safeSaveManager.listBackups(loaded.displayName)
                            if (showBanner) {
                                repository.update {
                                    it.copy(
                                        lastStatusBanner = "Linked ${loaded.displayName} (${loaded.snapshot.format.displayName})."
                                    )
                                }
                            }
                        }
                        .onFailure { err ->
                            if (err is CancellationException) throw err
                            saveErrorMessage = err.message ?: "Could not read save file."
                            if (showBanner) {
                                repository.update {
                                    it.copy(lastStatusBanner = "Save-Sync read error: ${err.message}")
                                }
                            }
                        }
                } finally {
                    saveBusy = false
                }
            }

            LaunchedEffect(Unit) {
                for (uriStr in linkedSaveChannel) {
                    activeTab = MobileTab.TRANSFERS
                    loadSaveFromUri(uriStr, makeActive = true, showBanner = true)
                }
            }

            LaunchedEffect(currentResumeTick, state.saveSyncEnabled, state.activeLinkedSaveUri) {
                val activeUri = state.activeLinkedSaveUri
                if (state.saveSyncEnabled &&
                    !activeUri.isNullOrBlank() &&
                    (lastAutoLoadedUri != activeUri || lastAutoLoadedTick != currentResumeTick)
                ) {
                    loadSaveFromUri(activeUri, makeActive = true, showBanner = false)
                }
            }

            LaunchedEffect(Unit) {
                for (widgetAction in widgetActionChannel) {
                    activeTab = MobileTab.WALKER
                    walkerSubMode = WalkerSubMode.HANDHELD
                    when (widgetAction) {
                        WIDGET_ACTION_RADAR -> {
                            when (val res = repository.startPhoneRadar()) {
                                is RadarStartResult.Ready -> {
                                    radarBattle = res.battle
                                    syncClient.pushPhoneSessionToWatch(res.updatedSession)
                                }
                                is RadarStartResult.Unavailable -> {
                                    repository.update { it.copy(lastStatusBanner = res.reason) }
                                }
                            }
                        }
                        WIDGET_ACTION_DOWSING -> {
                            when (val res = repository.startPhoneDowsing()) {
                                is DowsingStartResult.Ready -> {
                                    dowsingState = res.state
                                    syncClient.pushPhoneSessionToWatch(res.updatedSession)
                                }
                                is DowsingStartResult.Unavailable -> {
                                    repository.update { it.copy(lastStatusBanner = res.reason) }
                                }
                            }
                        }
                    }
                }
            }

            LaunchedEffect(Unit) {
                val (retroWatts, retroCount, wasRecovery) = repository.runStartupAchievementMigration()
                if (retroWatts > 0) {
                    retroactiveGrantDialog = Triple(retroWatts, retroCount, wasRecovery)
                    syncClient.pushPhoneSessionToWatch(repository.current().watchSession, urgent = true)
                }
                val diskCount = withContext(Dispatchers.IO) {
                    ParkSpriteRenderer.countCustomSprites(applicationContext)
                }
                repository.update {
                    if (it.importedSpriteCount != diskCount) it.copy(importedSpriteCount = diskCount) else it
                }
                val localeSyncedSession = repository.applyLocaleDefaultTemperatureUnitIfUnset(Locale.getDefault().country)
                if (localeSyncedSession != null) {
                    syncClient.pushPhoneSessionToWatch(localeSyncedSession)
                }
                val snapshot = repository.current()
                val elapsed = System.currentTimeMillis() - snapshot.lastUpdateCheckEpochMs
                if (snapshot.autoCheckUpdates && (elapsed >= 12L * 3600_000L || snapshot.optInAutoUpdate)) {
                    when (val res = updateChecker.checkLatestRelease(BuildConfig.VERSION_NAME)) {
                        is UpdateCheckResult.UpdateAvailable -> {
                            availableUpdate = res.release
                            val displayTag = AppVersionComparator.normalizeDisplayVersion(res.release.tagName)
                            updateStatusText = "Update available: $displayTag"
                            repository.recordUpdateCheck(res.release.tagName)
                            if (snapshot.optInAutoUpdate && res.release.phoneApkUrl != null &&
                                (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || packageManager.canRequestPackageInstalls())
                            ) {
                                repository.update {
                                    it.copy(lastStatusBanner = "Auto-updating PKWalker to $displayTag via DownloadManager...")
                                }
                                updateDownloadBusy = true
                                updateChecker.downloadPhoneApk(applicationContext, res.release.phoneApkUrl, res.release.tagName)
                                    .onSuccess { file ->
                                        updateChecker.installApkWithPackageInstaller(applicationContext, file)
                                            .onFailure {
                                                startActivity(updateChecker.createInstallIntent(applicationContext, file))
                                            }
                                    }
                                    .onFailure { showUpdateDialog = true }
                                if (snapshot.optInPushWatchUpdates && connectedWatches.isNotEmpty()) {
                                    showWatchUpdateDialog = true
                                }
                                updateDownloadBusy = false
                            }
                        }
                        is UpdateCheckResult.UpToDate -> {
                            updateStatusText = "Up to date (v${BuildConfig.VERSION_NAME})"
                            repository.recordUpdateCheck(res.latestTag)
                        }
                        is UpdateCheckResult.Error -> Unit
                    }
                }
            }

            LaunchedEffect(
                state.phoneWalkerModeEnabled,
                state.watchSession.stepTrackingSource,
                currentResumeTick
            ) {
                if (state.phoneWalkerModeEnabled &&
                    state.watchSession.stepTrackingSource == StepTrackingSource.BUILT_IN_SENSOR &&
                    phoneStepTracker.hasActivityPermission()
                ) {
                    phoneStepTracker.start()
                } else {
                    phoneStepTracker.stop()
                }
            }

            LaunchedEffect(currentResumeTick, state.watchSession.stepTrackingSource) {
                healthConnectAvailability = HealthConnectStepClient.getAvailability(applicationContext)
                hasHealthConnectPermission = if (healthConnectAvailability == HealthConnectAvailability.AVAILABLE) {
                    HealthConnectStepClient.hasStepsPermission(applicationContext)
                } else {
                    false
                }
                if (state.watchSession.stepTrackingSource == StepTrackingSource.HEALTH_APP && hasHealthConnectPermission) {
                    syncHealthConnectStepsAndPush(forceBanner = false)
                }
            }

            LaunchedEffect(
                state.watchSession.stepTrackingSource,
                state.watchSession.syncPerformanceMode,
                hasHealthConnectPermission
            ) {
                if (state.watchSession.stepTrackingSource != StepTrackingSource.HEALTH_APP || !hasHealthConnectPermission) {
                    return@LaunchedEffect
                }
                val intervalMs = if (state.watchSession.syncPerformanceMode == SyncPerformanceMode.BATTERY_SAVER) {
                    120_000L
                } else {
                    30_000L
                }
                while (true) {
                    delay(intervalMs)
                    syncHealthConnectStepsAndPush(forceBanner = false)
                }
            }

            // Automatically detect paired/connected Wear OS watches on startup and resume
            LaunchedEffect(currentResumeTick) {
                val names = syncClient.getConnectedWatchNames()
                connectedWatches = names
                if (names.isNotEmpty()) {
                    syncClient.requestWatchVersionInfo()
                    if (state.watchSession.syncPerformanceMode == SyncPerformanceMode.BALANCED_RESPONSIVE) {
                        syncClient.requestWatchSync()
                    }
                    repository.update {
                        if (it.lastStatusBanner == "Checking watch connection..." || it.lastStatusBanner.startsWith("No watch")) {
                            it.copy(lastStatusBanner = "Connected to ${names.joinToString()}.")
                        } else {
                            it
                        }
                    }
                } else {
                    repository.update {
                        if (it.lastStatusBanner == "Checking watch connection...") {
                            it.copy(lastStatusBanner = "Standalone Phone Mode ready (no watch connected).")
                        } else {
                            it
                        }
                    }
                }
            }

            val togglePhoneWalkerMode: (Boolean) -> Unit = { enabled ->
                scope.launch {
                    repository.setPhoneWalkerMode(enabled)
                    val usesSensor = repository.current().watchSession.stepTrackingSource == StepTrackingSource.BUILT_IN_SENSOR
                    if (enabled && usesSensor) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !phoneStepTracker.hasActivityPermission()) {
                            activityRecognitionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                        } else {
                            phoneStepTracker.start()
                        }
                    } else {
                        phoneStepTracker.stop()
                    }
                }
            }

            val handleSelectTemperatureUnit: (TemperatureUnit) -> Unit = { unit ->
                scope.launch {
                    val updated = repository.setTemperatureUnit(unit)
                    syncClient.pushPhoneSessionToWatch(updated)
                }
            }

            val handleSelectSyncMode: (SyncPerformanceMode) -> Unit = { mode ->
                scope.launch {
                    val updated = repository.setSyncPerformanceMode(mode)
                    syncClient.pushPhoneSessionToWatch(updated, urgent = true)
                }
            }

            val handleSelectStepSource: (StepTrackingSource) -> Unit = { source ->
                scope.launch {
                    val updated = repository.setStepTrackingSource(source)
                    syncClient.pushPhoneSessionToWatch(updated, urgent = true)
                    if (source == StepTrackingSource.HEALTH_APP &&
                        healthConnectAvailability == HealthConnectAvailability.AVAILABLE
                    ) {
                        val grantedNow = HealthConnectStepClient.hasStepsPermission(applicationContext)
                        hasHealthConnectPermission = grantedNow
                        if (grantedNow) {
                            syncHealthConnectStepsAndPush(forceBanner = true)
                        } else {
                            healthConnectPermissionLauncher.launch(HealthConnectStepClient.REQUIRED_PERMISSIONS)
                        }
                    }
                }
            }

            val handleRequestHealthConnectPermission: () -> Unit = {
                if (healthConnectAvailability == HealthConnectAvailability.AVAILABLE) {
                    healthConnectPermissionLauncher.launch(HealthConnectStepClient.REQUIRED_PERMISSIONS)
                }
            }

            val handleSyncHealthConnectNow: () -> Unit = {
                scope.launch { syncHealthConnectStepsAndPush(forceBanner = true) }
            }

            val handleSelectHealthOrigin: (String?) -> Unit = { packageName ->
                scope.launch {
                    repository.setHealthConnectOriginFilter(packageName)
                    syncHealthConnectStepsAndPush(forceBanner = true)
                }
            }

            val runManualUpdateCheck: () -> Unit = {
                scope.launch {
                    updateBusy = true
                    updateStatusText = "Checking GitHub Releases..."
                    when (val res = updateChecker.checkLatestRelease(BuildConfig.VERSION_NAME)) {
                        is UpdateCheckResult.UpdateAvailable -> {
                            availableUpdate = res.release
                            showUpdateDialog = true
                            val tag = AppVersionComparator.normalizeDisplayVersion(res.release.tagName)
                            updateStatusText = "Update available: $tag"
                            repository.recordUpdateCheck(res.release.tagName)
                            repository.update { it.copy(lastStatusBanner = "PKWalker $tag is available on GitHub!") }
                        }
                        is UpdateCheckResult.UpToDate -> {
                            updateStatusText = "Up to date (v${BuildConfig.VERSION_NAME})"
                            repository.recordUpdateCheck(res.latestTag)
                            repository.update { it.copy(lastStatusBanner = "PKWalker v${BuildConfig.VERSION_NAME} is up to date.") }
                        }
                        is UpdateCheckResult.Error -> {
                            updateStatusText = res.message
                            repository.update { it.copy(lastStatusBanner = res.message) }
                        }
                    }
                    updateBusy = false
                }
            }

            val openReleasesBrowser: (String) -> Unit = { url ->
                runCatching {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            }

            val downloadAndInstallPhoneUpdate: (ReleaseInfo) -> Unit = { release ->
                val apkUrl = release.phoneApkUrl
                if (apkUrl.isNullOrBlank()) {
                    openReleasesBrowser(release.htmlUrl)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !packageManager.canRequestPackageInstalls()) {
                    scope.launch {
                        repository.update {
                            it.copy(lastStatusBanner = "Allow 'Install unknown apps' for PKWalker, then tap Install again.")
                        }
                    }
                    runCatching {
                        startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:$packageName")
                            )
                        )
                    }
                } else {
                    scope.launch {
                        updateDownloadBusy = true
                        repository.update {
                            it.copy(lastStatusBanner = "Downloading ${AppVersionComparator.normalizeDisplayVersion(release.tagName)} phone APK via DownloadManager...")
                        }
                        updateChecker.downloadPhoneApk(applicationContext, apkUrl, release.tagName)
                            .onSuccess { file ->
                                showUpdateDialog = false
                                repository.update {
                                    it.copy(lastStatusBanner = "Launching PackageInstaller for ${file.name}...")
                                }
                                updateChecker.installApkWithPackageInstaller(applicationContext, file)
                                    .onFailure {
                                        startActivity(updateChecker.createInstallIntent(applicationContext, file))
                                    }
                            }
                            .onFailure { err ->
                                repository.update {
                                    it.copy(lastStatusBanner = "APK download failed: ${err.message}")
                                }
                            }
                        updateDownloadBusy = false
                    }
                }
            }

            LaunchedEffect(Unit) {
                if (state.cachedEvents.isEmpty()) {
                    val bundled = GitHubEventClient.loadBundledCatalog(applicationContext)
                    repository.updateEventsCatalog(bundled, fromRemote = false)
                }
            }

            val useDarkTheme = when (state.appColorSchemeMode) {
                AppColorSchemeMode.DARK -> true
                AppColorSchemeMode.LIGHT -> false
                AppColorSchemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            val baseDensity = LocalDensity.current
            val screenWidthDp = LocalConfiguration.current.screenWidthDp
            val autoScale = if (screenWidthDp in 300..384) {
                (screenWidthDp / 400f).coerceIn(0.86f, 1.0f)
            } else {
                1.0f
            }
            val manualScale = state.uiScalePercent.coerceIn(75, 120) / 100f
            val finalUiScale = (autoScale * manualScale).coerceIn(0.72f, 1.25f)
            val scaledDensity = Density(
                density = baseDensity.density * finalUiScale,
                fontScale = baseDensity.fontScale * finalUiScale
            )

            CompositionLocalProvider(LocalDensity provides scaledDensity) {
            MaterialTheme(
                colorScheme = if (useDarkTheme) darkColorScheme() else lightColorScheme()
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    // Unfolded Pixel 10 Pro Fold gets NavigationRail; folded phone gets bottom NavigationBar
                    val useNavRail = maxWidth >= 600.dp

                    Scaffold(
                        topBar = {
                            TopAppBar(
                                title = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text("PKWalker")
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = "${state.watchSession.watts}W",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                },
                                actions = {
                                    Surface(
                                        color = if (activeTab == MobileTab.PKDEX) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        },
                                        shape = RoundedCornerShape(999.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (activeTab == MobileTab.PKDEX) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant
                                            }
                                        ),
                                        modifier = Modifier
                                            .padding(end = 4.dp)
                                            .clickable { activeTab = MobileTab.PKDEX }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.MenuBook,
                                                contentDescription = "Open PKDex",
                                                tint = if (activeTab == MobileTab.PKDEX) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else {
                                                    MaterialTheme.colorScheme.onSecondaryContainer
                                                },
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "PKDex",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (activeTab == MobileTab.PKDEX) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else {
                                                    MaterialTheme.colorScheme.onSecondaryContainer
                                                },
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    IconButton(onClick = { activeTab = MobileTab.AWARDS }) {
                                        Icon(
                                            Icons.Filled.EmojiEvents,
                                            contentDescription = "Achievements",
                                            tint = if (activeTab == MobileTab.AWARDS) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                    }
                                    IconButton(onClick = { activeTab = MobileTab.SETTINGS }) {
                                        Icon(
                                            Icons.Filled.Settings,
                                            contentDescription = "Settings",
                                            tint = if (activeTab == MobileTab.SETTINGS) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                    }
                                }
                            )
                        },
                        bottomBar = {
                            if (!useNavRail) {
                                NavigationBar {
                                    MobileTab.entries.filter { it.showInBottomBar }.forEach { tab ->
                                        NavigationBarItem(
                                            selected = activeTab == tab,
                                            onClick = { activeTab = tab },
                                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                                            label = { Text(tab.label, maxLines = 1) }
                                        )
                                    }
                                }
                            }
                        }
                    ) { padding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(padding)
                        ) {
                            if (useNavRail) {
                                NavigationRail(
                                    modifier = Modifier.verticalScroll(rememberScrollState())
                                ) {
                                    MobileTab.entries.forEach { tab ->
                                        NavigationRailItem(
                                            selected = activeTab == tab,
                                            onClick = { activeTab = tab },
                                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                                            label = { Text(tab.label) }
                                        )
                                    }
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                val hideBannerForGameCorner = activeTab == MobileTab.PLAY && playSubMode == PlaySubMode.GAME_CORNER
                                if (!hideBannerForGameCorner) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = state.lastStatusBanner,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                        )
                                    }
                                }

                                val watchMismatchMessage: String? = remember(
                                    connectedWatches,
                                    state.watchVersionInfo,
                                    state.watchLastContactEpochMs
                                ) {
                                    if (connectedWatches.isEmpty()) return@remember null
                                    val phoneVer = AppVersionComparator.normalizeDisplayVersion(BuildConfig.VERSION_NAME)
                                    val wInfo = state.watchVersionInfo
                                    when {
                                        wInfo != null -> {
                                            val wApp = AppVersionComparator.normalizeDisplayVersion(wInfo.watchAppVersionName)
                                            val wFace = wInfo.watchFaceVersionName?.let {
                                                AppVersionComparator.normalizeDisplayVersion(it)
                                            }
                                            val appMismatch = wApp != phoneVer
                                            val faceMismatch = wFace != null && wFace != phoneVer
                                            if (!appMismatch && !faceMismatch) {
                                                null
                                            } else {
                                                "Version mismatch: Phone $phoneVer vs Watch App $wApp" +
                                                    (wFace?.let { " / Watch Face $it" } ?: "") +
                                                    ". Core features remain compatible, but updating your Watch App & Watch Face soon is recommended to avoid untested sync bugs."
                                            }
                                        }
                                        state.watchLastContactEpochMs > 0L ->
                                            "Version mismatch: Phone is $phoneVer while your paired watch appears to be on an older build (v1.3.1 or earlier). Core features keep working, but updating your Watch App & Watch Face soon is recommended."
                                        else -> null
                                    }
                                }
                                if (watchMismatchMessage != null && !dismissedMismatchWarning) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = watchMismatchMessage,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.End
                                            ) {
                                                TextButton(onClick = { showWatchUpdateDialog = true }) {
                                                    Text("Update Watch")
                                                }
                                                TextButton(onClick = { dismissedMismatchWarning = true }) {
                                                    Text("Dismiss")
                                                }
                                            }
                                        }
                                    }
                                }

                                val pendingBannerRelease = availableUpdate
                                if (pendingBannerRelease != null) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Update available: ${AppVersionComparator.normalizeDisplayVersion(pendingBannerRelease.tagName)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.weight(1f)
                                            )
                                            TextButton(onClick = { showUpdateDialog = true }) {
                                                Text("Details")
                                            }
                                            TextButton(onClick = { availableUpdate = null }) {
                                                Text("Dismiss")
                                            }
                                        }
                                    }
                                }

                                Box(modifier = Modifier.weight(1f)) {
                                    when (activeTab) {
                                        MobileTab.WALKER -> Column(modifier = Modifier.fillMaxSize()) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                                            ) {
                                                WalkerSubMode.entries.forEach { mode ->
                                                    val selected = walkerSubMode == mode
                                                    if (selected) {
                                                        Button(onClick = {}, modifier = Modifier.weight(1f)) {
                                                            Text(mode.label, maxLines = 1)
                                                        }
                                                    } else {
                                                        OutlinedButton(
                                                            onClick = { walkerSubMode = mode },
                                                            modifier = Modifier.weight(1f)
                                                        ) {
                                                            Text(mode.label, maxLines = 1)
                                                        }
                                                    }
                                                }
                                            }

                                            Box(modifier = Modifier.weight(1f)) {
                                                when (walkerSubMode) {
                                                    WalkerSubMode.OVERVIEW -> WalkerDashboardScreen(
                                                        state = state,
                                                        connectedWatches = connectedWatches,
                                                        healthConnectAvailability = healthConnectAvailability,
                                                        hasHealthConnectPermission = hasHealthConnectPermission,
                                                        onChangeColorScheme = { mode ->
                                                            scope.launch {
                                                                repository.update {
                                                                    it.copy(
                                                                        appColorSchemeMode = mode,
                                                                        lastStatusBanner = "App theme -> ${mode.label}"
                                                                    )
                                                                }
                                                            }
                                                        },
                                                        onToggleTheme = { theme ->
                                                            scope.launch {
                                                                val now = System.currentTimeMillis()
                                                                repository.update {
                                                                    it.copy(
                                                                        theme = theme,
                                                                        watchSession = it.watchSession.copy(
                                                                            theme = theme,
                                                                            updatedAtEpochMs = now
                                                                        ),
                                                                        lastStatusBanner = "Watch theme -> $theme"
                                                                    )
                                                                }
                                                                syncClient.syncTheme(theme)
                                                            }
                                                        },
                                                        onTogglePhoneWalkerMode = togglePhoneWalkerMode,
                                                        onToggleWatchFaceDailySteps = { showDaily ->
                                                            scope.launch {
                                                                val updated = repository.setShowDailyStepsOnWatchFace(showDaily)
                                                                syncClient.pushPhoneSessionToWatch(updated)
                                                            }
                                                        },
                                                        onSelectSyncPerformanceMode = handleSelectSyncMode,
                                                        onSelectStepTrackingSource = handleSelectStepSource,
                                                        onSelectHealthOrigin = handleSelectHealthOrigin,
                                                        onRequestHealthConnectPermission = handleRequestHealthConnectPermission,
                                                        onSyncHealthConnectNow = handleSyncHealthConnectNow,
                                                        onOpenHandheldWalker = { walkerSubMode = WalkerSubMode.HANDHELD },
                                                        onOpenCourseDrawer = { courseDrawerOpen = true },
                                                        onToggleWeather = { enabled ->
                                                            scope.launch {
                                                                if (!enabled) {
                                                                    val off = WeatherState(enabled = false)
                                                                    val now = System.currentTimeMillis()
                                                                    repository.update {
                                                                        it.copy(
                                                                            weather = off,
                                                                            watchSession = it.watchSession.copy(
                                                                                weather = off,
                                                                                updatedAtEpochMs = now
                                                                            ),
                                                                            lastStatusBanner = "Weather sync turned OFF."
                                                                        )
                                                                    }
                                                                    syncClient.syncWeather(off)
                                                                } else {
                                                                    val granted = ContextCompat.checkSelfPermission(
                                                                        this@MainActivity,
                                                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                                                    ) == PackageManager.PERMISSION_GRANTED
                                                                    if (granted) {
                                                                        refreshWeatherAndSync()
                                                                    } else {
                                                                        locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                                                    }
                                                                }
                                                            }
                                                        },
                                                        onSelectTemperatureUnit = handleSelectTemperatureUnit,
                                                        onRefreshWeather = {
                                                            scope.launch { refreshWeatherAndSync() }
                                                        },
                                                        onRefreshWatchNodes = {
                                                            scope.launch {
                                                                val names = syncClient.getConnectedWatchNames()
                                                                connectedWatches = names
                                                                if (names.isNotEmpty()) syncClient.requestWatchSync()
                                                            }
                                                        },
                                                        onOpenEmblems = {
                                                            awardsInitialTab = AwardsSubTab.EMBLEMS
                                                            activeTab = MobileTab.AWARDS
                                                        },
                                                        onOpenPkDex = {
                                                            activeTab = MobileTab.PKDEX
                                                        },
                                                        onOpenEvents = {
                                                            plazaSubMode = PlazaSubMode.EVENTS
                                                            activeTab = MobileTab.PLAZA
                                                        }
                                                    )

                                                    WalkerSubMode.HANDHELD -> PhoneWalkerScreen(
                                                        state = state,
                                                        connectedWatches = connectedWatches,
                                                        hasHardwareStepCounter = phoneStepTracker.hasHardwareStepCounter,
                                                        radarBattle = radarBattle,
                                                        dowsingState = dowsingState,
                                                        onTogglePhoneWalkerMode = togglePhoneWalkerMode,
                                                        onOpenCourseDrawer = { courseDrawerOpen = true },
                                                        onCheckGift = {
                                                            scope.launch {
                                                                val res = repository.checkPhoneWakeGift()
                                                                if (res !is WakeGiftResult.Cooldown) {
                                                                    latestGiftReveal = res
                                                                    syncClient.pushPhoneSessionToWatch(res.session)
                                                                }
                                                            }
                                                        },
                                                        onStartRadar = {
                                                            scope.launch {
                                                                when (val res = repository.startPhoneRadar()) {
                                                                    is RadarStartResult.Ready -> {
                                                                        radarBattle = res.battle
                                                                        syncClient.pushPhoneSessionToWatch(res.updatedSession)
                                                                    }
                                                                    is RadarStartResult.Unavailable -> {
                                                                        repository.update { it.copy(lastStatusBanner = res.reason) }
                                                                    }
                                                                }
                                                            }
                                                        },
                                                        onRadarAction = { action ->
                                                            val current = radarBattle ?: return@PhoneWalkerScreen
                                                            radarBattle = PkWalkerEngine.stepRadarBattle(current, action)
                                                        },
                                                        onFinishRadar = {
                                                            val finished = radarBattle ?: return@PhoneWalkerScreen
                                                            radarBattle = null
                                                            scope.launch {
                                                                val updated = repository.resolvePhoneRadarCapture(finished)
                                                                syncClient.pushPhoneSessionToWatch(updated)
                                                            }
                                                        },
                                                        onStartDowsing = {
                                                            scope.launch {
                                                                when (val res = repository.startPhoneDowsing()) {
                                                                    is DowsingStartResult.Ready -> {
                                                                        dowsingState = res.state
                                                                        syncClient.pushPhoneSessionToWatch(res.updatedSession)
                                                                    }
                                                                    is DowsingStartResult.Unavailable -> {
                                                                        repository.update { it.copy(lastStatusBanner = res.reason) }
                                                                    }
                                                                }
                                                            }
                                                        },
                                                        onPickDowsingPatch = { idx ->
                                                            val current = dowsingState ?: return@PhoneWalkerScreen
                                                            dowsingState = PkWalkerEngine.probeDowsingPatch(current, idx)
                                                        },
                                                        onFinishDowsing = {
                                                            val finished = dowsingState ?: return@PhoneWalkerScreen
                                                            dowsingState = null
                                                            scope.launch {
                                                                val updated = repository.finishPhoneDowsing(finished)
                                                                syncClient.pushPhoneSessionToWatch(updated)
                                                            }
                                                        },
                                                        onToggleUncappedXp = { enabled ->
                                                            scope.launch {
                                                                val updated = repository.togglePhoneUncappedXp(enabled)
                                                                syncClient.pushPhoneSessionToWatch(updated)
                                                            }
                                                        },
                                                        onReturnStroll = {
                                                            scope.launch {
                                                                val activeRadar = radarBattle
                                                                if (activeRadar != null && activeRadar.caught) {
                                                                    repository.resolvePhoneRadarCapture(activeRadar)
                                                                }
                                                                radarBattle = null
                                                                dowsingState = null
                                                                val updated = repository.returnPhoneStroll()
                                                                syncClient.pushPhoneSessionToWatch(updated)
                                                            }
                                                        },
                                                        onGoToBox = {
                                                            returnToHandheldAfterBoxSend = true
                                                            activeTab = MobileTab.BOX
                                                        },
                                                        onOpenPendingRouteEncounter = {
                                                            scope.launch {
                                                                val curState = repository.current()
                                                                if (curState.watchSession.activePokemon == null) {
                                                                    repository.update {
                                                                        it.copy(lastStatusBanner = "Send a companion from your Box to your Walker before meeting this visitor!")
                                                                    }
                                                                    returnToHandheldAfterBoxSend = true
                                                                    activeTab = MobileTab.BOX
                                                                    return@launch
                                                                }
                                                                val maxVisitors = PkWalkerEngine.maxVisitorsFor(curState.watchSession)
                                                                if (curState.watchSession.caughtVisitors.size >= maxVisitors) {
                                                                    repository.update {
                                                                        it.copy(lastStatusBanner = "Visitor slots full ($maxVisitors/$maxVisitors)! Return Stroll to Box first to meet this visitor.")
                                                                    }
                                                                    return@launch
                                                                }
                                                                val wild = repository.consumePendingRouteEncounter() ?: return@launch
                                                                dowsingState = null
                                                                val shinyPrefix = if (wild.isShiny) "★ Sparkling " else ""
                                                                radarBattle = PokeRadarBattleState(
                                                                    wildPokemon = wild,
                                                                    weatherBoosted = false,
                                                                    message = "${shinyPrefix}Wild ${wild.speciesName} (Lv.${wild.level}) appeared!"
                                                                )
                                                            }
                                                        },
                                                        latestGiftReveal = latestGiftReveal,
                                                        onDismissGiftReveal = { latestGiftReveal = null }
                                                    )
                                                }
                                            }
                                        }

                                        MobileTab.BOX -> BoxGridScreen(
                                            state = state,
                                            hasConnectedWatch = connectedWatches.isNotEmpty(),
                                            onSendToWatch = { mon ->
                                                val shouldReturnToHandheld = returnToHandheldAfterBoxSend
                                                returnToHandheldAfterBoxSend = false
                                                scope.launch {
                                                    val hasWatch = connectedWatches.isNotEmpty()
                                                    val banner = if (hasWatch) {
                                                        "Sent ${mon.nickname} to watch & phone walker!"
                                                    } else {
                                                        "${mon.nickname} started a stroll in Phone Walker!"
                                                    }
                                                    val session = repository.startLocalStroll(mon, banner)
                                                    repository.recordTransferEvent(listOf(mon))
                                                    if (hasWatch) {
                                                        val cmd = SendPokemonCommand(
                                                            pokemon = mon,
                                                            courseId = state.selectedCourseId,
                                                            theme = state.theme,
                                                            weather = state.weather,
                                                            unlockAllCourses = state.unlockAllCourses
                                                        )
                                                        syncClient.sendPokemonToWatch(cmd)
                                                        syncClient.pushPhoneSessionToWatch(session)
                                                    }
                                                    if (shouldReturnToHandheld || !hasWatch) {
                                                        activeTab = MobileTab.WALKER
                                                        walkerSubMode = WalkerSubMode.HANDHELD
                                                    }
                                                }
                                            },
                                            onToggleParkResident = { mon ->
                                                scope.launch { repository.toggleParkResident(mon) }
                                            },
                                            onToggleBattleTeam = { mon ->
                                                scope.launch { repository.toggleBattleTeamMember(mon.id) }
                                            },
                                            onRenameCompanion = { mon, newName ->
                                                scope.launch { repository.renameCompanion(mon.id, newName) }
                                            },
                                            onSwapMove = { mon, slotIdx, moveName ->
                                                scope.launch { repository.swapCompanionMove(mon.id, slotIdx, moveName) }
                                            },
                                            onEvolveCompanion = { mon, targetDex, consumedItem ->
                                                scope.launch {
                                                    val evolved = repository.evolveCompanion(mon.id, targetDex, consumedItem)
                                                    if (evolved && repository.current().watchSession.activePokemon?.id == mon.id) {
                                                        syncClient.pushPhoneSessionToWatch(repository.current().watchSession)
                                                    }
                                                }
                                            },
                                            onUseRareCandy = { mon ->
                                                scope.launch {
                                                    val used = repository.useRareCandy(mon.id)
                                                    if (used && repository.current().watchSession.activePokemon?.id == mon.id) {
                                                        syncClient.pushPhoneSessionToWatch(repository.current().watchSession)
                                                    }
                                                }
                                            },
                                            onGiveHeldItem = { mon, itemName ->
                                                scope.launch {
                                                    repository.giveHeldItem(mon.id, itemName)
                                                    if (repository.current().watchSession.activePokemon?.id == mon.id) {
                                                        syncClient.pushPhoneSessionToWatch(repository.current().watchSession)
                                                    }
                                                }
                                            },
                                            onTakeHeldItem = { mon ->
                                                scope.launch {
                                                    repository.takeHeldItem(mon.id)
                                                    if (repository.current().watchSession.activePokemon?.id == mon.id) {
                                                        syncClient.pushPhoneSessionToWatch(repository.current().watchSession)
                                                    }
                                                }
                                            },
                                            onTeachTmHm = { mon, slotIdx, tmItemName ->
                                                scope.launch {
                                                    val taught = repository.teachTmHmMove(mon.id, slotIdx, tmItemName)
                                                    if (taught && repository.current().watchSession.activePokemon?.id == mon.id) {
                                                        syncClient.pushPhoneSessionToWatch(repository.current().watchSession)
                                                    }
                                                }
                                            },
                                            onUseNatureMint = { mon, mintItemName ->
                                                scope.launch {
                                                    val used = repository.useNatureMint(mon.id, mintItemName)
                                                    if (used && repository.current().watchSession.activePokemon?.id == mon.id) {
                                                        syncClient.pushPhoneSessionToWatch(repository.current().watchSession)
                                                    }
                                                }
                                            },
                                            onUseEvVitamin = { mon, vitaminItemName ->
                                                scope.launch {
                                                    val used = repository.useEvVitamin(mon.id, vitaminItemName)
                                                    if (used && repository.current().watchSession.activePokemon?.id == mon.id) {
                                                        syncClient.pushPhoneSessionToWatch(repository.current().watchSession)
                                                    }
                                                }
                                            },
                                            onUseAbilityModifier = { mon, modItemName, chosenAbility ->
                                                scope.launch {
                                                    val used = repository.useAbilityModifier(mon.id, modItemName, chosenAbility)
                                                    if (used && repository.current().watchSession.activePokemon?.id == mon.id) {
                                                        syncClient.pushPhoneSessionToWatch(repository.current().watchSession)
                                                    }
                                                }
                                            },
                                            onActivateIncense = { speciesId ->
                                                scope.launch {
                                                    val activated = repository.activateRouteIncense(speciesId)
                                                    if (activated) {
                                                        syncClient.pushPhoneSessionToWatch(repository.current().watchSession)
                                                    }
                                                }
                                            },
                                            onExportPkFile = { mon ->
                                                pendingExportPokemon = mon
                                                val ext = mon.originFormat.name.lowercase().takeIf { it.startsWith("pk") } ?: "pk9"
                                                exportPkLauncher.launch("${mon.speciesName.lowercase()}.$ext")
                                            },
                                            onCopyShowdown = { mon ->
                                                val text = ShowdownCodec.formatSet(mon)
                                                val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                                                cm.setPrimaryClip(ClipData.newPlainText("PKWalker Showdown", text))
                                                scope.launch {
                                                    repository.update {
                                                        it.copy(lastStatusBanner = "Copied ${mon.nickname} Showdown set for PKForge!")
                                                    }
                                                }
                                            },
                                            onDelete = { mon ->
                                                scope.launch { repository.removePokemonFromBox(mon.id) }
                                            }
                                        )

                                        MobileTab.PLAY -> Column(modifier = Modifier.fillMaxSize()) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                                            ) {
                                                PlaySubMode.entries.forEach { mode ->
                                                    val selected = playSubMode == mode
                                                    if (selected) {
                                                        Button(onClick = {}, modifier = Modifier.weight(1f)) {
                                                            Text(mode.label, maxLines = 1)
                                                        }
                                                    } else {
                                                        OutlinedButton(
                                                            onClick = { playSubMode = mode },
                                                            modifier = Modifier.weight(1f)
                                                        ) {
                                                            Text(mode.label, maxLines = 1)
                                                        }
                                                    }
                                                }
                                            }
                                            Box(modifier = Modifier.weight(1f)) {
                                                when (playSubMode) {
                                                    PlaySubMode.BATTLES -> RouteBattleScreen(
                                                        state = state,
                                                        onDeductWatts = { cost ->
                                                            val ok = repository.deductBattleWatts(cost)
                                                            if (ok) {
                                                                syncClient.pushPhoneSessionToWatch(repository.current().watchSession)
                                                            }
                                                            ok
                                                        },
                                                        onBattleFinished = { battle: RouteBattleState ->
                                                            val defeatedCount = battle.enemyTeam.count { it.isFainted }
                                                            val updatedTeam = battle.playerTeam.map { slot ->
                                                                val xp = battle.xpGainedById[slot.pokemon.id] ?: 0L
                                                                RouteBattleEngine.applyBattleRewardsToCompanion(
                                                                    companion = slot.pokemon,
                                                                    xpGained = xp,
                                                                    defeatCount = defeatedCount
                                                                )
                                                            }
                                                            val partnerName = state.watchSession.activePokemon?.nickname ?: "Your companion"
                                                            val banner = when {
                                                                battle.triggeredEncounter != null ->
                                                                    "Oh! $partnerName has found someone? Check the Handheld Walker!"
                                                                battle.playerWon ->
                                                                    "Route Victory vs ${battle.trainerName}! +${battle.xpGainedById.values.sum()} XP" +
                                                                        if (battle.wattsBonusEarned > 0) " & +${battle.wattsBonusEarned}W" else ""
                                                                else -> "Defeated by ${battle.trainerName}. Earned +${battle.xpGainedById.values.sum()} XP."
                                                            }
                                                            val updated = repository.commitRouteBattleOutcome(
                                                                updatedTeam = updatedTeam,
                                                                wattsReward = battle.wattsBonusEarned,
                                                                encounteredWild = battle.triggeredEncounter,
                                                                banner = banner,
                                                                playerWon = battle.playerWon,
                                                                wasBoosted = battle.mode == RouteBattleMode.WATT_BOOSTED
                                                            )
                                                            syncClient.pushPhoneSessionToWatch(updated)
                                                        },
                                                        onOpenHandheldEncounter = {
                                                            scope.launch {
                                                                val curState = repository.current()
                                                                if (curState.watchSession.activePokemon == null) {
                                                                    repository.update {
                                                                        it.copy(lastStatusBanner = "Send a companion from your Box to your Walker before meeting this visitor!")
                                                                    }
                                                                    returnToHandheldAfterBoxSend = true
                                                                    activeTab = MobileTab.BOX
                                                                    return@launch
                                                                }
                                                                activeTab = MobileTab.WALKER
                                                                walkerSubMode = WalkerSubMode.HANDHELD
                                                                val maxVisitors = PkWalkerEngine.maxVisitorsFor(curState.watchSession)
                                                                if (curState.watchSession.caughtVisitors.size >= maxVisitors) {
                                                                    repository.update {
                                                                        it.copy(lastStatusBanner = "Visitor slots full ($maxVisitors/$maxVisitors)! Return Stroll to Box first to meet this visitor.")
                                                                    }
                                                                    return@launch
                                                                }
                                                                val wild = repository.consumePendingRouteEncounter() ?: return@launch
                                                                dowsingState = null
                                                                val shinyPrefix = if (wild.isShiny) "★ Sparkling " else ""
                                                                radarBattle = PokeRadarBattleState(
                                                                    wildPokemon = wild,
                                                                    weatherBoosted = false,
                                                                    message = "${shinyPrefix}Wild ${wild.speciesName} (Lv.${wild.level}) appeared!"
                                                                )
                                                            }
                                                        },
                                                        onOpenHandheldWalker = {
                                                            activeTab = MobileTab.WALKER
                                                            walkerSubMode = WalkerSubMode.HANDHELD
                                                        },
                                                        onGoToBox = {
                                                            returnToHandheldAfterBoxSend = false
                                                            activeTab = MobileTab.BOX
                                                        },
                                                        onOpenCourseDrawer = { courseDrawerOpen = true },
                                                        onSpeciesSeen = { speciesId, routeLabel ->
                                                            scope.launch {
                                                                repository.recordSeenSpecies(listOf(speciesId), routeLabel)
                                                            }
                                                        }
                                                    )

                                                    PlaySubMode.GAME_CORNER -> PkGameCornerScreen(
                                                        state = state,
                                                        onAnswerAgeCheck = { isAdult ->
                                                            scope.launch { repository.setGameCornerAgeVerified(isAdult) }
                                                        },
                                                        onSaveVoltorbState = { board, nextLevel, nextStreak, wattsDelta, banner ->
                                                            scope.launch {
                                                                val updated = repository.saveVoltorbFlipState(
                                                                    board = board,
                                                                    nextLevel = nextLevel,
                                                                    nextStreak = nextStreak,
                                                                    wattsDelta = wattsDelta,
                                                                    banner = banner
                                                                )
                                                                if (wattsDelta != 0) {
                                                                    syncClient.pushPhoneSessionToWatch(updated)
                                                                }
                                                            }
                                                        },
                                                        onApplySlotWatts = { wattsDelta, banner ->
                                                            val ok = repository.applySlotWattsDelta(wattsDelta, banner)
                                                            if (ok) {
                                                                syncClient.pushPhoneSessionToWatch(repository.current().watchSession)
                                                            }
                                                            ok
                                                        }
                                                    )
                                                }
                                            }
                                        }

                                        MobileTab.PLAZA -> Column(modifier = Modifier.fillMaxSize()) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                                            ) {
                                                PlazaSubMode.entries.forEach { mode ->
                                                    val selected = plazaSubMode == mode
                                                    if (selected) {
                                                        Button(onClick = {}, modifier = Modifier.weight(1f)) {
                                                            Text(mode.label, maxLines = 1)
                                                        }
                                                    } else {
                                                        OutlinedButton(
                                                            onClick = { plazaSubMode = mode },
                                                            modifier = Modifier.weight(1f)
                                                        ) {
                                                            Text(mode.label, maxLines = 1)
                                                        }
                                                    }
                                                }
                                            }
                                            Box(modifier = Modifier.weight(1f)) {
                                                when (plazaSubMode) {
                                                    PlazaSubMode.SHOP -> PkShopScreen(
                                                        state = state,
                                                        onBuyOffer = { offer ->
                                                            scope.launch {
                                                                val bought = repository.purchaseShopItem(offer)
                                                                if (bought) {
                                                                    syncClient.pushPhoneSessionToWatch(repository.current().watchSession)
                                                                }
                                                            }
                                                        },
                                                        onBuyAstralBeacon = {
                                                            scope.launch {
                                                                val res = repository.purchaseAstralBeaconAndSpawn()
                                                                syncClient.pushPhoneSessionToWatch(repository.current().watchSession)
                                                                res.onSuccess {
                                                                    val curState = repository.current()
                                                                    val wild = repository.consumePendingRouteEncounter() ?: return@onSuccess
                                                                    dowsingState = null
                                                                    val shinyPrefix = if (wild.isShiny) "★ Sparkling " else ""
                                                                    radarBattle = PokeRadarBattleState(
                                                                        wildPokemon = wild,
                                                                        weatherBoosted = false,
                                                                        message = "${shinyPrefix}Astral Beacon summoned ${wild.speciesName} (Lv.${wild.level})!"
                                                                    )
                                                                    activeTab = MobileTab.WALKER
                                                                    walkerSubMode = WalkerSubMode.HANDHELD
                                                                    if (curState.watchSession.activePokemon == null) {
                                                                        radarBattle = null
                                                                    }
                                                                }
                                                            }
                                                        },
                                                        onGoToBox = {
                                                            returnToHandheldAfterBoxSend = false
                                                            activeTab = MobileTab.BOX
                                                        }
                                                    )

                                                    PlazaSubMode.EVENTS -> EventsScreen(
                                                        state = state,
                                                        eventsBusy = eventsBusy,
                                                        onCheckEvents = {
                                                            scope.launch {
                                                                eventsBusy = true
                                                                GitHubEventClient.fetchLatestCatalog(applicationContext)
                                                                    .onSuccess { manifest ->
                                                                        repository.updateEventsCatalog(manifest, fromRemote = true)
                                                                    }
                                                                    .onFailure {
                                                                        val bundled = GitHubEventClient.loadBundledCatalog(applicationContext)
                                                                        repository.updateEventsCatalog(bundled, fromRemote = false)
                                                                        repository.update { s ->
                                                                            s.copy(lastStatusBanner = "Using bundled events (offline / GitHub unavailable).")
                                                                        }
                                                                    }
                                                                eventsBusy = false
                                                            }
                                                        },
                                                        onActivateEvent = { eventId ->
                                                            scope.launch { repository.setActiveEvent(eventId) }
                                                        },
                                                        onClaimTier = { eventId, tierNum ->
                                                            scope.launch {
                                                                val claimed = repository.claimEventTier(eventId, tierNum)
                                                                if (claimed) {
                                                                    syncClient.pushPhoneSessionToWatch(repository.current().watchSession)
                                                                }
                                                            }
                                                        }
                                                    )

                                                    PlazaSubMode.PARK -> PkParkScreen(
                                                        state = state,
                                                        onSelectHabitat = { habId ->
                                                            scope.launch { repository.setParkHabitat(habId) }
                                                        },
                                                        onSendToWatch = { mon ->
                                                            scope.launch {
                                                                val hasWatch = connectedWatches.isNotEmpty()
                                                                val banner = if (hasWatch) {
                                                                    "Sent ${mon.nickname} from PKPark to watch & phone walker!"
                                                                } else {
                                                                    "${mon.nickname} moved from PKPark into Phone Walker!"
                                                                }
                                                                val session = repository.startLocalStroll(mon, banner)
                                                                repository.recordTransferEvent(listOf(mon))
                                                                if (hasWatch) {
                                                                    val cmd = SendPokemonCommand(
                                                                        pokemon = mon,
                                                                        courseId = state.selectedCourseId,
                                                                        theme = state.theme,
                                                                        weather = state.weather,
                                                                        unlockAllCourses = state.unlockAllCourses
                                                                    )
                                                                    syncClient.sendPokemonToWatch(cmd)
                                                                    syncClient.pushPhoneSessionToWatch(session)
                                                                }
                                                            }
                                                        },
                                                        onRemoveFromPark = { mon ->
                                                            scope.launch { repository.toggleParkResident(mon) }
                                                        },
                                                        onGoToBox = { activeTab = MobileTab.BOX }
                                                    )
                                                }
                                            }
                                        }

                                        MobileTab.PKDEX -> PkDexScreen(state = state)

                                        MobileTab.AWARDS -> AchievementsScreen(
                                            state = state,
                                            initialTab = awardsInitialTab
                                        )

                                        MobileTab.TRANSFERS -> TransfersScreen(
                                            state = state,
                                            remoteFiles = remoteEntries,
                                            ftpBusy = ftpBusy,
                                            loadedSave = loadedSave,
                                            stagedSaveEdits = stagedSaveEdits,
                                            saveBusy = saveBusy,
                                            saveErrorMessage = saveErrorMessage,
                                            saveBackups = saveBackups,
                                            onLinkSaveFile = {
                                                linkSaveLauncher.launch(arrayOf("*/*"))
                                            },
                                            onSelectLinkedSave = { uriStr ->
                                                scope.launch {
                                                    repository.setActiveLinkedSave(uriStr)
                                                    loadSaveFromUri(uriStr, makeActive = true, showBanner = true)
                                                }
                                            },
                                            onUnlinkSave = handleUnlinkSave,
                                            onReloadActiveSave = {
                                                val uriStr = state.activeLinkedSaveUri ?: return@TransfersScreen
                                                scope.launch {
                                                    loadSaveFromUri(uriStr, makeActive = true, showBanner = true)
                                                }
                                            },
                                            onCopySlotToPkWalker = { mon ->
                                                scope.launch {
                                                    val copyMon = mon.copy(id = UUID.randomUUID().toString())
                                                    repository.applySaveTransferToBox(
                                                        added = listOf(copyMon),
                                                        removedIds = emptySet(),
                                                        statusBanner = "Copied ${copyMon.nickname} to PKWalker Box (save untouched)."
                                                    )
                                                }
                                            },
                                            onStageSaveEdit = { newAction ->
                                                fun slotKey(a: SaveEditAction): Pair<Int, Int> = when (a) {
                                                    is SaveEditAction.WithdrawToPkWalker -> a.boxIndex to a.slotIndex
                                                    is SaveEditAction.DepositFromPkWalker -> a.boxIndex to a.slotIndex
                                                    is SaveEditAction.SwapWithPkWalker -> a.boxIndex to a.slotIndex
                                                }
                                                val key = slotKey(newAction)
                                                stagedSaveEdits = stagedSaveEdits.filterNot { slotKey(it) == key } + newAction
                                            },
                                            onCancelSlotSaveEdit = { boxIdx, slotIdx ->
                                                stagedSaveEdits = stagedSaveEdits.filterNot { act ->
                                                    when (act) {
                                                        is SaveEditAction.WithdrawToPkWalker -> act.boxIndex == boxIdx && act.slotIndex == slotIdx
                                                        is SaveEditAction.DepositFromPkWalker -> act.boxIndex == boxIdx && act.slotIndex == slotIdx
                                                        is SaveEditAction.SwapWithPkWalker -> act.boxIndex == boxIdx && act.slotIndex == slotIdx
                                                    }
                                                }
                                            },
                                            onClearStagedSaveEdits = { stagedSaveEdits = emptyList() },
                                            onCommitStagedSaveEdits = {
                                                val currentLoaded = loadedSave ?: return@TransfersScreen
                                                if (stagedSaveEdits.isEmpty()) return@TransfersScreen
                                                scope.launch {
                                                    saveBusy = true
                                                    saveErrorMessage = null
                                                    try {
                                                        safeSaveManager.commitEditsSafely(
                                                            uri = Uri.parse(currentLoaded.uriString),
                                                            loaded = currentLoaded,
                                                            actions = stagedSaveEdits
                                                        ).onSuccess { res ->
                                                            loadedSave = res.updatedLoadedSave
                                                            stagedSaveEdits = emptyList()
                                                            lastAutoLoadedUri = res.updatedLoadedSave.uriString
                                                            lastAutoLoadedTick = currentResumeTick
                                                            repository.addOrUpdateLinkedSave(
                                                                LinkedSaveProfile(
                                                                    uriString = res.updatedLoadedSave.uriString,
                                                                    displayName = res.updatedLoadedSave.displayName,
                                                                    formatLabel = res.updatedLoadedSave.snapshot.format.displayName,
                                                                    lastReadEpochMs = System.currentTimeMillis(),
                                                                    lastSha256 = res.updatedLoadedSave.snapshot.sha256
                                                                ),
                                                                makeActive = true
                                                            )
                                                            repository.applySaveTransferToBox(
                                                                added = res.applied.withdrawnPokemon,
                                                                removedIds = res.applied.depositedPokemonIds,
                                                                statusBanner = "Save-Sync committed (${res.applied.withdrawnPokemon.size} received, ${res.applied.depositedPokemonIds.size} sent). Backup saved!"
                                                            )
                                                            saveBackups = safeSaveManager.listBackups(res.updatedLoadedSave.displayName)
                                                        }.onFailure { err ->
                                                            if (err is CancellationException) throw err
                                                            saveErrorMessage = err.message ?: "Commit aborted."
                                                            repository.update {
                                                                it.copy(lastStatusBanner = "Save-Sync write aborted: ${err.message}")
                                                            }
                                                        }
                                                    } finally {
                                                        saveBusy = false
                                                    }
                                                }
                                            },
                                            onCreateManualSaveBackup = {
                                                val currentLoaded = loadedSave ?: return@TransfersScreen
                                                scope.launch {
                                                    saveBusy = true
                                                    try {
                                                        safeSaveManager.createManualBackup(currentLoaded)
                                                            .onSuccess { bk ->
                                                                saveBackups = safeSaveManager.listBackups(currentLoaded.displayName)
                                                                repository.update {
                                                                    it.copy(lastStatusBanner = "Created verified backup: ${bk.fileName}")
                                                                }
                                                            }
                                                            .onFailure { err ->
                                                                saveErrorMessage = err.message
                                                            }
                                                    } finally {
                                                        saveBusy = false
                                                    }
                                                }
                                            },
                                            onRefreshSaveBackups = {
                                                scope.launch {
                                                    saveBackups = safeSaveManager.listBackups(loadedSave?.displayName)
                                                }
                                            },
                                            onRestoreSaveBackup = { bk ->
                                                val targetUri = state.activeLinkedSaveUri ?: return@TransfersScreen
                                                scope.launch {
                                                    saveBusy = true
                                                    saveErrorMessage = null
                                                    try {
                                                        safeSaveManager.restoreBackupToUri(bk.absolutePath, Uri.parse(targetUri))
                                                            .onSuccess { msg ->
                                                                loadSaveFromUri(targetUri, makeActive = true, showBanner = false)
                                                                repository.update { it.copy(lastStatusBanner = msg) }
                                                            }
                                                            .onFailure { err ->
                                                                if (err is CancellationException) throw err
                                                                saveErrorMessage = err.message
                                                            }
                                                    } finally {
                                                        saveBusy = false
                                                    }
                                                }
                                            },
                                            onImportLocalFile = {
                                                importFileLauncher.launch(arrayOf("*/*"))
                                            },
                                            onExportBoxAsBank = {
                                                pendingExportBox = state.pcBox
                                                exportBankLauncher.launch("pkwalker_box.bnk")
                                            },
                                            onImportShowdownText = { raw ->
                                                scope.launch {
                                                    val mons = ShowdownCodec.parseSet(
                                                        text = raw,
                                                        defaultOt = state.trainerOtName,
                                                        defaultTid = state.trainerTid,
                                                        defaultSid = state.trainerSid
                                                    )
                                                    if (mons.isNotEmpty()) {
                                                        repository.addPokemonToBox(
                                                            mons,
                                                            "Imported ${mons.size} companions from Showdown!"
                                                        )
                                                        repository.recordTransferEvent(mons)
                                                    } else {
                                                        repository.update {
                                                            it.copy(lastStatusBanner = "Could not recognize any species in pasted text.")
                                                        }
                                                    }
                                                }
                                            },
                                            onUpdateProfile = { updated ->
                                                scope.launch {
                                                    repository.update { it.copy(ftpProfile = updated) }
                                                }
                                            },
                                            onTestFtp = {
                                                scope.launch {
                                                    ftpBusy = true
                                                    val backend = ConsoleFtpTransferBackend(applicationContext, state.ftpProfile)
                                                    backend.testConnection()
                                                        .onSuccess { list ->
                                                            remoteEntries = list
                                                            repository.update {
                                                                it.copy(lastStatusBanner = "Connected! Found ${list.size} items.")
                                                            }
                                                        }
                                                        .onFailure { err ->
                                                            repository.update {
                                                                it.copy(lastStatusBanner = "FTP failed: ${err.message}")
                                                            }
                                                        }
                                                    ftpBusy = false
                                                }
                                            },
                                            onPullRemoteFile = { entry ->
                                                scope.launch {
                                                    ftpBusy = true
                                                    val backend = ConsoleFtpTransferBackend(applicationContext, state.ftpProfile)
                                                    backend.pullFileFromRemote(state.ftpProfile.remoteDirectory, entry.name)
                                                        .onSuccess { pull ->
                                                            if (pull.pokemon.isNotEmpty()) {
                                                                repository.addPokemonToBox(pull.pokemon, pull.notes)
                                                                repository.recordTransferEvent(pull.pokemon)
                                                            } else {
                                                                repository.update { it.copy(lastStatusBanner = pull.notes) }
                                                            }
                                                        }
                                                        .onFailure { err ->
                                                            repository.update {
                                                                it.copy(lastStatusBanner = "Pull failed: ${err.message}")
                                                            }
                                                        }
                                                    ftpBusy = false
                                                }
                                            },
                                            onPushBoxToConsoleFtp = {
                                                scope.launch {
                                                    ftpBusy = true
                                                    val backend = ConsoleFtpTransferBackend(applicationContext, state.ftpProfile)
                                                    val res = backend.pushPokemon(state.pcBox)
                                                    if (res.success) {
                                                        repository.recordTransferEvent(state.pcBox, res.message)
                                                    } else {
                                                        repository.update { it.copy(lastStatusBanner = res.message) }
                                                    }
                                                    ftpBusy = false
                                                }
                                            },
                                            onPingSwitchSysBotBase = { host ->
                                                scope.launch {
                                                    val res = SysBotBaseClient(host).ping()
                                                    repository.update {
                                                        it.copy(lastStatusBanner = res.getOrElse { e -> "sys-botbase error: ${e.message}" })
                                                    }
                                                }
                                            },
                                            onPullSwitchSysBotBase = { host ->
                                                scope.launch {
                                                    runCatching { SysBotBaseClient(host).pullPokemon() }
                                                        .onSuccess { pull ->
                                                            repository.addPokemonToBox(pull.pokemon, pull.notes)
                                                        }
                                                        .onFailure { err ->
                                                            repository.update {
                                                                it.copy(lastStatusBanner = "Peek failed: ${err.message}")
                                                            }
                                                        }
                                                }
                                            }
                                        )

                                        MobileTab.SETTINGS -> SpritesAndSettingsScreen(
                                            state = state,
                                            spriteBusy = isSpriteBusy,
                                            updateBusy = updateBusy,
                                            updateStatusText = updateStatusText,
                                            healthConnectAvailability = healthConnectAvailability,
                                            hasHealthConnectPermission = hasHealthConnectPermission,
                                            hasBundledWatchApks = hasBundledWatchApks,
                                            onUpdateTrainerOt = { newOt ->
                                                scope.launch {
                                                    val updatedSession = repository.updateTrainerOt(newOt)
                                                    syncClient.pushPhoneSessionToWatch(updatedSession)
                                                }
                                            },
                                            onChangeColorScheme = { mode ->
                                                scope.launch {
                                                    repository.update {
                                                        it.copy(
                                                            appColorSchemeMode = mode,
                                                            lastStatusBanner = "App theme -> ${mode.label}"
                                                        )
                                                    }
                                                }
                                            },
                                            onChangeUiScalePercent = { pct ->
                                                scope.launch { repository.setUiScalePercent(pct) }
                                            },
                                            onSelectTemperatureUnit = handleSelectTemperatureUnit,
                                            onSelectSyncPerformanceMode = handleSelectSyncMode,
                                            onSelectStepTrackingSource = handleSelectStepSource,
                                            onSelectHealthOrigin = handleSelectHealthOrigin,
                                            onRequestHealthConnectPermission = handleRequestHealthConnectPermission,
                                            onSyncHealthConnectNow = handleSyncHealthConnectNow,
                                            onToggleUnlockAllCourses = { enabled ->
                                                scope.launch {
                                                    val now = System.currentTimeMillis()
                                                    repository.update {
                                                        it.copy(
                                                            unlockAllCourses = enabled,
                                                            watchSession = it.watchSession.copy(
                                                                unlockAllCourses = enabled,
                                                                updatedAtEpochMs = now
                                                            ),
                                                            lastStatusBanner = if (enabled) "All 32 routes unlocked!" else "Standard route unlocks active."
                                                        )
                                                    }
                                                    syncClient.syncUnlockAllCourses(enabled)
                                                }
                                            },
                                            onToggleAutoCheckUpdates = { enabled ->
                                                scope.launch { repository.setAutoCheckUpdates(enabled) }
                                            },
                                            onToggleOptInAutoUpdate = { enabled ->
                                                scope.launch { repository.setOptInAutoUpdate(enabled) }
                                            },
                                            onToggleOptInPushWatchUpdates = { enabled ->
                                                scope.launch { repository.setOptInPushWatchUpdates(enabled) }
                                            },
                                            onToggleSaveSync = { enabled ->
                                                scope.launch { repository.setSaveSyncEnabled(enabled) }
                                            },
                                            onLinkSaveFile = {
                                                linkSaveLauncher.launch(arrayOf("*/*"))
                                            },
                                            onRemoveLinkedSave = handleUnlinkSave,
                                            onOpenWatchUpdateDialog = { showWatchUpdateDialog = true },
                                            onCheckForUpdates = runManualUpdateCheck,
                                            onOpenReleasesPage = {
                                                openReleasesBrowser(GitHubUpdateChecker.RELEASES_PAGE_URL)
                                            },
                                            onImportSpritePack = {
                                                importSpriteLauncher.launch(arrayOf("image/png", "application/zip", "*/*"))
                                            },
                                            onClearCustomSprites = {
                                                scope.launch {
                                                    spriteSyncBusy.value = true
                                                    try {
                                                        val removedCount = withContext(Dispatchers.IO) {
                                                            val localRemoved = ParkSpriteRenderer.clearAllCustomSprites(applicationContext)
                                                            syncClient.clearCustomSpritesOnWatch()
                                                            localRemoved
                                                        }
                                                        repository.update {
                                                            it.copy(
                                                                importedSpriteCount = 0,
                                                                spritePackVersion = it.spritePackVersion + 1,
                                                                lastStatusBanner = "Removed $removedCount custom sprite(s) from phone & watch."
                                                            )
                                                        }
                                                    } finally {
                                                        spriteSyncBusy.value = false
                                                    }
                                                }
                                            },
                                            onOpenSupportUrl = {
                                                runCatching {
                                                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://ko-fi.com/xclouduk")))
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    CoursePickerDrawer(
                        visible = courseDrawerOpen,
                        selectedCourseId = state.selectedCourseId,
                        lifetimeWatts = state.watchSession.lifetimeWatts,
                        unlockAllCourses = state.unlockAllCourses,
                        onSelectCourse = { courseId ->
                            val hasActiveIncense = state.watchSession.activeIncenseSpeciesId != null &&
                                courseId != state.watchSession.activeIncenseCourseId
                            if (hasActiveIncense) {
                                pendingCourseSwitchWithIncense = courseId
                            } else {
                                scope.launch {
                                    val updatedSession = repository.selectCourse(courseId)
                                    syncClient.syncCourse(courseId)
                                    syncClient.pushPhoneSessionToWatch(updatedSession)
                                }
                            }
                        },
                        onDismiss = { courseDrawerOpen = false }
                    )

                    val switchCourseId = pendingCourseSwitchWithIncense
                    if (switchCourseId != null) {
                        val nextCourse = remember(switchCourseId) { CourseCatalog.findById(switchCourseId) }
                        val activeIncenseName = remember(state.watchSession.activeIncenseSpeciesId) {
                            state.watchSession.activeIncenseSpeciesId?.let { NationalDexCatalog.lookup(it).name }
                                ?: "chosen species"
                        }
                        AlertDialog(
                            onDismissRequest = { pendingCourseSwitchWithIncense = null },
                            title = { Text("Switch Stroll Route?") },
                            text = {
                                Text(
                                    text = "Your active Route Incense for $activeIncenseName (60% encounter boost) is tied to your current route. Switching to ${nextCourse.name} will end the incense and remove its boosted rate.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        val targetId = switchCourseId
                                        pendingCourseSwitchWithIncense = null
                                        scope.launch {
                                            val updatedSession = repository.selectCourse(targetId)
                                            syncClient.syncCourse(targetId)
                                            syncClient.pushPhoneSessionToWatch(updatedSession)
                                        }
                                    }
                                ) {
                                    Text("Switch & Lose Incense")
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { pendingCourseSwitchWithIncense = null }) {
                                    Text("Stay on Route")
                                }
                            }
                        )
                    }

                    if (showWatchUpdateDialog) {
                        WatchAdbUpdateDialog(
                            state = state,
                            connectedWatchNames = connectedWatches,
                            hasBundledWatchApks = hasBundledWatchApks,
                            availableRelease = availableUpdate,
                            updateChecker = updateChecker,
                            onPersistWatchAdb = { host, paired ->
                                scope.launch { repository.recordAdbWatchInfo(host, paired) }
                            },
                            onRefreshWatchVersion = {
                                scope.launch { syncClient.requestWatchVersionInfo() }
                            },
                            onOpenReleasesPage = openReleasesBrowser,
                            onStatusBanner = { msg ->
                                scope.launch { repository.update { it.copy(lastStatusBanner = msg) } }
                            },
                            onDismiss = { showWatchUpdateDialog = false }
                        )
                    }

                    val dialogRelease = availableUpdate
                    if (showUpdateDialog && dialogRelease != null) {
                        val hasWatchPaired = connectedWatches.isNotEmpty()
                        val displayTag = AppVersionComparator.normalizeDisplayVersion(dialogRelease.tagName)
                        AlertDialog(
                            onDismissRequest = { if (!updateDownloadBusy) showUpdateDialog = false },
                            title = { Text("Update Available ($displayTag)") },
                            text = {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.verticalScroll(rememberScrollState())
                                ) {
                                    Text(
                                        text = "Installed: v${BuildConfig.VERSION_NAME}  ->  Latest: $displayTag",
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = if (hasWatchPaired) {
                                            "Connected watch detected (${connectedWatches.joinToString()}). Install the Phone APK via PackageInstaller, then use the built-in Wireless ADB updater to install Watch Face & Watch App directly over Wi-Fi."
                                        } else {
                                            "Standalone Phone Mode: download the updated Phone APK via DownloadManager and install with Android PackageInstaller, or view the release on GitHub."
                                        },
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    if (dialogRelease.notes.isNotBlank()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = dialogRelease.notes.take(800),
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    if (hasWatchPaired) {
                                        TextButton(
                                            enabled = !updateDownloadBusy,
                                            onClick = {
                                                showUpdateDialog = false
                                                showWatchUpdateDialog = true
                                            }
                                        ) {
                                            Text("Update Watch via Wireless ADB")
                                        }
                                        TextButton(
                                            enabled = !updateDownloadBusy,
                                            onClick = { openReleasesBrowser(dialogRelease.htmlUrl) }
                                        ) {
                                            Text("Open GitHub Releases")
                                        }
                                    } else if (dialogRelease.phoneApkUrl != null) {
                                        TextButton(
                                            enabled = !updateDownloadBusy,
                                            onClick = { openReleasesBrowser(dialogRelease.htmlUrl) }
                                        ) {
                                            Text("Open GitHub Releases Instead")
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                if (dialogRelease.phoneApkUrl != null) {
                                    Button(
                                        enabled = !updateDownloadBusy,
                                        onClick = { downloadAndInstallPhoneUpdate(dialogRelease) }
                                    ) {
                                        Text(if (updateDownloadBusy) "Downloading..." else "Install Phone APK")
                                    }
                                } else {
                                    Button(
                                        enabled = !updateDownloadBusy,
                                        onClick = { openReleasesBrowser(dialogRelease.htmlUrl) }
                                    ) {
                                        Text("Open GitHub Releases")
                                    }
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    enabled = !updateDownloadBusy,
                                    onClick = { showUpdateDialog = false }
                                ) {
                                    Text("Later")
                                }
                            }
                        )
                    }

                    if (state.trainerOtName.isBlank()) {
                        var otOnboardingDraft by remember { mutableStateOf("") }
                        AlertDialog(
                            onDismissRequest = {},
                            title = { Text("Set Original Trainer (OT)") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Welcome to PKWalker! Enter your Original Trainer (OT) name (max 12 characters). Existing stored companions will be tagged with this OT; future OT changes in Settings apply only to newly caught companions.",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    OutlinedTextField(
                                        value = otOnboardingDraft,
                                        onValueChange = { if (it.length <= 12) otOnboardingDraft = it },
                                        label = { Text("Trainer OT Name") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            },
                            confirmButton = {
                                Button(
                                    enabled = otOnboardingDraft.trim().isNotEmpty(),
                                    onClick = {
                                        scope.launch {
                                            repository.setInitialTrainerOt(otOnboardingDraft)
                                            syncClient.pushPhoneSessionToWatch(repository.current().watchSession)
                                        }
                                    }
                                ) {
                                    Text("Confirm OT")
                                }
                            }
                        )
                    }

                    val retroGrant = retroactiveGrantDialog
                    if (retroGrant != null) {
                        val (grantW, grantCount, wasRecovery) = retroGrant
                        AlertDialog(
                            onDismissRequest = { retroactiveGrantDialog = null },
                            title = {
                                Text(
                                    if (wasRecovery) "Achievement Watts Restored!" else "Achievement Rewards Unlocked!"
                                )
                            },
                            text = {
                                Text(
                                    text = if (wasRecovery) {
                                        "Fixed a watch-sync bug from v1.5.0 that could revert Achievement Watts. Restored +${grantW}W for $grantCount achievement(s) and locked them against future sync resets!"
                                    } else {
                                        "Achievements award Watts based on rarity. You have been retroactively credited +${grantW}W for $grantCount previously unlocked achievement(s)!"
                                    },
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            confirmButton = {
                                Button(onClick = { retroactiveGrantDialog = null }) {
                                    Text("Collect +${grantW}W!")
                                }
                            }
                        )
                    }
                }
            }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick.intValue++
    }

    override fun onPause() {
        super.onPause()
        if (::phoneStepTracker.isInitialized) {
            phoneStepTracker.flushPendingSync()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::phoneStepTracker.isInitialized) {
            phoneStepTracker.stop()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val widgetAction = intent.getStringExtra(EXTRA_WIDGET_ACTION)
        if (!widgetAction.isNullOrBlank()) {
            widgetActionChannel.trySend(widgetAction)
            intent.removeExtra(EXTRA_WIDGET_ACTION)
        }
        val action = intent.action ?: return
        if (action == Intent.ACTION_SEND) {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!sharedText.isNullOrBlank()) {
                val parsed = ShowdownCodec.parseSet(
                    text = sharedText,
                    sourceLabel = "PKForge Share",
                    defaultOt = "",
                    defaultTid = 12345,
                    defaultSid = 54321
                )
                if (parsed.isNotEmpty()) {
                    kotlinx.coroutines.MainScope().launch {
                        val cur = repository.current()
                        val stamped = if (cur.trainerOtName.isNotBlank()) {
                            parsed.map { it.copy(otName = cur.trainerOtName, otId = cur.trainerTid, otSecretId = cur.trainerSid) }
                        } else parsed
                        repository.addPokemonToBox(stamped, "Imported ${stamped.size} companions from Share!")
                        repository.recordTransferEvent(stamped)
                    }
                    return
                }
            }
            @Suppress("DEPRECATION")
            val streamUri: Uri? = intent.getParcelableExtra(Intent.EXTRA_STREAM)
            if (streamUri != null) handleImportedUri(streamUri)
        } else if (action == Intent.ACTION_VIEW) {
            intent.data?.let { handleImportedUri(it) }
        }
    }

    private fun handleImportedUri(uri: Uri) {
        lifecycleScope.launch {
            val isGameSave = withContext(Dispatchers.IO) {
                pkForgeInterop.isSupportedGameSave(uri)
            }
            if (isGameSave) {
                runCatching {
                    contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    )
                }
                linkedSaveChannel.trySend(uri.toString())
                return@launch
            }
            val res = withContext(Dispatchers.IO) {
                pkForgeInterop.importFromUri(uri)
            }
            res.onSuccess { pull ->
                if (pull.pokemon.isNotEmpty()) {
                    repository.addPokemonToBox(pull.pokemon, pull.notes)
                    repository.recordTransferEvent(pull.pokemon)
                } else {
                    repository.update { it.copy(lastStatusBanner = pull.notes) }
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                repository.update { it.copy(lastStatusBanner = "Import error: ${err.message}") }
            }
        }
    }

    private suspend fun syncHealthConnectStepsAndPush(forceBanner: Boolean) {
        val currentState = repository.current()
        val originFilter = currentState.healthConnectOriginFilter
        HealthConnectStepClient.readTodayStepsWithSources(applicationContext, originFilter)
            .onSuccess { snapshot ->
                val sourcesMap = snapshot.activeOrigins.associate { it.packageName to it.displayName }
                repository.updateDetectedHealthConnectSources(sourcesMap)
                val (updated, _) = repository.applyHealthConnectTodaySteps(snapshot.todaySteps)
                if (updated != null) {
                    val urgent = updated.syncPerformanceMode != SyncPerformanceMode.BATTERY_SAVER
                    syncClient.pushPhoneSessionToWatch(updated, urgent = urgent)
                }
                if (forceBanner) {
                    val sourceLabel = originFilter?.let { pkg ->
                        sourcesMap[pkg] ?: pkg
                    } ?: "All Sources"
                    repository.update {
                        it.copy(lastStatusBanner = "Health Connect synced ${snapshot.todaySteps} steps today ($sourceLabel).")
                    }
                }
            }
            .onFailure { err ->
                if (forceBanner) {
                    repository.update {
                        it.copy(lastStatusBanner = "Health Connect error: ${err.message}")
                    }
                }
            }
    }

    private suspend fun refreshWeatherAndSync() {
        weatherService.fetchCurrentWeather()
            .onSuccess { fetchResult ->
                val weather = fetchResult.weather
                val now = System.currentTimeMillis()
                var resultingSession = repository.current().watchSession
                repository.update { state ->
                    val chosenUnit = if (!state.watchSession.temperatureUnitManuallySet) {
                        TemperatureFormatter.defaultUnitForCountry(
                            fetchResult.countryCode ?: Locale.getDefault().country
                        )
                    } else {
                        state.watchSession.temperatureUnit
                    }
                    val formattedTemp = TemperatureFormatter.formatRounded(weather.temperatureC, chosenUnit)
                        ?: "--${chosenUnit.symbol}"
                    val nextSession = state.watchSession.copy(
                        weather = weather,
                        temperatureUnit = chosenUnit,
                        updatedAtEpochMs = now
                    )
                    resultingSession = nextSession
                    state.copy(
                        weather = weather,
                        watchSession = nextSession,
                        lastStatusBanner = "Weather synced: ${weather.condition.label} ($formattedTemp)"
                    )
                }
                syncClient.syncWeather(weather)
                syncClient.pushPhoneSessionToWatch(resultingSession)
            }
            .onFailure { err ->
                repository.update {
                    it.copy(lastStatusBanner = "Weather sync error: ${err.message}")
                }
            }
    }
}
