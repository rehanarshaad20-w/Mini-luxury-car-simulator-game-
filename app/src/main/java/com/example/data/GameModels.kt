package com.example.data

import androidx.compose.ui.graphics.Color

enum class ScreenRoute {
    MAIN_MENU,
    GARAGE,
    PLAYING
}

enum class GameMode {
    FREE_DRIVE,
    CITY_RACE
}

enum class SteeringMode(val label: String) {
    WHEEL("Steering Wheel"),
    BUTTONS("Arrow Buttons"),
    TILT("Tilt Steering")
}

enum class TimeOfDayMode(val label: String) {
    DAY("Day"),
    SUNSET("Sunset"),
    NIGHT("Night"),
    AUTO("Auto Cycle")
}

enum class GraphicsQuality(
    val label: String,
    val drawDistance: Float,
    val trafficCount: Int,
    val particleScale: Float,
    val showHeadlightPools: Boolean,
    val specularPower: Float
) {
    LOW("Low", 165f, 8, 0.4f, false, 16f),
    MEDIUM("Medium", 225f, 14, 0.7f, true, 32f),
    HIGH("High", 310f, 20, 1.0f, true, 48f),
    ULTRA("Ultra HD", 420f, 26, 1.3f, true, 72f)
}

enum class CameraMode(val label: String) {
    CHASE_CLOSE("Chase"),
    CHASE_FAR("Wide"),
    HOOD("Hood"),
    ORBIT("Cinematic")
}

enum class WheelStyle(val id: Int, val label: String, val price: Int) {
    MULTI_SPOKE(0, "Luxury Multi", 0),
    GOLD_DISH(1, "Gold Forged", 1200),
    CARBON_FIVE(2, "Carbon 5-Spoke", 1800),
    AERO_TURBINE(3, "Aero Turbine", 2500)
}

enum class SpoilerStyle(val id: Int, val label: String, val price: Int) {
    NONE(0, "Clean", 0),
    CARBON_LIP(1, "Carbon Lip", 800),
    GT_WING(2, "GT Wing", 1600),
    DUAL_SWAN(3, "Hyper Aero", 2800)
}

enum class CarBodyStyle {
    HYPER_W16,      // Bugatti
    WEDGE_V12,      // Lamborghini
    AERO_SCUDERIA,  // Ferrari
    GT_LONG_NOSE,   // Mercedes AMG GT / Maybach
    COUPE_SPORT     // BMW M4 / i8
}

enum class EngineSoundType(val baseHz: Float, val harmonicMix: Float, val turboWhistle: Float, val label: String) {
    W16_QUAD(54f, 0.65f, 0.42f, "W16 Quad-Turbo"),
    V12_HOWL(74f, 0.85f, 0.14f, "V12 Atmos"),
    V10_SCREAM(82f, 0.90f, 0.12f, "V10 High-Rev"),
    V8_BITURBO(60f, 0.72f, 0.28f, "V8 Bi-Turbo"),
    I6_HYBRID(68f, 0.58f, 0.50f, "Turbo Hybrid")
}

data class PaintOption(
    val id: Int,
    val name: String,
    val colorHex: Long,
    val accentHex: Long,
    val price: Int
) {
    val color: Color get() = Color(colorHex)
    val r: Float get() = ((colorHex shr 16) and 0xFF) / 255f
    val g: Float get() = ((colorHex shr 8) and 0xFF) / 255f
    val b: Float get() = (colorHex and 0xFF) / 255f
    val ar: Float get() = ((accentHex shr 16) and 0xFF) / 255f
    val ag: Float get() = ((accentHex shr 8) and 0xFF) / 255f
    val ab: Float get() = (accentHex and 0xFF) / 255f
}

object PaintPalette {
    val options = listOf(
        PaintOption(0, "Champagne Gold", 0xFFD9B44A, 0xFF1B1E26, 0),
        PaintOption(1, "Obsidian Gloss", 0xFF181C26, 0xFFD9B44A, 0),
        PaintOption(2, "Pearl Alabaster", 0xFFE8ECF2, 0xFF1E222D, 0),
        PaintOption(3, "Rosso Corsa", 0xFFD91E36, 0xFF12141A, 600),
        PaintOption(4, "Cobalt Monaco", 0xFF1B65D6, 0xFFE2E8F0, 600),
        PaintOption(5, "Verde Mantis", 0xFF33B85A, 0xFF14181F, 800),
        PaintOption(6, "Satin Copper", 0xFFC96F3B, 0xFF151820, 950),
        PaintOption(7, "Royal Amethyst", 0xFF6B3EC7, 0xFFF3D678, 1200)
    )

    fun byId(id: Int): PaintOption = options.firstOrNull { it.id == id } ?: options.first()
}

data class CarSpec(
    val id: String,
    val brand: String,
    val model: String,
    val price: Int,
    val bodyStyle: CarBodyStyle,
    val soundType: EngineSoundType,
    val defaultPaintId: Int,
    val defaultWheelId: Int,
    val defaultSpoilerId: Int,
    val baseTopSpeedKmh: Float,
    val baseAccel: Float,
    val baseHandling: Float,
    val baseBraking: Float,
    val baseNitro: Float,
    val lengthScale: Float,
    val widthScale: Float,
    val heightScale: Float
) {
    val fullName: String get() = "$brand $model"
}

object CarCatalog {
    val cars = listOf(
        CarSpec(
            id = "bmw_m4",
            brand = "BMW",
            model = "M4 Mini",
            price = 0,
            bodyStyle = CarBodyStyle.COUPE_SPORT,
            soundType = EngineSoundType.I6_HYBRID,
            defaultPaintId = 4,
            defaultWheelId = 0,
            defaultSpoilerId = 1,
            baseTopSpeedKmh = 215f,
            baseAccel = 0.70f,
            baseHandling = 0.78f,
            baseBraking = 0.76f,
            baseNitro = 0.70f,
            lengthScale = 1.00f,
            widthScale = 1.00f,
            heightScale = 1.02f
        ),
        CarSpec(
            id = "bmw_i8",
            brand = "BMW",
            model = "i8 Vision Mini",
            price = 3800,
            bodyStyle = CarBodyStyle.COUPE_SPORT,
            soundType = EngineSoundType.I6_HYBRID,
            defaultPaintId = 2,
            defaultWheelId = 3,
            defaultSpoilerId = 0,
            baseTopSpeedKmh = 228f,
            baseAccel = 0.75f,
            baseHandling = 0.82f,
            baseBraking = 0.79f,
            baseNitro = 0.78f,
            lengthScale = 1.02f,
            widthScale = 1.03f,
            heightScale = 0.94f
        ),
        CarSpec(
            id = "merc_maybach",
            brand = "Mercedes",
            model = "Maybach S Mini",
            price = 4500,
            bodyStyle = CarBodyStyle.GT_LONG_NOSE,
            soundType = EngineSoundType.V8_BITURBO,
            defaultPaintId = 1,
            defaultWheelId = 1,
            defaultSpoilerId = 0,
            baseTopSpeedKmh = 224f,
            baseAccel = 0.72f,
            baseHandling = 0.74f,
            baseBraking = 0.82f,
            baseNitro = 0.72f,
            lengthScale = 1.12f,
            widthScale = 1.05f,
            heightScale = 1.08f
        ),
        CarSpec(
            id = "merc_amg_gt",
            brand = "Mercedes",
            model = "AMG GT Mini",
            price = 6200,
            bodyStyle = CarBodyStyle.GT_LONG_NOSE,
            soundType = EngineSoundType.V8_BITURBO,
            defaultPaintId = 0,
            defaultWheelId = 2,
            defaultSpoilerId = 2,
            baseTopSpeedKmh = 248f,
            baseAccel = 0.80f,
            baseHandling = 0.84f,
            baseBraking = 0.84f,
            baseNitro = 0.80f,
            lengthScale = 1.06f,
            widthScale = 1.05f,
            heightScale = 0.95f
        ),
        CarSpec(
            id = "ferrari_f8",
            brand = "Ferrari",
            model = "F8 Tributo Mini",
            price = 8500,
            bodyStyle = CarBodyStyle.AERO_SCUDERIA,
            soundType = EngineSoundType.V8_BITURBO,
            defaultPaintId = 3,
            defaultWheelId = 1,
            defaultSpoilerId = 1,
            baseTopSpeedKmh = 262f,
            baseAccel = 0.86f,
            baseHandling = 0.88f,
            baseBraking = 0.87f,
            baseNitro = 0.82f,
            lengthScale = 1.04f,
            widthScale = 1.06f,
            heightScale = 0.90f
        ),
        CarSpec(
            id = "lambo_huracan",
            brand = "Lamborghini",
            model = "Huracán Mini",
            price = 9800,
            bodyStyle = CarBodyStyle.WEDGE_V12,
            soundType = EngineSoundType.V10_SCREAM,
            defaultPaintId = 5,
            defaultWheelId = 2,
            defaultSpoilerId = 2,
            baseTopSpeedKmh = 268f,
            baseAccel = 0.88f,
            baseHandling = 0.86f,
            baseBraking = 0.86f,
            baseNitro = 0.84f,
            lengthScale = 1.03f,
            widthScale = 1.08f,
            heightScale = 0.88f
        ),
        CarSpec(
            id = "ferrari_laferrari",
            brand = "Ferrari",
            model = "LaFerrari Mini",
            price = 13500,
            bodyStyle = CarBodyStyle.AERO_SCUDERIA,
            soundType = EngineSoundType.V12_HOWL,
            defaultPaintId = 3,
            defaultWheelId = 2,
            defaultSpoilerId = 3,
            baseTopSpeedKmh = 285f,
            baseAccel = 0.92f,
            baseHandling = 0.91f,
            baseBraking = 0.92f,
            baseNitro = 0.88f,
            lengthScale = 1.07f,
            widthScale = 1.09f,
            heightScale = 0.87f
        ),
        CarSpec(
            id = "lambo_aventador",
            brand = "Lamborghini",
            model = "Aventador Mini",
            price = 15200,
            bodyStyle = CarBodyStyle.WEDGE_V12,
            soundType = EngineSoundType.V12_HOWL,
            defaultPaintId = 6,
            defaultWheelId = 3,
            defaultSpoilerId = 2,
            baseTopSpeedKmh = 290f,
            baseAccel = 0.93f,
            baseHandling = 0.89f,
            baseBraking = 0.90f,
            baseNitro = 0.90f,
            lengthScale = 1.08f,
            widthScale = 1.12f,
            heightScale = 0.85f
        ),
        CarSpec(
            id = "bugatti_chiron",
            brand = "Bugatti",
            model = "Chiron Mini",
            price = 19500,
            bodyStyle = CarBodyStyle.HYPER_W16,
            soundType = EngineSoundType.W16_QUAD,
            defaultPaintId = 4,
            defaultWheelId = 1,
            defaultSpoilerId = 1,
            baseTopSpeedKmh = 312f,
            baseAccel = 0.96f,
            baseHandling = 0.92f,
            baseBraking = 0.94f,
            baseNitro = 0.95f,
            lengthScale = 1.09f,
            widthScale = 1.13f,
            heightScale = 0.89f
        ),
        CarSpec(
            id = "bugatti_mistral",
            brand = "Bugatti",
            model = "Mistral Mini",
            price = 25000,
            bodyStyle = CarBodyStyle.HYPER_W16,
            soundType = EngineSoundType.W16_QUAD,
            defaultPaintId = 0,
            defaultWheelId = 3,
            defaultSpoilerId = 3,
            baseTopSpeedKmh = 328f,
            baseAccel = 1.00f,
            baseHandling = 0.96f,
            baseBraking = 0.97f,
            baseNitro = 1.00f,
            lengthScale = 1.11f,
            widthScale = 1.15f,
            heightScale = 0.84f
        )
    )

    fun byId(id: String): CarSpec = cars.firstOrNull { it.id == id } ?: cars.first()
}

data class MissionDef(
    val id: String,
    val title: String,
    val description: String,
    val targetValue: Int,
    val rewardCoins: Int,
    val unitLabel: String
)

object MissionCatalog {
    val missions = listOf(
        MissionDef("coin_hunter", "Coin Hunter", "Collect floating golden coins around the city", 10, 1200, "Coins"),
        MissionDef("speed_demon", "Speed Trap", "Hit 190 km/h on a luxury boulevard", 190, 1000, "km/h"),
        MissionDef("drift_artist", "Drift Artist", "Chain 600 meters of smooth drifting", 600, 1500, "m"),
        MissionDef("night_cruiser", "Night Cruiser", "Drive 1,000 meters under the city night lights", 1000, 1300, "m"),
        MissionDef("podium_finish", "Grand Prix Winner", "Finish 1st place in the 3-lap City Race", 1, 2500, "Win"),
        MissionDef("city_explorer", "Boulevard Explorer", "Cruise 3,000 total meters in Free Drive", 3000, 1800, "m")
    )
}

data class CarCustomizationState(
    val carId: String,
    val isUnlocked: Boolean,
    val paintId: Int,
    val wheelId: Int,
    val spoilerId: Int,
    val engineLevel: Int,   // 0..5
    val turboLevel: Int,    // 0..5
    val handlingLevel: Int, // 0..5
    val brakeLevel: Int     // 0..5
) {
    fun effectiveTopSpeed(spec: CarSpec): Float = spec.baseTopSpeedKmh + engineLevel * 9f + turboLevel * 5f
    fun effectiveAccel(spec: CarSpec): Float = (spec.baseAccel + engineLevel * 0.035f + turboLevel * 0.025f).coerceAtMost(1.25f)
    fun effectiveHandling(spec: CarSpec): Float = (spec.baseHandling + handlingLevel * 0.045f).coerceAtMost(1.28f)
    fun effectiveBraking(spec: CarSpec): Float = (spec.baseBraking + brakeLevel * 0.04f).coerceAtMost(1.25f)
    fun effectiveNitro(spec: CarSpec): Float = (spec.baseNitro + turboLevel * 0.045f).coerceAtMost(1.30f)

    fun upgradeCost(currentLevel: Int): Int = 550 + currentLevel * 650
}

data class GameSettings(
    val steeringMode: SteeringMode = SteeringMode.WHEEL,
    val timeOfDayMode: TimeOfDayMode = TimeOfDayMode.AUTO,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    val masterVolume: Float = 0.85f,
    val engineVolume: Float = 0.80f,
    val trafficEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val headlightsOn: Boolean = true
)

data class RaceFinishResult(
    val placement: Int,
    val totalTimeSec: Float,
    val coinReward: Int,
    val isNewBest: Boolean,
    val playerCarName: String
)

data class MiniMapDot(
    val nx: Float, // -1..1
    val nz: Float, // -1..1
    val type: Int  // 0=traffic, 1=coin, 2=rival, 3=checkpoint
)

data class HudSnapshot(
    val speedKmh: Int = 0,
    val gearLabel: String = "D1",
    val rpmRatio: Float = 0.1f,
    val nitroRatio: Float = 1f,
    val isNitroActive: Boolean = false,
    val isReverseGear: Boolean = false,
    val isDrifting: Boolean = false,
    val driftBonusCoins: Int = 0,
    val sessionCoinsEarned: Int = 0,
    val timeOfDayNormalized: Float = 0.75f, // 0=midnight, 0.25=dawn, 0.5=noon, 0.75=sunset
    val cameraMode: CameraMode = CameraMode.CHASE_CLOSE,
    val raceLap: Int = 1,
    val raceTotalLaps: Int = 3,
    val racePosition: Int = 1,
    val raceTimeSec: Float = 0f,
    val raceCountdown: Int = 0, // >0 means 3,2,1 countdown
    val trafficLightColor: Int = 0, // 0=green, 1=yellow, 2=red (nearest)
    val playerNx: Float = 0f,
    val playerNz: Float = 0f,
    val playerHeadingRad: Float = 0f,
    val miniMapDots: List<MiniMapDot> = emptyList(),
    val missionToast: String? = null,
    val steeringWheelAngleDeg: Float = 0f
)
