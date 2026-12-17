package com.pkwalker.shared.model

import kotlinx.serialization.Serializable

@Serializable
enum class PokemonType {
    NORMAL, FIRE, WATER, ELECTRIC, GRASS, ICE,
    FIGHTING, POISON, GROUND, FLYING, PSYCHIC, BUG,
    ROCK, GHOST, DRAGON, DARK, STEEL, FAIRY
}

@Serializable
enum class PokemonFormat {
    PK1, PK2, PK3, PK4, PK5, PK6, PK7, PK8, PK9,
    PKSM_BNK, SHOWDOWN, SIMULATED
}

@Serializable
enum class GrowthRate {
    ERRATIC, FAST, MEDIUM_FAST, MEDIUM_SLOW, SLOW, FLUCTUATING
}

@Serializable
enum class CompanionGender(val symbol: String, val label: String) {
    MALE("\u2642", "Male"),
    FEMALE("\u2640", "Female"),
    GENDERLESS("\u2014", "Genderless"),
    UNKNOWN("", "Unknown")
}

@Serializable
enum class TemperatureUnit(val symbol: String, val label: String) {
    CELSIUS("\u00B0C", "Celsius (\u00B0C)"),
    FAHRENHEIT("\u00B0F", "Fahrenheit (\u00B0F)")
}

@Serializable
enum class SyncPerformanceMode(val label: String, val shortLabel: String) {
    BALANCED_RESPONSIVE("Responsive Sync", "Responsive"),
    BATTERY_SAVER("Battery Saver", "Battery Saver")
}

@Serializable
enum class StepTrackingSource(val label: String, val shortLabel: String) {
    BUILT_IN_SENSOR("Built-in Sensor", "Sensor"),
    HEALTH_APP("Health App", "Health App")
}

@Serializable
enum class DisplayTheme {
    LCD_MONOCHROME,
    FULL_COLOR
}

@Serializable
enum class WeatherCondition(val label: String, val badgeText: String) {
    CLEAR("Clear", "SUN"),
    CLOUDY("Cloudy", "CLD"),
    RAIN("Rain", "RAIN"),
    STORM("Storm", "STRM"),
    SNOW("Snow", "SNOW"),
    FOG("Fog", "FOG"),
    NIGHT_CLEAR("Clear Night", "MOON")
}

@Serializable
enum class WalkerMood(val label: String, val glyph: String) {
    HAPPY("Happy", "♥"),
    CURIOUS("Curious", "!"),
    ENERGETIC("Energetic", "⚡"),
    COZY("Cozy", "♪"),
    SLEEPY("Sleepy", "zZ")
}

@Serializable
enum class CourseCategory(val label: String) {
    PRE_NATIONAL("Pre-National"),
    POST_NATIONAL("Post-National"),
    SPECIAL("Special"),
    BONUS_GEN5_9("Gen 5–9")
}

@Serializable
data class SpeciesMetadata(
    val dexNumber: Int,
    val name: String,
    val generation: Int,
    val primaryType: PokemonType,
    val secondaryType: PokemonType? = null,
    val baseExpYield: Int = 100,
    val growthRate: GrowthRate = GrowthRate.MEDIUM_FAST,
    val evolutionStage: Int = 0,
    val isLegendaryOrMythical: Boolean = false
) {
    val types: List<PokemonType>
        get() = listOfNotNull(primaryType, secondaryType)
}

@Serializable
data class StatSpread(
    val hp: Int = 0,
    val atk: Int = 0,
    val def: Int = 0,
    val spAtk: Int = 0,
    val spDef: Int = 0,
    val speed: Int = 0
)

@Serializable
data class WalkerPokemon(
    val id: String,
    val speciesId: Int,
    val formId: Int = 0,
    val nickname: String,
    val speciesName: String,
    val level: Int,
    val experience: Long,
    val friendship: Int = 70,
    val isShiny: Boolean = false,
    val types: List<PokemonType>,
    val generation: Int,
    val originFormat: PokemonFormat = PokemonFormat.SIMULATED,
    val originSource: String = "PKWalker",
    val heldItemName: String? = null,
    val rawPayloadBase64: String? = null,
    val otName: String = "",
    val otId: Int = 0,
    val otSecretId: Int = 0,
    val pid: Long = 0L,
    val nature: String = "Hardy",
    val ability: String = "Keen Eye",
    val ivs: StatSpread = StatSpread(15, 15, 15, 15, 15, 15),
    val evs: StatSpread = StatSpread(0, 0, 0, 0, 0, 0),
    val moves: List<String> = emptyList(),
    val stepsWalkedWith: Long = 0L,
    val customMovesModified: Boolean = false,
    val gender: CompanionGender = CompanionGender.UNKNOWN,
    val formName: String? = null
)

@Serializable
data class WalkerItem(
    val itemId: Int,
    val name: String,
    val category: String,
    val quantity: Int = 1
)

@Serializable
data class CourseEncounter(
    val speciesId: Int,
    val minSteps: Int,
    val level: Int,
    val weight: Int = 10
)

@Serializable
data class CourseItemDrop(
    val itemId: Int,
    val name: String,
    val category: String,
    val minSteps: Int,
    val weight: Int = 10
)

@Serializable
data class Course(
    val id: String,
    val name: String,
    val regionTag: String,
    val category: CourseCategory = CourseCategory.PRE_NATIONAL,
    val minWattsToUnlock: Int,
    val weatherBonusType: PokemonType,
    val wildPool: List<CourseEncounter>,
    val itemPool: List<CourseItemDrop>
)

@Serializable
data class WeatherState(
    val enabled: Boolean = false,
    val condition: WeatherCondition = WeatherCondition.CLEAR,
    val temperatureC: Double? = null,
    val locationLabel: String = "",
    val updatedAtEpochMs: Long = 0L
)

@Serializable
data class StrollSession(
    val activePokemon: WalkerPokemon? = null,
    val courseId: String = "refreshing_field",
    val unlockAllCourses: Boolean = false,
    val stepsThisStroll: Int = 0,
    val totalStepsToday: Int = 0,
    val lifetimeSteps: Long = 0L,
    val watts: Int = 0,
    val lifetimeWatts: Long = 0L,
    val xpEarnedThisStroll: Long = 0L,
    val pendingLevelUps: Int = 0,
    val uncappedXpMode: Boolean = false,
    val caughtVisitors: List<WalkerPokemon> = emptyList(),
    val foundItems: List<WalkerItem> = emptyList(),
    val mood: WalkerMood = WalkerMood.HAPPY,
    val lastEventText: String = "Ready for a stroll!",
    val weather: WeatherState = WeatherState(enabled = false),
    val theme: DisplayTheme = DisplayTheme.FULL_COLOR,
    val strollStartedAtEpochMs: Long = 0L,
    val currentHourBucket: Long = 0L,
    val stepsInCurrentHour: Int = 0,
    val lastGiftOrBoredEpochMs: Long = 0L,
    val lastGiftSummary: String? = null,
    val totalCompanionSeconds: Long = 0L,
    val lastCompanionTickEpochMs: Long = 0L,
    val totalVisitorsCaught: Int = 0,
    val rareVisitorsCaught: Int = 0,
    val legendaryEncountered: Int = 0,
    val shinyEncountered: Int = 0,
    val totalItemsFound: Int = 0,
    val totalGiftsReceived: Int = 0,
    val showDailyStepsOnWatchFace: Boolean = false,
    val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val temperatureUnitManuallySet: Boolean = false,
    val syncPerformanceMode: SyncPerformanceMode = SyncPerformanceMode.BALANCED_RESPONSIVE,
    val stepTrackingSource: StepTrackingSource = StepTrackingSource.BUILT_IN_SENSOR,
    val lastHealthDailySteps: Int = -1,
    val lastHealthEpochDay: Long = 0L,
    val trainerOtName: String = "",
    val trainerTid: Int = 0,
    val trainerSid: Int = 0,
    val unlockedEmblemsCount: Int = 0,
    val phoneWattsEarned: Long = 0L,
    val phoneWattsSpent: Long = 0L,
    val seenSpeciesIds: Set<Int> = emptySet(),
    val activeIncenseSpeciesId: Int? = null,
    val activeIncenseCourseId: String? = null,
    val caughtCourseSpeciesIds: Set<Int> = emptySet(),
    val updatedAtEpochMs: Long = 0L
)
