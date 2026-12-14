package com.pkwalker.mobile.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pkwalker.mobile.BuildConfig
import com.pkwalker.mobile.adb.AdbDiscoveredEndpoint
import com.pkwalker.mobile.adb.WatchWirelessAdbInstaller
import com.pkwalker.mobile.data.CompanionState
import com.pkwalker.mobile.update.BundledWatchApkHelper
import com.pkwalker.mobile.update.GitHubUpdateChecker
import com.pkwalker.mobile.update.ReleaseInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WatchAdbUpdateDialog(
    state: CompanionState,
    connectedWatchNames: List<String>,
    hasBundledWatchApks: Boolean,
    availableRelease: ReleaseInfo?,
    updateChecker: GitHubUpdateChecker,
    onPersistWatchAdb: (host: String, paired: Boolean) -> Unit,
    onRefreshWatchVersion: () -> Unit,
    onOpenReleasesPage: (String) -> Unit,
    onStatusBanner: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var hostText by remember(state.lastAdbWatchHost) { mutableStateOf(state.lastAdbWatchHost) }
    var connectPortText by remember { mutableStateOf("") }
    var pairingPortText by remember { mutableStateOf("") }
    var pairingCodeText by remember { mutableStateOf("") }
    var pairSectionExpanded by remember(state.adbWatchPaired) { mutableStateOf(!state.adbWatchPaired) }
    var scanTrigger by remember { mutableIntStateOf(0) }
    var activeJob by remember { mutableStateOf<Job?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isErrorStatus by remember { mutableStateOf(false) }

    val discoveredEndpoints = remember { mutableStateListOf<AdbDiscoveredEndpoint>() }

    DisposableEffect(scanTrigger) {
        discoveredEndpoints.clear()
        val stopDiscovery = WatchWirelessAdbInstaller.discoverWatchEndpoints(context) { endpoint ->
            scope.launch {
                val existingIdx = discoveredEndpoints.indexOfFirst {
                    it.host == endpoint.host && it.port == endpoint.port && it.isPairing == endpoint.isPairing
                }
                if (existingIdx < 0) {
                    discoveredEndpoints.add(endpoint)
                }
                if (hostText.isBlank()) hostText = endpoint.host
                if (!endpoint.isPairing && connectPortText.isBlank()) {
                    connectPortText = endpoint.port.toString()
                } else if (endpoint.isPairing && pairingPortText.isBlank()) {
                    pairingPortText = endpoint.port.toString()
                }
            }
        }
        onDispose { stopDiscovery() }
    }

    val isBusy = activeJob?.isActive == true
    val targetVersionLabel = availableRelease?.tagName ?: "v${BuildConfig.VERSION_NAME}"

    fun cancelActiveOperation() {
        activeJob?.cancel()
        activeJob = null
        isErrorStatus = false
        statusMessage = "Cancelled. Adjust fields and try again anytime."
    }

    AlertDialog(
        onDismissRequest = {
            cancelActiveOperation()
            onDismiss()
        },
        title = {
            Text("Update Watch via Wireless ADB")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val wInfo = state.watchVersionInfo
                Text(
                    text = buildString {
                        append("Phone: v${BuildConfig.VERSION_NAME}")
                        if (wInfo != null) {
                            append(" • Watch App: v${wInfo.watchAppVersionName}")
                            wInfo.watchFaceVersionName?.let { append(" • Face: v$it") }
                        } else if (connectedWatchNames.isNotEmpty()) {
                            append(" • Watch: ${connectedWatchNames.joinToString()} (older build)")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )

                Text(
                    text = "Wear OS blocks silent app installs over Bluetooth, so PKWalker includes a built-in Wireless ADB client. Turn on Wireless debugging on your watch temporarily (both devices on the same Wi-Fi), install both APKs, then turn it back OFF.",
                    style = MaterialTheme.typography.bodySmall
                )

                // Discovered endpoints card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (discoveredEndpoints.isEmpty()) {
                                    "Scanning Wi-Fi for watch..."
                                } else {
                                    "Discovered on Wi-Fi (${discoveredEndpoints.size})"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            TextButton(
                                enabled = !isBusy,
                                onClick = { scanTrigger++ }
                            ) {
                                Text("Rescan")
                            }
                        }
                        if (discoveredEndpoints.isEmpty()) {
                            Text(
                                text = "Enable Developer options -> Wireless debugging on your watch, or type IP & port below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                discoveredEndpoints.forEach { ep ->
                                    val selected = hostText.trim() == ep.host && (
                                        (!ep.isPairing && connectPortText.trim() == ep.port.toString()) ||
                                            (ep.isPairing && pairingPortText.trim() == ep.port.toString())
                                        )
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            hostText = ep.host
                                            if (ep.isPairing) {
                                                pairingPortText = ep.port.toString()
                                                pairSectionExpanded = true
                                            } else {
                                                connectPortText = ep.port.toString()
                                            }
                                        },
                                        label = {
                                            Text(
                                                if (ep.isPairing) {
                                                    "Pair ${ep.host}:${ep.port}"
                                                } else {
                                                    "Watch ${ep.host}:${ep.port}"
                                                }
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Step 1: One-Time Pair Watch (Collapsible once paired)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { pairSectionExpanded = !pairSectionExpanded }
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (state.adbWatchPaired) {
                                        "Step 1: Pair Watch (Already Paired)"
                                    } else {
                                        "Step 1: Pair Watch (First Time)"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "On watch: Wireless debugging -> Pair new device",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = if (pairSectionExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = null
                            )
                        }
                        AnimatedVisibility(visible = pairSectionExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HorizontalDivider()
                                OutlinedTextField(
                                    value = hostText,
                                    onValueChange = { hostText = it },
                                    label = { Text("Watch Wi-Fi IP") },
                                    singleLine = true,
                                    enabled = !isBusy,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = pairingPortText,
                                        onValueChange = { pairingPortText = it.filter(Char::isDigit).take(5) },
                                        label = { Text("Pair Port") },
                                        singleLine = true,
                                        enabled = !isBusy,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = pairingCodeText,
                                        onValueChange = { pairingCodeText = it.filter(Char::isDigit).take(6) },
                                        label = { Text("6-Digit Code") },
                                        singleLine = true,
                                        enabled = !isBusy,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                OutlinedButton(
                                    enabled = !isBusy,
                                    onClick = {
                                        val pPort = pairingPortText.toIntOrNull() ?: 0
                                        isErrorStatus = false
                                        statusMessage = "Pairing with ${hostText.trim()}:$pPort..."
                                        activeJob = scope.launch {
                                            try {
                                                WatchWirelessAdbInstaller.pairWatch(
                                                    context = context,
                                                    host = hostText,
                                                    pairingPort = pPort,
                                                    pairingCode = pairingCodeText
                                                ).onSuccess {
                                                    onPersistWatchAdb(hostText.trim(), true)
                                                    isErrorStatus = false
                                                    statusMessage = "Paired cleanly! Now verify the Connect Port below and tap Install."
                                                    pairSectionExpanded = false
                                                    scanTrigger++
                                                }.onFailure { err ->
                                                    isErrorStatus = true
                                                    statusMessage = err.message ?: "Pairing failed."
                                                }
                                            } catch (_: CancellationException) {
                                                isErrorStatus = false
                                                statusMessage = "Pairing cancelled."
                                            } finally {
                                                activeJob = null
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Pair Watch")
                                }
                            }
                        }
                    }
                }

                // Step 2: Install Watch Face & Watch App
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Step 2: Install Watch Face & App ($targetVersionLabel)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = hostText,
                                onValueChange = { hostText = it },
                                label = { Text("Watch Wi-Fi IP") },
                                singleLine = true,
                                enabled = !isBusy,
                                modifier = Modifier.weight(1.4f)
                            )
                            OutlinedTextField(
                                value = connectPortText,
                                onValueChange = { connectPortText = it.filter(Char::isDigit).take(5) },
                                label = { Text("ADB Port") },
                                singleLine = true,
                                enabled = !isBusy,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Button(
                            enabled = !isBusy && (hasBundledWatchApks || (availableRelease?.watchAppApkUrl != null && availableRelease.watchFaceApkUrl != null)),
                            onClick = {
                                val cPort = connectPortText.toIntOrNull() ?: 0
                                isErrorStatus = false
                                statusMessage = "Preparing Watch Face & Watch App APKs..."
                                activeJob = scope.launch {
                                    try {
                                        val apksToInstall = mutableListOf<Pair<String, java.io.File>>()
                                        if (hasBundledWatchApks) {
                                            val faceFile = BundledWatchApkHelper.extractBundledApk(
                                                context,
                                                BundledWatchApkHelper.ASSET_WATCH_FACE,
                                                BundledWatchApkHelper.WATCH_FACE_FILE
                                            ).getOrThrow()
                                            val appFile = BundledWatchApkHelper.extractBundledApk(
                                                context,
                                                BundledWatchApkHelper.ASSET_WATCH_APP,
                                                BundledWatchApkHelper.WATCH_APP_FILE
                                            ).getOrThrow()
                                            apksToInstall += "Watch Face" to faceFile
                                            apksToInstall += "Watch App" to appFile
                                        } else {
                                            val rel = availableRelease ?: error("No watch APKs available.")
                                            rel.watchFaceApkUrl?.let { url ->
                                                statusMessage = "Downloading Watch Face APK..."
                                                val f = updateChecker.downloadApkViaDownloadManager(
                                                    context, url, "PKWalker-${rel.tagName}-watch-face.apk", "Watch Face"
                                                ).getOrThrow()
                                                apksToInstall += "Watch Face" to f
                                            }
                                            rel.watchAppApkUrl?.let { url ->
                                                statusMessage = "Downloading Watch App APK..."
                                                val f = updateChecker.downloadApkViaDownloadManager(
                                                    context, url, "PKWalker-${rel.tagName}-watch-app.apk", "Watch App"
                                                ).getOrThrow()
                                                apksToInstall += "Watch App" to f
                                            }
                                        }

                                        WatchWirelessAdbInstaller.installApksOverWirelessAdb(
                                            context = context,
                                            host = hostText,
                                            connectPort = cPort,
                                            apks = apksToInstall,
                                            onProgress = { msg ->
                                                scope.launch {
                                                    isErrorStatus = false
                                                    statusMessage = msg
                                                }
                                            }
                                        ).onSuccess { summary ->
                                            onPersistWatchAdb(hostText.trim(), true)
                                            onRefreshWatchVersion()
                                            isErrorStatus = false
                                            statusMessage = "Updated! ($summary). You can turn Wireless debugging back OFF on your watch."
                                            onStatusBanner("Watch updated via Wireless ADB ($summary)!")
                                        }.onFailure { err ->
                                            isErrorStatus = true
                                            statusMessage = err.message ?: "Watch install failed."
                                        }
                                    } catch (_: CancellationException) {
                                        isErrorStatus = false
                                        statusMessage = "Watch install cancelled."
                                    } catch (err: Exception) {
                                        isErrorStatus = true
                                        statusMessage = err.message ?: "Could not prepare APKs."
                                    } finally {
                                        activeJob = null
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (isBusy) "Installing..." else "Install Watch Face & App ($targetVersionLabel)",
                                maxLines = 1
                            )
                        }
                    }
                }

                if (!statusMessage.isNullOrBlank()) {
                    Surface(
                        color = if (isErrorStatus) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isErrorStatus) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                TextButton(
                    enabled = !isBusy,
                    onClick = { onOpenReleasesPage(availableRelease?.htmlUrl ?: GitHubUpdateChecker.RELEASES_PAGE_URL) }
                ) {
                    Text("Open GitHub Releases (Manual APKs)")
                }
            }
        },
        confirmButton = {
            if (isBusy) {
                OutlinedButton(onClick = { cancelActiveOperation() }) {
                    Text("Cancel")
                }
            }
        },
        dismissButton = {
            Row {
                Spacer(Modifier.width(4.dp))
                TextButton(onClick = {
                    cancelActiveOperation()
                    onDismiss()
                }) {
                    Text("Close")
                }
            }
        }
    )
}
