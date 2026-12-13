package com.pkwalker.shared.engine

import com.pkwalker.shared.model.StepTrackingSource
import com.pkwalker.shared.model.StrollSession
import com.pkwalker.shared.model.SyncPerformanceMode
import org.junit.Assert.assertEquals
import org.junit.Test

class HealthDailyStepCalculatorTest {

    @Test
    fun `initial baseline anchors health total without dumping earlier daily steps`() {
        val outcome = HealthDailyStepCalculator.computeDelta(
            previousHealthDailySteps = -1,
            previousHealthEpochDay = 0L,
            reportedDailySteps = 2_450,
            todayEpochDay = 20_500L
        )
        assertEquals(0, outcome.deltaSteps)
        assertEquals(2_450, outcome.newHealthDailySteps)
        assertEquals(20_500L, outcome.newHealthEpochDay)
        assertEquals(2_450, outcome.newTotalStepsToday)
    }

    @Test
    fun `same day forward progress credits exact delta and deduplicates overlapping reports`() {
        val forward = HealthDailyStepCalculator.computeDelta(
            previousHealthDailySteps = 2_450,
            previousHealthEpochDay = 20_500L,
            reportedDailySteps = 2_610,
            todayEpochDay = 20_500L
        )
        assertEquals(160, forward.deltaSteps)
        assertEquals(2_610, forward.newHealthDailySteps)

        val overlapping = HealthDailyStepCalculator.computeDelta(
            previousHealthDailySteps = 2_610,
            previousHealthEpochDay = 20_500L,
            reportedDailySteps = 2_590,
            todayEpochDay = 20_500L
        )
        assertEquals(0, overlapping.deltaSteps)
        assertEquals(2_610, overlapping.newHealthDailySteps)
    }

    @Test
    fun `midnight rollover credits new day steps cleanly`() {
        val rollover = HealthDailyStepCalculator.computeDelta(
            previousHealthDailySteps = 5_100,
            previousHealthEpochDay = 20_500L,
            reportedDailySteps = 85,
            todayEpochDay = 20_501L
        )
        assertEquals(85, rollover.deltaSteps)
        assertEquals(85, rollover.newHealthDailySteps)
        assertEquals(20_501L, rollover.newHealthEpochDay)
    }

    @Test
    fun `mergeSyncedSession preserves higher health daily steps and propagates modes`() {
        val local = StrollSession(
            syncPerformanceMode = SyncPerformanceMode.BALANCED_RESPONSIVE,
            stepTrackingSource = StepTrackingSource.BUILT_IN_SENSOR,
            lastHealthDailySteps = 3_100,
            lastHealthEpochDay = 20_500L,
            updatedAtEpochMs = 1_000L
        )
        val incoming = StrollSession(
            syncPerformanceMode = SyncPerformanceMode.BATTERY_SAVER,
            stepTrackingSource = StepTrackingSource.HEALTH_APP,
            lastHealthDailySteps = 2_900,
            lastHealthEpochDay = 20_500L,
            updatedAtEpochMs = 2_000L
        )
        val merged = PkWalkerEngine.mergeSyncedSession(local, incoming)
        assertEquals(SyncPerformanceMode.BATTERY_SAVER, merged.syncPerformanceMode)
        assertEquals(StepTrackingSource.HEALTH_APP, merged.stepTrackingSource)
        assertEquals(3_100, merged.lastHealthDailySteps)
        assertEquals(20_500L, merged.lastHealthEpochDay)
    }
}
