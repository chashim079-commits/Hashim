package com.example.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.opengl.GLES20
import android.opengl.GLUtils
import kotlin.math.sin
import kotlin.random.Random

/**
 * TextureFactory — Generates crisp, high-resolution procedural textures on the GL thread
 * (zero external image files required) to elevate the 3D scene from flat plastic shapes
 * to realistic wet-asphalt, lit glass skyscraper, stratified rock, and soft-glow visuals.
 */
object TextureFactory {

    data class TextureSet(
        val asphalt: Int,
        val skyscraper: Int,
        val canyonRock: Int,
        val coastalSteel: Int,
        val shadowGlow: Int,
        val lightFlare: Int
    )

    fun createAll(): TextureSet = TextureSet(
        asphalt = uploadBitmap(generateAsphaltBitmap(), repeat = true),
        skyscraper = uploadBitmap(generateSkyscraperBitmap(), repeat = true),
        canyonRock = uploadBitmap(generateCanyonRockBitmap(), repeat = true),
        coastalSteel = uploadBitmap(generateCoastalSteelBitmap(), repeat = true),
        shadowGlow = uploadBitmap(generateSoftRadialBitmap(), repeat = false),
        lightFlare = uploadBitmap(generateLightFlareBitmap(), repeat = false)
    )

    private fun uploadBitmap(bmp: Bitmap, repeat: Boolean): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val texId = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        val wrap = if (repeat) GLES20.GL_REPEAT else GLES20.GL_CLAMP_TO_EDGE
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        bmp.recycle()
        return texId
    }

    /**
     * 512x512 seamless highway tarmac texture:
     * RGB = high-frequency aggregate grain + dark tire wear tracks + concrete curb grain
     * A   = puddle smoothness mask (high alpha = mirror-wet reflective puddle!)
     */
    private fun generateAsphaltBitmap(): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(size * size)
        val rng = Random(42)

        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                // Fine mineral aggregate speckle
                val grain = (rng.nextInt(34) - 17)
                // Longitudinal subtle brushing / tire tracks along 4 lanes
                val lanePos = (u * 4f) % 1f
                val trackDist = kotlin.math.min(
                    kotlin.math.abs(lanePos - 0.30f),
                    kotlin.math.abs(lanePos - 0.70f)
                )
                val tireWear = if (trackDist < 0.14f) ((0.14f - trackDist) / 0.14f) else 0f

                // Macro asphalt variation patches (seamless periodic waves)
                val macro = (sin(u * Math.PI * 4.0) * sin(v * Math.PI * 4.0) * 0.5 +
                    sin((u + v) * Math.PI * 6.0) * 0.35).toFloat()

                val base = (44 + grain - (tireWear * 16f).toInt() + (macro * 12f).toInt()).coerceIn(14, 96)
                // Wet puddle mask (seamless)
                val puddleWave = (sin(u * Math.PI * 2.0 + 0.5) * sin(v * Math.PI * 2.0) * 0.6 +
                    sin(u * Math.PI * 6.0 - v * Math.PI * 4.0) * 0.4).toFloat()
                val wetness = ((puddleWave + 0.25f) * 1.1f + tireWear * 0.45f).coerceIn(0.08f, 1f)
                val wetAlpha = (wetness * 255f).toInt().coerceIn(0, 255)

                pixels[y * size + x] = Color.argb(wetAlpha, base, base + 1, base + 4)
            }
        }
        bmp.setPixels(pixels, 0, size, 0, 0, size, size)
        return bmp
    }

    /**
     * 512x512 photoreal glass skyscraper curtain wall texture:
     * Dark anodized steel mullions, varied lit office bays (warm amber / cool cyan / white),
     * subtle diagonal sky reflection sweep across the glass panels.
     */
    private fun generateSkyscraperBitmap(): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(12, 16, 28))

        val rng = Random(1337)
        val cols = 16
        val rows = 24
        val cellW = size.toFloat() / cols
        val cellH = size.toFloat() / rows
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        for (r in 0 until rows) {
            val floorDark = (r % 6 == 0)
            for (col in 0 until cols) {
                val x0 = col * cellW + 2.5f
                val y0 = r * cellH + 3.0f
                val x1 = (col + 1) * cellW - 2.5f
                val y1 = (r + 1) * cellH - 3.0f

                if (floorDark) {
                    paint.color = Color.rgb(18, 22, 34)
                } else {
                    val roll = rng.nextFloat()
                    paint.color = when {
                        roll < 0.16f -> Color.rgb(255, 224, 168) // warm office
                        roll < 0.28f -> Color.rgb(112, 232, 255) // cool cyber office
                        roll < 0.34f -> Color.rgb(255, 92, 198)  // neon loft
                        roll < 0.44f -> Color.rgb(165, 200, 235) // bright daylight office
                        else -> Color.rgb(20 + rng.nextInt(14), 28 + rng.nextInt(18), 46 + rng.nextInt(24))
                    }
                }
                c.drawRect(x0, y0, x1, y1, paint)
            }
        }

        // Diagonal glossy glass sheen across tower facade
        paint.shader = LinearGradient(
            0f, 0f, size.toFloat(), size.toFloat(),
            intArrayOf(Color.argb(0, 255, 255, 255), Color.argb(46, 180, 225, 255), Color.argb(0, 255, 255, 255)),
            floatArrayOf(0.25f, 0.50f, 0.72f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        paint.shader = null
        return bmp
    }

    /** 512x512 layered terracotta sandstone cliff texture for Sunset Canyon. */
    private fun generateCanyonRockBitmap(): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(size * size)
        val rng = Random(99)

        for (y in 0 until size) {
            val v = y.toFloat() / size
            val strata = (sin(v * Math.PI * 14.0) * 0.5 +
                sin(v * Math.PI * 34.0 + 1.2) * 0.3 +
                sin(v * Math.PI * 6.0) * 0.4).toFloat()
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val crack = sin(u * Math.PI * 12.0 + strata * 1.4).toFloat()
                val noise = (rng.nextInt(26) - 13)
                val shade = (0.72f + strata * 0.18f - (if (crack > 0.85f) 0.22f else 0f))
                val r = (196 * shade + noise).toInt().coerceIn(60, 240)
                val g = (94 * shade + noise * 0.6f).toInt().coerceIn(28, 150)
                val b = (58 * shade + noise * 0.4f).toInt().coerceIn(18, 100)
                pixels[y * size + x] = Color.argb(255, r, g, b)
            }
        }
        bmp.setPixels(pixels, 0, size, 0, 0, size, size)
        return bmp
    }

    /** 256x256 brushed architectural steel & truss detail for Coastal Midnight bridge pylons. */
    private fun generateCoastalSteelBitmap(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(34, 48, 66))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.rgb(58, 82, 108)
        paint.strokeWidth = 6f
        for (i in 0..size step 32) {
            c.drawLine(0f, i.toFloat(), size.toFloat(), i.toFloat(), paint)
        }
        paint.color = Color.rgb(20, 30, 44)
        paint.strokeWidth = 4f
        for (i in 0..size step 64) {
            c.drawLine(i.toFloat(), 0f, i.toFloat(), size.toFloat(), paint)
            c.drawLine(i.toFloat(), 0f, (i + 64).toFloat(), size.toFloat(), paint)
        }
        paint.color = Color.argb(200, 56, 248, 224)
        c.drawRect(size * 0.46f, 0f, size * 0.54f, size.toFloat(), paint)
        return bmp
    }

    /** Soft dark elliptical contact shadow texture placed beneath every car. */
    private fun generateSoftRadialBitmap(): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                size * 0.5f, size * 0.5f, size * 0.49f,
                intArrayOf(
                    Color.argb(235, 0, 0, 0),
                    Color.argb(175, 0, 0, 0),
                    Color.argb(65, 0, 0, 0),
                    Color.argb(0, 0, 0, 0)
                ),
                floatArrayOf(0f, 0.42f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(size * 0.5f, size * 0.5f, size * 0.49f, paint)
        return bmp
    }

    /** Soft luminous flare sprite used for headlight beams, tail streaks & nitro glow halos. */
    private fun generateLightFlareBitmap(): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                size * 0.5f, size * 0.5f, size * 0.5f,
                intArrayOf(
                    Color.argb(255, 255, 255, 255),
                    Color.argb(145, 255, 255, 255),
                    Color.argb(38, 255, 255, 255),
                    Color.argb(0, 255, 255, 255)
                ),
                floatArrayOf(0f, 0.22f, 0.58f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(size * 0.5f, size * 0.5f, size * 0.5f, paint)
        return bmp
    }
}
