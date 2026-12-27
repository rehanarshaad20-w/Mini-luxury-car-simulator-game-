package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.opengl.GLES20
import android.opengl.GLUtils
import kotlin.random.Random

object ProceduralTextures {

    fun createSkyscraperFacade(styleIndex: Int): Int {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val rand = Random(1337L + styleIndex * 97L)

        // Structural frame base (low alpha = non-emissive wall, higher alpha = glowing window at night)
        val frameColor = when (styleIndex % 3) {
            0 -> Color.argb(12, 26, 35, 50)   // Sleek blue-steel curtain wall
            1 -> Color.argb(10, 38, 34, 32)   // Warm bronze champagne tower
            else -> Color.argb(14, 22, 28, 36) // Dark obsidian monolith
        }
        c.drawColor(frameColor)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val cols = when (styleIndex % 3) {
            0 -> 8
            1 -> 6
            else -> 10
        }
        val rows = when (styleIndex % 3) {
            0 -> 16
            1 -> 12
            else -> 18
        }
        val cellW = size.toFloat() / cols
        val cellH = size.toFloat() / rows

        for (r in 0 until rows) {
            val floorLitChance = if (r % 5 == 0) 0.72f else 0.44f
            for (col in 0 until cols) {
                val lit = rand.nextFloat() < floorLitChance
                val padX = cellW * 0.14f
                val padY = cellH * 0.19f
                val left = col * cellW + padX
                val top = r * cellH + padY
                val right = (col + 1) * cellW - padX
                val bottom = (r + 1) * cellH - padY

                if (lit) {
                    val palette = rand.nextInt(4)
                    val colInt = when {
                        styleIndex % 3 == 1 && palette < 2 -> Color.argb(235, 255, 212, 132) // warm gold
                        palette == 0 -> Color.argb(225, 250, 228, 175) // champagne office
                        palette == 1 -> Color.argb(215, 165, 224, 255) // cool cyan interior
                        palette == 2 -> Color.argb(200, 220, 232, 248) // soft alabaster
                        else -> Color.argb(190, 255, 198, 118)         // amber lounge
                    }
                    paint.shader = LinearGradient(
                        left, top, left, bottom,
                        colInt,
                        Color.argb(Color.alpha(colInt), (Color.red(colInt) * 0.72f).toInt(), (Color.green(colInt) * 0.72f).toInt(), (Color.blue(colInt) * 0.78f).toInt()),
                        Shader.TileMode.CLAMP
                    )
                } else {
                    // Reflective dark blue-silver curtain glass during day, dark at night
                    val tint = 48 + rand.nextInt(32)
                    paint.shader = LinearGradient(
                        left, top, right, bottom,
                        Color.argb(20, tint, tint + 24, tint + 52),
                        Color.argb(15, tint - 14, tint + 2, tint + 24),
                        Shader.TileMode.CLAMP
                    )
                }
                c.drawRect(left, top, right, bottom, paint)
            }
            // Subtle horizontal architectural spandrel band
            paint.shader = null
            paint.color = when (styleIndex % 3) {
                1 -> Color.argb(16, 135, 114, 72)
                else -> Color.argb(14, 80, 96, 120)
            }
            c.drawRect(0f, r * cellH, size.toFloat(), r * cellH + cellH * 0.14f, paint)
        }
        return uploadTexture(bmp, repeat = true)
    }

    fun createAsphaltTexture(): Int {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.argb(0, 32, 35, 42))
        val rand = Random(404L)
        val p = Paint()
        for (i in 0 until 4500) {
            val x = rand.nextFloat() * size
            val y = rand.nextFloat() * size
            val v = 24 + rand.nextInt(26)
            p.color = Color.argb(0, v, v + 2, v + 6)
            c.drawRect(x, y, x + 2f, y + 2f, p)
        }
        // Subtle glossy sheen track lines
        p.shader = LinearGradient(0f, 0f, size.toFloat(), 0f,
            intArrayOf(
                Color.argb(0, 28, 31, 38),
                Color.argb(0, 42, 46, 56),
                Color.argb(0, 26, 29, 36),
                Color.argb(0, 44, 48, 58),
                Color.argb(0, 28, 31, 38)
            ),
            null, Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)
        return uploadTexture(bmp, repeat = true)
    }

    fun createMarbleFloorTexture(): Int {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.argb(0, 22, 26, 36))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rand = Random(888L)
        // Subtle marble veins
        p.strokeWidth = 1.6f
        for (i in 0 until 18) {
            p.color = Color.argb(0, 72 + rand.nextInt(32), 68 + rand.nextInt(26), 54 + rand.nextInt(24))
            var x = rand.nextFloat() * size
            var y = 0f
            while (y < size) {
                val nx = x + (rand.nextFloat() - 0.5f) * 28f
                val ny = y + 18f
                c.drawLine(x, y, nx, ny, p)
                x = nx
                y = ny
            }
        }
        // Crisp champagne tile grid
        p.color = Color.argb(35, 196, 166, 82)
        p.strokeWidth = 2f
        c.drawLine(0f, 0f, size.toFloat(), 0f, p)
        c.drawLine(0f, 0f, 0f, size.toFloat(), p)
        c.drawLine(size / 2f, 0f, size / 2f, size.toFloat(), p)
        c.drawLine(0f, size / 2f, size.toFloat(), size / 2f, p)
        return uploadTexture(bmp, repeat = true)
    }

    fun createRadialGlowTexture(softness: Float = 0.55f): Int {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val r = size / 2f
        p.shader = RadialGradient(
            r, r, r,
            intArrayOf(
                Color.argb(255, 255, 255, 255),
                Color.argb((255 * softness).toInt(), 255, 255, 255),
                Color.argb(0, 255, 255, 255)
            ),
            floatArrayOf(0f, 0.42f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(r, r, r, p)
        return uploadTexture(bmp, repeat = false)
    }

    private fun uploadTexture(bmp: Bitmap, repeat: Boolean): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val id = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        GLES20.glTexParameteri(
            GLES20.GL_TEXTURE_2D,
            GLES20.GL_TEXTURE_MIN_FILTER,
            GLES20.GL_LINEAR_MIPMAP_LINEAR
        )
        GLES20.glTexParameteri(
            GLES20.GL_TEXTURE_2D,
            GLES20.GL_TEXTURE_MAG_FILTER,
            GLES20.GL_LINEAR
        )
        val wrap = if (repeat) GLES20.GL_REPEAT else GLES20.GL_CLAMP_TO_EDGE
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        bmp.recycle()
        return id
    }
}
