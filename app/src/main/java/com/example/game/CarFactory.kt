package com.example.game

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Procedural 3D mesh for OpenGL ES 2.0.
 *
 * Vertex layout (9 floats = 36 bytes):
 *   [x, y, z, nx, ny, nz, u, v, matTag]
 *
 * Material tags:
 *   0 = Liquid-metal clearcoat body paint (Fresnel sky/horizon IBL reflections!)
 *   1 = Machined alloy rim paint
 *   2 = Matte carbon fiber / tire rubber / undertray
 *   3 = Mirror-tinted cockpit glass
 *   4 = Emissive LED headlight DRL strip
 *   5 = Emissive full-width LED tail/brake light blade
 *   6 = Emissive Accent A (neon blade / police left strobe)
 *   7 = Emissive Accent B (secondary accent / police right strobe)
 *   8 = Brushed chrome / exhaust tips / brake discs
 *   9 = Textured world surface (uses sampler2D uTex!)
 */
class ProceduralMesh(val vertices: FloatArray) {
    val vertexCount: Int = vertices.size / FLOATS_PER_VERTEX
    val buffer: FloatBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(vertices)
            position(0)
        }

    companion object {
        const val FLOATS_PER_VERTEX = 9
        const val STRIDE_BYTES = FLOATS_PER_VERTEX * 4
    }
}

class MeshBuilder {
    private val data = ArrayList<Float>(4096)

    fun addTri(
        x0: Float, y0: Float, z0: Float, u0: Float, v0: Float,
        x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
        x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
        matTag: Float
    ) {
        val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
        val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz)
        if (len > 1e-6f) { nx /= len; ny /= len; nz /= len } else { nx = 0f; ny = 1f; nz = 0f }
        pushVert(x0, y0, z0, nx, ny, nz, u0, v0, matTag)
        pushVert(x1, y1, z1, nx, ny, nz, u1, v1, matTag)
        pushVert(x2, y2, z2, nx, ny, nz, u2, v2, matTag)
    }

    /** Smooth-normal triangle (for curved lofted supercar bodywork!). */
    fun addSmoothTri(
        p0: FloatArray, n0: FloatArray,
        p1: FloatArray, n1: FloatArray,
        p2: FloatArray, n2: FloatArray,
        matTag: Float
    ) {
        pushVert(p0[0], p0[1], p0[2], n0[0], n0[1], n0[2], 0f, 0f, matTag)
        pushVert(p1[0], p1[1], p1[2], n1[0], n1[1], n1[2], 0f, 0f, matTag)
        pushVert(p2[0], p2[1], p2[2], n2[0], n2[1], n2[2], 0f, 0f, matTag)
    }

    fun addQuad(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        matTag: Float,
        uMax: Float = 1f,
        vMax: Float = 1f
    ) {
        addTri(x0, y0, z0, 0f, 0f, x1, y1, z1, uMax, 0f, x2, y2, z2, uMax, vMax, matTag)
        addTri(x0, y0, z0, 0f, 0f, x2, y2, z2, uMax, vMax, x3, y3, z3, 0f, vMax, matTag)
    }

    fun addBox(
        cx: Float, cy: Float, cz: Float,
        hx: Float, hy: Float, hz: Float,
        matTag: Float,
        topScaleX: Float = 1f,
        topScaleZ: Float = 1f,
        topOffsetZ: Float = 0f,
        frontSlopeY: Float = 0f,
        rearSlopeY: Float = 0f,
        uvScaleX: Float = 1f,
        uvScaleY: Float = 1f
    ) {
        val bx0 = cx - hx; val bx1 = cx + hx
        val bz0 = cz - hz; val bz1 = cz + hz
        val by = cy - hy

        val thx = hx * topScaleX
        val thz = hz * topScaleZ
        val tx0 = cx - thx; val tx1 = cx + thx
        val tz0 = cz + topOffsetZ - thz
        val tz1 = cz + topOffsetZ + thz
        val tyFront = cy + hy + frontSlopeY
        val tyRear = cy + hy + rearSlopeY

        addQuad(tx0, tyRear, tz1, tx1, tyRear, tz1, tx1, tyFront, tz0, tx0, tyFront, tz0, matTag, uvScaleX, uvScaleY)
        addQuad(bx0, by, bz0, bx1, by, bz0, bx1, by, bz1, bx0, by, bz1, matTag, uvScaleX, uvScaleY)
        addQuad(bx0, by, bz0, tx0, tyFront, tz0, tx1, tyFront, tz0, bx1, by, bz0, matTag, uvScaleX, uvScaleY)
        addQuad(bx1, by, bz1, tx1, tyRear, tz1, tx0, tyRear, tz1, bx0, by, bz1, matTag, uvScaleX, uvScaleY)
        addQuad(bx1, by, bz0, tx1, tyFront, tz0, tx1, tyRear, tz1, bx1, by, bz1, matTag, uvScaleX, uvScaleY)
        addQuad(bx0, by, bz1, tx0, tyRear, tz1, tx0, tyFront, tz0, bx0, by, bz0, matTag, uvScaleX, uvScaleY)
    }

    /**
     * Lofts a smooth, curved aerodynamic shell across a series of longitudinal cross-section rings
     * with averaged vertex normals so the Fresnel clearcoat shader sweeps seamlessly across curves!
     */
    fun addLoftedShell(
        rings: List<Array<FloatArray>>,
        matTag: Float,
        ringMatResolver: ((segIndex: Int, jIndex: Int) -> Float)? = null
    ) {
        val ringCount = rings.size
        val ptsPerRing = rings[0].size
        // Compute smooth vertex normals
        val normals = Array(ringCount) { Array(ptsPerRing) { floatArrayOf(0f, 0f, 0f) } }

        for (i in 0 until ringCount - 1) {
            val r0 = rings[i]
            val r1 = rings[i + 1]
            for (j in 0 until ptsPerRing) {
                val jn = (j + 1) % ptsPerRing
                val p00 = r0[j]; val p01 = r0[jn]
                val p10 = r1[j]; val p11 = r1[jn]
                // Face normal for (p00 -> p01 -> p11)
                val ux = p01[0] - p00[0]; val uy = p01[1] - p00[1]; val uz = p01[2] - p00[2]
                val vx = p11[0] - p00[0]; val vy = p11[1] - p00[1]; val vz = p11[2] - p00[2]
                val nx = uy * vz - uz * vy
                val ny = uz * vx - ux * vz
                val nz = ux * vy - uy * vx
                addN(normals[i][j], nx, ny, nz)
                addN(normals[i][jn], nx, ny, nz)
                addN(normals[i + 1][jn], nx, ny, nz)
                addN(normals[i + 1][j], nx, ny, nz)
            }
        }
        for (i in 0 until ringCount) {
            for (j in 0 until ptsPerRing) {
                normalizeInPlace(normals[i][j])
            }
        }

        // Emit outward CCW triangles
        for (i in 0 until ringCount - 1) {
            val r0 = rings[i]; val r1 = rings[i + 1]
            val n0 = normals[i]; val n1 = normals[i + 1]
            for (j in 0 until ptsPerRing) {
                val jn = (j + 1) % ptsPerRing
                val tag = ringMatResolver?.invoke(i, j) ?: matTag
                addSmoothTri(r0[j], n0[j], r0[jn], n0[jn], r1[jn], n1[jn], tag)
                addSmoothTri(r0[j], n0[j], r1[jn], n1[jn], r1[j], n1[j], tag)
            }
        }

        // Front cap (i=0, facing -Z) & Rear cap (i=last, facing +Z)
        val frontCenter = avgCenter(rings.first())
        val frontN = floatArrayOf(0f, 0f, -1f)
        val rf = rings.first()
        for (j in 0 until ptsPerRing) {
            val jn = (j + 1) % ptsPerRing
            addSmoothTri(frontCenter, frontN, rf[jn], frontN, rf[j], frontN, MAT_DARK_FALLBACK)
        }
        val rearCenter = avgCenter(rings.last())
        val rearN = floatArrayOf(0f, 0f, 1f)
        val rr = rings.last()
        for (j in 0 until ptsPerRing) {
            val jn = (j + 1) % ptsPerRing
            addSmoothTri(rearCenter, rearN, rr[j], rearN, rr[jn], rearN, MAT_DARK_FALLBACK)
        }
    }

    /** Adds a detailed multi-spoke alloy racing wheel with tire sidewall bevel & brake disc. */
    fun addRacingWheel(radius: Float, halfWidth: Float) {
        val segments = 16
        val rimOuter = radius * 0.72f
        val rimInner = radius * 0.24f
        val discR = radius * 0.48f
        val xL = -halfWidth
        val xR = halfWidth
        val twoPi = (2.0 * PI).toFloat()

        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * twoPi
            val a1 = ((i + 1).toFloat() / segments) * twoPi
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)

            // Outer rubber tread
            addQuad(
                xL, c0 * radius, s0 * radius,
                xL, c1 * radius, s1 * radius,
                xR, c1 * radius, s1 * radius,
                xR, c0 * radius, s0 * radius,
                CarFactory.MAT_DARK
            )
            // Sidewall bevel (right & left)
            addQuad(
                xR, c0 * radius, s0 * radius,
                xR, c1 * radius, s1 * radius,
                xR + 0.01f, c1 * rimOuter, s1 * rimOuter,
                xR + 0.01f, c0 * rimOuter, s0 * rimOuter,
                CarFactory.MAT_DARK
            )
            addQuad(
                xL - 0.01f, c0 * rimOuter, s0 * rimOuter,
                xL - 0.01f, c1 * rimOuter, s1 * rimOuter,
                xL, c1 * radius, s1 * radius,
                xL, c0 * radius, s0 * radius,
                CarFactory.MAT_DARK
            )
            // Brake disc backing
            addTri(xR - 0.03f, 0f, 0f, 0f, 0f, xR - 0.03f, c0 * discR, s0 * discR, 0f, 0f, xR - 0.03f, c1 * discR, s1 * discR, 0f, 0f, CarFactory.MAT_TRIM)
            addTri(xL + 0.03f, 0f, 0f, 0f, 0f, xL + 0.03f, c1 * discR, s1 * discR, 0f, 0f, xL + 0.03f, c0 * discR, s0 * discR, 0f, 0f, CarFactory.MAT_TRIM)

            // Rim outer lip
            addQuad(
                xR + 0.015f, c0 * rimOuter, s0 * rimOuter,
                xR + 0.015f, c1 * rimOuter, s1 * rimOuter,
                xR + 0.015f, c1 * (rimOuter - 0.04f), s1 * (rimOuter - 0.04f),
                xR + 0.015f, c0 * (rimOuter - 0.04f), s0 * (rimOuter - 0.04f),
                CarFactory.MAT_RIM
            )
            addQuad(
                xL - 0.015f, c0 * (rimOuter - 0.04f), s0 * (rimOuter - 0.04f),
                xL - 0.015f, c1 * (rimOuter - 0.04f), s1 * (rimOuter - 0.04f),
                xL - 0.015f, c1 * rimOuter, s1 * rimOuter,
                xL - 0.015f, c0 * rimOuter, s0 * rimOuter,
                CarFactory.MAT_RIM
            )

            // 8 aggressive concave alloy spokes
            if (i % 2 == 0) {
                val midA = (a0 + a1) * 0.5f
                val spW = 0.08f
                val sa0 = midA - spW; val sa1 = midA + spW
                val sx0 = cos(sa0); val sz0 = sin(sa0)
                val sx1 = cos(sa1); val sz1 = sin(sa1)
                addQuad(
                    xR + 0.005f, sx0 * rimInner, sz0 * rimInner,
                    xR + 0.005f, sx1 * rimInner, sz1 * rimInner,
                    xR + 0.025f, sx1 * rimOuter, sz1 * rimOuter,
                    xR + 0.025f, sx0 * rimOuter, sz0 * rimOuter,
                    CarFactory.MAT_RIM
                )
                addQuad(
                    xL - 0.025f, sx0 * rimOuter, sz0 * rimOuter,
                    xL - 0.025f, sx1 * rimOuter, sz1 * rimOuter,
                    xL - 0.005f, sx1 * rimInner, sz1 * rimInner,
                    xL - 0.005f, sx0 * rimInner, sz0 * rimInner,
                    CarFactory.MAT_RIM
                )
            }
            // Center lock nut
            addTri(xR + 0.018f, 0f, 0f, 0f, 0f, xR + 0.018f, c0 * rimInner * 0.7f, s0 * rimInner * 0.7f, 0f, 0f, xR + 0.018f, c1 * rimInner * 0.7f, s1 * rimInner * 0.7f, 0f, 0f, CarFactory.MAT_ACCENT_B)
            addTri(xL - 0.018f, 0f, 0f, 0f, 0f, xL - 0.018f, c1 * rimInner * 0.7f, s1 * rimInner * 0.7f, 0f, 0f, xL - 0.018f, c0 * rimInner * 0.7f, s0 * rimInner * 0.7f, 0f, 0f, CarFactory.MAT_ACCENT_B)
        }
    }

    fun addConeZ(cx: Float, cy: Float, cz: Float, radius: Float, length: Float, segments: Int, matTag: Float) {
        val tipZ = cz + length
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / segments) * (2f * PI.toFloat())
            val x0 = cx + cos(a0) * radius
            val y0 = cy + sin(a0) * radius
            val x1 = cx + cos(a1) * radius
            val y1 = cy + sin(a1) * radius
            addTri(x0, y0, cz, 0f, 0f, x1, y1, cz, 1f, 0f, cx, cy, tipZ, 0.5f, 1f, matTag)
        }
    }

    fun addDiamond(cx: Float, cy: Float, cz: Float, r: Float, h: Float, matTag: Float) {
        val topY = cy + h; val botY = cy - h
        val pts = arrayOf(
            floatArrayOf(cx + r, cy, cz),
            floatArrayOf(cx, cy, cz - r),
            floatArrayOf(cx - r, cy, cz),
            floatArrayOf(cx, cy, cz + r)
        )
        for (i in 0 until 4) {
            val p0 = pts[i]; val p1 = pts[(i + 1) % 4]
            addTri(p0[0], p0[1], p0[2], 0f, 0f, p1[0], p1[1], p1[2], 1f, 0f, cx, topY, cz, 0.5f, 1f, matTag)
            addTri(p1[0], p1[1], p1[2], 0f, 0f, p0[0], p0[1], p0[2], 1f, 0f, cx, botY, cz, 0.5f, 1f, matTag)
        }
    }

    private fun avgCenter(ring: Array<FloatArray>): FloatArray {
        var x = 0f; var y = 0f; var z = 0f
        for (p in ring) { x += p[0]; y += p[1]; z += p[2] }
        val inv = 1f / ring.size
        return floatArrayOf(x * inv, y * inv, z * inv)
    }

    private fun addN(n: FloatArray, dx: Float, dy: Float, dz: Float) {
        n[0] += dx; n[1] += dy; n[2] += dz
    }

    private fun normalizeInPlace(n: FloatArray) {
        val l = sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2])
        if (l > 1e-6f) { n[0] /= l; n[1] /= l; n[2] /= l } else { n[0] = 0f; n[1] = 1f; n[2] = 0f }
    }

    private fun pushVert(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, u: Float, v: Float, matTag: Float) {
        data.add(x); data.add(y); data.add(z)
        data.add(nx); data.add(ny); data.add(nz)
        data.add(u); data.add(v)
        data.add(matTag)
    }

    fun build(): ProceduralMesh = ProceduralMesh(data.toFloatArray())

    companion object {
        private const val MAT_DARK_FALLBACK = 2f
    }
}

/**
 * CarFactory — Builds smooth, lofted, hypercar-silhouette 3D meshes inspired by Asphalt 9:
 *   - Curved multi-station chassis with pinched waist, bulging rear haunches, low wedge nose
 *   - Swept-back tinted teardrop cockpit canopy
 *   - Swan-neck GT carbon rear wing with glowing neon endplates
 *   - Multi-vane carbon rear diffuser + quad metallic exhaust tips
 *   - Razor-sharp LED DRL headlight strips & full-width glowing tail light blade
 *   - Textured glass skyscrapers, stratified sandstone canyon mesas, steel bridge pylons
 */
object CarFactory {

    const val MAT_BODY = 0f
    const val MAT_RIM = 1f
    const val MAT_DARK = 2f
    const val MAT_GLASS = 3f
    const val MAT_HEADLIGHT = 4f
    const val MAT_TAILLIGHT = 5f
    const val MAT_ACCENT_A = 6f
    const val MAT_ACCENT_B = 7f
    const val MAT_TRIM = 8f
    const val MAT_TEXTURED = 9f

    private data class Station(
        val z: Float,
        val halfW: Float,
        val bottomY: Float,
        val shoulderY: Float,
        val deckY: Float,
        val deckPinch: Float
    )

    private fun makeRing(s: Station): Array<FloatArray> {
        val hw = s.halfW
        val lw = hw * 0.94f
        val dw = hw * s.deckPinch
        val by = s.bottomY
        val sy = s.shoulderY
        val dy = s.deckY
        val midY = by + (sy - by) * 0.56f
        // 10-point cross section going CCW when viewed from rear (+Z):
        // right-bottom -> right-flared-mid -> right-shoulder -> right-deck -> center-deck -> left-deck -> ...
        return arrayOf(
            floatArrayOf(0f, by, s.z),
            floatArrayOf(lw, by + 0.03f, s.z),
            floatArrayOf(hw, midY, s.z),
            floatArrayOf(hw * 0.92f, sy, s.z),
            floatArrayOf(dw, dy, s.z),
            floatArrayOf(0f, dy + 0.035f, s.z),
            floatArrayOf(-dw, dy, s.z),
            floatArrayOf(-hw * 0.92f, sy, s.z),
            floatArrayOf(-hw, midY, s.z),
            floatArrayOf(-lw, by + 0.03f, s.z)
        )
    }

    fun buildSupercarBody(spec: GameConfig.CarSpec): ProceduralMesh {
        val mb = MeshBuilder()
        val w = spec.bodyWidthScale
        val noseDrop = if (spec.bodyStyle == 3) -0.05f else 0f
        val haunch = if (spec.bodyStyle >= 2) 1.14f else 1.08f

        // Smooth 9-station sculpted hypercar body loft (from aggressive nose -2.38 to wide diffuser +2.28)
        val stations = listOf(
            Station(-2.36f, 0.72f * w, 0.16f, 0.28f + noseDrop, 0.34f + noseDrop, 0.72f),
            Station(-2.02f, 0.96f * w, 0.15f, 0.42f, 0.49f, 0.78f),
            Station(-1.35f, 1.04f * w, 0.15f, 0.56f, 0.61f, 0.80f), // front fender crest
            Station(-0.68f, 0.98f * w, 0.16f, 0.54f, 0.64f, 0.74f), // sculpted door waist
            Station(0.18f,  0.96f * w, 0.16f, 0.56f, 0.68f, 0.72f), // side intake pinch
            Station(0.95f,  1.05f * w * haunch * 0.96f, 0.17f, 0.69f, 0.77f, 0.76f), // wide rear haunch
            Station(1.58f,  1.04f * w * haunch * 0.95f, 0.18f, 0.72f, 0.80f, 0.78f), // rear fender peak
            Station(2.12f,  0.99f * w, 0.20f, 0.66f, 0.74f, 0.82f), // tail taper
            Station(2.28f,  0.91f * w, 0.22f, 0.58f, 0.68f, 0.84f)  // rear fascia
        )
        mb.addLoftedShell(stations.map { makeRing(it) }, MAT_BODY)

        // Smooth curved teardrop cockpit canopy lofted over the chassis
        val canopyStations = listOf(
            Station(-1.12f, 0.64f * w, 0.56f, 0.60f, 0.62f, 0.82f),
            Station(-0.62f, 0.72f * w, 0.59f, 0.80f, 0.96f, 0.68f),
            Station(-0.10f, 0.74f * w, 0.62f, 0.88f, 1.13f, 0.62f), // roof apex
            Station(0.52f,  0.70f * w, 0.64f, 0.86f, 1.08f, 0.64f),
            Station(1.18f,  0.60f * w, 0.69f, 0.79f, 0.87f, 0.70f),
            Station(1.82f,  0.46f * w, 0.72f, 0.74f, 0.76f, 0.76f)  // engine louvers tail
        )
        mb.addLoftedShell(canopyStations.map { makeRing(it) }, MAT_GLASS) { seg, j ->
            // Roof spine strip & rear deck painted/carbon for true hypercar look
            when {
                seg >= 3 && j in 3..6 -> MAT_DARK
                seg == 2 && j in 4..5 -> MAT_BODY
                else -> MAT_GLASS
            }
        }

        // Front aggressive carbon aero splitter + dive canards
        mb.addBox(0f, 0.14f, -2.30f, 1.04f * w, 0.035f, 0.24f, MAT_DARK)
        mb.addBox(-1.02f * w, 0.22f, -2.14f, 0.07f, 0.09f, 0.18f, MAT_ACCENT_A)
        mb.addBox(1.02f * w, 0.22f, -2.14f, 0.07f, 0.09f, 0.18f, MAT_ACCENT_A)

        // Deep side carbon aero skirts + intake scoop trim
        mb.addBox(-1.02f * w, 0.16f, -0.05f, 0.09f, 0.035f, 1.55f, MAT_DARK)
        mb.addBox(1.02f * w, 0.16f, -0.05f, 0.09f, 0.035f, 1.55f, MAT_DARK)
        mb.addBox(-0.98f * w, 0.36f, 0.42f, 0.05f, 0.14f, 0.42f, MAT_DARK)
        mb.addBox(0.98f * w, 0.36f, 0.42f, 0.05f, 0.14f, 0.42f, MAT_DARK)

        // Aggressive rear carbon diffuser with 5 vertical aero strakes
        mb.addBox(0f, 0.24f, 2.26f, 0.90f * w, 0.13f, 0.14f, MAT_DARK)
        for (fx in floatArrayOf(-0.62f, -0.31f, 0f, 0.31f, 0.62f)) {
            mb.addBox(fx * w, 0.24f, 2.34f, 0.025f, 0.13f, 0.12f, MAT_TRIM)
        }

        // Quad brushed-titanium exhaust tips
        for (ex in floatArrayOf(-0.46f, -0.26f, 0.26f, 0.46f)) {
            mb.addBox(ex, 0.30f, 2.32f, 0.065f, 0.055f, 0.12f, MAT_TRIM)
        }

        // Side mirrors (sleek blade stalks)
        mb.addBox(-0.98f * w, 0.72f, -0.62f, 0.14f, 0.045f, 0.09f, MAT_DARK)
        mb.addBox(0.98f * w, 0.72f, -0.62f, 0.14f, 0.045f, 0.09f, MAT_DARK)

        // Swan-neck carbon GT rear wing + painted/neon endplates
        val wingW = (1.06f + spec.bodyStyle * 0.05f) * w
        val wy = 0.78f + spec.wingHeight * 0.72f
        mb.addBox(-0.42f, 0.74f + spec.wingHeight * 0.34f, 1.98f, 0.038f, spec.wingHeight * 0.38f, 0.16f, MAT_DARK)
        mb.addBox(0.42f, 0.74f + spec.wingHeight * 0.34f, 1.98f, 0.038f, spec.wingHeight * 0.38f, 0.16f, MAT_DARK)
        mb.addBox(0f, wy, 2.08f, wingW, 0.032f, 0.26f, MAT_DARK, frontSlopeY = -0.02f, rearSlopeY = 0.04f)
        mb.addBox(-wingW, wy - 0.02f, 2.08f, 0.025f, 0.15f, 0.30f, MAT_BODY)
        mb.addBox(wingW, wy - 0.02f, 2.08f, 0.025f, 0.15f, 0.30f, MAT_BODY)
        mb.addBox(-wingW - 0.01f, wy - 0.02f, 2.08f, 0.015f, 0.09f, 0.22f, MAT_ACCENT_A)
        mb.addBox(wingW + 0.01f, wy - 0.02f, 2.08f, 0.015f, 0.09f, 0.22f, MAT_ACCENT_A)

        // Shark fin spine on higher-tier hypercars
        if (spec.bodyStyle >= 1) {
            mb.addBox(0f, 1.02f, 1.32f, 0.025f, 0.16f, 0.56f, MAT_BODY, topScaleZ = 0.52f, frontSlopeY = 0.05f)
        }

        // Razor-sharp angled LED headlight DRL strips
        mb.addBox(-0.62f * w, 0.42f, -2.26f, 0.26f, 0.036f, 0.08f, MAT_HEADLIGHT)
        mb.addBox(0.62f * w, 0.42f, -2.26f, 0.26f, 0.036f, 0.08f, MAT_HEADLIGHT)

        // Signature Asphalt-style full-width LED tail light blade
        mb.addBox(0f, 0.62f, 2.27f, 0.88f * w, 0.038f, 0.045f, MAT_TAILLIGHT)
        mb.addBox(-0.76f * w, 0.56f, 2.27f, 0.18f, 0.045f, 0.048f, MAT_TAILLIGHT)
        mb.addBox(0.76f * w, 0.56f, 2.27f, 0.18f, 0.045f, 0.048f, MAT_TAILLIGHT)

        // Subtle lower neon pinstripe accent
        mb.addBox(-1.05f * w, 0.20f, 0.05f, 0.02f, 0.022f, 1.25f, MAT_ACCENT_A)
        mb.addBox(1.05f * w, 0.20f, 0.05f, 0.02f, 0.022f, 1.25f, MAT_ACCENT_A)

        return mb.build()
    }

    fun buildWheel(): ProceduralMesh {
        val mb = MeshBuilder()
        mb.addRacingWheel(radius = 0.38f, halfWidth = 0.21f)
        return mb.build()
    }

    fun buildExhaustFlame(): ProceduralMesh {
        val mb = MeshBuilder()
        mb.addConeZ(0f, 0f, 0f, radius = 0.16f, length = 1.35f, segments = 10, matTag = MAT_ACCENT_A)
        return mb.build()
    }

    fun buildTrafficSedan(): ProceduralMesh {
        val mb = MeshBuilder()
        val stations = listOf(
            Station(-2.12f, 0.82f, 0.20f, 0.52f, 0.58f, 0.84f),
            Station(-1.45f, 0.90f, 0.20f, 0.64f, 0.70f, 0.86f),
            Station(1.40f,  0.90f, 0.20f, 0.66f, 0.72f, 0.86f),
            Station(2.12f,  0.84f, 0.22f, 0.62f, 0.68f, 0.84f)
        )
        mb.addLoftedShell(stations.map { makeRing(it) }, MAT_BODY)
        val glass = listOf(
            Station(-0.98f, 0.74f, 0.68f, 0.82f, 0.90f, 0.80f),
            Station(-0.35f, 0.76f, 0.70f, 1.06f, 1.24f, 0.74f),
            Station(0.68f,  0.76f, 0.70f, 1.06f, 1.24f, 0.74f),
            Station(1.30f,  0.72f, 0.70f, 0.84f, 0.90f, 0.80f)
        )
        mb.addLoftedShell(glass.map { makeRing(it) }, MAT_GLASS)
        mb.addBox(-0.62f, 0.48f, -2.13f, 0.20f, 0.05f, 0.04f, MAT_HEADLIGHT)
        mb.addBox(0.62f, 0.48f, -2.13f, 0.20f, 0.05f, 0.04f, MAT_HEADLIGHT)
        mb.addBox(0f, 0.56f, 2.13f, 0.78f, 0.05f, 0.04f, MAT_TAILLIGHT)
        return mb.build()
    }

    fun buildTrafficSuv(): ProceduralMesh {
        val mb = MeshBuilder()
        val stations = listOf(
            Station(-2.28f, 0.94f, 0.24f, 0.70f, 0.78f, 0.88f),
            Station(-1.35f, 1.02f, 0.24f, 0.82f, 0.88f, 0.90f),
            Station(2.22f,  1.00f, 0.26f, 0.84f, 0.90f, 0.90f)
        )
        mb.addLoftedShell(stations.map { makeRing(it) }, MAT_BODY)
        val glass = listOf(
            Station(-1.12f, 0.92f, 0.86f, 1.18f, 1.50f, 0.84f),
            Station(1.98f,  0.90f, 0.88f, 1.24f, 1.52f, 0.84f)
        )
        mb.addLoftedShell(glass.map { makeRing(it) }, MAT_GLASS)
        mb.addBox(-0.72f, 0.64f, -2.29f, 0.22f, 0.06f, 0.04f, MAT_HEADLIGHT)
        mb.addBox(0.72f, 0.64f, -2.29f, 0.22f, 0.06f, 0.04f, MAT_HEADLIGHT)
        mb.addBox(-0.74f, 0.70f, 2.23f, 0.20f, 0.14f, 0.04f, MAT_TAILLIGHT)
        mb.addBox(0.74f, 0.70f, 2.23f, 0.20f, 0.14f, 0.04f, MAT_TAILLIGHT)
        return mb.build()
    }

    fun buildPoliceInterceptor(): ProceduralMesh {
        val mb = MeshBuilder()
        val stations = listOf(
            Station(-2.24f, 0.84f, 0.18f, 0.48f, 0.54f, 0.82f),
            Station(-1.45f, 1.00f, 0.18f, 0.62f, 0.68f, 0.84f),
            Station(1.38f,  1.02f, 0.18f, 0.66f, 0.74f, 0.86f),
            Station(2.22f,  0.92f, 0.20f, 0.62f, 0.70f, 0.84f)
        )
        mb.addLoftedShell(stations.map { makeRing(it) }, MAT_DARK) { seg, _ ->
            if (seg == 1) MAT_TRIM else MAT_DARK
        }
        val canopy = listOf(
            Station(-0.98f, 0.76f, 0.64f, 0.84f, 1.04f, 0.76f),
            Station(0.65f,  0.76f, 0.68f, 0.90f, 1.12f, 0.76f),
            Station(1.38f,  0.66f, 0.70f, 0.78f, 0.84f, 0.78f)
        )
        mb.addLoftedShell(canopy.map { makeRing(it) }, MAT_GLASS)
        // High-contrast strobe lightbar
        mb.addBox(0f, 1.22f, 0.04f, 0.64f, 0.055f, 0.14f, MAT_DARK)
        mb.addBox(-0.34f, 1.27f, 0.04f, 0.28f, 0.07f, 0.13f, MAT_ACCENT_A)
        mb.addBox(0.34f, 1.27f, 0.04f, 0.28f, 0.07f, 0.13f, MAT_ACCENT_B)
        mb.addBox(0f, 0.36f, -2.30f, 0.68f, 0.16f, 0.10f, MAT_TRIM)
        mb.addBox(-0.68f, 0.46f, -2.25f, 0.22f, 0.045f, 0.04f, MAT_HEADLIGHT)
        mb.addBox(0.68f, 0.46f, -2.25f, 0.22f, 0.045f, 0.04f, MAT_HEADLIGHT)
        mb.addBox(0f, 0.60f, 2.23f, 0.84f, 0.05f, 0.04f, MAT_TAILLIGHT)
        return mb.build()
    }

    fun buildPickupDiamond(): ProceduralMesh {
        val mb = MeshBuilder()
        mb.addDiamond(0f, 0f, 0f, r = 0.66f, h = 0.96f, matTag = MAT_ACCENT_A)
        mb.addDiamond(0f, 0f, 0f, r = 0.86f, h = 0.14f, matTag = MAT_HEADLIGHT)
        return mb.build()
    }

    fun buildUnitCube(matTag: Float): ProceduralMesh {
        val mb = MeshBuilder()
        mb.addBox(0f, 0f, 0f, 0.5f, 0.5f, 0.5f, matTag)
        return mb.build()
    }

    /** Textured glass skyscraper with dark structural mullions & glowing rooftop neon strips. */
    fun buildSkyscraper(): ProceduralMesh {
        val mb = MeshBuilder()
        mb.addBox(0f, 0.5f, 0f, 0.5f, 0.5f, 0.5f, MAT_TEXTURED, uvScaleX = 1.0f, uvScaleY = 2.0f)
        // Roof parapet + glowing architectural neon crown
        mb.addBox(0f, 1.01f, 0f, 0.52f, 0.025f, 0.52f, MAT_DARK)
        mb.addBox(0f, 0.99f, 0.51f, 0.49f, 0.018f, 0.018f, MAT_ACCENT_A)
        mb.addBox(-0.50f, 0.50f, 0.50f, 0.024f, 0.49f, 0.024f, MAT_ACCENT_A)
        mb.addBox(0.50f, 0.50f, 0.50f, 0.024f, 0.49f, 0.024f, MAT_ACCENT_B)
        return mb.build()
    }

    /** Textured stratified sandstone canyon mesa. */
    fun buildCanyonMesa(): ProceduralMesh {
        val mb = MeshBuilder()
        mb.addBox(0f, 0.25f, 0f, 0.62f, 0.25f, 0.62f, MAT_TEXTURED, topScaleX = 0.84f, topScaleZ = 0.84f, uvScaleX = 1.5f, uvScaleY = 0.8f)
        mb.addBox(0f, 0.62f, 0f, 0.48f, 0.20f, 0.48f, MAT_TEXTURED, topScaleX = 0.80f, topScaleZ = 0.80f, uvScaleX = 1.2f, uvScaleY = 0.7f)
        mb.addBox(0f, 0.92f, 0f, 0.34f, 0.14f, 0.34f, MAT_TEXTURED, topScaleX = 0.86f, topScaleZ = 0.86f, uvScaleX = 1.0f, uvScaleY = 0.6f)
        return mb.build()
    }

    /** Textured steel suspension bridge pylon with glowing arch beacon. */
    fun buildBridgePylon(): ProceduralMesh {
        val mb = MeshBuilder()
        mb.addBox(0f, 0.5f, 0f, 0.18f, 0.5f, 0.22f, MAT_TEXTURED, uvScaleX = 1.0f, uvScaleY = 3.0f)
        mb.addBox(0f, 0.98f, 0f, 0.26f, 0.035f, 0.26f, MAT_ACCENT_B)
        return mb.build()
    }

    /** Overhead architectural highway light gantry spanning the 4 lanes. */
    fun buildGantryArch(): ProceduralMesh {
        val mb = MeshBuilder()
        val halfSpan = GameConfig.ROAD_HALF_WIDTH + 0.85f
        val h = 7.4f
        mb.addBox(-halfSpan, h * 0.5f, 0f, 0.22f, h * 0.5f, 0.24f, MAT_DARK)
        mb.addBox(halfSpan, h * 0.5f, 0f, 0.22f, h * 0.5f, 0.24f, MAT_DARK)
        mb.addBox(0f, h, 0f, halfSpan + 0.25f, 0.24f, 0.26f, MAT_DARK)
        // Intense crisp overhead light bar
        mb.addBox(0f, h - 0.26f, 0f, halfSpan - 0.3f, 0.06f, 0.12f, MAT_HEADLIGHT)
        mb.addBox(-halfSpan + 0.24f, h * 0.52f, 0f, 0.05f, h * 0.45f, 0.10f, MAT_ACCENT_A)
        mb.addBox(halfSpan - 0.24f, h * 0.52f, 0f, 0.05f, h * 0.45f, 0.10f, MAT_ACCENT_A)
        return mb.build()
    }

    /** Ground-plane quad (XZ) for contact shadows & additive wet-road light reflections. */
    fun buildFlatQuad(): ProceduralMesh {
        val mb = MeshBuilder()
        mb.addQuad(
            -0.5f, 0f, 0.5f,
            0.5f, 0f, 0.5f,
            0.5f, 0f, -0.5f,
            -0.5f, 0f, -0.5f,
            MAT_TEXTURED
        )
        return mb.build()
    }
}
