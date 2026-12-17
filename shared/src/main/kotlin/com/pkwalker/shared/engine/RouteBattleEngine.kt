package com.pkwalker.shared.engine

import com.pkwalker.shared.catalog.BattleDataCatalog
import com.pkwalker.shared.catalog.CourseCatalog
import com.pkwalker.shared.catalog.EvolutionCatalog
import com.pkwalker.shared.catalog.ItemCatalog
import com.pkwalker.shared.catalog.MoveCategory
import com.pkwalker.shared.catalog.MoveDefinition
import com.pkwalker.shared.catalog.NationalDexCatalog
import com.pkwalker.shared.catalog.TypeChart
import com.pkwalker.shared.model.Course
import com.pkwalker.shared.model.PokemonType
import com.pkwalker.shared.model.StatSpread
import com.pkwalker.shared.model.WalkerPokemon
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

enum class RouteBattleMode(
    val label: String,
    val termsSummary: String,
    val wattCost: Int,
    val xpMultiplier: Double,
    val winWattBonusMin: Int,
    val winWattBonusMax: Int,
    val encounterChancePct: Int
) {
    FREE_PRACTICE(
        label = "Free Entry (Reduced XP)",
        termsSummary = "Unlimited Free Entry • 50% XP • No Watt or Visitor Bonus",
        wattCost = 0,
        xpMultiplier = 0.5,
        winWattBonusMin = 0,
        winWattBonusMax = 0,
        encounterChancePct = 0
    ),
    WATT_BOOSTED(
        label = "Watt-Boosted Battle (15W)",
        termsSummary = "15W Entry • Full 100% XP • +3–8W Win Return • Chance for Route Visitor (1% Shiny)",
        wattCost = 15,
        xpMultiplier = 1.0,
        winWattBonusMin = 3,
        winWattBonusMax = 8,
        encounterChancePct = 30
    )
}

data class CalculatedStats(
    val hp: Int,
    val atk: Int,
    val def: Int,
    val spAtk: Int,
    val spDef: Int,
    val speed: Int
)

data class BattleCombatant(
    val pokemon: WalkerPokemon,
    val maxHp: Int,
    val currentHp: Int,
    val movePps: Map<String, Int>,
    val participated: Boolean = false,
    val heldItemConsumed: Boolean = false,
    val lockedMoveName: String? = null
) {
    val isFainted: Boolean get() = currentHp <= 0
    val activeHeldItem: String?
        get() = pokemon.heldItemName?.takeIf { !heldItemConsumed && it.isNotBlank() }
}

data class RouteBattleState(
    val trainerTitle: String,
    val trainerName: String,
    val courseId: String,
    val courseName: String,
    val routeElement: PokemonType,
    val mode: RouteBattleMode,
    val trainerOtName: String = "",
    val trainerTid: Int = 0,
    val trainerSid: Int = 0,
    val playerTeam: List<BattleCombatant>,
    val activePlayerIndex: Int = 0,
    val enemyTeam: List<BattleCombatant>,
    val activeEnemyIndex: Int = 0,
    val turnNumber: Int = 1,
    val turnLog: List<String> = emptyList(),
    val lastHitType: PokemonType? = null,
    val lastHitTargetIsEnemy: Boolean? = null,
    val lastEffectiveness: Double = 1.0,
    val finished: Boolean = false,
    val playerWon: Boolean = false,
    val mustSwitch: Boolean = false,
    val xpGainedById: Map<String, Long> = emptyMap(),
    val wattsBonusEarned: Int = 0,
    val canReceiveVisitor: Boolean = true,
    val incenseSpeciesId: Int? = null,
    val incenseCourseId: String? = null,
    val triggeredEncounter: WalkerPokemon? = null
) {
    val activePlayer: BattleCombatant get() = playerTeam[activePlayerIndex]
    val activeEnemy: BattleCombatant get() = enemyTeam[activeEnemyIndex]
}

/**
 * Pure-Kotlin 3v3 Route Battle simulation engine.
 * - Generates route-aligned rival squads scaled cleanly to zone difficulty & player team level.
 * - Computes stats using species tier + IVs + EVs + Nature, type effectiveness & STAB.
 * - Enforces Move or Switch controls only (no running or bag items).
 */
object RouteBattleEngine {

    private val trainerNamesByType: Map<PokemonType, List<String>> = mapOf(
        PokemonType.GRASS to listOf("Meadow Scout Rowan", "Botanist Ivy", "Ranger Fern"),
        PokemonType.BUG to listOf("Bug Catcher Pip", "Woodland Guide Moss", "Trail Keeper Bram"),
        PokemonType.ROCK to listOf("Crag Hiker Flint", "Geologist Slate", "Quarry Scout Shale"),
        PokemonType.WATER to listOf("Angler Marina", "Reef Swimmer Tide", "Dockhand Brook"),
        PokemonType.NORMAL to listOf("Stroller Maya", "Courier Leo", "Jogger Quinn"),
        PokemonType.GHOST to listOf("Spelunker Shade", "Lantern Bearer Dusk", "Mystic Sage Wren"),
        PokemonType.FIRE to listOf("Blaze Hiker Ember", "Forge Scout Cole", "Ridge Guide Ash"),
        PokemonType.FLYING to listOf("Gale Watcher Skye", "Peak Glider Zephyr", "Lookout Wren"),
        PokemonType.ICE to listOf("Alpine Guide Frost", "Summit Hiker Glace", "Tundra Ranger Boreas"),
        PokemonType.ELECTRIC to listOf("Circuit Runner Volt", "Storm Spotter Spark", "Beacon Tech Watt"),
        PokemonType.DRAGON to listOf("Astral Ace Orion", "Crest Warden Vance", "Elder Challenger Kai"),
        PokemonType.PSYCHIC to listOf("Seer Celeste", "Chrono Guide Aura", "Stargazer Lyra")
    )

    fun computeStats(pokemon: WalkerPokemon): CalculatedStats {
        val meta = NationalDexCatalog.lookup(pokemon.speciesId)
        val stageBonus = meta.evolutionStage * 18
        val legendBonus = if (meta.isLegendaryOrMythical) 28 else 0
        val baseCore = 55 + stageBonus + legendBonus
        val nature = BattleDataCatalog.findNature(pokemon.nature)

        fun calcOther(base: Int, iv: Int, ev: Int, key: String): Int {
            val core = (((2 * base + iv + (ev / 4)) * pokemon.level) / 100) + 5
            return (core * nature.multiplierFor(key)).roundToInt().coerceAtLeast(5)
        }

        val hp = (((2 * (baseCore + 5) + pokemon.ivs.hp + (pokemon.evs.hp / 4)) * pokemon.level) / 100) + pokemon.level + 10
        return CalculatedStats(
            hp = hp.coerceAtLeast(12),
            atk = calcOther(baseCore, pokemon.ivs.atk, pokemon.evs.atk, "atk"),
            def = calcOther(baseCore, pokemon.ivs.def, pokemon.evs.def, "def"),
            spAtk = calcOther(baseCore, pokemon.ivs.spAtk, pokemon.evs.spAtk, "spAtk"),
            spDef = calcOther(baseCore, pokemon.ivs.spDef, pokemon.evs.spDef, "spDef"),
            speed = calcOther(baseCore, pokemon.ivs.speed, pokemon.evs.speed, "speed")
        )
    }

    fun startBattle(
        course: Course,
        playerTeam: List<WalkerPokemon>,
        mode: RouteBattleMode,
        trainerOtName: String = "",
        trainerTid: Int = 0,
        trainerSid: Int = 0,
        canReceiveVisitor: Boolean = true,
        incenseSpeciesId: Int? = null,
        incenseCourseId: String? = null,
        rng: Random = Random.Default
    ): RouteBattleState {
        require(playerTeam.isNotEmpty()) { "Choose at least 1 companion for your Battle Team in the Box first." }

        val hydratedPlayerTeam = playerTeam.take(3).mapIndexed { index, raw ->
            val hydrated = NationalDexCatalog.hydrateCompanion(raw, trainerOtName, trainerTid, trainerSid)
            toCombatant(hydrated, participated = (index == 0))
        }

        val routeBaseLevel = when {
            course.minWattsToUnlock <= 0 -> 6
            course.minWattsToUnlock <= 200 -> 10
            course.minWattsToUnlock <= 800 -> 16
            course.minWattsToUnlock <= 2500 -> 24
            else -> 32
        }
        val playerAvgLevel = hydratedPlayerTeam.map { it.pokemon.level }.average().roundToInt()
        val enemyLevel = ((routeBaseLevel + playerAvgLevel) / 2).coerceIn(3, 85)

        val effectivePool = CourseCatalog.effectiveWildPool(course)
        val alignedPool = effectivePool.filter {
            val meta = NationalDexCatalog.lookup(it.speciesId)
            meta.primaryType == course.weatherBonusType || meta.secondaryType == course.weatherBonusType
        }.ifEmpty { effectivePool }

        val enemyTeam = List(3) { slot ->
            val sourcePool = if (slot == 2) alignedPool else effectivePool
            val pick = sourcePool[rng.nextInt(sourcePool.size)]
            val lvl = (enemyLevel + rng.nextInt(-2, 3)).coerceIn(2, 95)
            val generated = NationalDexCatalog.createPokemon(
                dexNumber = pick.speciesId,
                level = lvl,
                isShiny = false,
                source = "Route Challenger (${course.name})",
                rng = rng
            )
            toCombatant(generated, participated = false)
        }

        val trainerList = trainerNamesByType[course.weatherBonusType]
            ?: listOf("${course.weatherBonusType.name.lowercase().replaceFirstChar { it.uppercase() }} Challenger Alex")
        val trainerLabel = trainerList[rng.nextInt(trainerList.size)]

        return RouteBattleState(
            trainerTitle = "${course.name} Challenger",
            trainerName = trainerLabel,
            courseId = course.id,
            courseName = course.name,
            routeElement = course.weatherBonusType,
            mode = mode,
            trainerOtName = trainerOtName,
            trainerTid = trainerTid,
            trainerSid = trainerSid,
            canReceiveVisitor = canReceiveVisitor,
            incenseSpeciesId = incenseSpeciesId,
            incenseCourseId = incenseCourseId,
            playerTeam = hydratedPlayerTeam,
            activePlayerIndex = 0,
            enemyTeam = enemyTeam,
            activeEnemyIndex = 0,
            turnLog = listOf(
                "$trainerLabel challenges your squad! (${mode.label})",
                "Go, ${hydratedPlayerTeam.first().pokemon.nickname}!"
            )
        )
    }

    fun executeMove(
        state: RouteBattleState,
        moveName: String,
        rng: Random = Random.Default
    ): RouteBattleState {
        if (state.finished || state.mustSwitch) return state

        var current = state
        val player = current.activePlayer
        val enemy = current.activeEnemy
        val playerMove = BattleDataCatalog.findMove(moveName)
            ?: BattleDataCatalog.defaultFallbackMove(player.pokemon.types.first())
        val enemyMove = pickEnemyMove(enemy, player, rng)

        val playerStats = computeStats(player.pokemon)
        val enemyStats = computeStats(enemy.pokemon)
        val playerSpeed = if (player.activeHeldItem.equals("Choice Scarf", ignoreCase = true)) {
            (playerStats.speed * 1.5).roundToInt()
        } else {
            playerStats.speed
        }
        val enemySpeed = if (enemy.activeHeldItem.equals("Choice Scarf", ignoreCase = true)) {
            (enemyStats.speed * 1.5).roundToInt()
        } else {
            enemyStats.speed
        }
        val playerQuickClaw = player.activeHeldItem.equals("Quick Claw", ignoreCase = true) && rng.nextInt(100) < 20
        val enemyQuickClaw = enemy.activeHeldItem.equals("Quick Claw", ignoreCase = true) && rng.nextInt(100) < 20

        val logs = mutableListOf<String>()
        val playerGoesFirst = when {
            playerMove.priority != enemyMove.priority -> playerMove.priority > enemyMove.priority
            playerQuickClaw && !enemyQuickClaw -> {
                logs += "${player.pokemon.nickname}'s Quick Claw let it move first!"
                true
            }
            enemyQuickClaw && !playerQuickClaw -> {
                logs += "${enemy.pokemon.nickname}'s Quick Claw let it move first!"
                false
            }
            playerSpeed != enemySpeed -> playerSpeed > enemySpeed
            else -> rng.nextBoolean()
        }

        // Apply Choice lock when attacker uses an offensive or selected move while holding a Choice item
        val playerHeld = player.activeHeldItem.orEmpty()
        if (playerHeld in setOf("Choice Band", "Choice Specs", "Choice Scarf") && player.lockedMoveName == null) {
            current = updateCombatant(current, isPlayer = true) { it.copy(lockedMoveName = playerMove.name) }
        }
        val enemyHeld = enemy.activeHeldItem.orEmpty()
        if (enemyHeld in setOf("Choice Band", "Choice Specs", "Choice Scarf") && enemy.lockedMoveName == null) {
            current = updateCombatant(current, isPlayer = false) { it.copy(lockedMoveName = enemyMove.name) }
        }
        var lastType: PokemonType? = null
        var lastTargetEnemy: Boolean? = null
        var lastEff = 1.0

        if (playerGoesFirst) {
            val hit1 = applySingleAttack(current, attackerIsPlayer = true, move = playerMove, rng = rng)
            current = hit1.nextState
            logs += hit1.logLine
            lastType = playerMove.type
            lastTargetEnemy = true
            lastEff = hit1.effectiveness

            if (!current.activeEnemy.isFainted) {
                val hit2 = applySingleAttack(current, attackerIsPlayer = false, move = enemyMove, rng = rng)
                current = hit2.nextState
                logs += hit2.logLine
                lastType = enemyMove.type
                lastTargetEnemy = false
                lastEff = hit2.effectiveness
            }
        } else {
            val hit1 = applySingleAttack(current, attackerIsPlayer = false, move = enemyMove, rng = rng)
            current = hit1.nextState
            logs += hit1.logLine
            lastType = enemyMove.type
            lastTargetEnemy = false
            lastEff = hit1.effectiveness

            if (!current.activePlayer.isFainted) {
                val hit2 = applySingleAttack(current, attackerIsPlayer = true, move = playerMove, rng = rng)
                current = hit2.nextState
                logs += hit2.logLine
                lastType = playerMove.type
                lastTargetEnemy = true
                lastEff = hit2.effectiveness
            }
        }

        current = current.copy(
            turnNumber = current.turnNumber + 1,
            turnLog = (current.turnLog + logs).takeLast(6),
            lastHitType = lastType,
            lastHitTargetIsEnemy = lastTargetEnemy,
            lastEffectiveness = lastEff
        )

        return resolvePostTurn(current, rng)
    }

    fun switchActiveCompanion(
        state: RouteBattleState,
        newIndex: Int,
        rng: Random = Random.Default
    ): RouteBattleState {
        if (state.finished) return state
        if (newIndex !in state.playerTeam.indices || newIndex == state.activePlayerIndex) return state
        if (state.playerTeam[newIndex].isFainted) return state

        val wasForcedSwitch = state.mustSwitch
        val newActive = state.playerTeam[newIndex]
        val updatedTeam = state.playerTeam.mapIndexed { idx, c ->
            when (idx) {
                state.activePlayerIndex -> c.copy(lockedMoveName = null)
                newIndex -> c.copy(participated = true)
                else -> c
            }
        }
        var next = state.copy(
            playerTeam = updatedTeam,
            activePlayerIndex = newIndex,
            mustSwitch = false,
            turnLog = (state.turnLog + "Sent out ${newActive.pokemon.nickname}!").takeLast(6)
        )

        if (!wasForcedSwitch && !next.activeEnemy.isFainted) {
            val enemyMove = pickEnemyMove(next.activeEnemy, next.activePlayer, rng)
            val counter = applySingleAttack(next, attackerIsPlayer = false, move = enemyMove, rng = rng)
            next = counter.nextState.copy(
                turnNumber = next.turnNumber + 1,
                turnLog = (next.turnLog + counter.logLine).takeLast(6),
                lastHitType = enemyMove.type,
                lastHitTargetIsEnemy = false,
                lastEffectiveness = counter.effectiveness
            )
            return resolvePostTurn(next, rng)
        }
        return next
    }

    fun applyBattleRewardsToCompanion(
        companion: WalkerPokemon,
        xpGained: Long,
        defeatCount: Int = 1
    ): WalkerPokemon {
        if (xpGained <= 0L) return companion
        val meta = NationalDexCatalog.lookup(companion.speciesId)
        val totalExp = companion.experience + xpGained
        var computedLevel = companion.level
        while (computedLevel < 100 &&
            totalExp >= NationalDexCatalog.expForLevel(computedLevel + 1, meta.growthRate)
        ) {
            computedLevel++
        }
        val evGain = (defeatCount * 2).coerceIn(1, 8)
        val powerBonus = (defeatCount * 8).coerceIn(8, 32)
        val powerStat = com.pkwalker.shared.catalog.ItemCatalog.powerItemStatKey(companion.heldItemName.orEmpty())

        var hpEv = companion.evs.hp
        var atkEv = companion.evs.atk
        var defEv = companion.evs.def
        var spAtkEv = companion.evs.spAtk
        var spDefEv = companion.evs.spDef
        var speedEv = companion.evs.speed

        fun addEvToStat(stat: String, amount: Int) {
            val total = hpEv + atkEv + defEv + spAtkEv + spDefEv + speedEv
            val remTotal = (510 - total).coerceAtLeast(0)
            if (remTotal <= 0 || amount <= 0) return
            when (stat) {
                "hp" -> hpEv += amount.coerceAtMost(252 - hpEv).coerceAtMost(remTotal)
                "atk" -> atkEv += amount.coerceAtMost(252 - atkEv).coerceAtMost(remTotal)
                "def" -> defEv += amount.coerceAtMost(252 - defEv).coerceAtMost(remTotal)
                "spAtk" -> spAtkEv += amount.coerceAtMost(252 - spAtkEv).coerceAtMost(remTotal)
                "spDef" -> spDefEv += amount.coerceAtMost(252 - spDefEv).coerceAtMost(remTotal)
                "speed" -> speedEv += amount.coerceAtMost(252 - speedEv).coerceAtMost(remTotal)
            }
        }

        if (powerStat != null) {
            addEvToStat(powerStat, powerBonus)
        }
        addEvToStat("speed", evGain)
        addEvToStat("atk", evGain)

        return companion.copy(
            level = computedLevel,
            experience = totalExp,
            evs = companion.evs.copy(
                hp = hpEv,
                atk = atkEv,
                def = defEv,
                spAtk = spAtkEv,
                spDef = spDefEv,
                speed = speedEv
            )
        )
    }

    private fun resolvePostTurn(state: RouteBattleState, rng: Random): RouteBattleState {
        var current = state

        // Check if active enemy fainted -> award XP & send next enemy OR win battle
        if (current.activeEnemy.isFainted) {
            val defeated = current.activeEnemy.pokemon
            val updatedXp = distributeVictoryXp(current, defeated)
            val logs = mutableListOf("${defeated.nickname} fainted!")
            val nextEnemyIdx = current.enemyTeam.indexOfFirst { !it.isFainted }
            if (nextEnemyIdx < 0) {
                val wattsBonus = if (current.mode.winWattBonusMax > 0) {
                    rng.nextInt(current.mode.winWattBonusMin, current.mode.winWattBonusMax + 1)
                } else {
                    0
                }
                val encounter = maybeRollBoostedEncounter(current, rng)
                if (wattsBonus > 0) logs += "Earned +${wattsBonus}W return bonus!"
                if (encounter != null) {
                    val partnerName = current.activePlayer.pokemon.nickname
                    logs += "Oh! $partnerName has found someone?"
                }
                return current.copy(
                    finished = true,
                    playerWon = true,
                    mustSwitch = false,
                    xpGainedById = updatedXp,
                    wattsBonusEarned = wattsBonus,
                    triggeredEncounter = encounter,
                    turnLog = (current.turnLog + logs).takeLast(6)
                )
            } else {
                val nextEnemy = current.enemyTeam[nextEnemyIdx]
                logs += "${current.trainerName} sent out ${nextEnemy.pokemon.nickname}!"
                current = current.copy(
                    activeEnemyIndex = nextEnemyIdx,
                    xpGainedById = updatedXp,
                    turnLog = (current.turnLog + logs).takeLast(6)
                )
            }
        }

        // Check if active player fainted -> force switch OR lose battle
        if (current.activePlayer.isFainted) {
            val nextAlivePlayer = current.playerTeam.indexOfFirst { !it.isFainted }
            return if (nextAlivePlayer < 0) {
                current.copy(
                    finished = true,
                    playerWon = false,
                    mustSwitch = false,
                    turnLog = (current.turnLog + "${current.activePlayer.pokemon.nickname} fainted! No companions left.").takeLast(6)
                )
            } else {
                current.copy(
                    mustSwitch = true,
                    turnLog = (current.turnLog + "${current.activePlayer.pokemon.nickname} fainted! Choose next companion.").takeLast(6)
                )
            }
        }

        // End-of-turn Leftovers healing for surviving non-fainted active battlers
        val leftoverLogs = mutableListOf<String>()
        listOf(true to current.activePlayer, false to current.activeEnemy).forEach { (isPlayer, battler) ->
            if (!battler.isFainted &&
                battler.activeHeldItem.equals("Leftovers", ignoreCase = true) &&
                battler.currentHp < battler.maxHp
            ) {
                val heal = (battler.maxHp / 16).coerceAtLeast(1)
                val nextHp = (battler.currentHp + heal).coerceAtMost(battler.maxHp)
                current = updateCombatant(current, isPlayer) { it.copy(currentHp = nextHp) }
                leftoverLogs += "${battler.pokemon.nickname} restored +${nextHp - battler.currentHp} HP via Leftovers!"
            }
        }
        if (leftoverLogs.isNotEmpty()) {
            current = current.copy(turnLog = (current.turnLog + leftoverLogs).takeLast(6))
        }

        return current
    }

    private fun distributeVictoryXp(state: RouteBattleState, defeated: WalkerPokemon): Map<String, Long> {
        val participants = state.playerTeam.filter { it.participated && !it.isFainted }
            .ifEmpty { listOf(state.activePlayer) }
        val mut = state.xpGainedById.toMutableMap()
        participants.forEach { combatant ->
            val levelRatio = (defeated.level.toDouble() / combatant.pokemon.level.coerceAtLeast(1).toDouble())
                .coerceIn(0.35, 2.5)
            val baseXp = (22.0 * defeated.level * levelRatio * state.mode.xpMultiplier)
                .roundToInt()
                .coerceAtLeast(12)
                .toLong()
            mut[combatant.pokemon.id] = (mut[combatant.pokemon.id] ?: 0L) + baseXp
        }
        return mut
    }

    private fun maybeRollBoostedEncounter(state: RouteBattleState, rng: Random): WalkerPokemon? {
        if (!state.canReceiveVisitor) return null
        if (state.mode.encounterChancePct <= 0) return null
        if (rng.nextInt(100) >= state.mode.encounterChancePct) return null
        val course = CourseCatalog.findById(state.courseId)
        val pool = CourseCatalog.effectiveWildPool(course)
        val incenseMatch = if (state.incenseSpeciesId != null && state.incenseCourseId == state.courseId) {
            pool.firstOrNull { it.speciesId == state.incenseSpeciesId }
        } else {
            null
        }
        val pick = if (incenseMatch != null && rng.nextInt(100) < PkWalkerEngine.INCENSE_BOOST_CHANCE_PERCENT) {
            incenseMatch
        } else {
            pool[rng.nextInt(pool.size)]
        }
        val isShiny = rng.nextInt(100) == 0 // Exact 1% boosted route encounter shiny chance
        return NationalDexCatalog.createPokemon(
            dexNumber = pick.speciesId,
            level = pick.level,
            isShiny = isShiny,
            source = "Route Battle (${course.name})",
            otName = state.trainerOtName,
            otId = state.trainerTid,
            otSecretId = state.trainerSid,
            rng = rng
        ).copy(friendship = 70)
    }

    private data class SingleHitOutcome(
        val nextState: RouteBattleState,
        val logLine: String,
        val effectiveness: Double
    )

    private fun applySingleAttack(
        state: RouteBattleState,
        attackerIsPlayer: Boolean,
        move: MoveDefinition,
        rng: Random
    ): SingleHitOutcome {
        val attacker = if (attackerIsPlayer) state.activePlayer else state.activeEnemy
        val defender = if (attackerIsPlayer) state.activeEnemy else state.activePlayer

        val updatedPpMap = attacker.movePps.toMutableMap().apply {
            val cur = this[move.name] ?: move.maxPp
            this[move.name] = (cur - 1).coerceAtLeast(0)
        }

        if (rng.nextInt(100) >= move.accuracy) {
            val next = updateAttackerPps(state, attackerIsPlayer, updatedPpMap)
            return SingleHitOutcome(next, "${attacker.pokemon.nickname} used ${move.name}, but missed!", 1.0)
        }

        if (move.category == MoveCategory.STATUS || move.power <= 0) {
            val next = updateAttackerPps(state, attackerIsPlayer, updatedPpMap)
            return SingleHitOutcome(next, "${attacker.pokemon.nickname} used ${move.name}!", 1.0)
        }

        val atkItem = attacker.activeHeldItem.orEmpty()
        val defItem = defender.activeHeldItem.orEmpty()

        // Air Balloon grants Ground immunity while unconsumed
        if (move.type == PokemonType.GROUND && defItem.equals("Air Balloon", ignoreCase = true)) {
            val next = updateAttackerPps(state, attackerIsPlayer, updatedPpMap)
            return SingleHitOutcome(next, "${defender.pokemon.nickname}'s Air Balloon avoided the Ground move!", 0.0)
        }

        val eff = TypeChart.multiplier(move.type, defender.pokemon.types)
        if (eff == 0.0) {
            val next = updateAttackerPps(state, attackerIsPlayer, updatedPpMap)
            return SingleHitOutcome(next, "${attacker.pokemon.nickname} used ${move.name} — no effect!", 0.0)
        }

        val atkStats = computeStats(attacker.pokemon)
        val defStats = computeStats(defender.pokemon)
        val atkVal = if (move.category == MoveCategory.PHYSICAL) atkStats.atk else atkStats.spAtk
        var defVal = if (move.category == MoveCategory.PHYSICAL) defStats.def else defStats.spDef
        if (defItem.equals("Eviolite", ignoreCase = true) && EvolutionCatalog.canEverEvolve(defender.pokemon.speciesId)) {
            defVal = (defVal * 1.5).roundToInt().coerceAtLeast(1)
        }
        if (defItem.equals("Assault Vest", ignoreCase = true) && move.category == MoveCategory.SPECIAL) {
            defVal = (defVal * 1.5).roundToInt().coerceAtLeast(1)
        }

        val itemDmgMultiplier = buildList {
            if (atkItem.equals("Choice Band", true) && move.category == MoveCategory.PHYSICAL) add(1.5)
            if (atkItem.equals("Choice Specs", true) && move.category == MoveCategory.SPECIAL) add(1.5)
            if (atkItem.equals("Muscle Band", true) && move.category == MoveCategory.PHYSICAL) add(1.1)
            if (atkItem.equals("Wise Glasses", true) && move.category == MoveCategory.SPECIAL) add(1.1)
            if (atkItem.equals("Life Orb", true)) add(1.3)
            if (atkItem.equals("Expert Belt", true) && eff > 1.0) add(1.2)
            val heldDef = ItemCatalog.findByName(atkItem)
            if (heldDef?.typeBoost == move.type) add(1.2)
        }.fold(1.0) { acc, m -> acc * m }

        val critChance = if (atkItem.equals("Scope Lens", true) || atkItem.equals("Razor Claw", true)) 12 else 4
        val isCrit = rng.nextInt(100) < critChance
        val critMult = if (isCrit) 1.5 else 1.0

        val stab = if (move.type in attacker.pokemon.types) 1.5 else 1.0
        val variance = rng.nextInt(85, 101) / 100.0
        val rawDmg = ((((2.0 * attacker.pokemon.level / 5.0 + 2.0) * move.power * atkVal / defVal.coerceAtLeast(1)) / 50.0) + 2.0) *
            stab * eff * variance * itemDmgMultiplier * critMult
        var finalDmg = max(1, rawDmg.roundToInt())

        val extraLogs = mutableListOf<String>()
        var nextState = updateAttackerPps(state, attackerIsPlayer, updatedPpMap)

        var newDefenderHp = (defender.currentHp - finalDmg).coerceAtLeast(0)
        var defConsumed = defender.heldItemConsumed

        // Focus Sash: if at full HP and hit would KO, survive at 1 HP
        if (newDefenderHp == 0 && !defConsumed && defItem.equals("Focus Sash", true) && defender.currentHp == defender.maxHp) {
            newDefenderHp = 1
            defConsumed = true
            extraLogs += "${defender.pokemon.nickname} hung on using Focus Sash!"
        }

        // Air Balloon pops when hit by any damaging move
        if (finalDmg > 0 && !defConsumed && defItem.equals("Air Balloon", true)) {
            defConsumed = true
            extraLogs += "${defender.pokemon.nickname}'s Air Balloon popped!"
        }

        // Oran Berry / Sitrus Berry heal when surviving below or at 50% HP
        if (newDefenderHp in 1 until defender.maxHp && !defConsumed && newDefenderHp * 2 <= defender.maxHp) {
            when {
                defItem.equals("Oran Berry", true) -> {
                    val healedHp = (newDefenderHp + 10).coerceAtMost(defender.maxHp)
                    extraLogs += "${defender.pokemon.nickname} ate Oran Berry (+${healedHp - newDefenderHp} HP)!"
                    newDefenderHp = healedHp
                    defConsumed = true
                }
                defItem.equals("Sitrus Berry", true) -> {
                    val healAmt = (defender.maxHp / 4).coerceAtLeast(1)
                    val healedHp = (newDefenderHp + healAmt).coerceAtMost(defender.maxHp)
                    extraLogs += "${defender.pokemon.nickname} ate Sitrus Berry (+${healedHp - newDefenderHp} HP)!"
                    newDefenderHp = healedHp
                    defConsumed = true
                }
            }
        }

        nextState = updateCombatant(nextState, isPlayer = !attackerIsPlayer) {
            it.copy(currentHp = newDefenderHp, heldItemConsumed = defConsumed)
        }

        // Attacker recoil / healing items + Defender Rocky Helmet
        var nextAttackerHp = attacker.currentHp
        if (atkItem.equals("Shell Bell", true) && newDefenderHp < defender.currentHp) {
            val heal = (finalDmg / 8).coerceAtLeast(1)
            nextAttackerHp = (nextAttackerHp + heal).coerceAtMost(attacker.maxHp)
        }
        if (atkItem.equals("Life Orb", true)) {
            val recoil = (attacker.maxHp / 10).coerceAtLeast(1)
            nextAttackerHp = (nextAttackerHp - recoil).coerceAtLeast(0)
            extraLogs += "${attacker.pokemon.nickname} lost -$recoil HP to Life Orb!"
        }
        if (defItem.equals("Rocky Helmet", true) && move.category == MoveCategory.PHYSICAL && nextAttackerHp > 0) {
            val rocky = (attacker.maxHp / 6).coerceAtLeast(1)
            nextAttackerHp = (nextAttackerHp - rocky).coerceAtLeast(0)
            extraLogs += "${attacker.pokemon.nickname} was hurt (-$rocky HP) by Rocky Helmet!"
        }
        if (nextAttackerHp != attacker.currentHp) {
            nextState = updateCombatant(nextState, isPlayer = attackerIsPlayer) {
                it.copy(currentHp = nextAttackerHp)
            }
        }

        val critTag = if (isCrit) " Crit!" else ""
        val effTag = when {
            eff >= 2.0 -> " Super effective!"
            eff < 1.0 -> " Not very effective..."
            else -> ""
        }
        val baseLine = "${attacker.pokemon.nickname} used ${move.name} (-$finalDmg HP)!$critTag$effTag"
        val combinedLog = if (extraLogs.isEmpty()) baseLine else "$baseLine ${extraLogs.joinToString(" ")}"
        return SingleHitOutcome(
            nextState = nextState,
            logLine = combinedLog,
            effectiveness = eff
        )
    }

    private fun updateCombatant(
        state: RouteBattleState,
        isPlayer: Boolean,
        transform: (BattleCombatant) -> BattleCombatant
    ): RouteBattleState = if (isPlayer) {
        state.copy(
            playerTeam = state.playerTeam.mapIndexed { idx, c ->
                if (idx == state.activePlayerIndex) transform(c) else c
            }
        )
    } else {
        state.copy(
            enemyTeam = state.enemyTeam.mapIndexed { idx, c ->
                if (idx == state.activeEnemyIndex) transform(c) else c
            }
        )
    }

    private fun updateAttackerPps(
        state: RouteBattleState,
        attackerIsPlayer: Boolean,
        newPps: Map<String, Int>
    ): RouteBattleState = if (attackerIsPlayer) {
        state.copy(
            playerTeam = state.playerTeam.mapIndexed { idx, c ->
                if (idx == state.activePlayerIndex) c.copy(movePps = newPps) else c
            }
        )
    } else {
        state.copy(
            enemyTeam = state.enemyTeam.mapIndexed { idx, c ->
                if (idx == state.activeEnemyIndex) c.copy(movePps = newPps) else c
            }
        )
    }

    private fun applyDamageAndPp(
        state: RouteBattleState,
        attackerIsPlayer: Boolean,
        attackerPps: Map<String, Int>,
        newDefenderHp: Int
    ): RouteBattleState = if (attackerIsPlayer) {
        state.copy(
            playerTeam = state.playerTeam.mapIndexed { idx, c ->
                if (idx == state.activePlayerIndex) c.copy(movePps = attackerPps) else c
            },
            enemyTeam = state.enemyTeam.mapIndexed { idx, c ->
                if (idx == state.activeEnemyIndex) c.copy(currentHp = newDefenderHp) else c
            }
        )
    } else {
        state.copy(
            enemyTeam = state.enemyTeam.mapIndexed { idx, c ->
                if (idx == state.activeEnemyIndex) c.copy(movePps = attackerPps) else c
            },
            playerTeam = state.playerTeam.mapIndexed { idx, c ->
                if (idx == state.activePlayerIndex) c.copy(currentHp = newDefenderHp) else c
            }
        )
    }

    private fun pickEnemyMove(
        enemy: BattleCombatant,
        player: BattleCombatant,
        rng: Random
    ): MoveDefinition {
        val candidates = enemy.pokemon.moves.mapNotNull { BattleDataCatalog.findMove(it) }
            .ifEmpty { listOf(BattleDataCatalog.defaultFallbackMove(enemy.pokemon.types.first())) }
        val damaging = candidates.filter { it.power > 0 && TypeChart.multiplier(it.type, player.pokemon.types) > 0.0 }
        return if (damaging.isNotEmpty() && rng.nextInt(100) < 85) {
            damaging[rng.nextInt(damaging.size)]
        } else {
            candidates[rng.nextInt(candidates.size)]
        }
    }

    private fun toCombatant(pokemon: WalkerPokemon, participated: Boolean): BattleCombatant {
        val stats = computeStats(pokemon)
        val moves = pokemon.moves.ifEmpty {
            BattleDataCatalog.defaultMovesFor(pokemon.speciesId, pokemon.level)
        }
        val movePps = moves.associateWith { name ->
            BattleDataCatalog.findMove(name)?.maxPp ?: 20
        }
        return BattleCombatant(
            pokemon = pokemon.copy(moves = moves),
            maxHp = stats.hp,
            currentHp = stats.hp,
            movePps = movePps,
            participated = participated
        )
    }
}
