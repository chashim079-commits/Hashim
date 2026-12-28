package com.example.game

import kotlin.random.Random

enum class VehicleKind {
    TRAFFIC_SEDAN,
    TRAFFIC_SUV,
    RIVAL,
    POLICE
}

enum class PickupKind {
    NITRO,
    CASH
}

class PooledVehicle {
    var active = false
    var kind = VehicleKind.TRAFFIC_SEDAN
    var modelIndex = 0
    var lane = 0
    var x = 0f
    var z = -150f
    var yOffset = 0f
    var speed = 26f
    var r = 0.6f
    var g = 0.6f
    var b = 0.65f
    var nearMissed = false
    var wrecked = false
    var vx = 0f
    var vy = 0f
    var spinYawDeg = 0f
    var spinRollDeg = 0f
    var spinRate = 0f
}

class PooledPickup {
    var active = false
    var kind = PickupKind.NITRO
    var x = 0f
    var z = -120f
}

class PooledProp {
    var active = false
    var x = 0f
    var z = 0f
    var scaleX = 1f
    var scaleY = 1f
    var scaleZ = 1f
    var variant = 0
}

class PooledGantry {
    var active = false
    var z = 0f
}

class PooledParticle {
    var active = false
    var x = 0f
    var y = 0f
    var z = 0f
    var vx = 0f
    var vy = 0f
    var vz = 0f
    var size = 0.25f
    var rot = 0f
    var life = 0f
    var maxLife = 1f
    var r = 1f
    var g = 0.8f
    var b = 0.2f
}

/**
 * WorldManager — Zero-GC object-pooled endless highway ecosystem.
 * Manages fixed pools of traffic, rival racers, police interceptors,
 * pickups, roadside props, overhead gantries, and spark/debris particles.
 */
class WorldManager {

    val vehicles = Array(MAX_VEHICLES) { PooledVehicle() }
    val pickups = Array(MAX_PICKUPS) { PooledPickup() }
    val props = Array(MAX_PROPS) { PooledProp() }
    val gantries = Array(MAX_GANTRIES) { PooledGantry() }
    val particles = Array(MAX_PARTICLES) { PooledParticle() }

    private val trafficPalette = arrayOf(
        floatArrayOf(0.76f, 0.78f, 0.82f),
        floatArrayOf(0.24f, 0.28f, 0.36f),
        floatArrayOf(0.72f, 0.18f, 0.20f),
        floatArrayOf(0.18f, 0.36f, 0.62f),
        floatArrayOf(0.84f, 0.62f, 0.16f),
        floatArrayOf(0.16f, 0.48f, 0.40f)
    )

    private val rivalPalette = arrayOf(
        floatArrayOf(1.00f, 0.16f, 0.56f),
        floatArrayOf(0.12f, 0.96f, 0.68f),
        floatArrayOf(1.00f, 0.54f, 0.08f),
        floatArrayOf(0.56f, 0.20f, 1.00f)
    )

    init {
        populateInitialScenery()
    }

    fun resetEntities() {
        for (v in vehicles) v.active = false
        for (p in pickups) p.active = false
        for (pt in particles) pt.active = false
        populateInitialScenery()
    }

    private fun populateInitialScenery() {
        // Place towering skyline / mesas / bridge pylons flanking the highway
        val perSide = MAX_PROPS / 2
        val spacing = 22f
        for (i in 0 until perSide) {
            val zPos = 20f - i * spacing
            configureProp(props[i * 2], side = -1f, zPos = zPos, index = i)
            configureProp(props[i * 2 + 1], side = 1f, zPos = zPos, index = i)
        }
        // Overhead neon highway gantries
        for (i in gantries.indices) {
            gantries[i].active = true
            gantries[i].z = -45f - i * 68f
        }
    }

    private fun configureProp(prop: PooledProp, side: Float, zPos: Float, index: Int) {
        prop.active = true
        val roadClear = GameConfig.ROAD_HALF_WIDTH + 6.5f + Random.nextFloat() * 14f
        prop.x = side * roadClear
        prop.z = zPos
        prop.scaleX = 5.5f + Random.nextFloat() * 6.5f
        prop.scaleY = 14f + Random.nextFloat() * 26f
        prop.scaleZ = 6f + Random.nextFloat() * 6f
        prop.variant = index % 2
    }

    fun scrollScenery(deltaZ: Float) {
        val wrapZ = 34f
        val respawnZ = -240f
        for (p in props) {
            if (!p.active) continue
            p.z += deltaZ
            if (p.z > wrapZ) {
                val side = if (p.x < 0f) -1f else 1f
                configureProp(p, side, respawnZ - Random.nextFloat() * 12f, Random.nextInt(2))
            }
        }
        for (g in gantries) {
            if (!g.active) continue
            g.z += deltaZ
            if (g.z > 28f) {
                g.z = -244f
            }
        }
    }

    fun laneCenterX(lane: Int): Float {
        return (lane - (GameConfig.LANE_COUNT - 1) * 0.5f) * GameConfig.LANE_WIDTH
    }

    fun spawnTrafficOrRival(spawnRival: Boolean, spawnPolice: Boolean) {
        val slot = vehicles.firstOrNull { !it.active } ?: return
        val lane = Random.nextInt(GameConfig.LANE_COUNT)
        val x = laneCenterX(lane)
        val z = if (spawnPolice) 18f else (-195f - Random.nextFloat() * 35f)

        // Prevent spawning directly inside another active vehicle
        for (other in vehicles) {
            if (other.active && !other.wrecked && other.lane == lane && kotlin.math.abs(other.z - z) < 20f) {
                return
            }
        }

        slot.active = true
        slot.lane = lane
        slot.x = x
        slot.z = z
        slot.yOffset = 0f
        slot.nearMissed = false
        slot.wrecked = false
        slot.vx = 0f
        slot.vy = 0f
        slot.spinYawDeg = 0f
        slot.spinRollDeg = 0f
        slot.spinRate = 0f

        when {
            spawnPolice -> {
                slot.kind = VehicleKind.POLICE
                slot.modelIndex = 0
                slot.speed = 68f
                slot.r = 0.12f; slot.g = 0.14f; slot.b = 0.18f
            }
            spawnRival -> {
                val c = rivalPalette[Random.nextInt(rivalPalette.size)]
                slot.kind = VehicleKind.RIVAL
                slot.modelIndex = Random.nextInt(GameConfig.CARS.size)
                slot.speed = 38f + Random.nextFloat() * 14f
                slot.r = c[0]; slot.g = c[1]; slot.b = c[2]
            }
            else -> {
                val isSuv = Random.nextFloat() < 0.36f
                val c = trafficPalette[Random.nextInt(trafficPalette.size)]
                slot.kind = if (isSuv) VehicleKind.TRAFFIC_SUV else VehicleKind.TRAFFIC_SEDAN
                slot.modelIndex = 0
                slot.speed = (20f + Random.nextFloat() * 11f) + lane * 2.5f
                slot.r = c[0]; slot.g = c[1]; slot.b = c[2]
            }
        }
    }

    fun spawnPickup() {
        val slot = pickups.firstOrNull { !it.active } ?: return
        val lane = Random.nextInt(GameConfig.LANE_COUNT)
        slot.active = true
        slot.kind = if (Random.nextFloat() < 0.52f) PickupKind.NITRO else PickupKind.CASH
        slot.x = laneCenterX(lane)
        slot.z = -180f - Random.nextFloat() * 40f
    }

    fun emitBurst(
        x: Float, y: Float, z: Float,
        count: Int,
        r: Float, g: Float, b: Float,
        speedSpread: Float = 14f,
        sizeBase: Float = 0.32f
    ) {
        var emitted = 0
        for (pt in particles) {
            if (pt.active) continue
            pt.active = true
            pt.x = x + (Random.nextFloat() - 0.5f) * 0.6f
            pt.y = y + Random.nextFloat() * 0.4f
            pt.z = z + (Random.nextFloat() - 0.5f) * 0.6f
            pt.vx = (Random.nextFloat() - 0.5f) * speedSpread
            pt.vy = 2.5f + Random.nextFloat() * speedSpread * 0.7f
            pt.vz = (Random.nextFloat() - 0.3f) * speedSpread
            pt.size = sizeBase + Random.nextFloat() * sizeBase
            pt.rot = Random.nextFloat() * 360f
            pt.maxLife = 0.35f + Random.nextFloat() * 0.45f
            pt.life = pt.maxLife
            pt.r = r; pt.g = g; pt.b = b
            emitted++
            if (emitted >= count) break
        }
    }

    fun updateParticles(dt: Float) {
        for (pt in particles) {
            if (!pt.active) continue
            pt.life -= dt
            if (pt.life <= 0f) {
                pt.active = false
                continue
            }
            pt.vy -= 18f * dt
            pt.x += pt.vx * dt
            pt.y = (pt.y + pt.vy * dt).coerceAtLeast(0.05f)
            pt.z += pt.vz * dt
            pt.rot += 280f * dt
        }
    }

    companion object {
        const val MAX_VEHICLES = 16
        const val MAX_PICKUPS = 6
        const val MAX_PROPS = 24
        const val MAX_GANTRIES = 4
        const val MAX_PARTICLES = 64
    }
}
