package com.pkwalker.shared.engine

/**
 * Outcome of comparing a reported daily step total from a system Health provider
 * (Wear OS Health Services `STEPS_DAILY` or Android Health Connect `StepsRecord`)
 * against the last synced daily total.
 */
data class HealthDailyStepOutcome(
    val deltaSteps: Int,
    val newHealthDailySteps: Int,
    val newHealthEpochDay: Long,
    val newTotalStepsToday: Int
)

/**
 * Deduplicates daily step totals reported independently by Wear OS Health Services and
 * Android Health Connect so Watch + Phone never double-count the same steps and never
 * dump pre-existing daily steps as new stroll steps when switching to Health App mode.
 */
object HealthDailyStepCalculator {

    const val MAX_SINGLE_DELTA = 20_000

    fun computeDelta(
        previousHealthDailySteps: Int,
        previousHealthEpochDay: Long,
        reportedDailySteps: Int,
        todayEpochDay: Long
    ): HealthDailyStepOutcome {
        val safeReported = reportedDailySteps.coerceAtLeast(0)

        // First baseline after enabling Health App mode (or upgrading): anchor today without dumping earlier steps.
        if (previousHealthDailySteps < 0 || previousHealthEpochDay <= 0L) {
            return HealthDailyStepOutcome(
                deltaSteps = 0,
                newHealthDailySteps = safeReported,
                newHealthEpochDay = todayEpochDay,
                newTotalStepsToday = safeReported
            )
        }

        // Ignore stale reports from an earlier calendar day.
        if (todayEpochDay < previousHealthEpochDay) {
            return HealthDailyStepOutcome(
                deltaSteps = 0,
                newHealthDailySteps = previousHealthDailySteps,
                newHealthEpochDay = previousHealthEpochDay,
                newTotalStepsToday = previousHealthDailySteps
            )
        }

        // New day rolled over -> credit today's accumulated health steps cleanly.
        if (todayEpochDay > previousHealthEpochDay) {
            val newDayDelta = safeReported.coerceIn(0, MAX_SINGLE_DELTA)
            return HealthDailyStepOutcome(
                deltaSteps = newDayDelta,
                newHealthDailySteps = safeReported,
                newHealthEpochDay = todayEpochDay,
                newTotalStepsToday = safeReported
            )
        }

        // Same day: strictly monotonic so overlapping Watch Health Services + Phone Health Connect never double-count.
        if (safeReported <= previousHealthDailySteps) {
            return HealthDailyStepOutcome(
                deltaSteps = 0,
                newHealthDailySteps = previousHealthDailySteps,
                newHealthEpochDay = previousHealthEpochDay,
                newTotalStepsToday = previousHealthDailySteps
            )
        }

        val delta = (safeReported - previousHealthDailySteps).coerceIn(0, MAX_SINGLE_DELTA)
        return HealthDailyStepOutcome(
            deltaSteps = delta,
            newHealthDailySteps = safeReported,
            newHealthEpochDay = todayEpochDay,
            newTotalStepsToday = safeReported
        )
    }
}
