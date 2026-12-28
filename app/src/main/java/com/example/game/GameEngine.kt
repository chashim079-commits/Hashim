package com.example.game

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

enum class GameMode {
    MENU,
    GARAGE,
    MISSIONS,
    PLAYING,
    PAUSED,
    GAME_OVER
}

data class HudPopup(
    val id: Long,
    val title: String,
    val subtitle: String,
    val accentHex: Long
)

data class RenderFrameState(
    val mode: GameMode = GameMode.MENU,
    val themeId: GameConfig.ThemeId = GameConfig.ThemeId.NEON_CYBER,
    val selectedCarIndex: Int = 0,
    val paintIndex: Int = 0,
    val rimIndex: Int = 0,
    val playerX: Float = 0f,
    val playerYawDeg: Float = 0f,
    val playerSteer: Float = 0f,
    val speed: Float = 0f,
    val roadScroll: Float = 0f,
    val drifting: Boolean = false,
    val nitroActive: Boolean = false,
    val slowMoTimer: Float = 0f,
    val shakeOffsetX: Float = 0f,
    val shakeOffsetY: Float = 0f,
    val elapsed: Float = 0f
) {
    val isGarageOrMenu: Boolean
        get() = mode == GameMode.MENU || mode == GameMode.GARAGE || mode == GameMode.MISSIONS
}

data class RaceSummary(
    val distanceM: Int = 0,
    val topSpeedKmh: Int = 0,
    val nearMisses: Int = 0,
    val takedowns: Int = 0,
    val score: Int = 0,
    val cashEarned: Int = 0,
    val reviveUsed: Boolean = false,
    val doubledCash: Boolean = false
)

data class UiState(
    val mode: GameMode = GameMode.MENU,
    val save: PlayerSaveData,
    val speedKmh: Int = 0,
    val nitroPct: Float = 55f,        // 0..100
    val nitroActive: Boolean = false,
    val drifting: Boolean = false,
    val policeHeatActive: Boolean = false,
    val policeHeatSec: Float = 0f,
    val distanceM: Int = 0,
    val score: Int = 0,
    val runCash: Int = 0,
    val nearMissCount: Int = 0,
    val takedownCount: Int = 0,
    val slowMoActive: Boolean = false,
    val activeMission: GameConfig.MissionDef? = null,
    val activeMissionProgress01: Float = 0f,
    val activeMissionText: String = "",
    val popup: HudPopup? = null,
    val garagePreviewCarIndex: Int = 0,
    val lastSummary: RaceSummary = RaceSummary()
)

/**
 * GameEngine — Core simulation loop, arcade driving physics, drift/nitro,
 * slow-motion rival takedowns, police heat, 16-mission tracker, and persistence.
 *
 * Thread-safe snapshot publisher consumed by Jetpack Compose via StateFlow.
 */
class GameEngine(context: Context) {

    private val saveStore = SaveStore(context)
    val world = WorldManager()
    val audio = AudioSynth()

    @Volatile
    private var saveData: PlayerSaveData = saveStore.load()

    @Volatile
    var mode: GameMode = GameMode.MENU
        private set

    // Input flags written by UI / keyboard
    @Volatile private var inputLeft = false
    @Volatile private var inputRight = false
    @Volatile private var inputDrift = false
    @Volatile private var inputNitro = false

    // Driving physics state (GL thread)
    private var playerX = 0f
    private var playerVx = 0f
    private var playerYaw = 0f
    private var speed = 0f
    private var roadScroll = 0f
    private var nitroFuel = 65f
    private var nitroActive = false
    private var drifting = false
    private var driftAccumSec = 0f
    private var driftHoldTimer = 0f
    private var distanceM = 0f
    private var score = 0f
    private var runCash = 0
    private var lastCashDistChunk = 0
    private var topSpeedKmh = 0
    private var nearMisses = 0
    private var takedowns = 0
    private var boostTakedowns = 0
    private var nitroPickups = 0
    private var cashPickups = 0
    private var policeHeatActive = false
    private var policeHeatSec = 0f
    private var raceElapsed = 0f
    private var slowMoTimer = 0f
    private var shakeAmp = 0f
    private var elapsed = 0f
    private var spawnTimer = 0.6f
    private var pickupTimer = 2.5f
    private var policeSpawnTimer = 4f
    private var reviveUsed = false
    private var doubledCash = false
    private var garageCarIndex = GameConfig.CARS.indexOfFirst { it.id == saveData.selectedCarId }.coerceAtLeast(0)
    private var popupSeq = 0L
    private var activePopup: HudPopup? = null
    private var popupTimer = 0f
    private var uiSyncTimer = 0f
    private var lastSummary = RaceSummary()

    @Volatile
    var renderState = RenderFrameState(
        mode = mode,
        themeId = saveData.selectedTheme,
        selectedCarIndex = garageCarIndex,
        paintIndex = currentCarState(garageCarIndex).paintIndex,
        rimIndex = currentCarState(garageCarIndex).rimIndex
    )
        private set

    private val _uiState = MutableStateFlow(buildUiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private fun currentCarSpec(index: Int = selectedCarIndex()): GameConfig.CarSpec =
        GameConfig.CARS[index.coerceIn(0, GameConfig.CARS.lastIndex)]

    private fun selectedCarIndex(): Int =
        GameConfig.CARS.indexOfFirst { it.id == saveData.selectedCarId }.coerceAtLeast(0)

    private fun currentCarState(index: Int = selectedCarIndex()): CarCustomState {
        val spec = currentCarSpec(index)
        return saveData.carStates[spec.id] ?: CarCustomState(
            unlocked = spec.price == 0,
            paintIndex = spec.defaultPaintIndex,
            rimIndex = spec.defaultRimIndex,
            speedLevel = 0,
            accelLevel = 0,
            nitroLevel = 0,
            handlingLevel = 0
        )
    }

    // --- Public Input API ---
    fun setSteerLeft(down: Boolean) { inputLeft = down }
    fun setSteerRight(down: Boolean) { inputRight = down }
    fun setDrift(down: Boolean) { inputDrift = down }
    fun setNitro(down: Boolean) { inputNitro = down }

    fun clearInputs() {
        inputLeft = false
        inputRight = false
        inputDrift = false
        inputNitro = false
    }

    // --- Lifecycle ---
    fun onResume() {
        audio.setMuted(saveData.muted)
        audio.start()
    }

    fun onPause() {
        if (mode == GameMode.PLAYING) {
            mode = GameMode.PAUSED
            pushUiState()
        }
        clearInputs()
        audio.updateDrivingState(false, 0f, false, false, false, 1f)
        audio.stop()
    }

    // --- Navigation & Actions ---
    fun startRace() {
        audio.playClick()
        clearInputs()
        world.resetEntities()
        playerX = 0f
        playerVx = 0f
        playerYaw = 0f
        speed = 24f
        nitroFuel = 65f
        nitroActive = false
        drifting = false
        driftAccumSec = 0f
        driftHoldTimer = 0f
        distanceM = 0f
        score = 0f
        runCash = 0
        lastCashDistChunk = 0
        topSpeedKmh = 0
        nearMisses = 0
        takedowns = 0
        boostTakedowns = 0
        nitroPickups = 0
        cashPickups = 0
        policeHeatActive = false
        policeHeatSec = 0f
        raceElapsed = 0f
        slowMoTimer = 0f
        shakeAmp = 0f
        spawnTimer = 0.55f
        pickupTimer = 2.0f
        policeSpawnTimer = 3.5f
        reviveUsed = false
        doubledCash = false
        activePopup = null
        popupTimer = 0f
        garageCarIndex = selectedCarIndex()
        mode = GameMode.PLAYING
        showPopup("RACE START", currentCarSpec().name, currentTheme().accentHex, 1.3f)
        pushUiState()
    }

    fun reviveRace() {
        if (mode != GameMode.GAME_OVER || reviveUsed) return
        audio.playClick()
        GameConfig.AdHooks.showReviveRewarded {
            reviveUsed = true
            // Clear nearby vehicles so the player resumes safely
            for (v in world.vehicles) {
                if (v.active && abs(v.z) < 42f) v.active = false
            }
            speed = 36f
            nitroFuel = 80f
            nitroActive = true
            slowMoTimer = 0f
            shakeAmp = 0.25f
            mode = GameMode.PLAYING
            showPopup("REVIVED!", "NITRO SURGE", 0xFF0DF2FFL, 1.4f)
            pushUiState()
        }
    }

    fun doubleLastRaceCash() {
        if (mode != GameMode.GAME_OVER || doubledCash || lastSummary.cashEarned <= 0) return
        audio.playClick()
        GameConfig.AdHooks.showDoubleCashRewarded {
            doubledCash = true
            val bonus = lastSummary.cashEarned
            saveData = saveData.copy(cash = saveData.cash + bonus)
            saveStore.save(saveData)
            lastSummary = lastSummary.copy(cashEarned = bonus * 2, doubledCash = true)
            showPopup("2X BONUS!", "+$$bonus CASH", 0xFFFFB814L, 1.6f)
            pushUiState()
        }
    }

    fun togglePause() {
        audio.playClick()
        if (mode == GameMode.PLAYING) {
            mode = GameMode.PAUSED
            clearInputs()
        } else if (mode == GameMode.PAUSED) {
            mode = GameMode.PLAYING
        }
        pushUiState()
    }

    fun goToMenu() {
        audio.playClick()
        clearInputs()
        garageCarIndex = selectedCarIndex()
        mode = GameMode.MENU
        pushUiState()
    }

    fun openGarage() {
        audio.playClick()
        clearInputs()
        garageCarIndex = selectedCarIndex()
        mode = GameMode.GARAGE
        pushUiState()
    }

    fun openMissions() {
        audio.playClick()
        clearInputs()
        mode = GameMode.MISSIONS
        pushUiState()
    }

    fun setTheme(themeId: GameConfig.ThemeId) {
        audio.playClick()
        saveData = saveData.copy(selectedTheme = themeId)
        saveStore.save(saveData)
        pushUiState()
    }

    fun toggleMute() {
        val next = !saveData.muted
        saveData = saveData.copy(muted = next)
        audio.setMuted(next)
        if (!next) audio.playClick()
        saveStore.save(saveData)
        pushUiState()
    }

    // --- Garage Actions ---
    fun stepGarageCar(delta: Int) {
        audio.playClick()
        val count = GameConfig.CARS.size
        garageCarIndex = (garageCarIndex + delta + count) % count
        pushUiState()
    }

    fun buyOrEquipGarageCar() {
        val spec = GameConfig.CARS[garageCarIndex]
        val state = currentCarState(garageCarIndex)
        if (state.unlocked) {
            audio.playClick()
            saveData = saveData.copy(selectedCarId = spec.id)
            saveStore.save(saveData)
        } else if (saveData.cash >= spec.price) {
            audio.playMissionComplete()
            val updatedStates = saveData.carStates.toMutableMap()
            updatedStates[spec.id] = state.copy(unlocked = true)
            saveData = saveData.copy(
                cash = saveData.cash - spec.price,
                selectedCarId = spec.id,
                carStates = updatedStates
            )
            saveStore.save(saveData)
        }
        pushUiState()
    }

    fun setGaragePaint(paintIndex: Int) {
        val spec = GameConfig.CARS[garageCarIndex]
        val state = currentCarState(garageCarIndex)
        audio.playClick()
        val updated = saveData.carStates.toMutableMap()
        updated[spec.id] = state.copy(paintIndex = paintIndex.coerceIn(0, GameConfig.PAINT_SWATCHES.lastIndex))
        saveData = saveData.copy(carStates = updated)
        saveStore.save(saveData)
        pushUiState()
    }

    fun setGarageRim(rimIndex: Int) {
        val spec = GameConfig.CARS[garageCarIndex]
        val state = currentCarState(garageCarIndex)
        audio.playClick()
        val updated = saveData.carStates.toMutableMap()
        updated[spec.id] = state.copy(rimIndex = rimIndex.coerceIn(0, GameConfig.RIM_SWATCHES.lastIndex))
        saveData = saveData.copy(carStates = updated)
        saveStore.save(saveData)
        pushUiState()
    }

    fun upgradeStat(statKey: String) {
        val spec = GameConfig.CARS[garageCarIndex]
        val st = currentCarState(garageCarIndex)
        if (!st.unlocked) return
        val currentLvl = when (statKey) {
            "speed" -> st.speedLevel
            "accel" -> st.accelLevel
            "nitro" -> st.nitroLevel
            "handling" -> st.handlingLevel
            else -> return
        }
        if (currentLvl >= GameConfig.MAX_UPGRADE_LEVEL) return
        val cost = GameConfig.upgradeCost(currentLvl)
        if (saveData.cash < cost) return

        audio.playPickup()
        val updatedCar = when (statKey) {
            "speed" -> st.copy(speedLevel = currentLvl + 1)
            "accel" -> st.copy(accelLevel = currentLvl + 1)
            "nitro" -> st.copy(nitroLevel = currentLvl + 1)
            "handling" -> st.copy(handlingLevel = currentLvl + 1)
            else -> st
        }
        val map = saveData.carStates.toMutableMap()
        map[spec.id] = updatedCar
        saveData = saveData.copy(cash = saveData.cash - cost, carStates = map)
        saveStore.save(saveData)
        pushUiState()
    }

    // --- Frame Tick (called by GL Thread) ---
    fun tick(rawDt: Float) {
        elapsed += rawDt

        if (popupTimer > 0f) {
            popupTimer -= rawDt
            if (popupTimer <= 0f) {
                activePopup = null
                pushUiState()
            }
        }

        if (mode != GameMode.PLAYING) {
            audio.updateDrivingState(false, 0f, false, false, false, 1f)
            val previewIdx = if (mode == GameMode.GARAGE) garageCarIndex else selectedCarIndex()
            val st = currentCarState(previewIdx)
            if (mode == GameMode.MENU) {
                roadScroll = (roadScroll + rawDt * 14f) % 4000f
                world.scrollScenery(rawDt * 14f)
            }
            renderState = RenderFrameState(
                mode = mode,
                themeId = saveData.selectedTheme,
                selectedCarIndex = previewIdx,
                paintIndex = st.paintIndex,
                rimIndex = st.rimIndex,
                roadScroll = roadScroll,
                elapsed = elapsed
            )
            return
        }

        // Handle slow-motion takedown hit-stop
        val timeScale = if (slowMoTimer > 0f) {
            slowMoTimer = (slowMoTimer - rawDt).coerceAtLeast(0f)
            GameConfig.TAKEDOWN_SLOWMO_SCALE
        } else 1f
        val dt = rawDt * timeScale

        val spec = currentCarSpec()
        val st = currentCarState()
        val maxSpeed = GameConfig.effectiveTopSpeed(spec, st.speedLevel)
        val accel = GameConfig.effectiveAccel(spec, st.accelLevel)
        val nitroPow = GameConfig.effectiveNitroPower(spec, st.nitroLevel)
        val handling = GameConfig.effectiveHandling(spec, st.handlingLevel)

        // Nitro activation
        nitroActive = inputNitro && nitroFuel > 2f
        if (nitroActive) {
            nitroFuel = (nitroFuel - GameConfig.NITRO_DRAIN_PER_SEC * dt).coerceAtLeast(0f)
            shakeAmp = (shakeAmp + dt * 0.4f).coerceAtMost(0.22f)
        } else {
            nitroFuel = (nitroFuel + GameConfig.NITRO_PASSIVE_CHARGE_PER_SEC * dt).coerceAtMost(100f)
        }

        // Steering & Drift
        val steerInput = (if (inputRight) 1f else 0f) - (if (inputLeft) 1f else 0f)
        drifting = inputDrift && speed > 28f && abs(steerInput) > 0.1f
        val driftBoost = if (drifting) GameConfig.DRIFT_LATERAL_BONUS else 1f
        val targetVx = steerInput * 12.2f * handling * driftBoost
        playerVx += (targetVx - playerVx) * (dt * (if (drifting) 7.5f else 11.5f)).coerceAtMost(1f)
        playerX += playerVx * dt

        // Keep player inside guardrails with spark scrape feedback
        val maxX = GameConfig.ROAD_HALF_WIDTH - GameConfig.PLAYER_HALF_WIDTH - 0.15f
        if (playerX < -maxX) {
            playerX = -maxX
            playerVx = 0f
            world.emitBurst(-GameConfig.ROAD_HALF_WIDTH + 0.2f, 0.4f, 0.8f, 2, 1f, 0.72f, 0.2f, 6f, 0.16f)
        } else if (playerX > maxX) {
            playerX = maxX
            playerVx = 0f
            world.emitBurst(GameConfig.ROAD_HALF_WIDTH - 0.2f, 0.4f, 0.8f, 2, 1f, 0.72f, 0.2f, 6f, 0.16f)
        }

        // Drift nitro charging + tire spark spray
        val targetYaw = if (drifting) {
            -steerInput * GameConfig.DRIFT_MAX_YAW_DEG
        } else {
            -steerInput * 8.5f
        }
        playerYaw += (targetYaw - playerYaw) * (dt * 10f).coerceAtMost(1f)

        if (drifting) {
            driftHoldTimer += dt
            driftAccumSec += dt
            nitroFuel = (nitroFuel + GameConfig.NITRO_DRIFT_CHARGE_PER_SEC * dt).coerceAtMost(100f)
            if (Random.nextFloat() < 0.75f) {
                world.emitBurst(playerX - 0.85f, 0.18f, 1.55f, 1, 1f, 0.75f, 0.25f, 5f, 0.14f)
                world.emitBurst(playerX + 0.85f, 0.18f, 1.55f, 1, 1f, 0.75f, 0.25f, 5f, 0.14f)
            }
            updateMissionProgress(GameConfig.MissionType.DRIFT_SECONDS, driftAccumSec, additive = false)
        }

        // Speed & Acceleration
        val targetSpeed = if (nitroActive) {
            maxSpeed + GameConfig.NITRO_SPEED_BONUS * nitroPow
        } else if (drifting) {
            maxSpeed * 0.88f
        } else {
            maxSpeed
        }
        val effectiveAccel = if (nitroActive) accel * 2.15f else accel
        if (speed < targetSpeed) {
            speed = (speed + effectiveAccel * dt).coerceAtMost(targetSpeed)
        } else {
            speed = (speed - 18f * dt).coerceAtLeast(targetSpeed)
        }

        val speedKmh = speed * GameConfig.UNIT_TO_KMH
        if (speedKmh.toInt() > topSpeedKmh) {
            topSpeedKmh = speedKmh.toInt()
            updateMissionProgress(GameConfig.MissionType.TOP_SPEED_KMH, speedKmh, additive = false)
        }

        // World progression
        val dz = speed * dt
        roadScroll = (roadScroll + dz) % 4000f
        distanceM += dz * 0.85f
        score += dz * (if (nitroActive) 2.5f else 1.2f)
        raceElapsed += dt
        world.scrollScenery(dz)

        // Cash awarded steadily per 100m driven
        val chunk = (distanceM / 100f).toInt()
        if (chunk > lastCashDistChunk) {
            runCash += (chunk - lastCashDistChunk) * GameConfig.CASH_PER_100M
            lastCashDistChunk = chunk
        }
        updateMissionProgress(GameConfig.MissionType.DISTANCE_M, distanceM, additive = false)

        // Police Heat activation
        if (!policeHeatActive && raceElapsed > GameConfig.POLICE_TRIGGER_TIME && speedKmh >= GameConfig.POLICE_TRIGGER_SPEED_KMH) {
            policeHeatActive = true
            showPopup("POLICE HEAT!", "OUTRUN INTERCEPTORS", 0xFFFF2E4CL, 1.8f)
        }
        if (policeHeatActive) {
            policeHeatSec += dt
            updateMissionProgress(GameConfig.MissionType.POLICE_SURVIVE_SEC, policeHeatSec, additive = false)
            policeSpawnTimer -= dt
            if (policeSpawnTimer <= 0f) {
                policeSpawnTimer = 6.5f + Random.nextFloat() * 4f
                world.spawnTrafficOrRival(spawnRival = false, spawnPolice = true)
            }
        }

        // Spawn Traffic, Rivals & Pickups
        spawnTimer -= dt
        if (spawnTimer <= 0f) {
            val densityBoost = (distanceM / 1800f).coerceAtMost(0.45f)
            spawnTimer = (1.15f - densityBoost + Random.nextFloat() * 0.55f).coerceAtLeast(0.48f)
            val isRival = Random.nextFloat() < 0.24f
            world.spawnTrafficOrRival(spawnRival = isRival, spawnPolice = false)
        }

        pickupTimer -= dt
        if (pickupTimer <= 0f) {
            pickupTimer = 2.8f + Random.nextFloat() * 2.4f
            world.spawnPickup()
        }

        // Update Vehicles & Collisions
        var crashTriggered = false
        for (v in world.vehicles) {
            if (!v.active) continue

            if (v.wrecked) {
                v.x += v.vx * dt
                v.vy -= 22f * dt
                v.yOffset = (v.yOffset + v.vy * dt).coerceAtLeast(0f)
                v.z += (speed - v.speed * 0.4f) * dt
                v.spinYawDeg += v.spinRate * dt
                v.spinRollDeg += v.spinRate * 0.7f * dt
                if (v.z > 28f || abs(v.x) > 36f) v.active = false
                continue
            }

            if (v.kind == VehicleKind.POLICE) {
                // Chase player smoothly from behind or flank alongside
                val targetLaneX = playerX
                v.x += (targetLaneX - v.x) * (dt * 1.6f).coerceAtMost(1f)
                val targetZ = if (nitroActive) 22f else 9.5f
                v.z += (targetZ - v.z) * (dt * 0.9f).coerceAtMost(1f)
                if (policeHeatSec > 28f && v.z > 24f) v.active = false
                // Slightly bump police off if player sideswipes with nitro
                if (abs(v.z) < 4.0f && abs(v.x - playerX) < 1.9f) {
                    if (nitroActive) {
                        triggerTakedown(v, boostHit = true)
                    } else {
                        crashTriggered = true
                    }
                }
                continue
            }

            // Advance traffic / rivals relative to player speed
            v.z += (speed - v.speed) * dt
            if (v.z > 26f || v.z < -260f) {
                v.active = false
                continue
            }

            val dx = abs(v.x - playerX)
            val dzCar = abs(v.z)

            // Near-miss check (passing close beside another car at speed)
            if (!v.nearMissed && v.z > -1.0f && v.z < 5.0f && dx in 1.95f..3.35f) {
                v.nearMissed = true
                nearMisses++
                runCash += GameConfig.CASH_NEAR_MISS
                score += 120f
                nitroFuel = (nitroFuel + GameConfig.NITRO_NEAR_MISS_REFILL).coerceAtMost(100f)
                audio.playNearMiss()
                showPopup("NEAR MISS!", "+$${GameConfig.CASH_NEAR_MISS}  +NITRO", 0xFF0DF2FFL, 1.0f)
                updateMissionProgress(GameConfig.MissionType.NEAR_MISSES, 1f, additive = true)
            }

            // Collision check
            if (dzCar < 3.9f && dx < 1.88f) {
                if (v.kind == VehicleKind.RIVAL && (nitroActive || drifting)) {
                    triggerTakedown(v, boostHit = nitroActive)
                } else if (nitroActive && v.kind != VehicleKind.TRAFFIC_SUV) {
                    // Nitro shockwave blasts smaller cars aside!
                    triggerTakedown(v, boostHit = true)
                } else {
                    crashTriggered = true
                    break
                }
            }
        }

        // Update Pickups
        for (p in world.pickups) {
            if (!p.active) continue
            p.z += dz
            if (p.z > 18f) {
                p.active = false
                continue
            }
            if (abs(p.z) < 2.9f && abs(p.x - playerX) < 2.0f) {
                p.active = false
                audio.playPickup()
                if (p.kind == PickupKind.NITRO) {
                    nitroPickups++
                    nitroFuel = (nitroFuel + GameConfig.NITRO_CELL_REFILL).coerceAtMost(100f)
                    world.emitBurst(p.x, 1.0f, p.z, 10, 0.1f, 0.92f, 1.0f, 9f, 0.22f)
                    showPopup("NITRO CELL!", "+36% BOOST", 0xFF0DF2FFL, 0.85f)
                    updateMissionProgress(GameConfig.MissionType.NITRO_PICKUPS, 1f, additive = true)
                } else {
                    cashPickups++
                    runCash += GameConfig.CASH_ORB_VALUE
                    world.emitBurst(p.x, 1.0f, p.z, 10, 1.0f, 0.82f, 0.12f, 9f, 0.22f)
                    showPopup("CASH ORB!", "+$${GameConfig.CASH_ORB_VALUE}", 0xFFFFB814L, 0.85f)
                    updateMissionProgress(GameConfig.MissionType.CASH_PICKUPS, 1f, additive = true)
                }
            }
        }

        world.updateParticles(dt)

        // Update camera shake decay
        shakeAmp = (shakeAmp - rawDt * 1.4f).coerceAtLeast(0f)
        val shakeX = if (shakeAmp > 0f) sin(elapsed * 75f) * shakeAmp else 0f
        val shakeY = if (shakeAmp > 0f) sin(elapsed * 62f + 1.4f) * shakeAmp * 0.7f else 0f

        // Update procedural audio engine
        val rpm01 = ((speed / maxSpeed) * 0.85f + 0.15f).coerceIn(0.15f, 1.25f)
        audio.updateDrivingState(
            active = true,
            rpm01 = rpm01,
            nitro = nitroActive,
            drift = drifting,
            policeSiren = policeHeatActive,
            timeScale = timeScale
        )

        if (crashTriggered) {
            finishRace()
            return
        }

        renderState = RenderFrameState(
            mode = mode,
            themeId = saveData.selectedTheme,
            selectedCarIndex = selectedCarIndex(),
            paintIndex = st.paintIndex,
            rimIndex = st.rimIndex,
            playerX = playerX,
            playerYawDeg = playerYaw,
            playerSteer = steerInput,
            speed = speed,
            roadScroll = roadScroll,
            drifting = drifting,
            nitroActive = nitroActive,
            slowMoTimer = slowMoTimer,
            shakeOffsetX = shakeX,
            shakeOffsetY = shakeY,
            elapsed = elapsed
        )

        uiSyncTimer += rawDt
        if (uiSyncTimer >= 0.05f) {
            uiSyncTimer = 0f
            pushUiState()
        }
    }

    private fun triggerTakedown(v: PooledVehicle, boostHit: Boolean) {
        v.wrecked = true
        val dir = if (v.x >= playerX) 1f else -1f
        v.vx = dir * (16f + Random.nextFloat() * 8f)
        v.vy = 11f
        v.spinRate = dir * 320f
        slowMoTimer = GameConfig.TAKEDOWN_SLOWMO_DURATION
        shakeAmp = 0.65f
        audio.playCrash()
        world.emitBurst(v.x, 1.0f, v.z, 22, 1f, 0.56f, 0.12f, 20f, 0.34f)
        world.emitBurst(v.x, 1.2f, v.z, 12, 1f, 0.92f, 0.45f, 15f, 0.24f)

        takedowns++
        if (boostHit) boostTakedowns++
        runCash += GameConfig.CASH_TAKEDOWN
        score += 450f
        nitroFuel = (nitroFuel + GameConfig.NITRO_TAKEDOWN_REFILL).coerceAtMost(100f)
        showPopup("TAKEDOWN!", "+$${GameConfig.CASH_TAKEDOWN}  SHOCKWAVE", 0xFFFF5233L, 1.35f)
        updateMissionProgress(GameConfig.MissionType.TAKEDOWNS, 1f, additive = true)
        if (boostHit) {
            updateMissionProgress(GameConfig.MissionType.BOOST_TAKEDOWNS, 1f, additive = true)
        }
    }

    private fun finishRace() {
        audio.playCrash()
        world.emitBurst(playerX, 0.9f, 0f, 26, 1f, 0.36f, 0.10f, 20f, 0.36f)
        clearInputs()
        mode = GameMode.GAME_OVER
        shakeAmp = 0.8f

        val distInt = distanceM.toInt()
        val scoreInt = score.toInt()
        val newCash = saveData.cash + runCash
        val newBestDist = maxOf(saveData.bestDistanceM, distInt)
        val newBestScore = maxOf(saveData.bestScore, scoreInt)
        val nextRaces = saveData.totalRaces + 1

        saveData = saveData.copy(
            cash = newCash,
            bestDistanceM = newBestDist,
            bestScore = newBestScore,
            totalRaces = nextRaces
        )
        saveStore.save(saveData)

        lastSummary = RaceSummary(
            distanceM = distInt,
            topSpeedKmh = topSpeedKmh,
            nearMisses = nearMisses,
            takedowns = takedowns,
            score = scoreInt,
            cashEarned = runCash,
            reviveUsed = reviveUsed,
            doubledCash = doubledCash
        )
        GameConfig.AdHooks.onRaceFinished(nextRaces) {}
        pushUiState()
    }

    private fun updateMissionProgress(type: GameConfig.MissionType, value: Float, additive: Boolean) {
        val active = currentActiveMission() ?: return
        if (active.type != type) return
        val prev = saveData.missionProgress[active.id] ?: 0f
        val next = if (additive) prev + value else maxOf(prev, value)

        val progMap = saveData.missionProgress.toMutableMap()
        if (next >= active.target) {
            progMap[active.id] = active.target
            val completed = saveData.completedMissionIds + active.id
            saveData = saveData.copy(
                cash = saveData.cash + active.rewardCash,
                completedMissionIds = completed,
                missionProgress = progMap
            )
            saveStore.save(saveData)
            audio.playMissionComplete()
            showPopup(
                "MISSION COMPLETE!",
                "${active.title}  +$${active.rewardCash}",
                0xFF14E67AL,
                2.0f
            )
        } else {
            progMap[active.id] = next
            saveData = saveData.copy(missionProgress = progMap)
        }
    }

    private fun currentActiveMission(): GameConfig.MissionDef? =
        GameConfig.MISSIONS.firstOrNull { it.id !in saveData.completedMissionIds }

    private fun currentTheme(): GameConfig.VisualTheme =
        GameConfig.THEMES[saveData.selectedTheme] ?: GameConfig.THEMES.values.first()

    private fun showPopup(title: String, subtitle: String, accentHex: Long, duration: Float) {
        popupSeq++
        activePopup = HudPopup(popupSeq, title, subtitle, accentHex)
        popupTimer = duration
    }

    private fun buildUiState(): UiState {
        val active = currentActiveMission()
        val progVal = active?.let { saveData.missionProgress[it.id] ?: 0f } ?: 0f
        val prog01 = if (active != null) (progVal / active.target).coerceIn(0f, 1f) else 1f
        val progText = if (active != null) {
            val curStr = progVal.toInt().coerceAtMost(active.target.toInt())
            val tgtStr = active.target.toInt()
            "$curStr / $tgtStr"
        } else "ALL COMPLETE"

        return UiState(
            mode = mode,
            save = saveData,
            speedKmh = (speed * GameConfig.UNIT_TO_KMH).toInt(),
            nitroPct = nitroFuel,
            nitroActive = nitroActive,
            drifting = drifting,
            policeHeatActive = policeHeatActive,
            policeHeatSec = policeHeatSec,
            distanceM = distanceM.toInt(),
            score = score.toInt(),
            runCash = runCash,
            nearMissCount = nearMisses,
            takedownCount = takedowns,
            slowMoActive = slowMoTimer > 0f,
            activeMission = active,
            activeMissionProgress01 = prog01,
            activeMissionText = progText,
            popup = activePopup,
            garagePreviewCarIndex = garageCarIndex,
            lastSummary = lastSummary
        )
    }

    private fun pushUiState() {
        _uiState.value = buildUiState()
    }
}
