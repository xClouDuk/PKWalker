package com.pkwalker.shared.gamecorner

import kotlinx.serialization.Serializable
import java.security.SecureRandom

@Serializable
enum class VoltorbFlipStatus {
    PLAYING,
    WON,
    LOST,
    QUIT
}

enum class VoltorbMemoMark {
    VOLTORB,
    ONE,
    TWO,
    THREE
}

@Serializable
data class VoltorbFlipTile(
    val value: Int, // 0 = Voltorb, 1..3 = multiplier card
    val revealed: Boolean = false,
    val memoVoltorb: Boolean = false,
    val memoOne: Boolean = false,
    val memoTwo: Boolean = false,
    val memoThree: Boolean = false
)

@Serializable
data class VoltorbFlipBoardState(
    val level: Int = 1,
    val tiles: List<VoltorbFlipTile>,
    val currentWatts: Int = 0,
    val cardsFlipped: Int = 0,
    val status: VoltorbFlipStatus = VoltorbFlipStatus.PLAYING,
    val consecutiveHighWins: Int = 0,
    val lastEventText: String = "Flip cards to collect W! Avoid Voltorb!",
    val currentPoints: Int = 0
)

/**
 * Authentic HGSS Voltorb Flip engine with cryptographically secure board generation
 * (`SecureRandom`) to prevent predictable RNG manipulation while remaining compatible
 * with classic probability analysis.
 *
 * Points follow authentic x1/x2/x3 multiplication on safe cards, converting to Watts
 * at `10 points = 1 W` (floored) so casual early flips cannot print hundreds of W for free,
 * while skilled Lv.5–Lv.8 clears remain genuinely rewarding.
 */
object VoltorbFlipEngine {

    const val GRID_SIZE = 5
    const val TILE_COUNT = 25
    const val MAX_LEVEL = 8
    const val POINTS_PER_WATT = 10

    fun pointsToWatts(points: Int): Int =
        if (points <= 0) 0 else points / POINTS_PER_WATT

    private data class LevelBoardConfig(
        val x2Count: Int,
        val x3Count: Int,
        val voltorbCount: Int
    )

    private val levelConfigs: Map<Int, List<LevelBoardConfig>> = mapOf(
        1 to listOf(
            LevelBoardConfig(3, 1, 6),
            LevelBoardConfig(0, 3, 6),
            LevelBoardConfig(5, 0, 6),
            LevelBoardConfig(2, 2, 6),
            LevelBoardConfig(4, 1, 6)
        ),
        2 to listOf(
            LevelBoardConfig(1, 3, 7),
            LevelBoardConfig(6, 0, 7),
            LevelBoardConfig(3, 2, 7),
            LevelBoardConfig(0, 4, 7),
            LevelBoardConfig(5, 1, 7)
        ),
        3 to listOf(
            LevelBoardConfig(2, 3, 8),
            LevelBoardConfig(7, 0, 8),
            LevelBoardConfig(4, 2, 8),
            LevelBoardConfig(1, 4, 8),
            LevelBoardConfig(6, 1, 8)
        ),
        4 to listOf(
            LevelBoardConfig(3, 3, 8),
            LevelBoardConfig(0, 5, 8),
            LevelBoardConfig(8, 0, 10),
            LevelBoardConfig(5, 2, 10),
            LevelBoardConfig(2, 4, 10)
        ),
        5 to listOf(
            LevelBoardConfig(7, 1, 10),
            LevelBoardConfig(4, 3, 10),
            LevelBoardConfig(1, 5, 10),
            LevelBoardConfig(9, 0, 10),
            LevelBoardConfig(6, 2, 10)
        ),
        6 to listOf(
            LevelBoardConfig(3, 4, 10),
            LevelBoardConfig(0, 6, 10),
            LevelBoardConfig(8, 1, 10),
            LevelBoardConfig(5, 3, 10),
            LevelBoardConfig(2, 5, 10)
        ),
        7 to listOf(
            LevelBoardConfig(7, 2, 10),
            LevelBoardConfig(4, 4, 10),
            LevelBoardConfig(1, 6, 13),
            LevelBoardConfig(9, 1, 13),
            LevelBoardConfig(6, 3, 10)
        ),
        8 to listOf(
            LevelBoardConfig(0, 7, 10),
            LevelBoardConfig(8, 2, 10),
            LevelBoardConfig(5, 4, 10),
            LevelBoardConfig(2, 6, 10),
            LevelBoardConfig(7, 3, 10)
        )
    )

    private val csprng = SecureRandom()

    private val secureNextInt: (Int) -> Int = { bound ->
        require(bound > 0)
        csprng.nextInt(bound)
    }

    fun newBoard(
        level: Int = 1,
        consecutiveHighWins: Int = 0,
        nextIntFn: (Int) -> Int = secureNextInt
    ): VoltorbFlipBoardState {
        val safeLevel = level.coerceIn(1, MAX_LEVEL)
        val configs = levelConfigs.getValue(safeLevel)
        val picked = configs[nextIntFn(configs.size)]
        val onesCount = TILE_COUNT - picked.x2Count - picked.x3Count - picked.voltorbCount

        val values = MutableList(TILE_COUNT) { 1 }
        var cursor = 0
        repeat(picked.voltorbCount) { values[cursor++] = 0 }
        repeat(picked.x2Count) { values[cursor++] = 2 }
        repeat(picked.x3Count) { values[cursor++] = 3 }
        repeat(onesCount) { values[cursor++] = 1 }

        // Fisher-Yates shuffle backed by SecureRandom
        for (i in values.lastIndex downTo 1) {
            val j = nextIntFn(i + 1)
            val tmp = values[i]
            values[i] = values[j]
            values[j] = tmp
        }

        return VoltorbFlipBoardState(
            level = safeLevel,
            tiles = values.map { VoltorbFlipTile(value = it) },
            currentWatts = 0,
            cardsFlipped = 0,
            status = VoltorbFlipStatus.PLAYING,
            consecutiveHighWins = consecutiveHighWins,
            lastEventText = "Lv.$safeLevel: Flip cards to collect W! (10 pts = 1W)",
            currentPoints = 0
        )
    }

    fun rowSummary(board: VoltorbFlipBoardState, row: Int): Pair<Int, Int> {
        var points = 0
        var voltorbs = 0
        for (col in 0 until GRID_SIZE) {
            val tile = board.tiles[row * GRID_SIZE + col]
            if (tile.value == 0) voltorbs++ else points += tile.value
        }
        return points to voltorbs
    }

    fun colSummary(board: VoltorbFlipBoardState, col: Int): Pair<Int, Int> {
        var points = 0
        var voltorbs = 0
        for (row in 0 until GRID_SIZE) {
            val tile = board.tiles[row * GRID_SIZE + col]
            if (tile.value == 0) voltorbs++ else points += tile.value
        }
        return points to voltorbs
    }

    fun flipTile(board: VoltorbFlipBoardState, index: Int): VoltorbFlipBoardState {
        if (board.status != VoltorbFlipStatus.PLAYING) return board
        if (index !in board.tiles.indices) return board
        val target = board.tiles[index]
        if (target.revealed) return board

        if (target.value == 0) {
            val revealedAll = board.tiles.mapIndexed { idx, tile ->
                if (idx == index || !tile.revealed) tile.copy(revealed = true) else tile
            }
            return board.copy(
                tiles = revealedAll,
                currentWatts = 0,
                currentPoints = 0,
                status = VoltorbFlipStatus.LOST,
                consecutiveHighWins = 0,
                lastEventText = "BOOM! Hit a Voltorb! Lost current pts & W!"
            )
        }

        val prevPoints = if (board.currentPoints > 0) board.currentPoints else board.currentWatts
        val nextPoints = if (prevPoints == 0) target.value else prevPoints * target.value
        val nextWatts = pointsToWatts(nextPoints)
        val nextFlipped = board.cardsFlipped + 1
        val updatedTiles = board.tiles.mapIndexed { idx, tile ->
            if (idx == index) tile.copy(revealed = true) else tile
        }
        val allMultipliersFound = updatedTiles.none { (it.value == 2 || it.value == 3) && !it.revealed }

        if (allMultipliersFound) {
            val revealedAll = updatedTiles.map { it.copy(revealed = true) }
            val nextStreak = board.consecutiveHighWins + 1
            return board.copy(
                tiles = revealedAll,
                currentWatts = nextWatts,
                currentPoints = nextPoints,
                cardsFlipped = nextFlipped,
                status = VoltorbFlipStatus.WON,
                consecutiveHighWins = nextStreak,
                lastEventText = "Game Clear! $nextPoints pts -> +${nextWatts}W!"
            )
        }

        val hitMsg = when (target.value) {
            3 -> "x3! $nextPoints pts (${nextWatts}W)"
            2 -> "x2! $nextPoints pts (${nextWatts}W)"
            else -> "Found 1! $nextPoints pts (${nextWatts}W)"
        }
        return board.copy(
            tiles = updatedTiles,
            currentWatts = nextWatts,
            currentPoints = nextPoints,
            cardsFlipped = nextFlipped,
            lastEventText = hitMsg
        )
    }

    fun toggleMemo(board: VoltorbFlipBoardState, index: Int, mark: VoltorbMemoMark): VoltorbFlipBoardState {
        if (board.status != VoltorbFlipStatus.PLAYING) return board
        if (index !in board.tiles.indices) return board
        val target = board.tiles[index]
        if (target.revealed) return board

        val updatedTiles = board.tiles.mapIndexed { idx, tile ->
            if (idx != index) {
                tile
            } else {
                when (mark) {
                    VoltorbMemoMark.VOLTORB -> tile.copy(memoVoltorb = !tile.memoVoltorb)
                    VoltorbMemoMark.ONE -> tile.copy(memoOne = !tile.memoOne)
                    VoltorbMemoMark.TWO -> tile.copy(memoTwo = !tile.memoTwo)
                    VoltorbMemoMark.THREE -> tile.copy(memoThree = !tile.memoThree)
                }
            }
        }
        return board.copy(tiles = updatedTiles)
    }

    /**
     * Quits the current round, banking [VoltorbFlipBoardState.currentWatts] and revealing
     * the remaining tiles, returning the updated board and banked W.
     */
    fun quitBoard(board: VoltorbFlipBoardState): Pair<VoltorbFlipBoardState, Int> {
        if (board.status != VoltorbFlipStatus.PLAYING) return board to 0
        val currentPts = if (board.currentPoints > 0) board.currentPoints else board.currentWatts
        val banked = pointsToWatts(currentPts)
        val revealedAll = board.tiles.map { it.copy(revealed = true) }
        val nextBoard = board.copy(
            tiles = revealedAll,
            currentWatts = banked,
            consecutiveHighWins = 0,
            status = VoltorbFlipStatus.QUIT,
            lastEventText = if (banked > 0) "Cashed out +${banked}W! Resetting to Lv.1." else "Quit round (0W). Resetting to Lv.1."
        )
        return nextBoard to banked
    }

    fun nextLevelAfterRound(board: VoltorbFlipBoardState): Int = when (board.status) {
        VoltorbFlipStatus.WON -> {
            if (board.level >= 7 && board.consecutiveHighWins >= 5 && board.cardsFlipped >= 8) {
                MAX_LEVEL
            } else if (board.level == 7 && board.consecutiveHighWins < 5) {
                // Classic HGSS Lv.8 unlock requires a 5-game high-card streak, while Lv.1->7 advances on win
                7
            } else {
                (board.level + 1).coerceAtMost(MAX_LEVEL)
            }
        }
        VoltorbFlipStatus.LOST -> {
            if (board.cardsFlipped < board.level) {
                board.cardsFlipped.coerceAtLeast(1)
            } else {
                board.level
            }
        }
        VoltorbFlipStatus.QUIT -> 1
        VoltorbFlipStatus.PLAYING -> board.level
    }
}
