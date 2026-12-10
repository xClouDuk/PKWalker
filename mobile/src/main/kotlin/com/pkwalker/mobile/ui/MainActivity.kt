package com.pkwalker.mobile.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.pkwalker.mobile.data.AppColorSchemeMode
import com.pkwalker.mobile.data.CompanionRepository
import com.pkwalker.mobile.data.CompanionState
import com.pkwalker.mobile.sync.MobileWearSyncClient
import com.pkwalker.mobile.transfer.ConsoleFtpTransferBackend
import com.pkwalker.mobile.transfer.PkForgeInteropManager
import com.pkwalker.mobile.transfer.RemoteEntryInfo
import com.pkwalker.mobile.transfer.SysBotBaseClient
import com.pkwalker.mobile.weather.OpenMeteoWeatherService
import com.pkwalker.shared.model.WalkerPokemon
import com.pkwalker.shared.model.WeatherState
import com.pkwalker.shared.sync.SendPokemonCommand
import com.pkwalker.shared.transfer.ShowdownCodec
import kotlinx.coroutines.launch

private enum class MobileTab(val label: String, val icon: ImageVector, val showInBottomBar: Boolean = true) {
    WALKER("Walker", Icons.AutoMirrored.Filled.DirectionsWalk),
    BOX("Box", Icons.Filled.Inventory2),
    PARK("PKPark", Icons.Filled.Park),
    AWARDS("Awards", Icons.Filled.EmojiEvents),
    TRANSFERS("Transfers", Icons.Filled.SwapHoriz),
    SETTINGS("Settings", Icons.Filled.Settings, showInBottomBar = false)
}

class MainActivity : ComponentActivity() {

    private lateinit var repository: CompanionRepository
    private lateinit var syncClient: MobileWearSyncClient
    private lateinit var pkForgeInterop: PkForgeInteropManager
    private lateinit var weatherService: OpenMeteoWeatherService

    private var pendingExportPokemon: WalkerPokemon? = null
    private var pendingExportBox: List<WalkerPokemon> = emptyList()
    private val resumeTick = mutableIntStateOf(0)

    private val importFileLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) handleImportedUri(uri)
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
            kotlinx.coroutines.MainScope().launch {
                val parsed = pkForgeInterop.importSpritePackFromUri(uri)
                parsed.onSuccess { map ->
                    var pushed = 0
                    map.forEach { (dexId, pngBytes) ->
                        ParkSpriteRenderer.saveCustomSpritePng(applicationContext, dexId, pngBytes)
                        if (syncClient.pushSpriteAssetToWatch(dexId, pngBytes).isSuccess) {
                            pushed++
                        }
                    }
                    repository.update {
                        it.copy(
                            importedSpriteCount = it.importedSpriteCount + map.size,
                            lastStatusBanner = "Imported ${map.size} sprites ($pushed synced to watch)."
                        )
                    }
                }.onFailure { err ->
                    repository.update { it.copy(lastStatusBanner = "Sprite import failed: ${err.message}") }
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

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        repository = CompanionRepository(applicationContext)
        syncClient = MobileWearSyncClient(applicationContext)
        pkForgeInterop = PkForgeInteropManager(applicationContext)
        weatherService = OpenMeteoWeatherService(applicationContext)

        handleIncomingIntent(intent)

        setContent {
            val state by repository.stateFlow.collectAsState(initial = CompanionState())
            val scope = rememberCoroutineScope()
            var activeTab by remember { mutableStateOf(MobileTab.WALKER) }
            var connectedWatches by remember { mutableStateOf<List<String>>(emptyList()) }
            var remoteEntries by remember { mutableStateOf<List<RemoteEntryInfo>>(emptyList()) }
            var ftpBusy by remember { mutableStateOf(false) }
            var courseDrawerOpen by remember { mutableStateOf(false) }
            val currentResumeTick by resumeTick

            // Automatically detect paired/connected Wear OS watches on startup and resume
            LaunchedEffect(currentResumeTick) {
                val names = syncClient.getConnectedWatchNames()
                connectedWatches = names
                if (names.isNotEmpty()) {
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
                            it.copy(lastStatusBanner = "No watch detected yet. Tap Check if watch is waking.")
                        } else {
                            it
                        }
                    }
                }
            }

            val useDarkTheme = when (state.appColorSchemeMode) {
                AppColorSchemeMode.DARK -> true
                AppColorSchemeMode.LIGHT -> false
                AppColorSchemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            MaterialTheme(
                colorScheme = if (useDarkTheme) darkColorScheme() else lightColorScheme()
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    // Unfolded Pixel 10 Pro Fold gets NavigationRail; folded phone gets bottom NavigationBar
                    val useNavRail = maxWidth >= 600.dp

                    Scaffold(
                        topBar = {
                            TopAppBar(
                                title = { Text("PKWalker Companion") },
                                actions = {
                                    IconButton(onClick = { activeTab = MobileTab.SETTINGS }) {
                                        Icon(Icons.Filled.Settings, contentDescription = "Settings")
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
                                NavigationRail {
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

                                Box(modifier = Modifier.weight(1f)) {
                                    when (activeTab) {
                                        MobileTab.WALKER -> WalkerDashboardScreen(
                                            state = state,
                                            connectedWatches = connectedWatches,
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
                                                    repository.update {
                                                        it.copy(theme = theme, lastStatusBanner = "Watch theme -> $theme")
                                                    }
                                                    syncClient.syncTheme(theme)
                                                }
                                            },
                                            onOpenCourseDrawer = { courseDrawerOpen = true },
                                            onToggleWeather = { enabled ->
                                                scope.launch {
                                                    if (!enabled) {
                                                        val off = WeatherState(enabled = false)
                                                        repository.update {
                                                            it.copy(weather = off, lastStatusBanner = "Weather sync turned OFF.")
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
                                            onRefreshWeather = {
                                                scope.launch { refreshWeatherAndSync() }
                                            },
                                            onRefreshWatchNodes = {
                                                scope.launch {
                                                    connectedWatches = syncClient.getConnectedWatchNames()
                                                }
                                            }
                                        )

                                        MobileTab.BOX -> PokemonBoxScreen(
                                            state = state,
                                            onSendToWatch = { mon ->
                                                scope.launch {
                                                    val cmd = SendPokemonCommand(
                                                        pokemon = mon,
                                                        courseId = state.selectedCourseId,
                                                        theme = state.theme,
                                                        weather = state.weather,
                                                        unlockAllCourses = state.unlockAllCourses
                                                    )
                                                    val res = syncClient.sendPokemonToWatch(cmd)
                                                    res.onSuccess { count ->
                                                        repository.update {
                                                            it.copy(
                                                                watchSession = it.watchSession.copy(activePokemon = mon),
                                                                lastStatusBanner = "Sent ${mon.nickname} to $count Wear OS device(s)!"
                                                            )
                                                        }
                                                        repository.recordTransferEvent(listOf(mon))
                                                    }.onFailure { err ->
                                                        repository.update {
                                                            it.copy(lastStatusBanner = "Watch send failed: ${err.message}")
                                                        }
                                                    }
                                                }
                                            },
                                            onToggleParkResident = { mon ->
                                                scope.launch { repository.toggleParkResident(mon) }
                                            },
                                            onExportPkFile = { mon ->
                                                pendingExportPokemon = mon
                                                val ext = mon.originFormat.name.lowercase().takeIf { it.startsWith("pk") } ?: "pk4"
                                                exportPkLauncher.launch("${mon.speciesName.lowercase()}.$ext")
                                            },
                                            onCopyShowdown = { mon ->
                                                val text = ShowdownCodec.formatSet(mon)
                                                val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                                                cm.setPrimaryClip(ClipData.newPlainText("Pokemon Showdown", text))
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

                                        MobileTab.PARK -> PkParkScreen(
                                            state = state,
                                            onSelectHabitat = { habId ->
                                                scope.launch { repository.setParkHabitat(habId) }
                                            },
                                            onSendToWatch = { mon ->
                                                scope.launch {
                                                    val cmd = SendPokemonCommand(
                                                        pokemon = mon,
                                                        courseId = state.selectedCourseId,
                                                        theme = state.theme,
                                                        weather = state.weather,
                                                        unlockAllCourses = state.unlockAllCourses
                                                    )
                                                    val res = syncClient.sendPokemonToWatch(cmd)
                                                    res.onSuccess { count ->
                                                        repository.update {
                                                            it.copy(
                                                                watchSession = it.watchSession.copy(activePokemon = mon),
                                                                lastStatusBanner = "Sent ${mon.nickname} from PKPark to $count watch(es)!"
                                                            )
                                                        }
                                                        repository.recordTransferEvent(listOf(mon))
                                                    }.onFailure { err ->
                                                        repository.update {
                                                            it.copy(lastStatusBanner = "Watch send failed: ${err.message}")
                                                        }
                                                    }
                                                }
                                            },
                                            onRemoveFromPark = { mon ->
                                                scope.launch { repository.toggleParkResident(mon) }
                                            },
                                            onGoToBox = { activeTab = MobileTab.BOX }
                                        )

                                        MobileTab.AWARDS -> AchievementsScreen(state = state)

                                        MobileTab.TRANSFERS -> TransfersScreen(
                                            state = state,
                                            remoteFiles = remoteEntries,
                                            ftpBusy = ftpBusy,
                                            onImportLocalFile = {
                                                importFileLauncher.launch(arrayOf("*/*"))
                                            },
                                            onExportBoxAsBank = {
                                                pendingExportBox = state.pcBox
                                                exportBankLauncher.launch("pkwalker_box.bnk")
                                            },
                                            onImportShowdownText = { raw ->
                                                scope.launch {
                                                    val mons = ShowdownCodec.parseSet(raw)
                                                    if (mons.isNotEmpty()) {
                                                        repository.addPokemonToBox(
                                                            mons,
                                                            "Imported ${mons.size} Pokemon from Showdown!"
                                                        )
                                                        repository.recordTransferEvent(mons)
                                                    } else {
                                                        repository.update {
                                                            it.copy(lastStatusBanner = "Could not recognize any Pokemon species in pasted text.")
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
                                            onToggleUnlockAllCourses = { enabled ->
                                                scope.launch {
                                                    repository.update {
                                                        it.copy(
                                                            unlockAllCourses = enabled,
                                                            lastStatusBanner = if (enabled) "All 32 routes unlocked!" else "Standard route unlocks active."
                                                        )
                                                    }
                                                    syncClient.syncUnlockAllCourses(enabled)
                                                }
                                            },
                                            onImportSpritePack = {
                                                importSpriteLauncher.launch(arrayOf("image/png", "application/zip", "*/*"))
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
                            scope.launch {
                                val course = com.pkwalker.shared.catalog.CourseCatalog.findById(courseId)
                                repository.update {
                                    it.copy(selectedCourseId = courseId, lastStatusBanner = "Route -> ${course.name}")
                                }
                                syncClient.syncCourse(courseId)
                            }
                        },
                        onDismiss = { courseDrawerOpen = false }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick.intValue++
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action ?: return
        if (action == Intent.ACTION_SEND) {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!sharedText.isNullOrBlank()) {
                val parsed = ShowdownCodec.parseSet(sharedText, sourceLabel = "PKForge Share")
                if (parsed.isNotEmpty()) {
                    kotlinx.coroutines.MainScope().launch {
                        repository.addPokemonToBox(parsed, "Imported ${parsed.size} Pokemon from Share!")
                        repository.recordTransferEvent(parsed)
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
        kotlinx.coroutines.MainScope().launch {
            pkForgeInterop.importFromUri(uri)
                .onSuccess { pull ->
                    if (pull.pokemon.isNotEmpty()) {
                        repository.addPokemonToBox(pull.pokemon, pull.notes)
                        repository.recordTransferEvent(pull.pokemon)
                    } else {
                        repository.update { it.copy(lastStatusBanner = pull.notes) }
                    }
                }
                .onFailure { err ->
                    repository.update { it.copy(lastStatusBanner = "Import error: ${err.message}") }
                }
        }
    }

    private suspend fun refreshWeatherAndSync() {
        weatherService.fetchCurrentWeather()
            .onSuccess { weather ->
                repository.update {
                    it.copy(
                        weather = weather,
                        lastStatusBanner = "Weather synced: ${weather.condition.label} (${weather.temperatureC}\u00B0C)"
                    )
                }
                syncClient.syncWeather(weather)
            }
            .onFailure { err ->
                repository.update {
                    it.copy(lastStatusBanner = "Weather sync error: ${err.message}")
                }
            }
    }
}
