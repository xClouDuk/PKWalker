package com.pkwalker.shared.gamecorner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameCornerEnginesTest {

    @Test
    fun `voltorb flip builds 25-tile boards across levels 1 to 8 with accurate summaries and multipliers`() {
        for (lvl in 1..VoltorbFlipEngine.MAX_LEVEL) {
            val board = VoltorbFlipEngine.newBoard(level = lvl)
            assertEquals(VoltorbFlipEngine.TILE_COUNT, board.tiles.size)
            val rowVoltorbs = (0 until 5).sumOf { VoltorbFlipEngine.rowSummary(board, it).second }
            val colVoltorbs = (0 until 5).sumOf { VoltorbFlipEngine.colSummary(board, it).second }
            assertEquals(rowVoltorbs, colVoltorbs)
            assertTrue(rowVoltorbs >= 6)
        }

        val deterministicBoard = VoltorbFlipBoardState(
            level = 1,
            tiles = List(25) { idx ->
                when (idx) {
                    0 -> VoltorbFlipTile(2)
                    1 -> VoltorbFlipTile(3)
                    2 -> VoltorbFlipTile(0)
                    else -> VoltorbFlipTile(1)
                }
            }
        )

        val marked = VoltorbFlipEngine.toggleMemo(deterministicBoard, 2, VoltorbMemoMark.VOLTORB)
        assertTrue(marked.tiles[2].memoVoltorb)
        val unmarked = VoltorbFlipEngine.toggleMemo(marked, 2, VoltorbMemoMark.VOLTORB)
        assertFalse(unmarked.tiles[2].memoVoltorb)

        val afterFirst = VoltorbFlipEngine.flipTile(unmarked, 0)
        assertEquals(2, afterFirst.currentWatts)
        assertEquals(VoltorbFlipStatus.PLAYING, afterFirst.status)

        val afterSecond = VoltorbFlipEngine.flipTile(afterFirst, 1)
        assertEquals(6, afterSecond.currentWatts)
        assertEquals(VoltorbFlipStatus.WON, afterSecond.status)
        assertEquals(2, VoltorbFlipEngine.nextLevelAfterRound(afterSecond))

        val hitBomb = VoltorbFlipEngine.flipTile(afterFirst, 2)
        assertEquals(0, hitBomb.currentWatts)
        assertEquals(VoltorbFlipStatus.LOST, hitBomb.status)

        val (quitBoard, banked) = VoltorbFlipEngine.quitBoard(afterFirst)
        assertEquals(2, banked)
        assertEquals(VoltorbFlipStatus.QUIT, quitBoard.status)
    }

    @Test
    fun `pk slots evaluates 5W 15W 25W paylines, payouts, and balanced ~88 percent RTP`() {
        // Center stops at index 0 on all 3 reels -> SEVEN at middle row (row 1)
        val centerJackpot = PkSlotsEngine.evaluateSpin(listOf(0, 0, 0), wager = 5)
        assertTrue(centerJackpot.isJackpot)
        assertEquals(1500, centerJackpot.totalPayoutWatts)

        // With wager 5W, top row match is NOT active; with wager 15W, top row IS active!
        // Stop index 1 puts SEVEN at top row (row 0 = stop - 1 = 0)
        val topIgnoredAt5W = PkSlotsEngine.evaluateSpin(listOf(1, 1, 1), wager = 5)
        assertFalse(topIgnoredAt5W.isJackpot)
        val topJackpotAt15W = PkSlotsEngine.evaluateSpin(listOf(1, 1, 1), wager = 15)
        assertTrue(topJackpotAt15W.isJackpot)
        assertTrue(topJackpotAt15W.totalPayoutWatts >= 1500)

        // Pikachu trio on center line: REEL_0[4]=PIKACHU, REEL_1[7]=PIKACHU, REEL_2[6]=PIKACHU
        val pikaWin = PkSlotsEngine.evaluateSpin(listOf(4, 7, 6), wager = 5)
        assertEquals(400, pikaWin.totalPayoutWatts)

        // Single Cherry on left reel center line: REEL_0[2]=CHERRIES, REEL_1[2]=STARYU, REEL_2[2]=SLOWPOKE
        val cherryOne = PkSlotsEngine.evaluateSpin(listOf(2, 2, 2), wager = 5)
        assertEquals(5, cherryOne.totalPayoutWatts)

        // Exact analytical RTP across all wager tiers must stay sustainably under 1.0 (~88.5%)
        PkSlotsEngine.WAGER_TIERS.forEach { tier ->
            val rtp = PkSlotsEngine.exactRtpForWager(tier)
            assertTrue("Expected RTP between 0.80 and 0.93 for wager $tier, got $rtp", rtp in 0.80..0.93)
        }
    }
}
