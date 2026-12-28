package com.example.game

import android.content.Context
import android.content.SharedPreferences

/**
 * Persistent local save data matching ConfigFile semantics using SharedPreferences.
 */
data class CarCustomState(
    val unlocked: Boolean,
    val paintIndex: Int,
    val rimIndex: Int,
    val speedLevel: Int,
    val accelLevel: Int,
    val nitroLevel: Int,
    val handlingLevel: Int
)

data class PlayerSaveData(
    val cash: Int,
    val selectedCarId: String,
    val selectedTheme: GameConfig.ThemeId,
    val bestDistanceM: Int,
    val bestScore: Int,
    val totalRaces: Int,
    val muted: Boolean,
    val completedMissionIds: Set<Int>,
    val missionProgress: Map<Int, Float>,
    val carStates: Map<String, CarCustomState>
)

class SaveStore(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): PlayerSaveData {
        val cash = prefs.getInt(KEY_CASH, 800) // friendly starter cash so players can try upgrades
        val selectedCarId = prefs.getString(KEY_SELECTED_CAR, GameConfig.CARS.first().id)
            ?: GameConfig.CARS.first().id
        val themeName = prefs.getString(KEY_THEME, GameConfig.ThemeId.NEON_CYBER.name)
        val selectedTheme = GameConfig.ThemeId.entries.firstOrNull { it.name == themeName }
            ?: GameConfig.ThemeId.NEON_CYBER
        val bestDist = prefs.getInt(KEY_BEST_DIST, 0)
        val bestScore = prefs.getInt(KEY_BEST_SCORE, 0)
        val totalRaces = prefs.getInt(KEY_TOTAL_RACES, 0)
        val muted = prefs.getBoolean(KEY_MUTED, false)

        val completedIds = prefs.getStringSet(KEY_COMPLETED_MISSIONS, emptySet())
            ?.mapNotNull { it.toIntOrNull() }
            ?.toSet()
            ?: emptySet()

        val missionProgress = mutableMapOf<Int, Float>()
        for (m in GameConfig.MISSIONS) {
            val v = prefs.getFloat("mission_prog_${m.id}", 0f)
            if (v > 0f) missionProgress[m.id] = v
        }

        val carStates = mutableMapOf<String, CarCustomState>()
        for (car in GameConfig.CARS) {
            val prefix = "car_${car.id}_"
            carStates[car.id] = CarCustomState(
                unlocked = prefs.getBoolean("${prefix}unlocked", car.price == 0),
                paintIndex = prefs.getInt("${prefix}paint", car.defaultPaintIndex)
                    .coerceIn(0, GameConfig.PAINT_SWATCHES.lastIndex),
                rimIndex = prefs.getInt("${prefix}rim", car.defaultRimIndex)
                    .coerceIn(0, GameConfig.RIM_SWATCHES.lastIndex),
                speedLevel = prefs.getInt("${prefix}speed", 0)
                    .coerceIn(0, GameConfig.MAX_UPGRADE_LEVEL),
                accelLevel = prefs.getInt("${prefix}accel", 0)
                    .coerceIn(0, GameConfig.MAX_UPGRADE_LEVEL),
                nitroLevel = prefs.getInt("${prefix}nitro", 0)
                    .coerceIn(0, GameConfig.MAX_UPGRADE_LEVEL),
                handlingLevel = prefs.getInt("${prefix}handling", 0)
                    .coerceIn(0, GameConfig.MAX_UPGRADE_LEVEL)
            )
        }

        return PlayerSaveData(
            cash = cash,
            selectedCarId = selectedCarId,
            selectedTheme = selectedTheme,
            bestDistanceM = bestDist,
            bestScore = bestScore,
            totalRaces = totalRaces,
            muted = muted,
            completedMissionIds = completedIds,
            missionProgress = missionProgress,
            carStates = carStates
        )
    }

    fun save(data: PlayerSaveData) {
        val editor = prefs.edit()
        editor.putInt(KEY_CASH, data.cash)
        editor.putString(KEY_SELECTED_CAR, data.selectedCarId)
        editor.putString(KEY_THEME, data.selectedTheme.name)
        editor.putInt(KEY_BEST_DIST, data.bestDistanceM)
        editor.putInt(KEY_BEST_SCORE, data.bestScore)
        editor.putInt(KEY_TOTAL_RACES, data.totalRaces)
        editor.putBoolean(KEY_MUTED, data.muted)
        editor.putStringSet(
            KEY_COMPLETED_MISSIONS,
            data.completedMissionIds.map { it.toString() }.toSet()
        )
        for (m in GameConfig.MISSIONS) {
            editor.putFloat("mission_prog_${m.id}", data.missionProgress[m.id] ?: 0f)
        }
        for ((carId, st) in data.carStates) {
            val prefix = "car_${carId}_"
            editor.putBoolean("${prefix}unlocked", st.unlocked)
            editor.putInt("${prefix}paint", st.paintIndex)
            editor.putInt("${prefix}rim", st.rimIndex)
            editor.putInt("${prefix}speed", st.speedLevel)
            editor.putInt("${prefix}accel", st.accelLevel)
            editor.putInt("${prefix}nitro", st.nitroLevel)
            editor.putInt("${prefix}handling", st.handlingLevel)
        }
        editor.apply()
    }

    companion object {
        private const val PREFS_NAME = "apex_velocity_save"
        private const val KEY_CASH = "cash"
        private const val KEY_SELECTED_CAR = "selected_car"
        private const val KEY_THEME = "theme"
        private const val KEY_BEST_DIST = "best_dist"
        private const val KEY_BEST_SCORE = "best_score"
        private const val KEY_TOTAL_RACES = "total_races"
        private const val KEY_MUTED = "muted"
        private const val KEY_COMPLETED_MISSIONS = "completed_missions"
    }
}
