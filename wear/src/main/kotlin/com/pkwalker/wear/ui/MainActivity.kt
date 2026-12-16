package com.pkwalker.wear.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.wear.ambient.AmbientLifecycleObserver
import androidx.lifecycle.lifecycleScope
import com.pkwalker.shared.engine.DowsingStartResult
import com.pkwalker.shared.engine.DowsingState
import com.pkwalker.shared.engine.PkWalkerEngine
import com.pkwalker.shared.engine.PokeRadarBattleState
import com.pkwalker.shared.engine.RadarStartResult
import com.pkwalker.shared.engine.WakeGiftResult
import com.pkwalker.shared.model.StepTrackingSource
import com.pkwalker.shared.model.StrollSession
import com.pkwalker.wear.BuildConfig
import com.pkwalker.wear.data.WearSessionRepository
import com.pkwalker.wear.sensors.HealthServicesStepTracker
import com.pkwalker.wear.sensors.WatchHardwareStepReader
import com.pkwalker.wear.sync.WearDataLayerClient
import com.pkwalker.wear.ui.theme.PkWalkerWearTheme
import com.pkwalker.wear.update.WatchApkInstaller
import kotlinx.coroutines.launch

enum class WearRoute {
    HOME, RADAR, DOWSING, BAG, SETTINGS
}

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_START_ROUTE = "pkwalker_start_route"
    }

    private lateinit var repository: WearSessionRepository
    private lateinit var syncClient: WearDataLayerClient
    private lateinit var stepTracker: HealthServicesStepTracker

    private var isAmbientState = mutableStateOf(false)
    private var requestedRouteState = mutableStateOf<WearRoute?>(null)

    private val ambientObserver = AmbientLifecycleObserver(
        this,
        object : AmbientLifecycleObserver.AmbientLifecycleCallback {
            override fun onEnterAmbient(ambientDetails: AmbientLifecycleObserver.AmbientDetails) {
                isAmbientState.value = true
            }

            override fun onExitAmbient() {
                isAmbientState.value = false
            }
        }
    )

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            stepTracker.register()
            lifecycleScope.launch {
                val current = repository.currentSession()
                if (current.stepTrackingSource == StepTrackingSource.BUILT_IN_SENSOR) {
                    stepTracker.startForegroundLiveTracking()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycle.addObserver(ambientObserver)

        repository = WearSessionRepository(applicationContext)
        syncClient = WearDataLayerClient(applicationContext)
        stepTracker = HealthServicesStepTracker(applicationContext, repository)

        ensureActivityPermission()
        consumeRouteIntent(intent)

        setContent {
            val session by repository.sessionFlow.collectAsState(initial = StrollSession())
            val isAmbient by isAmbientState
            val pendingDeepLink by requestedRouteState
            val scope = rememberCoroutineScope()

            var route by remember { mutableStateOf(WearRoute.HOME) }
            var radarBattle by remember { mutableStateOf<PokeRadarBattleState?>(null) }
            var radarError by remember { mutableStateOf<String?>(null) }
            var dowsingState by remember { mutableStateOf<DowsingState?>(null) }
            var dowsingError by remember { mutableStateOf<String?>(null) }
            var giftReveal by remember { mutableStateOf<WakeGiftResult?>(null) }

            LaunchedEffect(Unit) {
                syncClient.pushVersionInfoToPhone(WatchApkInstaller.collectVersionInfo(applicationContext))
            }

            LaunchedEffect(session.stepTrackingSource) {
                if (session.stepTrackingSource == StepTrackingSource.HEALTH_APP) {
                    stepTracker.stopForegroundLiveTracking()
                } else if (WatchHardwareStepReader.hasActivityPermission(this@MainActivity)) {
                    stepTracker.startForegroundLiveTracking()
                }
            }

            suspend fun launchRadar() {
                route = WearRoute.RADAR
                radarBattle = null
                radarError = null
                when (val res = repository.startRadar()) {
                    is RadarStartResult.Ready -> radarBattle = res.battle
                    is RadarStartResult.Unavailable -> radarError = res.reason
                }
            }

            suspend fun launchDowsing() {
                route = WearRoute.DOWSING
                dowsingState = null
                dowsingError = null
                when (val res = repository.startDowsing()) {
                    is DowsingStartResult.Ready -> dowsingState = res.state
                    is DowsingStartResult.Unavailable -> dowsingError = res.reason
                }
            }

            LaunchedEffect(pendingDeepLink) {
                val target = pendingDeepLink ?: return@LaunchedEffect
                requestedRouteState.value = null
                // Launch on composition scope so clearing requestedRouteState does not cancel the coroutine!
                scope.launch {
                    when (target) {
                        WearRoute.RADAR -> runCatching { launchRadar() }
                            .onFailure { radarError = "Radar error: ${it.message}" }
                        WearRoute.DOWSING -> runCatching { launchDowsing() }
                            .onFailure { dowsingError = "Dowsing error: ${it.message}" }
                        WearRoute.BAG -> route = WearRoute.BAG
                        WearRoute.SETTINGS -> route = WearRoute.SETTINGS
                        WearRoute.HOME -> route = WearRoute.HOME
                    }
                }
            }

            PkWalkerWearTheme(theme = session.theme, isAmbient = isAmbient) {
                when (if (isAmbient) WearRoute.HOME else route) {
                    WearRoute.HOME -> StrollHomeScreen(
                        session = session,
                        isAmbient = isAmbient,
                        onCheckPartner = {
                            scope.launch {
                                val gift = repository.checkWakeGift()
                                if (gift is WakeGiftResult.ItemGift || gift is WakeGiftResult.WattsGift) {
                                    giftReveal = gift
                                }
                                syncClient.pushSessionToPhone(gift.session)
                                syncClient.pushAchievementsToPhone(repository.currentAchievementPayload())
                            }
                        },
                        onOpenRadar = { scope.launch { launchRadar() } },
                        onOpenDowsing = { scope.launch { launchDowsing() } },
                        onOpenBag = { route = WearRoute.BAG },
                        onOpenSettings = { route = WearRoute.SETTINGS }
                    )

                    WearRoute.RADAR -> PokeRadarScreen(
                        session = session,
                        battle = radarBattle,
                        errorMessage = radarError,
                        onAction = { action ->
                            val current = radarBattle ?: return@PokeRadarScreen
                            radarBattle = repository.stepRadarBattle(current, action)
                        },
                        onFinish = {
                            val finished = radarBattle
                            scope.launch {
                                if (finished != null) {
                                    val next = repository.resolveRadarCapture(finished)
                                    syncClient.pushSessionToPhone(next)
                                    syncClient.pushAchievementsToPhone(repository.currentAchievementPayload())
                                }
                                route = WearRoute.HOME
                            }
                        }
                    )

                    WearRoute.DOWSING -> DowsingScreen(
                        session = session,
                        state = dowsingState,
                        errorMessage = dowsingError,
                        onPickPatch = { idx ->
                            val current = dowsingState ?: return@DowsingScreen
                            dowsingState = PkWalkerEngine.probeDowsingPatch(current, idx)
                        },
                        onFinish = {
                            val finished = dowsingState
                            scope.launch {
                                if (finished != null) {
                                    val next = repository.finishDowsing(finished)
                                    syncClient.pushSessionToPhone(next)
                                    syncClient.pushAchievementsToPhone(repository.currentAchievementPayload())
                                }
                                route = WearRoute.HOME
                            }
                        }
                    )

                    WearRoute.BAG -> BagAndCourseScreen(
                        session = session,
                        onSelectCourse = { id ->
                            scope.launch {
                                repository.setCourse(id)
                                syncClient.pushSessionToPhone(repository.currentSession())
                            }
                        },
                        onReturnStrollToPhone = {
                            scope.launch {
                                val payload = repository.prepareReturnStrollPayload()
                                syncClient.sendReturnStrollToPhone(payload)
                                syncClient.pushSessionToPhone(repository.currentSession())
                                syncClient.pushAchievementsToPhone(repository.currentAchievementPayload())
                                route = WearRoute.HOME
                            }
                        },
                        onOpenSettings = { route = WearRoute.SETTINGS },
                        onBack = { route = WearRoute.HOME }
                    )

                    WearRoute.SETTINGS -> WearSettingsScreen(
                        session = session,
                        onToggleTheme = { theme ->
                            scope.launch {
                                repository.setTheme(theme)
                                syncClient.pushSessionToPhone(repository.currentSession())
                            }
                        },
                        onToggleUncappedXp = { uncapped ->
                            scope.launch { repository.toggleUncappedXp(uncapped) }
                        },
                        onToggleWatchFaceDailySteps = { showDaily ->
                            scope.launch {
                                repository.setShowDailyStepsOnWatchFace(showDaily)
                                syncClient.pushSessionToPhone(repository.currentSession())
                            }
                        },
                        onToggleTemperatureUnit = { unit ->
                            scope.launch {
                                val updated = repository.setTemperatureUnit(unit)
                                syncClient.pushSessionToPhone(updated)
                            }
                        },
                        onToggleSyncPerformanceMode = { mode ->
                            scope.launch {
                                val updated = repository.setSyncPerformanceMode(mode)
                                syncClient.pushSessionToPhone(updated, urgent = true)
                            }
                        },
                        onToggleStepTrackingSource = { source ->
                            scope.launch {
                                val updated = repository.setStepTrackingSource(source)
                                syncClient.pushSessionToPhone(updated, urgent = true)
                            }
                        },
                        onAddTestSteps = {
                            if (BuildConfig.DEBUG) {
                                scope.launch {
                                    val updated = repository.addTestSteps(100)
                                    syncClient.pushSessionToPhone(updated)
                                    syncClient.pushAchievementsToPhone(repository.currentAchievementPayload())
                                }
                            }
                        },
                        onBack = { route = WearRoute.HOME }
                    )
                }
                val activeGift = giftReveal
                if (!isAmbient && activeGift != null && route == WearRoute.HOME) {
                    WatchGiftRevealOverlay(
                        session = session,
                        gift = activeGift,
                        onDismiss = { giftReveal = null }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (WatchHardwareStepReader.hasActivityPermission(this)) {
            stepTracker.register()
        }
        lifecycleScope.launch {
            runCatching {
                val current = repository.currentSession()
                if (current.stepTrackingSource == StepTrackingSource.BUILT_IN_SENSOR &&
                    WatchHardwareStepReader.hasActivityPermission(this@MainActivity)
                ) {
                    stepTracker.startForegroundLiveTracking()
                    WatchHardwareStepReader.syncStepsNow(applicationContext, repository, syncClient)
                }
                val gift = repository.checkWakeGift()
                syncClient.pushSessionToPhone(gift.session)
                syncClient.pushAchievementsToPhone(repository.currentAchievementPayload())
            }
        }
    }

    override fun onPause() {
        super.onPause()
        stepTracker.flushPendingSync()
        stepTracker.stopForegroundLiveTracking()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::stepTracker.isInitialized) {
            stepTracker.stopForegroundLiveTracking()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeRouteIntent(intent)
    }

    private fun consumeRouteIntent(intent: Intent?) {
        val raw = intent?.getStringExtra(EXTRA_START_ROUTE) ?: return
        val parsed = runCatching { WearRoute.valueOf(raw) }.getOrNull() ?: return
        requestedRouteState.value = parsed
    }

    private fun ensureActivityPermission() {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACTIVITY_RECOGNITION
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            stepTracker.register()
        } else {
            permissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
        }
    }
}
