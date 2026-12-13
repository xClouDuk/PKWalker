package com.pkwalker.shared.engine

/**
 * Outcome of comparing a new cumulative hardware step counter reading against the persisted baseline.
 */
data class StepDeltaOutcome(
    val deltaSteps: Int,
    val newBaselineReading: Long,
    val newBootCount: Int,
    val newTimestampMs: Long,
    val rebaselined: Boolean = false
)

/**
 * Guards hardware `TYPE_STEP_COUNTER` step deltas against:
 * 1. Out-of-order FIFO burst events on wake (never mistaken for a reboot when `BOOT_COUNT` matches).
 * 2. First-run / upgrade re-baselining from pre-boot-count releases.
 * 3. Implausible shake/batch spikes over short intervals via an elapsed-time step-rate ceiling.
 */
object StepCounterDeltaCalculator {

    const val MAX_STEPS_PER_SECOND = 5
    const val MIN_BURST_ALLOWANCE = 60
    const val MAX_SINGLE_DELTA = 20_000

    fun computeDelta(
        previousReading: Long,
        currentReading: Long,
        previousBootCount: Int,
        currentBootCount: Int,
        previousTimestampMs: Long,
        nowMs: Long
    ): StepDeltaOutcome {
        if (currentReading < 0L) {
            return StepDeltaOutcome(0, previousReading, previousBootCount, previousTimestampMs)
        }

        // First baseline OR upgrade from an earlier build where the reading dropped/reset before BOOT_COUNT existed.
        if (previousReading < 0L ||
            (previousBootCount < 0 && currentBootCount >= 0 && currentReading < previousReading)
        ) {
            return StepDeltaOutcome(
                deltaSteps = 0,
                newBaselineReading = currentReading,
                newBootCount = currentBootCount,
                newTimestampMs = nowMs,
                rebaselined = true
            )
        }

        val plausibleMax: Int = if (previousTimestampMs > 0L && nowMs >= previousTimestampMs) {
            val elapsedSec = ((nowMs - previousTimestampMs) / 1000L).coerceAtLeast(1L)
            (elapsedSec * MAX_STEPS_PER_SECOND)
                .coerceIn(MIN_BURST_ALLOWANCE.toLong(), MAX_SINGLE_DELTA.toLong())
                .toInt()
        } else {
            MAX_SINGLE_DELTA
        }

        // Genuine device reboot: Android's BOOT_COUNT incremented since last persisted reading.
        if (previousBootCount >= 0 && currentBootCount >= 0 && currentBootCount != previousBootCount) {
            val rebootDelta = currentReading
                .coerceAtMost(plausibleMax.toLong())
                .toInt()
                .coerceAtLeast(0)
            return StepDeltaOutcome(
                deltaSteps = rebootDelta,
                newBaselineReading = currentReading,
                newBootCount = currentBootCount,
                newTimestampMs = nowMs,
                rebaselined = true
            )
        }

        // Same boot session (or boot count unavailable): counter MUST only increase monotonically.
        // Out-of-order FIFO events or duplicates must NEVER be treated as a reboot.
        if (currentReading <= previousReading) {
            return StepDeltaOutcome(0, previousReading, previousBootCount, previousTimestampMs)
        }

        val rawDelta = currentReading - previousReading
        val clampedDelta = rawDelta.coerceAtMost(plausibleMax.toLong()).toInt()
        return StepDeltaOutcome(
            deltaSteps = clampedDelta,
            newBaselineReading = currentReading,
            newBootCount = currentBootCount,
            newTimestampMs = nowMs,
            rebaselined = false
        )
    }
}
