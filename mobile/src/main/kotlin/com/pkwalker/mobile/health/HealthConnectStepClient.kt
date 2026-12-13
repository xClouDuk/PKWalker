package com.pkwalker.mobile.health

import android.content.Context
import android.os.Build
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class HealthConnectAvailability {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE
}

data class HealthConnectSourceInfo(
    val packageName: String,
    val displayName: String
)

data class HealthConnectStepSnapshot(
    val todaySteps: Long,
    val activeOrigins: List<HealthConnectSourceInfo>
)

/**
 * Reads today's deduplicated/filtered step count and contributing wearable/fitness app sources
 * from Android Health Connect (Samsung Health, Fitbit, Google Fit, Zepp, Mi Fitness, Health Sync,
 * and on-device synthetic Device Data Providers) when the user selects
 * [com.pkwalker.shared.model.StepTrackingSource.HEALTH_APP].
 */
object HealthConnectStepClient {

    val REQUIRED_PERMISSIONS: Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class)
    )

    private val rawHexTokenRegex = Regex("^[a-zA-Z]?[0-9a-fA-F]{16,}$")

    private val knownOriginNames: Map<String, String> = mapOf(
        "com.sec.android.app.shealth" to "Samsung Health",
        "com.samsung.android.service.health" to "Samsung Health Service",
        "com.fitbit.FitbitMobile" to "Fitbit / Pixel Watch",
        "com.google.android.apps.fitness" to "Google Fit",
        "com.google.android.apps.wear.companion" to "Pixel Watch",
        "com.google.android.gms" to "Google Play Services",
        "com.huami.watch.hmwatchmanager" to "Zepp (Amazfit)",
        "com.xiaomi.wearable" to "Mi Fitness (Xiaomi)",
        "com.xiaomi.hm.health" to "Zepp Life (Xiaomi)",
        "nl.appyhapps.healthsync" to "Health Sync (Garmin / Huawei)",
        "com.withings.wiscale2" to "Withings",
        "com.garmin.android.apps.connectmobile" to "Garmin Connect",
        "com.coros.coros" to "COROS",
        "com.ouraring.oura" to "Oura",
        "com.huawei.health" to "Huawei Health",
        "com.strava" to "Strava",
        "com.polar.flow" to "Polar Flow",
        "com.polar.beat" to "Polar Beat",
        "com.nike.plusgps" to "Nike Run Club",
        "com.google.android.apps.healthdata" to "Health Connect",
        "com.android.healthconnect.controller" to "Health Connect (On-Device)",
        "com.google.android.healthconnect.controller" to "Health Connect (On-Device)",
        "android" to "${Build.MODEL} (Phone Sensors)"
    )

    fun isSuspiciousRawLabel(label: String): Boolean =
        rawHexTokenRegex.matches(label.trim())

    fun isSyntheticOrHashedPackage(packageName: String): Boolean {
        val pkg = packageName.trim()
        if (pkg.isEmpty()) return true
        val lower = pkg.lowercase()
        if (lower == "android" ||
            lower.startsWith("com.android.healthconnect.") ||
            lower.startsWith("com.google.android.healthconnect.")
        ) {
            return true
        }
        val tail = pkg.substringAfterLast('.')
        return rawHexTokenRegex.matches(tail)
    }

    fun friendlySourceName(context: Context, packageName: String): String {
        knownOriginNames[packageName]?.let { return it }
        if (!isSyntheticOrHashedPackage(packageName)) {
            val appLabel = runCatching {
                val pm = context.packageManager
                val appInfo = pm.getApplicationInfo(packageName, 0)
                pm.getApplicationLabel(appInfo).toString().takeIf { it.isNotBlank() }
            }.getOrNull()
            if (appLabel != null && !isSuspiciousRawLabel(appLabel)) {
                return appLabel
            }
            val candidate = packageName.substringAfterLast('.')
                .takeIf { it.isNotBlank() && !isSuspiciousRawLabel(it) }
                ?.replaceFirstChar { it.uppercase() }
            if (candidate != null) return candidate
        }
        return fallbackSyntheticLabel(packageName, device = null)
    }

    private fun fallbackSyntheticLabel(packageName: String, device: Device?): String {
        if (device != null) {
            val manufacturer = device.manufacturer.orEmpty().trim()
            val model = device.model.orEmpty().trim()
            val combinedModel = when {
                model.isNotEmpty() && manufacturer.isNotEmpty() &&
                    model.startsWith(manufacturer, ignoreCase = true) -> model
                model.isNotEmpty() && manufacturer.isNotEmpty() -> "$manufacturer $model"
                model.isNotEmpty() -> model
                manufacturer.isNotEmpty() -> manufacturer
                else -> ""
            }
            val typeSuffix = when (device.type) {
                Device.TYPE_PHONE -> "Phone"
                Device.TYPE_WATCH -> "Watch"
                Device.TYPE_FITNESS_BAND -> "Fitness Band"
                Device.TYPE_RING -> "Smart Ring"
                else -> ""
            }
            if (combinedModel.isNotEmpty() && !isSuspiciousRawLabel(combinedModel)) {
                return if (typeSuffix.isNotEmpty() && !combinedModel.contains(typeSuffix, ignoreCase = true)) {
                    "$combinedModel ($typeSuffix)"
                } else {
                    combinedModel
                }
            }
            if (typeSuffix == "Phone") return "${Build.MODEL} (Phone)"
            if (typeSuffix.isNotEmpty()) return "Connected $typeSuffix"
        }
        val lower = packageName.lowercase()
        return when {
            lower == "android" || ".phone." in lower -> "${Build.MODEL} (Phone Sensors)"
            ".watch." in lower || ".wear." in lower -> "Connected Watch (Health Connect)"
            else -> "On-Device Steps (Health Connect)"
        }
    }

    private suspend fun resolveOriginDisplayName(
        context: Context,
        client: HealthConnectClient,
        packageName: String,
        windowStart: Instant,
        windowEnd: Instant
    ): String {
        knownOriginNames[packageName]?.let { return it }
        val synthetic = isSyntheticOrHashedPackage(packageName)
        if (!synthetic) {
            val appLabel = runCatching {
                val pm = context.packageManager
                val appInfo = pm.getApplicationInfo(packageName, 0)
                pm.getApplicationLabel(appInfo).toString().takeIf { it.isNotBlank() && !isSuspiciousRawLabel(it) }
            }.getOrNull()
            if (appLabel != null) return appLabel
        }
        // Inspect recent StepsRecord device metadata so Android 16 SPNs like
        // com.android.healthconnect.phone.j84d75bf7babd3e9681315c34e27192d4 display cleanly as device model.
        val deviceFromRecords = runCatching {
            client.readRecords(
                ReadRecordsRequest(
                    recordType = StepsRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(windowStart, windowEnd),
                    dataOriginFilter = setOf(DataOrigin(packageName)),
                    ascendingOrder = false,
                    pageSize = 5
                )
            ).records.firstNotNullOfOrNull { it.metadata.device }
        }.getOrNull()
        if (deviceFromRecords != null) {
            return fallbackSyntheticLabel(packageName, deviceFromRecords)
        }
        return friendlySourceName(context, packageName)
    }

    fun getAvailability(context: Context): HealthConnectAvailability =
        when (HealthConnectClient.getSdkStatus(context)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectAvailability.UPDATE_REQUIRED
            else -> HealthConnectAvailability.UNAVAILABLE
        }

    suspend fun hasStepsPermission(context: Context): Boolean = withContext(Dispatchers.IO) {
        if (getAvailability(context) != HealthConnectAvailability.AVAILABLE) return@withContext false
        runCatching {
            val client = HealthConnectClient.getOrCreate(context)
            client.permissionController.getGrantedPermissions().containsAll(REQUIRED_PERMISSIONS)
        }.getOrDefault(false)
    }

    suspend fun readTodayStepsTotal(context: Context): Result<Long> =
        readTodayStepsWithSources(context, originPackageFilter = null).map { it.todaySteps }

    suspend fun readTodayStepsWithSources(
        context: Context,
        originPackageFilter: String? = null
    ): Result<HealthConnectStepSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val availability = getAvailability(context)
            require(availability == HealthConnectAvailability.AVAILABLE) {
                if (availability == HealthConnectAvailability.UPDATE_REQUIRED) {
                    "Health Connect needs an update before it can sync steps."
                } else {
                    "Health Connect is not available on this device. Use Built-in Sensor instead."
                }
            }
            val client = HealthConnectClient.getOrCreate(context)
            val now = Instant.now()
            val startOfDay = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant()
            val filterSet = originPackageFilter?.takeIf { it.isNotBlank() }
                ?.let { setOf(DataOrigin(it)) }
                ?: emptySet()

            val todayResponse = client.aggregate(
                AggregateRequest(
                    metrics = setOf(StepsRecord.COUNT_TOTAL),
                    timeRangeFilter = TimeRangeFilter.between(startOfDay, now),
                    dataOriginFilter = filterSet
                )
            )

            // Discover all recent step contributors over the past 7 days even before today's first step.
            val weekStart = now.minus(7, ChronoUnit.DAYS)
            val discoveryResponse = client.aggregate(
                AggregateRequest(
                    metrics = setOf(StepsRecord.COUNT_TOTAL),
                    timeRangeFilter = TimeRangeFilter.between(weekStart, now)
                )
            )
            val rawPackages = (discoveryResponse.dataOrigins + todayResponse.dataOrigins)
                .map { it.packageName }
                .distinct()
            val origins = rawPackages.map { pkg ->
                HealthConnectSourceInfo(
                    packageName = pkg,
                    displayName = resolveOriginDisplayName(context, client, pkg, weekStart, now)
                )
            }.sortedBy { it.displayName.lowercase() }

            HealthConnectStepSnapshot(
                todaySteps = todayResponse[StepsRecord.COUNT_TOTAL] ?: 0L,
                activeOrigins = origins
            )
        }
    }
}
