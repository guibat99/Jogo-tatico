package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.opengl.GLES20
import android.opengl.GLUtils
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generates crisp procedural textures in memory and uploads them to OpenGL ES 2.0.
 */
class ProceduralTextures {
    val stonePlaza: Int
    val grass: Int
    val stucco: Int
    val terracottaRoof: Int
    val woodCrate: Int
    val clockFace: Int
    val glooCrystal: Int
    val brickWall: Int

    init {
        stonePlaza = upload(makeStonePlazaBitmap())
        grass = upload(makeGrassBitmap())
        stucco = upload(makeStuccoBitmap())
        terracottaRoof = upload(makeTerracottaBitmap())
        woodCrate = upload(makeWoodCrateBitmap())
        clockFace = upload(makeClockFaceBitmap(), clamp = true)
        glooCrystal = upload(makeGlooBitmap())
        brickWall = upload(makeBrickWallBitmap())
    }

    private fun upload(bitmap: Bitmap, clamp: Boolean = false): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
        val wrap = if (clamp) GLES20.GL_CLAMP_TO_EDGE else GLES20.GL_REPEAT
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        bitmap.recycle()
        return ids[0]
    }

    private fun makeStonePlazaBitmap(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(186, 174, 154))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(42)
        val tile = 64
        for (y in 0 until size step tile) {
            val offset = if ((y / tile) % 2 == 0) 0 else tile / 2
            for (x in -tile until size + tile step tile) {
                val shade = rng.nextInt(-14, 15)
                p.color = Color.rgb(
                    (198 + shade).coerceIn(0, 255),
                    (184 + shade).coerceIn(0, 255),
                    (160 + shade).coerceIn(0, 255)
                )
                c.drawRect((x + offset + 3).toFloat(), (y + 3).toFloat(), (x + offset + tile - 3).toFloat(), (y + tile - 3).toFloat(), p)
            }
        }
        p.color = Color.argb(38, 95, 82, 68)
        for (i in 0 until 260) {
            val rx = rng.nextFloat() * size
            val ry = rng.nextFloat() * size
            c.drawCircle(rx, ry, rng.nextFloat() * 3f + 1f, p)
        }
        return bmp
    }

    private fun makeGrassBitmap(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(92, 126, 62))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(7)
        for (i in 0 until 700) {
            val shade = rng.nextInt(-22, 24)
            p.color = Color.rgb(
                (96 + shade).coerceIn(40, 160),
                (132 + shade).coerceIn(60, 180),
                (64 + shade / 2).coerceIn(30, 110)
            )
            val rx = rng.nextFloat() * size
            val ry = rng.nextFloat() * size
            c.drawCircle(rx, ry, rng.nextFloat() * 8f + 3f, p)
        }
        return bmp
    }

    private fun makeStuccoBitmap(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(232, 214, 186))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(19)
        for (i in 0 until 420) {
            val d = rng.nextInt(-10, 11)
            p.color = Color.argb(55, (226 + d).coerceIn(0, 255), (206 + d).coerceIn(0, 255), (176 + d).coerceIn(0, 255))
            c.drawCircle(rng.nextFloat() * size, rng.nextFloat() * size, rng.nextFloat() * 14f + 4f, p)
        }
        p.color = Color.argb(35, 160, 132, 102)
        c.drawRect(0f, (size - 20).toFloat(), size.toFloat(), size.toFloat(), p)
        return bmp
    }

    private fun makeBrickWallBitmap(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(142, 128, 112))
        val p = Paint()
        val rng = Random(88)
        val h = 32
        val w = 64
        for (row in 0 until size / h) {
            val off = if (row % 2 == 0) 0 else w / 2
            for (col in -1..size / w + 1) {
                val d = rng.nextInt(-16, 17)
                p.color = Color.rgb(
                    (174 + d).coerceIn(0, 255),
                    (148 + d).coerceIn(0, 255),
                    (126 + d).coerceIn(0, 255)
                )
                c.drawRect((col * w + off + 2).toFloat(), (row * h + 2).toFloat(), ((col + 1) * w + off - 2).toFloat(), ((row + 1) * h - 2).toFloat(), p)
            }
        }
        return bmp
    }

    private fun makeTerracottaBitmap(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(168, 76, 48))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(31)
        val rowH = 32
        val colW = 32
        for (y in 0 until size step rowH) {
            for (x in 0 until size step colW) {
                val d = rng.nextInt(-15, 16)
                p.color = Color.rgb(
                    (184 + d).coerceIn(0, 255),
                    (86 + d / 2).coerceIn(0, 255),
                    (54 + d / 2).coerceIn(0, 255)
                )
                c.drawRect((x + 2).toFloat(), (y + 2).toFloat(), (x + colW - 2).toFloat(), (y + rowH - 3).toFloat(), p)
                p.color = Color.argb(60, 75, 28, 16)
                c.drawRect(x.toFloat(), (y + rowH - 4).toFloat(), (x + colW).toFloat(), (y + rowH).toFloat(), p)
            }
        }
        return bmp
    }

    private fun makeWoodCrateBitmap(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(148, 102, 58))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Planks
        for (y in 0 until size step 42) {
            p.color = if ((y / 42) % 2 == 0) Color.rgb(156, 110, 64) else Color.rgb(138, 94, 52)
            c.drawRect(0f, y.toFloat(), size.toFloat(), (y + 40).toFloat(), p)
        }
        // Frame + diagonal brace
        p.style = Paint.Style.STROKE
        p.strokeWidth = 26f
        p.color = Color.rgb(108, 72, 38)
        c.drawRect(13f, 13f, (size - 13).toFloat(), (size - 13).toFloat(), p)
        p.strokeWidth = 18f
        c.drawLine(24f, 24f, (size - 24).toFloat(), (size - 24).toFloat(), p)
        return bmp
    }

    private fun makeClockFaceBitmap(): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cx = size / 2f
        val cy = size / 2f

        // Stucco surround
        c.drawColor(Color.rgb(220, 198, 168))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Dark outer bronze rim
        p.color = Color.rgb(66, 52, 40)
        c.drawCircle(cx, cy, 234f, p)
        // Gold inner ring
        p.color = Color.rgb(206, 162, 74)
        c.drawCircle(cx, cy, 214f, p)
        // Ivory dial
        p.color = Color.rgb(248, 240, 222)
        c.drawCircle(cx, cy, 196f, p)

        // Inner decorative circle
        p.style = Paint.Style.STROKE
        p.strokeWidth = 5f
        p.color = Color.rgb(135, 112, 82)
        c.drawCircle(cx, cy, 140f, p)

        // Hour marks
        p.style = Paint.Style.FILL
        p.color = Color.rgb(34, 30, 26)
        for (h in 0 until 12) {
            val angle = h * (PI / 6.0) - PI / 2.0
            val rOuter = 182f
            val rInner = if (h % 3 == 0) 144f else 156f
            val w = if (h % 3 == 0) 14f else 8f
            val x1 = cx + (cos(angle) * rInner).toFloat()
            val y1 = cy + (sin(angle) * rInner).toFloat()
            val x2 = cx + (cos(angle) * rOuter).toFloat()
            val y2 = cy + (sin(angle) * rOuter).toFloat()
            p.strokeWidth = w
            c.drawLine(x1, y1, x2, y2, p)
        }

        // Hands (10:10 classic hero clock time!)
        p.strokeCap = Paint.Cap.ROUND
        p.color = Color.rgb(24, 22, 20)
        p.strokeWidth = 18f
        c.drawLine(cx, cy, cx - 84f, cy - 52f, p) // Hour
        p.strokeWidth = 12f
        c.drawLine(cx, cy, cx + 116f, cy - 78f, p) // Minute
        // Red center cap
        p.color = Color.rgb(198, 48, 38)
        c.drawCircle(cx, cy, 16f, p)
        return bmp
    }

    private fun makeGlooBitmap(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(68, 186, 240))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(101)
        // Diagonal crystalline sheen bands
        for (i in 0 until 32) {
            val path = Path()
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            path.moveTo(x, y)
            path.lineTo(x + rng.nextFloat() * 88f - 44f, y + rng.nextFloat() * 88f - 44f)
            path.lineTo(x + rng.nextFloat() * 88f - 44f, y + rng.nextFloat() * 88f - 44f)
            path.close()
            p.color = when (i % 3) {
                0 -> Color.argb(120, 228, 250, 255)
                1 -> Color.argb(95, 18, 108, 172)
                else -> Color.argb(100, 128, 224, 255)
            }
            c.drawPath(path, p)
        }
        // Subtle hexagonal / diagonal ice vein lines
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3f
        p.color = Color.argb(130, 240, 253, 255)
        for (k in 0..size step 64) {
            c.drawLine(k.toFloat(), 0f, (k + 48).toFloat(), size.toFloat(), p)
        }
        // Frosted neon ice rim frame
        p.strokeWidth = 10f
        p.color = Color.argb(190, 225, 252, 255)
        c.drawRect(5f, 5f, (size - 5).toFloat(), (size - 5).toFloat(), p)
        return bmp
    }
}
