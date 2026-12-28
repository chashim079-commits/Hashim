package com.example.game

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * HighwayRenderer — AAA-inspired OpenGL ES 2.0 renderer featuring:
 *  - Procedural fake-IBL Fresnel clearcoat reflection shader on smooth lofted supercars
 *  - High-res textured wet asphalt with puddle smoothness masks & tire wear tracks
 *  - Textured glass skyscrapers, stratified canyon sandstone, & steel bridge pylons
 *  - Atmospheric sky dome with sun/moon disc halo & subtle cloud glow
 *  - Soft elliptical contact shadows grounding every vehicle onto the tarmac
 *  - Additive bloom/glow pass for wet-road taillight smears, headlight beams,
 *    police strobe reflections, and dual layered nitro shockwave plumes
 *  - Low-slung cinematic Asphalt-style chase camera & dark studio turntable showroom
 */
class HighwayRenderer(
    private val engine: GameEngine
) : GLSurfaceView.Renderer {

    private var meshProgram = 0
    private var skyProgram = 0
    private var roadProgram = 0
    private var decalProgram = 0

    // Mesh shader locations
    private var aPos = 0
    private var aNorm = 0
    private var aUv = 0
    private var aMat = 0
    private var uMvp = 0
    private var uModel = 0
    private var uEyePos = 0
    private var uBodyColor = 0
    private var uRimColor = 0
    private var uAccentA = 0
    private var uAccentB = 0
    private var uBrakeGlow = 0
    private var uSunDir = 0
    private var uSunColor = 0
    private var uAmbient = 0
    private var uSkyTop = 0
    private var uSkyHorizon = 0
    private var uFogColor = 0
    private var uFogDensity = 0
    private var uRoadScroll = 0
    private var uTex = 0

    // Sky shader locations
    private var skyAPos = 0
    private var skyUTop = 0
    private var skyUHorizon = 0
    private var skyUGround = 0
    private var skyUSunColor = 0
    private var skyUAccent = 0
    private var skyUTime = 0

    // Road shader locations
    private var roadAPos = 0
    private var roadUMvp = 0
    private var roadUOffset = 0
    private var roadUBase = 0
    private var roadUStripe = 0
    private var roadUEdge = 0
    private var roadUGround = 0
    private var roadUFog = 0
    private var roadUFogDensity = 0
    private var roadUSheen = 0
    private var roadUAccentAlt = 0
    private var roadUSkyHorizon = 0
    private var roadUTex = 0

    // Shadow / Additive Glow Decal shader locations
    private var decAPos = 0
    private var decAUv = 0
    private var decUMvp = 0
    private var decUColor = 0
    private var decUAlpha = 0
    private var decUTex = 0

    // Procedural Textures & Meshes
    private lateinit var textures: TextureFactory.TextureSet
    private lateinit var supercarMeshes: List<ProceduralMesh>
    private lateinit var wheelMesh: ProceduralMesh
    private lateinit var flameMesh: ProceduralMesh
    private lateinit var sedanMesh: ProceduralMesh
    private lateinit var suvMesh: ProceduralMesh
    private lateinit var policeMesh: ProceduralMesh
    private lateinit var pickupMesh: ProceduralMesh
    private lateinit var cubeMesh: ProceduralMesh
    private lateinit var skyscraperMesh: ProceduralMesh
    private lateinit var mesaMesh: ProceduralMesh
    private lateinit var bridgePylonMesh: ProceduralMesh
    private lateinit var gantryMesh: ProceduralMesh
    private lateinit var flatQuadMesh: ProceduralMesh

    private lateinit var skyQuad: FloatBuffer
    private lateinit var roadQuad: FloatBuffer
    private lateinit var groundQuad: FloatBuffer

    // Pre-allocated matrices (zero GC per frame)
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val rollMatrix = FloatArray(16)
    private val tempMatrix = FloatArray(16)
    private val wheelOffsets = arrayOf(
        floatArrayOf(-0.98f, 0.36f, -1.32f),
        floatArrayOf(0.98f, 0.36f, -1.32f),
        floatArrayOf(-1.00f, 0.38f, 1.32f),
        floatArrayOf(1.00f, 0.38f, 1.32f)
    )

    private var aspect = 16f / 9f
    private var currentFov = GameConfig.BASE_FOV_DEG
    private var turntableAngle = 36f
    private var lastFrameNs = System.nanoTime()
    private var wheelSpinDeg = 0f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)
        GLES20.glDisable(GLES20.GL_BLEND)

        meshProgram = buildProgram(MESH_VERT_SHADER, MESH_FRAG_SHADER)
        aPos = GLES20.glGetAttribLocation(meshProgram, "aPos")
        aNorm = GLES20.glGetAttribLocation(meshProgram, "aNorm")
        aUv = GLES20.glGetAttribLocation(meshProgram, "aUv")
        aMat = GLES20.glGetAttribLocation(meshProgram, "aMat")
        uMvp = GLES20.glGetUniformLocation(meshProgram, "uMvp")
        uModel = GLES20.glGetUniformLocation(meshProgram, "uModel")
        uEyePos = GLES20.glGetUniformLocation(meshProgram, "uEyePos")
        uBodyColor = GLES20.glGetUniformLocation(meshProgram, "uBodyColor")
        uRimColor = GLES20.glGetUniformLocation(meshProgram, "uRimColor")
        uAccentA = GLES20.glGetUniformLocation(meshProgram, "uAccentA")
        uAccentB = GLES20.glGetUniformLocation(meshProgram, "uAccentB")
        uBrakeGlow = GLES20.glGetUniformLocation(meshProgram, "uBrakeGlow")
        uSunDir = GLES20.glGetUniformLocation(meshProgram, "uSunDir")
        uSunColor = GLES20.glGetUniformLocation(meshProgram, "uSunColor")
        uAmbient = GLES20.glGetUniformLocation(meshProgram, "uAmbient")
        uSkyTop = GLES20.glGetUniformLocation(meshProgram, "uSkyTop")
        uSkyHorizon = GLES20.glGetUniformLocation(meshProgram, "uSkyHorizon")
        uFogColor = GLES20.glGetUniformLocation(meshProgram, "uFogColor")
        uFogDensity = GLES20.glGetUniformLocation(meshProgram, "uFogDensity")
        uRoadScroll = GLES20.glGetUniformLocation(meshProgram, "uRoadScroll")
        uTex = GLES20.glGetUniformLocation(meshProgram, "uTex")

        skyProgram = buildProgram(SKY_VERT_SHADER, SKY_FRAG_SHADER)
        skyAPos = GLES20.glGetAttribLocation(skyProgram, "aPos")
        skyUTop = GLES20.glGetUniformLocation(skyProgram, "uTop")
        skyUHorizon = GLES20.glGetUniformLocation(skyProgram, "uHorizon")
        skyUGround = GLES20.glGetUniformLocation(skyProgram, "uGround")
        skyUSunColor = GLES20.glGetUniformLocation(skyProgram, "uSunColor")
        skyUAccent = GLES20.glGetUniformLocation(skyProgram, "uAccent")
        skyUTime = GLES20.glGetUniformLocation(skyProgram, "uTime")

        roadProgram = buildProgram(ROAD_VERT_SHADER, ROAD_FRAG_SHADER)
        roadAPos = GLES20.glGetAttribLocation(roadProgram, "aPos")
        roadUMvp = GLES20.glGetUniformLocation(roadProgram, "uMvp")
        roadUOffset = GLES20.glGetUniformLocation(roadProgram, "uOffset")
        roadUBase = GLES20.glGetUniformLocation(roadProgram, "uBase")
        roadUStripe = GLES20.glGetUniformLocation(roadProgram, "uStripe")
        roadUEdge = GLES20.glGetUniformLocation(roadProgram, "uEdge")
        roadUGround = GLES20.glGetUniformLocation(roadProgram, "uGround")
        roadUFog = GLES20.glGetUniformLocation(roadProgram, "uFog")
        roadUFogDensity = GLES20.glGetUniformLocation(roadProgram, "uFogDensity")
        roadUSheen = GLES20.glGetUniformLocation(roadProgram, "uSheen")
        roadUAccentAlt = GLES20.glGetUniformLocation(roadProgram, "uAccentAlt")
        roadUSkyHorizon = GLES20.glGetUniformLocation(roadProgram, "uSkyHorizon")
        roadUTex = GLES20.glGetUniformLocation(roadProgram, "uTex")

        decalProgram = buildProgram(DECAL_VERT_SHADER, DECAL_FRAG_SHADER)
        decAPos = GLES20.glGetAttribLocation(decalProgram, "aPos")
        decAUv = GLES20.glGetAttribLocation(decalProgram, "aUv")
        decUMvp = GLES20.glGetUniformLocation(decalProgram, "uMvp")
        decUColor = GLES20.glGetUniformLocation(decalProgram, "uColor")
        decUAlpha = GLES20.glGetUniformLocation(decalProgram, "uAlpha")
        decUTex = GLES20.glGetUniformLocation(decalProgram, "uTex")

        textures = TextureFactory.createAll()

        supercarMeshes = GameConfig.CARS.map { CarFactory.buildSupercarBody(it) }
        wheelMesh = CarFactory.buildWheel()
        flameMesh = CarFactory.buildExhaustFlame()
        sedanMesh = CarFactory.buildTrafficSedan()
        suvMesh = CarFactory.buildTrafficSuv()
        policeMesh = CarFactory.buildPoliceInterceptor()
        pickupMesh = CarFactory.buildPickupDiamond()
        cubeMesh = CarFactory.buildUnitCube(CarFactory.MAT_ACCENT_A)
        skyscraperMesh = CarFactory.buildSkyscraper()
        mesaMesh = CarFactory.buildCanyonMesa()
        bridgePylonMesh = CarFactory.buildBridgePylon()
        gantryMesh = CarFactory.buildGantryArch()
        flatQuadMesh = CarFactory.buildFlatQuad()

        skyQuad = floatBuf(floatArrayOf(
            -1f, -1f, 1f, -1f, -1f, 1f,
            -1f, 1f, 1f, -1f, 1f, 1f
        ))

        val rHalf = GameConfig.ROAD_HALF_WIDTH
        roadQuad = floatBuf(floatArrayOf(
            -rHalf - 1.4f, 0f, 36f,
            rHalf + 1.4f, 0f, 36f,
            -rHalf - 1.4f, 0f, -260f,
            -rHalf - 1.4f, 0f, -260f,
            rHalf + 1.4f, 0f, 36f,
            rHalf + 1.4f, 0f, -260f
        ))

        groundQuad = floatBuf(floatArrayOf(
            -190f, -0.18f, 36f,
            190f, -0.18f, 36f,
            -190f, -0.18f, -260f,
            -190f, -0.18f, -260f,
            190f, -0.18f, 36f,
            190f, -0.18f, -260f
        ))

        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        aspect = if (height > 0) width.toFloat() / height.toFloat() else 1f
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val rawDt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = now

        engine.tick(rawDt)
        val frame = engine.renderState
        val theme = GameConfig.THEMES[frame.themeId] ?: GameConfig.THEMES.values.first()

        wheelSpinDeg = (wheelSpinDeg + frame.speed * rawDt * 46f) % 360f
        if (frame.isGarageOrMenu) {
            turntableAngle = (turntableAngle + rawDt * 20f) % 360f
        }

        // Dramatic Asphalt-style low & wide FOV chase camera
        val speedNorm = (frame.speed / 88f).coerceIn(0f, 1.3f)
        val targetFov = when {
            frame.isGarageOrMenu -> 40f
            frame.nitroActive -> 82f
            else -> 58f + 13f * speedNorm.coerceAtMost(1f)
        }
        currentFov += (targetFov - currentFov) * (rawDt * 6.5f).coerceAtMost(1f)
        Matrix.perspectiveM(projMatrix, 0, currentFov, aspect, 0.25f, 300f)

        val eyeX: Float
        val eyeY: Float
        val eyeZ: Float
        val lookX: Float
        val lookY: Float
        val lookZ: Float
        var rollDeg = 0f

        if (frame.isGarageOrMenu) {
            val rad = turntableAngle * (PI.toFloat() / 180f)
            val dist = if (aspect < 0.85f) 7.2f else 5.8f
            eyeX = sin(rad) * dist
            eyeY = if (frame.mode == GameMode.GARAGE) 1.55f else 1.75f
            eyeZ = cos(rad) * dist
            lookX = 0f
            lookY = if (frame.mode == GameMode.GARAGE) 0.52f else 0.72f
            lookZ = 0f
        } else {
            val slowOrbit = if (frame.slowMoTimer > 0f) sin(frame.elapsed * 3.8f) * 2.2f else 0f
            eyeX = frame.playerX * 0.82f + frame.shakeOffsetX + slowOrbit
            eyeY = 2.48f + frame.shakeOffsetY + (if (frame.nitroActive) -0.18f else 0f)
            eyeZ = 6.25f + (if (frame.nitroActive) -0.75f else 0f)
            lookX = frame.playerX * 0.94f
            lookY = 0.88f
            lookZ = -22f
            rollDeg = -frame.playerSteer * 3.8f
        }

        Matrix.setLookAtM(viewMatrix, 0, eyeX, eyeY, eyeZ, lookX, lookY, lookZ, 0f, 1f, 0f)
        if (rollDeg != 0f) {
            Matrix.setRotateM(rollMatrix, 0, rollDeg, 0f, 0f, 1f)
            Matrix.multiplyMM(tempMatrix, 0, rollMatrix, 0, viewMatrix, 0)
            System.arraycopy(tempMatrix, 0, viewMatrix, 0, 16)
        }
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // 1. Atmospheric Sky Dome with sun/moon disc & clouds
        GLES20.glClearColor(theme.fogColor[0], theme.fogColor[1], theme.fogColor[2], 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        drawSky(theme, frame.elapsed)

        // 2. High-res Textured Wet Asphalt Highway
        drawRoadAndGround(theme, frame.roadScroll)

        // 3. Bind Theme Prop Texture & Shared Lighting Uniforms
        val propTex = when (theme.id) {
            GameConfig.ThemeId.NEON_CYBER -> textures.skyscraper
            GameConfig.ThemeId.SUNSET_CANYON -> textures.canyonRock
            GameConfig.ThemeId.COASTAL_MIDNIGHT -> textures.coastalSteel
        }
        GLES20.glUseProgram(meshProgram)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, propTex)
        GLES20.glUniform1i(uTex, 0)
        GLES20.glUniform3f(uEyePos, eyeX, eyeY, eyeZ)
        GLES20.glUniform3fv(uSunDir, 1, theme.sunDir, 0)
        GLES20.glUniform3fv(uSunColor, 1, theme.sunColor, 0)
        GLES20.glUniform3fv(uAmbient, 1, theme.ambientColor, 0)
        GLES20.glUniform3fv(uSkyTop, 1, theme.skyTop, 0)
        GLES20.glUniform3fv(uSkyHorizon, 1, theme.skyHorizon, 0)
        GLES20.glUniform3fv(uFogColor, 1, theme.fogColor, 0)
        GLES20.glUniform1f(uFogDensity, theme.fogDensity)
        GLES20.glUniform1f(uRoadScroll, frame.roadScroll)

        // 4. Scenery Props (Glass Skyscrapers / Sandstone Mesas / Steel Bridge Pylons)
        val scenery = engine.world.props
        val propMesh = when (theme.id) {
            GameConfig.ThemeId.NEON_CYBER -> skyscraperMesh
            GameConfig.ThemeId.SUNSET_CANYON -> mesaMesh
            GameConfig.ThemeId.COASTAL_MIDNIGHT -> bridgePylonMesh
        }
        for (i in scenery.indices) {
            val p = scenery[i]
            if (!p.active) continue
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, p.x, 0f, p.z)
            Matrix.scaleM(modelMatrix, 0, p.scaleX, p.scaleY, p.scaleZ)
            val tint = if (p.variant == 0) theme.propPrimary else theme.propSecondary
            drawMesh(
                propMesh,
                tint[0], tint[1], tint[2],
                0.2f, 0.2f, 0.2f,
                theme.propAccent[0], theme.propAccent[1], theme.propAccent[2],
                theme.propAccentAlt[0], theme.propAccentAlt[1], theme.propAccentAlt[2],
                0f
            )
        }

        // Overhead Architectural Light Gantries
        if (!frame.isGarageOrMenu) {
            val gantries = engine.world.gantries
            for (i in gantries.indices) {
                val g = gantries[i]
                if (!g.active) continue
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, 0f, 0f, g.z)
                drawMesh(
                    gantryMesh,
                    0.08f, 0.09f, 0.12f,
                    0.2f, 0.2f, 0.2f,
                    theme.propAccent[0], theme.propAccent[1], theme.propAccent[2],
                    theme.propAccentAlt[0], theme.propAccentAlt[1], theme.propAccentAlt[2],
                    0f
                )
            }
        }

        // 5. Soft Ground Contact Shadows (makes every car look heavy & planted!)
        val carIdx = frame.selectedCarIndex.coerceIn(0, supercarMeshes.lastIndex)
        val carMesh = supercarMeshes[carIdx]
        val paint = GameConfig.PAINT_SWATCHES[frame.paintIndex.coerceIn(0, GameConfig.PAINT_SWATCHES.lastIndex)]
        val rim = GameConfig.RIM_SWATCHES[frame.rimIndex.coerceIn(0, GameConfig.RIM_SWATCHES.lastIndex)]
        val carX = if (frame.isGarageOrMenu) 0f else frame.playerX
        val carYaw = if (frame.isGarageOrMenu) 0f else frame.playerYawDeg
        val carRoll = if (frame.isGarageOrMenu) 0f else -frame.playerSteer * 4.4f
        val brakeGlow = if (frame.drifting) 1.0f else 0.25f

        beginShadowPass()
        drawDecal(carX, 0.03f, 0f, carYaw, 3.0f, 5.8f, 0f, 0f, 0f, 0.92f)
        if (!frame.isGarageOrMenu) {
            for (v in engine.world.vehicles) {
                if (!v.active || v.yOffset > 2.5f) continue
                drawDecal(v.x, 0.03f, v.z, v.spinYawDeg, 2.9f, 5.5f, 0f, 0f, 0f, 0.85f)
            }
        }
        endBlendPass()

        // 6. Player Hero Supercar (smooth lofted body + Fresnel clearcoat reflections!)
        GLES20.glUseProgram(meshProgram)
        drawVehicleWithWheels(
            bodyMesh = carMesh,
            x = carX, y = 0.01f, z = 0f,
            yawDeg = carYaw, rollDeg = carRoll,
            bodyR = paint.r, bodyG = paint.g, bodyB = paint.b,
            rimR = rim.r, rimG = rim.g, rimB = rim.b,
            accAR = if (frame.nitroActive) 0.14f else theme.propAccent[0],
            accAG = if (frame.nitroActive) 0.94f else theme.propAccent[1],
            accAB = if (frame.nitroActive) 1.00f else theme.propAccent[2],
            accBR = theme.propAccentAlt[0], accBG = theme.propAccentAlt[1], accBB = theme.propAccentAlt[2],
            brakeGlow = brakeGlow,
            spinWheels = !frame.isGarageOrMenu
        )

        // 7. Traffic, Rivals, Police, Pickups & Debris
        if (!frame.isGarageOrMenu) {
            val vehicles = engine.world.vehicles
            for (i in vehicles.indices) {
                val v = vehicles[i]
                if (!v.active) continue
                val mesh = when (v.kind) {
                    VehicleKind.TRAFFIC_SEDAN -> sedanMesh
                    VehicleKind.TRAFFIC_SUV -> suvMesh
                    VehicleKind.RIVAL -> supercarMeshes[v.modelIndex.coerceIn(0, supercarMeshes.lastIndex)]
                    VehicleKind.POLICE -> policeMesh
                }
                val flashRed = sin(frame.elapsed * 24f) > 0f
                val accAR = if (v.kind == VehicleKind.POLICE) (if (flashRed) 1f else 0.06f) else theme.propAccentAlt[0]
                val accAG = if (v.kind == VehicleKind.POLICE) 0.10f else theme.propAccentAlt[1]
                val accAB = if (v.kind == VehicleKind.POLICE) (if (flashRed) 0.12f else 1f) else theme.propAccentAlt[2]
                val accBR = if (v.kind == VehicleKind.POLICE) (if (flashRed) 0.06f else 1f) else theme.propAccent[0]
                val accBG = if (v.kind == VehicleKind.POLICE) 0.10f else theme.propAccent[1]
                val accBB = if (v.kind == VehicleKind.POLICE) (if (flashRed) 1f else 0.12f) else theme.propAccent[2]

                drawVehicleWithWheels(
                    bodyMesh = mesh,
                    x = v.x, y = v.yOffset, z = v.z,
                    yawDeg = v.spinYawDeg, rollDeg = v.spinRollDeg,
                    bodyR = v.r, bodyG = v.g, bodyB = v.b,
                    rimR = 0.78f, rimG = 0.82f, rimB = 0.88f,
                    accAR = accAR, accAG = accAG, accAB = accAB,
                    accBR = accBR, accBG = accBG, accBB = accBB,
                    brakeGlow = 0.35f,
                    spinWheels = true
                )
            }

            // Pickups
            for (p in engine.world.pickups) {
                if (!p.active) continue
                val bob = sin(frame.elapsed * 5f + p.x) * 0.22f
                val spin = (frame.elapsed * 165f + p.z * 3f) % 360f
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, p.x, 1.15f + bob, p.z)
                Matrix.rotateM(modelMatrix, 0, spin, 0f, 1f, 0f)
                val isNitro = p.kind == PickupKind.NITRO
                drawMesh(
                    pickupMesh,
                    if (isNitro) 0.06f else 1f, if (isNitro) 0.94f else 0.82f, if (isNitro) 1f else 0.12f,
                    1f, 1f, 1f,
                    if (isNitro) 0.06f else 1f, if (isNitro) 0.94f else 0.82f, if (isNitro) 1f else 0.12f,
                    1f, 1f, 1f,
                    0f
                )
            }

            // Debris / Sparks
            for (pt in engine.world.particles) {
                if (!pt.active) continue
                val s = pt.size * (pt.life / pt.maxLife).coerceIn(0.15f, 1f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, pt.x, pt.y, pt.z)
                Matrix.rotateM(modelMatrix, 0, pt.rot, 1f, 1f, 0f)
                Matrix.scaleM(modelMatrix, 0, s, s, s)
                drawMesh(cubeMesh, pt.r, pt.g, pt.b, pt.r, pt.g, pt.b, pt.r, pt.g, pt.b, pt.r, pt.g, pt.b, 0f)
            }
        }

        // 8. Additive Bloom / Wet-Road Light Reflections & Nitro Plume Pass
        beginAdditivePass()

        // Showroom floor glowing ring halo in Menu / Garage
        if (frame.isGarageOrMenu) {
            drawDecal(0f, 0.04f, 0f, 0f, 7.6f, 7.6f, theme.propAccent[0], theme.propAccent[1], theme.propAccent[2], 0.30f)
            drawDecal(0f, 0.05f, 0f, 0f, 4.4f, 4.4f, paint.r, paint.g, paint.b, 0.24f)
        } else {
            // Player headlight projection pool forward onto wet asphalt
            drawDecal(carX - 0.65f, 0.05f, -7.8f, carYaw, 3.0f, 11.5f, 0.82f, 0.94f, 1.0f, 0.22f)
            drawDecal(carX + 0.65f, 0.05f, -7.8f, carYaw, 3.0f, 11.5f, 0.82f, 0.94f, 1.0f, 0.22f)

            // Signature wet-asphalt crimson taillight streak reflected behind player car
            val tailAlpha = if (frame.drifting) 0.58f else 0.34f
            drawDecal(carX, 0.05f, 4.8f, carYaw, 2.8f, 6.2f, 1.0f, 0.08f, 0.18f, tailAlpha)

            // Nitro underglow & dual exhaust shockwave bloom
            if (frame.nitroActive) {
                drawDecal(carX, 0.06f, 1.5f, carYaw, 4.2f, 8.8f, 0.08f, 0.88f, 1.0f, 0.44f)
                drawDecal(carX, 0.07f, 4.2f, carYaw, 2.4f, 5.2f, 1.0f, 0.58f, 0.12f, 0.40f)
            }

            // Wet-road taillight/siren smears under traffic, rivals & police
            for (v in engine.world.vehicles) {
                if (!v.active || v.wrecked) continue
                if (v.kind == VehicleKind.POLICE) {
                    val flashRed = sin(frame.elapsed * 24f) > 0f
                    drawDecal(
                        v.x, 0.06f, v.z + 1.5f, 0f, 7.2f, 8.2f,
                        if (flashRed) 1.0f else 0.12f, 0.12f, if (flashRed) 0.14f else 1.0f, 0.38f
                    )
                } else {
                    drawDecal(v.x, 0.05f, v.z + 3.6f, 0f, 2.4f, 4.8f, 1.0f, 0.08f, 0.14f, 0.24f)
                }
            }
        }

        // Layered additive dual exhaust flame cones (blue plasma outer + hot orange/white inner)
        if (frame.nitroActive || frame.drifting) {
            GLES20.glUseProgram(meshProgram)
            val flicker = 0.86f + sin(frame.elapsed * 62f) * 0.26f
            val outerLen = (if (frame.nitroActive) 2.25f else 0.72f) * flicker
            val innerLen = outerLen * 0.62f
            val outerRad = if (frame.nitroActive) 1.18f else 0.64f
            for (ex in floatArrayOf(-0.36f, 0.36f)) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, carX, 0.01f, 0f)
                Matrix.rotateM(modelMatrix, 0, carYaw, 0f, 1f, 0f)
                Matrix.translateM(modelMatrix, 0, ex, 0.30f, 2.34f)
                Matrix.scaleM(modelMatrix, 0, outerRad, outerRad, outerLen)
                val oa = if (frame.nitroActive) floatArrayOf(0.06f, 0.78f, 1.0f) else floatArrayOf(1.0f, 0.44f, 0.06f)
                drawMesh(flameMesh, oa[0], oa[1], oa[2], 1f, 1f, 1f, oa[0], oa[1], oa[2], 1f, 1f, 1f, 0f)

                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, carX, 0.01f, 0f)
                Matrix.rotateM(modelMatrix, 0, carYaw, 0f, 1f, 0f)
                Matrix.translateM(modelMatrix, 0, ex, 0.30f, 2.34f)
                Matrix.scaleM(modelMatrix, 0, outerRad * 0.56f, outerRad * 0.56f, innerLen)
                val ia = if (frame.nitroActive) floatArrayOf(0.95f, 0.98f, 1.0f) else floatArrayOf(1.0f, 0.88f, 0.42f)
                drawMesh(flameMesh, ia[0], ia[1], ia[2], 1f, 1f, 1f, ia[0], ia[1], ia[2], 1f, 1f, 1f, 0f)
            }
        }

        endBlendPass()
    }

    private fun beginShadowPass() {
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)
        GLES20.glUseProgram(decalProgram)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.shadowGlow)
        GLES20.glUniform1i(decUTex, 0)
    }

    private fun beginAdditivePass() {
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glDepthMask(false)
        GLES20.glUseProgram(decalProgram)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.lightFlare)
        GLES20.glUniform1i(decUTex, 0)
    }

    private fun endBlendPass() {
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawDecal(
        x: Float, y: Float, z: Float,
        yawDeg: Float, scaleX: Float, scaleZ: Float,
        r: Float, g: Float, b: Float, alpha: Float
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, scaleX, 1f, scaleZ)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(decUMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(decUColor, r, g, b)
        GLES20.glUniform1f(decUAlpha, alpha)

        val buf = flatQuadMesh.buffer
        buf.position(0)
        GLES20.glEnableVertexAttribArray(decAPos)
        GLES20.glVertexAttribPointer(decAPos, 3, GLES20.GL_FLOAT, false, ProceduralMesh.STRIDE_BYTES, buf)
        buf.position(6)
        GLES20.glEnableVertexAttribArray(decAUv)
        GLES20.glVertexAttribPointer(decAUv, 2, GLES20.GL_FLOAT, false, ProceduralMesh.STRIDE_BYTES, buf)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, flatQuadMesh.vertexCount)
        GLES20.glDisableVertexAttribArray(decAPos)
        GLES20.glDisableVertexAttribArray(decAUv)
    }

    private fun drawSky(theme: GameConfig.VisualTheme, elapsed: Float) {
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glUseProgram(skyProgram)
        GLES20.glUniform3fv(skyUTop, 1, theme.skyTop, 0)
        GLES20.glUniform3fv(skyUHorizon, 1, theme.skyHorizon, 0)
        GLES20.glUniform3fv(skyUGround, 1, theme.groundColor, 0)
        GLES20.glUniform3fv(skyUSunColor, 1, theme.sunColor, 0)
        GLES20.glUniform3fv(skyUAccent, 1, theme.propAccent, 0)
        GLES20.glUniform1f(skyUTime, elapsed)
        skyQuad.position(0)
        GLES20.glEnableVertexAttribArray(skyAPos)
        GLES20.glVertexAttribPointer(skyAPos, 2, GLES20.GL_FLOAT, false, 0, skyQuad)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
        GLES20.glDisableVertexAttribArray(skyAPos)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    }

    private fun drawRoadAndGround(theme: GameConfig.VisualTheme, roadScroll: Float) {
        GLES20.glUseProgram(roadProgram)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.asphalt)
        GLES20.glUniform1i(roadUTex, 0)
        GLES20.glUniformMatrix4fv(roadUMvp, 1, false, vpMatrix, 0)
        GLES20.glUniform1f(roadUOffset, roadScroll)
        GLES20.glUniform3fv(roadUBase, 1, theme.roadBase, 0)
        GLES20.glUniform3fv(roadUStripe, 1, theme.roadStripe, 0)
        GLES20.glUniform3fv(roadUEdge, 1, theme.roadEdgeGlow, 0)
        GLES20.glUniform3fv(roadUGround, 1, theme.groundColor, 0)
        GLES20.glUniform3fv(roadUFog, 1, theme.fogColor, 0)
        GLES20.glUniform1f(roadUFogDensity, theme.fogDensity)
        GLES20.glUniform1f(roadUSheen, theme.roadSheen)
        GLES20.glUniform3fv(roadUAccentAlt, 1, theme.propAccentAlt, 0)
        GLES20.glUniform3fv(roadUSkyHorizon, 1, theme.skyHorizon, 0)

        groundQuad.position(0)
        GLES20.glEnableVertexAttribArray(roadAPos)
        GLES20.glVertexAttribPointer(roadAPos, 3, GLES20.GL_FLOAT, false, 0, groundQuad)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)

        roadQuad.position(0)
        GLES20.glVertexAttribPointer(roadAPos, 3, GLES20.GL_FLOAT, false, 0, roadQuad)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
        GLES20.glDisableVertexAttribArray(roadAPos)
    }

    private fun drawVehicleWithWheels(
        bodyMesh: ProceduralMesh,
        x: Float, y: Float, z: Float,
        yawDeg: Float, rollDeg: Float,
        bodyR: Float, bodyG: Float, bodyB: Float,
        rimR: Float, rimG: Float, rimB: Float,
        accAR: Float, accAG: Float, accAB: Float,
        accBR: Float, accBG: Float, accBB: Float,
        brakeGlow: Float,
        spinWheels: Boolean
    ) {
        val baseM = FloatArray(16)
        Matrix.setIdentityM(baseM, 0)
        Matrix.translateM(baseM, 0, x, y, z)
        Matrix.rotateM(baseM, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(baseM, 0, rollDeg, 0f, 0f, 1f)
        System.arraycopy(baseM, 0, modelMatrix, 0, 16)

        drawMesh(bodyMesh, bodyR, bodyG, bodyB, rimR, rimG, rimB, accAR, accAG, accAB, accBR, accBG, accBB, brakeGlow)

        for (off in wheelOffsets) {
            Matrix.translateM(modelMatrix, 0, baseM, 0, off[0], off[1], off[2])
            if (spinWheels) {
                Matrix.rotateM(modelMatrix, 0, -wheelSpinDeg, 1f, 0f, 0f)
            }
            drawMesh(wheelMesh, bodyR, bodyG, bodyB, rimR, rimG, rimB, accAR, accAG, accAB, accBR, accBG, accBB, 0f)
        }
    }

    private fun drawMesh(
        mesh: ProceduralMesh,
        bodyR: Float, bodyG: Float, bodyB: Float,
        rimR: Float, rimG: Float, rimB: Float,
        accAR: Float, accAG: Float, accAB: Float,
        accBR: Float, accBG: Float, accBB: Float,
        brakeGlow: Float
    ) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES20.glUniform3f(uBodyColor, bodyR, bodyG, bodyB)
        GLES20.glUniform3f(uRimColor, rimR, rimG, rimB)
        GLES20.glUniform3f(uAccentA, accAR, accAG, accAB)
        GLES20.glUniform3f(uAccentB, accBR, accBG, accBB)
        GLES20.glUniform1f(uBrakeGlow, brakeGlow)

        val buf = mesh.buffer
        buf.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, ProceduralMesh.STRIDE_BYTES, buf)

        buf.position(3)
        GLES20.glEnableVertexAttribArray(aNorm)
        GLES20.glVertexAttribPointer(aNorm, 3, GLES20.GL_FLOAT, false, ProceduralMesh.STRIDE_BYTES, buf)

        buf.position(6)
        GLES20.glEnableVertexAttribArray(aUv)
        GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, ProceduralMesh.STRIDE_BYTES, buf)

        buf.position(8)
        GLES20.glEnableVertexAttribArray(aMat)
        GLES20.glVertexAttribPointer(aMat, 1, GLES20.GL_FLOAT, false, ProceduralMesh.STRIDE_BYTES, buf)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)

        GLES20.glDisableVertexAttribArray(aPos)
        GLES20.glDisableVertexAttribArray(aNorm)
        GLES20.glDisableVertexAttribArray(aUv)
        GLES20.glDisableVertexAttribArray(aMat)
    }

    private fun floatBuf(arr: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(arr.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply { put(arr); position(0) }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        return shader
    }

    private fun buildProgram(vertSrc: String, fragSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragSrc)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        return prog
    }

    companion object {
        private const val MESH_VERT_SHADER = """
            attribute vec3 aPos;
            attribute vec3 aNorm;
            attribute vec2 aUv;
            attribute float aMat;
            uniform mat4 uMvp;
            uniform mat4 uModel;
            varying vec3 vWorldPos;
            varying vec3 vWorldNorm;
            varying vec2 vUv;
            varying float vMat;
            varying float vDepth;
            void main() {
                vec4 wp = uModel * vec4(aPos, 1.0);
                vWorldPos = wp.xyz;
                vWorldNorm = normalize((uModel * vec4(aNorm, 0.0)).xyz);
                vUv = aUv;
                vMat = aMat;
                gl_Position = uMvp * vec4(aPos, 1.0);
                vDepth = gl_Position.z;
            }
        """

        /**
         * Procedural PBR-inspired Fresnel Clearcoat + Fake Environment Reflection (IBL)
         * fragment shader! Sweeps realistic horizon sky, zenith, and passing gantry
         * light reflections across curved lofted supercar bodywork.
         */
        private const val MESH_FRAG_SHADER = """
            precision mediump float;
            varying vec3 vWorldPos;
            varying vec3 vWorldNorm;
            varying vec2 vUv;
            varying float vMat;
            varying float vDepth;
            uniform vec3 uEyePos;
            uniform vec3 uBodyColor;
            uniform vec3 uRimColor;
            uniform vec3 uAccentA;
            uniform vec3 uAccentB;
            uniform float uBrakeGlow;
            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform vec3 uAmbient;
            uniform vec3 uSkyTop;
            uniform vec3 uSkyHorizon;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform float uRoadScroll;
            uniform sampler2D uTex;

            vec3 sampleEnv(vec3 r) {
                float h = clamp(r.y * 0.5 + 0.5, 0.0, 1.0);
                vec3 sky = mix(uFogColor * 0.45, uSkyHorizon, smoothstep(0.32, 0.52, h));
                sky = mix(sky, uSkyTop * 1.15, smoothstep(0.50, 0.92, h));
                // Sweeping overhead highway lightbar reflection streaks across clearcoat!
                float band = pow(clamp(sin((r.z * 6.0) + uRoadScroll * 0.12), 0.0, 1.0), 10.0);
                sky += mix(uAccentA, uSunColor, 0.5) * band * smoothstep(0.45, 0.85, h) * 0.85;
                // Crisp horizon neon strip reflection
                float horLine = pow(clamp(1.0 - abs(r.y - 0.04) * 5.0, 0.0, 1.0), 3.0);
                sky += uSkyHorizon * horLine * 0.95;
                return sky;
            }

            void main() {
                vec3 n = normalize(vWorldNorm);
                vec3 l = normalize(uSunDir);
                vec3 v = normalize(uEyePos - vWorldPos);
                vec3 h = normalize(l + v);
                vec3 refl = reflect(-v, n);
                float ndv = max(dot(n, v), 0.0);
                float fresnel = pow(clamp(1.0 - ndv, 0.0, 1.0), 4.0);
                float diff = max(dot(n, l), 0.0);

                vec3 baseCol = uBodyColor;
                vec3 envCol = sampleEnv(refl);
                float specPow = 64.0;
                float specStr = 1.0;
                float reflMix = 0.0;
                float emissive = 0.0;

                if (vMat < 0.5) {
                    // Liquid-Metal Clearcoat Supercar Lacquer
                    baseCol = uBodyColor;
                    specPow = 96.0;
                    specStr = 1.45;
                    reflMix = 0.24 + fresnel * 0.58;
                } else if (vMat < 1.5) {
                    // Machined Alloy Racing Rims
                    baseCol = uRimColor;
                    specPow = 68.0;
                    specStr = 1.35;
                    reflMix = 0.32 + fresnel * 0.45;
                } else if (vMat < 2.5) {
                    // Matte Carbon Fiber / Rubber
                    baseCol = vec3(0.06, 0.07, 0.09);
                    specPow = 22.0;
                    specStr = 0.35;
                    reflMix = 0.06 + fresnel * 0.14;
                } else if (vMat < 3.5) {
                    // Mirror-Tinted Cockpit Glass Canopy
                    baseCol = vec3(0.02, 0.04, 0.08);
                    specPow = 128.0;
                    specStr = 1.85;
                    reflMix = 0.58 + fresnel * 0.38;
                } else if (vMat < 4.5) {
                    // Intense LED Headlight DRL
                    baseCol = vec3(0.95, 0.99, 1.00);
                    emissive = 1.35;
                } else if (vMat < 5.5) {
                    // Signature LED Tail / Brake Blade
                    baseCol = vec3(1.00, 0.07, 0.14);
                    emissive = 1.10 + uBrakeGlow * 0.95;
                } else if (vMat < 6.5) {
                    baseCol = uAccentA;
                    emissive = 1.15;
                } else if (vMat < 7.5) {
                    baseCol = uAccentB;
                    emissive = 1.15;
                } else if (vMat < 8.5) {
                    // Brushed Chrome / Titanium Exhaust / Brake Disc
                    baseCol = vec3(0.86, 0.89, 0.94);
                    specPow = 88.0;
                    specStr = 1.4;
                    reflMix = 0.42;
                } else {
                    // Textured World Surface (Skyscraper glass, Sandstone rock, Steel bridge)
                    vec4 tex = texture2D(uTex, vUv);
                    baseCol = tex.rgb * (0.42 + uBodyColor * 1.15);
                    float lum = dot(tex.rgb, vec3(0.299, 0.587, 0.114));
                    emissive = smoothstep(0.45, 0.85, lum) * 0.72;
                    specPow = 28.0;
                    specStr = 0.30;
                    reflMix = 0.0;
                }

                float spec = pow(max(dot(n, h), 0.0), specPow) * specStr;
                vec3 lit = baseCol * (uAmbient * 0.85 + uSunColor * diff * 0.92) + uSunColor * spec;
                lit = mix(lit, envCol * (0.85 + baseCol * 0.45), clamp(reflMix, 0.0, 0.90));
                vec3 col = mix(lit, baseCol * (1.0 + emissive * 0.45), clamp(emissive, 0.0, 1.0));

                // ACES Filmic Tonemapping Curve
                vec3 a = col * (2.51 * col + 0.03);
                vec3 b = col * (2.43 * col + 0.59) + 0.14;
                col = clamp(a / b, 0.0, 1.0);

                // Exponential Atmospheric Distance Fog
                float fogF = exp(-pow(max(vDepth, 0.0) * uFogDensity, 1.55));
                col = mix(uFogColor, col, clamp(fogF, 0.0, 1.0));
                gl_FragColor = vec4(col, 1.0);
            }
        """

        private const val SKY_VERT_SHADER = """
            attribute vec2 aPos;
            varying vec2 vUv;
            void main() {
                vUv = aPos * 0.5 + 0.5;
                gl_Position = vec4(aPos, 0.999, 1.0);
            }
        """

        private const val SKY_FRAG_SHADER = """
            precision mediump float;
            varying vec2 vUv;
            uniform vec3 uTop;
            uniform vec3 uHorizon;
            uniform vec3 uGround;
            uniform vec3 uSunColor;
            uniform vec3 uAccent;
            uniform float uTime;
            void main() {
                float h = vUv.y;
                vec3 col;
                if (h >= 0.46) {
                    float t = smoothstep(0.46, 0.98, h);
                    col = mix(uHorizon, uTop, t);
                    // Subtle atmospheric cloud wisps drifting across upper sky
                    float cloud = sin(vUv.x * 9.0 + uTime * 0.04) * sin(vUv.y * 18.0 - 1.2);
                    col += uHorizon * smoothstep(0.25, 0.95, cloud) * (1.0 - t) * 0.18;
                    // Glowing low sun/moon disc & corona halo
                    float dSun = length(vec2((vUv.x - 0.5) * 1.4, vUv.y - 0.57));
                    col += uSunColor * smoothstep(0.11, 0.025, dSun) * 0.85;
                    col += uHorizon * smoothstep(0.38, 0.06, dSun) * 0.42;
                } else {
                    float t = smoothstep(0.18, 0.46, h);
                    col = mix(uGround, uHorizon, t);
                }
                // Faint distant horizon glow band
                float glow = pow(clamp(1.0 - abs(h - 0.47) * 6.5, 0.0, 1.0), 2.5);
                col += mix(uHorizon, uAccent, 0.35) * glow * 0.45;
                gl_FragColor = vec4(col, 1.0);
            }
        """

        private const val ROAD_VERT_SHADER = """
            attribute vec3 aPos;
            uniform mat4 uMvp;
            varying vec3 vWorld;
            varying float vDepth;
            void main() {
                vWorld = aPos;
                gl_Position = uMvp * vec4(aPos, 1.0);
                vDepth = gl_Position.z;
            }
        """

        private const val ROAD_FRAG_SHADER = """
            precision mediump float;
            varying vec3 vWorld;
            varying float vDepth;
            uniform float uOffset;
            uniform vec3 uBase;
            uniform vec3 uStripe;
            uniform vec3 uEdge;
            uniform vec3 uGround;
            uniform vec3 uFog;
            uniform float uFogDensity;
            uniform float uSheen;
            uniform vec3 uAccentAlt;
            uniform vec3 uSkyHorizon;
            uniform sampler2D uTex;
            void main() {
                float halfRoad = 6.4;
                vec3 col = uGround;

                if (vWorld.y > -0.06 && abs(vWorld.x) < halfRoad + 1.4) {
                    float zScroll = vWorld.z - uOffset;
                    vec2 roadUv = vec2((vWorld.x + halfRoad) / (halfRoad * 2.0), zScroll * 0.055);
                    vec4 asp = texture2D(uTex, roadUv);
                    float wetness = asp.a * uSheen;

                    // Realistic grained asphalt darkened by rain puddles
                    col = uBase * (0.45 + asp.r * 2.2) * (1.0 - wetness * 0.34);

                    // Puddles mirror the glowing sky horizon & alternating neon lights!
                    vec3 reflSky = mix(uSkyHorizon, mix(uEdge, uAccentAlt, 0.5 + 0.5 * sin(zScroll * 0.09)), 0.45);
                    float farFade = smoothstep(0.0, 95.0, max(vDepth, 0.0));
                    col += reflSky * wetness * (0.20 + farFade * 0.32);

                    // Sweeping overhead gantry light pools on tarmac
                    float gantryPool = pow(clamp(cos(zScroll * 0.092), 0.0, 1.0), 8.0);
                    col += uStripe * gantryPool * (0.14 + wetness * 0.22);

                    // Concrete rumble strip curb + glowing barrier edge
                    if (abs(vWorld.x) > halfRoad) {
                        float rumble = step(0.0, sin(zScroll * 1.15));
                        col = mix(vec3(0.18, 0.19, 0.22), mix(uEdge, uAccentAlt, 0.35), rumble * 0.85);
                    } else {
                        // Sharp 4-lane highway markings
                        float dash = step(0.15, fract(zScroll * 0.095));
                        float dCenter = abs(vWorld.x);
                        float dOuter = min(abs(vWorld.x - 3.2), abs(vWorld.x + 3.2));
                        if (dCenter < 0.075) {
                            col = mix(col, uStripe, 0.94);
                        } else if (dOuter < 0.065 && dash > 0.5) {
                            col = mix(col, uStripe, 0.88);
                        }
                        if (abs(abs(vWorld.x) - (halfRoad - 0.18)) < 0.11) {
                            col = mix(col, uEdge, 0.96);
                        }
                    }
                } else {
                    // Moody ocean / desert floor with subtle atmospheric reflection
                    float zScroll = vWorld.z - uOffset;
                    float wave = smoothstep(0.55, 1.0, sin(zScroll * 0.22 + vWorld.x * 0.14));
                    col = uGround + mix(uSkyHorizon, uEdge, 0.4) * wave * 0.09;
                }

                float fogF = exp(-pow(max(vDepth, 0.0) * uFogDensity, 1.55));
                col = mix(uFog, col, clamp(fogF, 0.0, 1.0));
                gl_FragColor = vec4(col, 1.0);
            }
        """

        private const val DECAL_VERT_SHADER = """
            attribute vec3 aPos;
            attribute vec2 aUv;
            uniform mat4 uMvp;
            varying vec2 vUv;
            void main() {
                vUv = aUv;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val DECAL_FRAG_SHADER = """
            precision mediump float;
            varying vec2 vUv;
            uniform vec3 uColor;
            uniform float uAlpha;
            uniform sampler2D uTex;
            void main() {
                float mask = texture2D(uTex, vUv).a;
                gl_FragColor = vec4(uColor, mask * uAlpha);
            }
        """
    }
}
