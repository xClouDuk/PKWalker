package com.pkwalker.shared.gamecorner

import java.security.SecureRandom

enum class SlotSymbol(val label: String, val dexId: Int?) {
    SEVEN("7", null),
    PIKACHU("Pikachu", 25),
    VOLTORB("Voltorb", 100),
    SLOWPOKE("Slowpoke", 79),
    STARYU("Staryu", 120),
    CHERRIES("Cherries", null)
}

data class SlotLineWin(
    val paylineIndex: Int,
    val symbol: SlotSymbol,
    val payoutWatts: Int,
    val label: String
)

data class SlotSpinEvaluation(
    val totalPayoutWatts: Int,
    val lineWins: List<SlotLineWin>,
    val isJackpot: Boolean
)

/**
 * Balanced FRLG-inspired Game Corner Slot Machine engine adapted to Watts (W):
 * - 3 circular 21-stop reel strips (1x 7, 2x Pikachu, 3x Voltorb, 4x Slowpoke, 6x Staryu, 5x Cherries per reel)
 * - Wager 5W (center line), 15W (3 horizontal lines), 25W (all 5 lines including diagonals)
 * - ~88.5% analytical RTP so small wins/losses happen naturally, 25W carries real risk,
 *   and rare 7-7-7 jackpots (+1,500W) feel genuinely huge without replacing walking.
 */
object PkSlotsEngine {

    const val REEL_LENGTH = 21
    const val WAGER_1_LINE = 5
    const val WAGER_3_LINES = 15
    const val WAGER_5_LINES = 25
    val WAGER_TIERS: List<Int> = listOf(WAGER_1_LINE, WAGER_3_LINES, WAGER_5_LINES)

    private val csprng = SecureRandom()

    val REEL_0: List<SlotSymbol> = listOf(
        SlotSymbol.SEVEN,
        SlotSymbol.STARYU,
        SlotSymbol.CHERRIES,
        SlotSymbol.SLOWPOKE,
        SlotSymbol.PIKACHU,
        SlotSymbol.STARYU,
        SlotSymbol.CHERRIES,
        SlotSymbol.VOLTORB,
        SlotSymbol.STARYU,
        SlotSymbol.SLOWPOKE,
        SlotSymbol.CHERRIES,
        SlotSymbol.STARYU,
        SlotSymbol.VOLTORB,
        SlotSymbol.SLOWPOKE,
        SlotSymbol.CHERRIES,
        SlotSymbol.PIKACHU,
        SlotSymbol.STARYU,
        SlotSymbol.SLOWPOKE,
        SlotSymbol.VOLTORB,
        SlotSymbol.STARYU,
        SlotSymbol.CHERRIES
    )

    val REEL_1: List<SlotSymbol> = listOf(
        SlotSymbol.SEVEN,
        SlotSymbol.CHERRIES,
        SlotSymbol.STARYU,
        SlotSymbol.SLOWPOKE,
        SlotSymbol.VOLTORB,
        SlotSymbol.STARYU,
        SlotSymbol.CHERRIES,
        SlotSymbol.PIKACHU,
        SlotSymbol.STARYU,
        SlotSymbol.SLOWPOKE,
        SlotSymbol.CHERRIES,
        SlotSymbol.VOLTORB,
        SlotSymbol.STARYU,
        SlotSymbol.SLOWPOKE,
        SlotSymbol.CHERRIES,
        SlotSymbol.STARYU,
        SlotSymbol.PIKACHU,
        SlotSymbol.VOLTORB,
        SlotSymbol.SLOWPOKE,
        SlotSymbol.STARYU,
        SlotSymbol.CHERRIES
    )

    val REEL_2: List<SlotSymbol> = listOf(
        SlotSymbol.SEVEN,
        SlotSymbol.STARYU,
        SlotSymbol.SLOWPOKE,
        SlotSymbol.CHERRIES,
        SlotSymbol.VOLTORB,
        SlotSymbol.STARYU,
        SlotSymbol.PIKACHU,
        SlotSymbol.CHERRIES,
        SlotSymbol.STARYU,
        SlotSymbol.SLOWPOKE,
        SlotSymbol.VOLTORB,
        SlotSymbol.CHERRIES,
        SlotSymbol.STARYU,
        SlotSymbol.SLOWPOKE,
        SlotSymbol.PIKACHU,
        SlotSymbol.CHERRIES,
        SlotSymbol.STARYU,
        SlotSymbol.VOLTORB,
        SlotSymbol.SLOWPOKE,
        SlotSymbol.STARYU,
        SlotSymbol.CHERRIES
    )

    val reels: List<List<SlotSymbol>> = listOf(REEL_0, REEL_1, REEL_2)

    val PAYLINES: List<Triple<Int, Int, Int>> = listOf(
        Triple(1, 1, 1),
        Triple(0, 0, 0),
        Triple(2, 2, 2),
        Triple(0, 1, 2),
        Triple(2, 1, 0)
    )

    fun activeLineIndicesForWager(wager: Int): List<Int> = when {
        wager <= WAGER_1_LINE -> listOf(0)
        wager <= WAGER_3_LINES -> listOf(0, 1, 2)
        else -> listOf(0, 1, 2, 3, 4)
    }

    fun symbolAt(reelIndex: Int, stopIndex: Int): SlotSymbol {
        val strip = reels[reelIndex.coerceIn(0, 2)]
        return strip[Math.floorMod(stopIndex, REEL_LENGTH)]
    }

    fun visibleColumn(reelIndex: Int, centerPos: Int): Triple<SlotSymbol, SlotSymbol, SlotSymbol> =
        Triple(
            symbolAt(reelIndex, centerPos - 1),
            symbolAt(reelIndex, centerPos),
            symbolAt(reelIndex, centerPos + 1)
        )

    fun secureRandomStartOffsets(): List<Int> =
        List(3) { csprng.nextInt(REEL_LENGTH) }

    fun evaluateSpin(reelCenterIndices: List<Int>, wager: Int): SlotSpinEvaluation {
        require(reelCenterIndices.size == 3)
        val cols = listOf(
            visibleColumn(0, reelCenterIndices[0]).toList(),
            visibleColumn(1, reelCenterIndices[1]).toList(),
            visibleColumn(2, reelCenterIndices[2]).toList()
        )
        val wins = mutableListOf<SlotLineWin>()
        var jackpot = false

        activeLineIndicesForWager(wager).forEach { lineIdx ->
            val (r0, r1, r2) = PAYLINES[lineIdx]
            val s0 = cols[0][r0]
            val s1 = cols[1][r1]
            val s2 = cols[2][r2]
            val match = evaluateLineSymbols(s0, s1, s2)
            if (match != null) {
                val (sym, payout, label) = match
                if (sym == SlotSymbol.SEVEN) jackpot = true
                wins += SlotLineWin(
                    paylineIndex = lineIdx,
                    symbol = sym,
                    payoutWatts = payout,
                    label = label
                )
            }
        }

        return SlotSpinEvaluation(
            totalPayoutWatts = wins.sumOf { it.payoutWatts },
            lineWins = wins,
            isJackpot = jackpot
        )
    }

    /**
     * Exact analytical Return-To-Player ratio across all 21^3 = 9,261 uniform stop triples.
     */
    fun exactRtpForWager(wager: Int): Double {
        var totalReturn = 0L
        for (i0 in 0 until REEL_LENGTH) {
            for (i1 in 0 until REEL_LENGTH) {
                for (i2 in 0 until REEL_LENGTH) {
                    totalReturn += evaluateSpin(listOf(i0, i1, i2), wager).totalPayoutWatts
                }
            }
        }
        val combos = REEL_LENGTH * REEL_LENGTH * REEL_LENGTH.toDouble()
        return (totalReturn.toDouble() / combos) / wager.toDouble()
    }

    private fun evaluateLineSymbols(
        s0: SlotSymbol,
        s1: SlotSymbol,
        s2: SlotSymbol
    ): Triple<SlotSymbol, Int, String>? = when {
        s0 == SlotSymbol.SEVEN && s1 == SlotSymbol.SEVEN && s2 == SlotSymbol.SEVEN ->
            Triple(SlotSymbol.SEVEN, 1500, "7-7-7 JACKPOT! +1,500W")
        s0 == SlotSymbol.PIKACHU && s1 == SlotSymbol.PIKACHU && s2 == SlotSymbol.PIKACHU ->
            Triple(SlotSymbol.PIKACHU, 400, "Pikachu Trio! +400W")
        s0 == SlotSymbol.VOLTORB && s1 == SlotSymbol.VOLTORB && s2 == SlotSymbol.VOLTORB ->
            Triple(SlotSymbol.VOLTORB, 150, "Voltorb Trio! +150W")
        s0 == SlotSymbol.SLOWPOKE && s1 == SlotSymbol.SLOWPOKE && s2 == SlotSymbol.SLOWPOKE ->
            Triple(SlotSymbol.SLOWPOKE, 75, "Slowpoke Trio! +75W")
        s0 == SlotSymbol.STARYU && s1 == SlotSymbol.STARYU && s2 == SlotSymbol.STARYU ->
            Triple(SlotSymbol.STARYU, 40, "Staryu Trio! +40W")
        s0 == SlotSymbol.CHERRIES && s1 == SlotSymbol.CHERRIES && s2 == SlotSymbol.CHERRIES ->
            Triple(SlotSymbol.CHERRIES, 35, "3x Cherries! +35W")
        s0 == SlotSymbol.CHERRIES && s1 == SlotSymbol.CHERRIES ->
            Triple(SlotSymbol.CHERRIES, 15, "2x Cherries! +15W")
        s0 == SlotSymbol.CHERRIES ->
            Triple(SlotSymbol.CHERRIES, 5, "1x Cherry! +5W")
        else -> null
    }
}
