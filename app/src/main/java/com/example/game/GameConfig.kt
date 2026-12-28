package com.example.game

/**
 * GameConfig — Single source of truth for all tunable game balance,
 * car stats, paint/rim customization, 16 progressive missions,
 * 3 visual themes, and monetization hook points.
 *
 * Designed for instant reskinning with zero external data files.
 */
object GameConfig {

    // --- Highway Geometry Constants ---
    const val LANE_COUNT = 4
    const val LANE_WIDTH = 3.2f
    const val ROAD_WIDTH = LANE_COUNT * LANE_WIDTH // 12.8m wide 4-lane highway
    const val ROAD_HALF_WIDTH = ROAD_WIDTH * 0.5f
    const val PLAYER_HALF_WIDTH = 1.05f
    const val CAR_LENGTH = 4.6f
    const val ROAD_SEGMENT_LENGTH = 26f
    const val ROAD_SEGMENT_COUNT = 12
    const val TOTAL_ROAD_LENGTH = ROAD_SEGMENT_LENGTH * ROAD_SEGMENT_COUNT

    // --- Physics & Arcade Feel ---
    const val BASE_GRAVITY_STEER_ACCEL = 22f
    const val DRIFT_LATERAL_BONUS = 1.32f
    const val DRIFT_MAX_YAW_DEG = 19f
    const val NITRO_SPEED_BONUS = 36f // world units/sec added (~+95 km/h feel)
    const val NITRO_DRAIN_PER_SEC = 28f
    const val NITRO_DRIFT_CHARGE_PER_SEC = 24f
    const val NITRO_PASSIVE_CHARGE_PER_SEC = 3.2f
    const val NITRO_NEAR_MISS_REFILL = 18f
    const val NITRO_CELL_REFILL = 36f
    const val NITRO_TAKEDOWN_REFILL = 28f
    const val UNIT_TO_KMH = 3.2f // converts world speed to displayed km/h

    // --- Rewards ---
    const val CASH_NEAR_MISS = 25
    const val CASH_TAKEDOWN = 150
    const val CASH_ORB_VALUE = 45
    const val CASH_PER_100M = 12

    // --- Slow Motion & Hit-Stop ---
    const val TAKEDOWN_SLOWMO_DURATION = 0.85f
    const val TAKEDOWN_SLOWMO_SCALE = 0.28f

    // --- Police Heat ---
    const val POLICE_TRIGGER_TIME = 12f
    const val POLICE_TRIGGER_SPEED_KMH = 175f

    // --- Camera ---
    const val BASE_FOV_DEG = 56f
    const val MAX_SPEED_FOV_DEG = 68f
    const val NITRO_FOV_DEG = 80f

    // --- Car Archetypes ---
    data class CarSpec(
        val id: String,
        val name: String,
        val tier: String,
        val price: Int,
        val baseTopSpeed: Float,     // world units/sec
        val baseAccel: Float,        // world units/sec^2
        val baseNitroPower: Float,   // multiplier around 1.0..1.35
        val baseHandling: Float,     // lateral responsiveness
        val defaultPaintIndex: Int,
        val defaultRimIndex: Int,
        val bodyStyle: Int,          // 0=Wedge GT, 1=Twin-Aero, 2=Endurance Wide, 3=Apex Blade
        val wingHeight: Float,
        val bodyWidthScale: Float
    )

    val CARS: List<CarSpec> = listOf(
        CarSpec(
            id = "valkyrie_gt",
            name = "VALKYRIE GT",
            tier = "CLASS C",
            price = 0,
            baseTopSpeed = 62f,   // ~198 km/h base, ~310+ with nitro & upgrades
            baseAccel = 19f,
            baseNitroPower = 1.0f,
            baseHandling = 1.0f,
            defaultPaintIndex = 0,
            defaultRimIndex = 0,
            bodyStyle = 0,
            wingHeight = 0.56f,
            bodyWidthScale = 1.0f
        ),
        CarSpec(
            id = "phantom_r9",
            name = "PHANTOM R9",
            tier = "CLASS B",
            price = 2500,
            baseTopSpeed = 69f,
            baseAccel = 22.5f,
            baseNitroPower = 1.12f,
            baseHandling = 1.10f,
            defaultPaintIndex = 1,
            defaultRimIndex = 1,
            bodyStyle = 1,
            wingHeight = 0.72f,
            bodyWidthScale = 1.04f
        ),
        CarSpec(
            id = "solaris_x",
            name = "SOLARIS X",
            tier = "CLASS A",
            price = 6500,
            baseTopSpeed = 76f,
            baseAccel = 26f,
            baseNitroPower = 1.24f,
            baseHandling = 1.18f,
            defaultPaintIndex = 2,
            defaultRimIndex = 2,
            bodyStyle = 2,
            wingHeight = 0.80f,
            bodyWidthScale = 1.08f
        ),
        CarSpec(
            id = "hyperion_v12",
            name = "HYPERION V12",
            tier = "CLASS S",
            price = 14000,
            baseTopSpeed = 84f,
            baseAccel = 30.5f,
            baseNitroPower = 1.38f,
            baseHandling = 1.28f,
            defaultPaintIndex = 3,
            defaultRimIndex = 3,
            bodyStyle = 3,
            wingHeight = 0.90f,
            bodyWidthScale = 1.11f
        )
    )

    // --- Paint & Rim Swatches ---
    data class ColorSwatch(
        val name: String,
        val r: Float,
        val g: Float,
        val b: Float,
        val argb: Long
    )

    val PAINT_SWATCHES: List<ColorSwatch> = listOf(
        ColorSwatch("Electric Cyan", 0.04f, 0.86f, 0.98f, 0xFF0ADCFAL),
        ColorSwatch("Crimson Blaze", 0.96f, 0.14f, 0.24f, 0xFFF5243DL),
        ColorSwatch("Solar Gold", 1.00f, 0.72f, 0.08f, 0xFFFFB814L),
        ColorSwatch("Cyber Magenta", 0.96f, 0.16f, 0.82f, 0xFFF529D1L),
        ColorSwatch("Emerald Surge", 0.08f, 0.90f, 0.48f, 0xFF14E67AL),
        ColorSwatch("Arctic Pearl", 0.92f, 0.95f, 0.99f, 0xFFEBF2FCL),
        ColorSwatch("Obsidian", 0.14f, 0.16f, 0.21f, 0xFF242936L),
        ColorSwatch("Cobalt Pulse", 0.20f, 0.36f, 0.98f, 0xFF335CFAL)
    )

    val RIM_SWATCHES: List<ColorSwatch> = listOf(
        ColorSwatch("Titanium", 0.78f, 0.82f, 0.88f, 0xFFC7D1E0L),
        ColorSwatch("Matte Gold", 0.95f, 0.74f, 0.24f, 0xFFF2BD3DL),
        ColorSwatch("Neon Cyan", 0.08f, 0.95f, 1.00f, 0xFF14F2FFL),
        ColorSwatch("Plasma Red", 1.00f, 0.20f, 0.26f, 0xFFFF3342L),
        ColorSwatch("Acid Lime", 0.62f, 1.00f, 0.12f, 0xFF9EFF1FL),
        ColorSwatch("Stealth", 0.18f, 0.20f, 0.24f, 0xFF2E333DL)
    )

    const val MAX_UPGRADE_LEVEL = 5

    fun upgradeCost(currentLevel: Int): Int {
        return when (currentLevel) {
            0 -> 350
            1 -> 750
            2 -> 1400
            3 -> 2400
            4 -> 3900
            else -> 0
        }
    }

    // --- Effective Upgraded Stats ---
    fun effectiveTopSpeed(car: CarSpec, speedLevel: Int): Float =
        car.baseTopSpeed + speedLevel * 3.8f

    fun effectiveAccel(car: CarSpec, accelLevel: Int): Float =
        car.baseAccel + accelLevel * 2.2f

    fun effectiveNitroPower(car: CarSpec, nitroLevel: Int): Float =
        car.baseNitroPower + nitroLevel * 0.08f

    fun effectiveHandling(car: CarSpec, handlingLevel: Int): Float =
        car.baseHandling + handlingLevel * 0.09f

    // --- 3 Switchable Visual Themes ---
    enum class ThemeId(val displayName: String, val shortLabel: String) {
        NEON_CYBER("Neon Cyber City", "Cyber"),
        SUNSET_CANYON("Sunset Canyon", "Canyon"),
        COASTAL_MIDNIGHT("Coastal Midnight", "Coastal")
    }

    data class VisualTheme(
        val id: ThemeId,
        val skyTop: FloatArray,
        val skyHorizon: FloatArray,
        val fogColor: FloatArray,
        val fogDensity: Float,
        val sunDir: FloatArray,
        val sunColor: FloatArray,
        val ambientColor: FloatArray,
        val roadBase: FloatArray,
        val roadStripe: FloatArray,
        val roadEdgeGlow: FloatArray,
        val groundColor: FloatArray,
        val propPrimary: FloatArray,
        val propSecondary: FloatArray,
        val propAccent: FloatArray,
        val propAccentAlt: FloatArray,
        val roadSheen: Float,         // rain-slick specular reflection intensity
        val accentHex: Long,
        val secondaryHex: Long
    )

    val THEMES: Map<ThemeId, VisualTheme> = mapOf(
        ThemeId.NEON_CYBER to VisualTheme(
            id = ThemeId.NEON_CYBER,
            skyTop = floatArrayOf(0.03f, 0.03f, 0.11f),
            skyHorizon = floatArrayOf(0.24f, 0.07f, 0.34f),
            fogColor = floatArrayOf(0.14f, 0.06f, 0.24f),
            fogDensity = 0.0115f,
            sunDir = floatArrayOf(-0.35f, 0.65f, -0.55f),
            sunColor = floatArrayOf(0.62f, 0.72f, 1.00f),
            ambientColor = floatArrayOf(0.18f, 0.14f, 0.28f),
            roadBase = floatArrayOf(0.09f, 0.10f, 0.15f),
            roadStripe = floatArrayOf(0.86f, 0.94f, 1.00f),
            roadEdgeGlow = floatArrayOf(0.06f, 0.92f, 1.00f),
            groundColor = floatArrayOf(0.04f, 0.04f, 0.09f),
            propPrimary = floatArrayOf(0.08f, 0.09f, 0.18f),
            propSecondary = floatArrayOf(0.12f, 0.10f, 0.24f),
            propAccent = floatArrayOf(0.05f, 0.95f, 1.00f),
            propAccentAlt = floatArrayOf(1.00f, 0.16f, 0.76f),
            roadSheen = 0.92f,
            accentHex = 0xFF0DF2FFL,
            secondaryHex = 0xFFFF29C1L
        ),
        ThemeId.SUNSET_CANYON to VisualTheme(
            id = ThemeId.SUNSET_CANYON,
            skyTop = floatArrayOf(0.19f, 0.10f, 0.32f),
            skyHorizon = floatArrayOf(0.98f, 0.46f, 0.20f),
            fogColor = floatArrayOf(0.88f, 0.42f, 0.22f),
            fogDensity = 0.0092f,
            sunDir = floatArrayOf(0.28f, 0.42f, -0.82f),
            sunColor = floatArrayOf(1.00f, 0.78f, 0.48f),
            ambientColor = floatArrayOf(0.38f, 0.21f, 0.18f),
            roadBase = floatArrayOf(0.16f, 0.14f, 0.16f),
            roadStripe = floatArrayOf(1.00f, 0.80f, 0.28f),
            roadEdgeGlow = floatArrayOf(1.00f, 0.56f, 0.16f),
            groundColor = floatArrayOf(0.56f, 0.25f, 0.14f),
            propPrimary = floatArrayOf(0.64f, 0.26f, 0.16f),
            propSecondary = floatArrayOf(0.48f, 0.19f, 0.13f),
            propAccent = floatArrayOf(1.00f, 0.66f, 0.22f),
            propAccentAlt = floatArrayOf(0.98f, 0.36f, 0.20f),
            roadSheen = 0.45f,
            accentHex = 0xFFFFA826L,
            secondaryHex = 0xFFFF5233L
        ),
        ThemeId.COASTAL_MIDNIGHT to VisualTheme(
            id = ThemeId.COASTAL_MIDNIGHT,
            skyTop = floatArrayOf(0.02f, 0.06f, 0.14f),
            skyHorizon = floatArrayOf(0.06f, 0.26f, 0.36f),
            fogColor = floatArrayOf(0.05f, 0.19f, 0.28f),
            fogDensity = 0.0102f,
            sunDir = floatArrayOf(-0.45f, 0.58f, -0.60f),
            sunColor = floatArrayOf(0.64f, 0.90f, 1.00f),
            ambientColor = floatArrayOf(0.10f, 0.22f, 0.30f),
            roadBase = floatArrayOf(0.11f, 0.14f, 0.18f),
            roadStripe = floatArrayOf(0.90f, 0.96f, 1.00f),
            roadEdgeGlow = floatArrayOf(0.14f, 0.95f, 0.78f),
            groundColor = floatArrayOf(0.02f, 0.13f, 0.20f),
            propPrimary = floatArrayOf(0.12f, 0.18f, 0.26f),
            propSecondary = floatArrayOf(0.08f, 0.14f, 0.22f),
            propAccent = floatArrayOf(0.16f, 0.98f, 0.80f),
            propAccentAlt = floatArrayOf(0.32f, 0.68f, 1.00f),
            roadSheen = 0.78f,
            accentHex = 0xFF29FACCL,
            secondaryHex = 0xFF52ADFFL
        )
    )

    // --- 16 Progressive Asphalt-Style Missions ---
    enum class MissionType {
        DISTANCE_M,
        NEAR_MISSES,
        TOP_SPEED_KMH,
        DRIFT_SECONDS,
        NITRO_PICKUPS,
        CASH_PICKUPS,
        TAKEDOWNS,
        BOOST_TAKEDOWNS,
        POLICE_SURVIVE_SEC
    }

    data class MissionDef(
        val id: Int,
        val title: String,
        val description: String,
        val type: MissionType,
        val target: Float,
        val rewardCash: Int
    )

    val MISSIONS: List<MissionDef> = listOf(
        MissionDef(1, "WARMUP RUN", "Travel 500 m", MissionType.DISTANCE_M, 500f, 200),
        MissionDef(2, "CLOSE SHAVE", "Perform 5 Near-Misses", MissionType.NEAR_MISSES, 5f, 300),
        MissionDef(3, "SPEED CHECK", "Reach 210 km/h", MissionType.TOP_SPEED_KMH, 210f, 350),
        MissionDef(4, "SIDEWAYS STYLE", "Drift for 6 Seconds", MissionType.DRIFT_SECONDS, 6f, 400),
        MissionDef(5, "NITRO HUNGER", "Collect 4 Nitro Cells", MissionType.NITRO_PICKUPS, 4f, 450),
        MissionDef(6, "FIRST IMPACT", "Knockdown 1 Rival Racer", MissionType.TAKEDOWNS, 1f, 500),
        MissionDef(7, "RAZOR EDGE", "Perform 8 Near-Misses", MissionType.NEAR_MISSES, 8f, 600),
        MissionDef(8, "REDLINE", "Reach 250 km/h", MissionType.TOP_SPEED_KMH, 250f, 700),
        MissionDef(9, "STREET SWEEP", "Collect 6 Cash Orbs", MissionType.CASH_PICKUPS, 6f, 750),
        MissionDef(10, "DRIFT MASTER", "Drift for 15 Seconds", MissionType.DRIFT_SECONDS, 15f, 850),
        MissionDef(11, "SHOCKWAVE", "Knockdown 3 Rivals while Boosting", MissionType.BOOST_TAKEDOWNS, 3f, 1000),
        MissionDef(12, "HEAT RUNNER", "Survive 30s Police Heat", MissionType.POLICE_SURVIVE_SEC, 30f, 1100),
        MissionDef(13, "LONG HAUL", "Travel 2,000 m", MissionType.DISTANCE_M, 2000f, 1250),
        MissionDef(14, "MACH BREAKER", "Reach 295 km/h", MissionType.TOP_SPEED_KMH, 295f, 1400),
        MissionDef(15, "ENFORCER", "Knockdown 5 Rival Racers", MissionType.TAKEDOWNS, 5f, 1750),
        MissionDef(16, "MOST WANTED", "Survive 60s Police Heat", MissionType.POLICE_SURVIVE_SEC, 60f, 2500)
    )

    // --- AdMob / Monetization Integration Hooks ---
    object AdHooks {
        /**
         * Hook for interstitial ad after a race ends (e.g., every 3rd race).
         * Wire your AdMob InterstitialAd.show() callback here when shipping.
         */
        fun onRaceFinished(raceCount: Int, onContinue: () -> Unit) {
            onContinue()
        }

        /**
         * Hook for rewarded video ad to revive after a wreck.
         * Replace the immediate grant with your RewardedAd listener when monetizing.
         */
        fun showReviveRewarded(onRewardEarned: () -> Unit) {
            onRewardEarned()
        }

        /**
         * Hook for rewarded cash multiplier on race results.
         */
        fun showDoubleCashRewarded(onRewardEarned: () -> Unit) {
            onRewardEarned()
        }
    }
}
