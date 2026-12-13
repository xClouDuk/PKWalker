package com.pkwalker.shared.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StepCounterDeltaCalculatorTest {

    @Test
    fun `initial baseline and upgrade rebaseline yield zero phantom steps`() {
        val initial = StepCounterDeltaCalculator.computeDelta(
            previousReading = -1L,
            currentReading = 6_450L,
            previousBootCount = -1,
            currentBootCount = 12,
            previousTimestampMs = 0L,
            nowMs = 1_000_000L
        )
        assertEquals(0, initial.deltaSteps)
        assertEquals(6_450L, initial.newBaselineReading)
        assertEquals(12, initial.newBootCount)
        assertTrue(initial.rebaselined)

        val upgradeForward = StepCounterDeltaCalculator.computeDelta(
            previousReading = 6_200L,
            currentReading = 6_250L,
            previousBootCount = -1,
            currentBootCount = 12,
            previousTimestampMs = 900_000L,
            nowMs = 1_000_000L
        )
        assertEquals(50, upgradeForward.deltaSteps)
        assertEquals(6_250L, upgradeForward.newBaselineReading)
        assertEquals(12, upgradeForward.newBootCount)
        assertFalse(upgradeForward.rebaselined)

        val upgradeReset = StepCounterDeltaCalculator.computeDelta(
            previousReading = 6_200L,
            currentReading = 120L,
            previousBootCount = -1,
            currentBootCount = 12,
            previousTimestampMs = 900_000L,
            nowMs = 1_000_000L
        )
        assertEquals(0, upgradeReset.deltaSteps)
        assertEquals(120L, upgradeReset.newBaselineReading)
        assertEquals(12, upgradeReset.newBootCount)
        assertTrue(upgradeReset.rebaselined)
    }

    @Test
    fun `normal monotonic increment within same boot adds exact steps`() {
        val outcome = StepCounterDeltaCalculator.computeDelta(
            previousReading = 6_500L,
            currentReading = 6_512L,
            previousBootCount = 12,
            currentBootCount = 12,
            previousTimestampMs = 1_000_000L,
            nowMs = 1_010_000L
        )
        assertEquals(12, outcome.deltaSteps)
        assertEquals(6_512L, outcome.newBaselineReading)
        assertFalse(outcome.rebaselined)
    }

    @Test
    fun `out of order FIFO event within same boot yields zero and preserves high watermark`() {
        val outcome = StepCounterDeltaCalculator.computeDelta(
            previousReading = 6_502L,
            currentReading = 6_500L,
            previousBootCount = 12,
            currentBootCount = 12,
            previousTimestampMs = 1_010_000L,
            nowMs = 1_010_050L
        )
        assertEquals(0, outcome.deltaSteps)
        assertEquals(6_502L, outcome.newBaselineReading)
        assertEquals(12, outcome.newBootCount)
    }

    @Test
    fun `real boot count change resets baseline and credits post-boot steps`() {
        val outcome = StepCounterDeltaCalculator.computeDelta(
            previousReading = 6_500L,
            currentReading = 140L,
            previousBootCount = 12,
            currentBootCount = 13,
            previousTimestampMs = 1_000_000L,
            nowMs = 1_600_000L
        )
        assertEquals(140, outcome.deltaSteps)
        assertEquals(140L, outcome.newBaselineReading)
        assertEquals(13, outcome.newBootCount)
        assertTrue(outcome.rebaselined)
    }

    @Test
    fun `short window implausible spike clamps to MIN_BURST_ALLOWANCE`() {
        val outcome = StepCounterDeltaCalculator.computeDelta(
            previousReading = 1_000L,
            currentReading = 7_000L,
            previousBootCount = 12,
            currentBootCount = 12,
            previousTimestampMs = 1_000_000L,
            nowMs = 1_003_000L
        )
        assertEquals(StepCounterDeltaCalculator.MIN_BURST_ALLOWANCE, outcome.deltaSteps)
        assertEquals(7_000L, outcome.newBaselineReading)
    }

    @Test
    fun `long background walk credits full delta up to ceiling`() {
        val outcome = StepCounterDeltaCalculator.computeDelta(
            previousReading = 1_000L,
            currentReading = 2_800L,
            previousBootCount = 12,
            currentBootCount = 12,
            previousTimestampMs = 1_000_000L,
            nowMs = 1_000_000L + 2L * 3_600_000L
        )
        assertEquals(1_800, outcome.deltaSteps)
        assertEquals(2_800L, outcome.newBaselineReading)
    }
}
