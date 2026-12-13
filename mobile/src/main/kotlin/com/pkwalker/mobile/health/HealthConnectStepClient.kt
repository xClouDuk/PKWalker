package com.pkwalker.mobile.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class HealthConnectAvailability {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE
}

/**
 * Reads today's deduplicated/filtered step count from Android Health Connect
 * (Google Fit, Fitbit, Samsung Health, Pixel Health, etc.) when the user selects
 * [com.pkwalker.shared.model.StepTrackingSource.HEALTH_APP].
 */
object HealthConnectStepClient {

    val REQUIRED_PERMISSIONS: Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class)
    )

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

    suspend fun readTodayStepsTotal(context: Context): Result<Long> = withContext(Dispatchers.IO) {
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
            val startOfDay = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant()
            val now = Instant.now()
            val response = client.aggregate(
                AggregateRequest(
                    metrics = setOf(StepsRecord.COUNT_TOTAL),
                    timeRangeFilter = TimeRangeFilter.between(startOfDay, now)
                )
            )
            response[StepsRecord.COUNT_TOTAL] ?: 0L
        }
    }
}
