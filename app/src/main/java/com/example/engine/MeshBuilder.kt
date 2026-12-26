package com.example.engine

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Interleaved vertex buffer: position(3), normal(3), uv(2), color(4) = 12 floats / vertex.
 */
class GpuMesh(vertices: FloatArray) {
    val vertexCount: Int = vertices.size / 12
    val buffer: FloatBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(vertices)
            position(0)
        }

    fun draw(shader: LitShaderProgram, mode: Int = GLES20.GL_TRIANGLES) {
        buffer.position(0)
        GLES20.glEnableVertexAttribArray(shader.aPosition)
        GLES20.glVertexAttribPointer(shader.aPosition, 3, GLES20.GL_FLOAT, false, STRIDE, buffer)

        buffer.position(3)
        GLES20.glEnableVertexAttribArray(shader.aNormal)
        GLES20.glVertexAttribPointer(shader.aNormal, 3, GLES20.GL_FLOAT, false, STRIDE, buffer)

        buffer.position(6)
        GLES20.glEnableVertexAttribArray(shader.aTexCoord)
        GLES20.glVertexAttribPointer(shader.aTexCoord, 2, GLES20.GL_FLOAT, false, STRIDE, buffer)

        buffer.position(8)
        GLES20.glEnableVertexAttribArray(shader.aColor)
        GLES20.glVertexAttribPointer(shader.aColor, 4, GLES20.GL_FLOAT, false, STRIDE, buffer)

        GLES20.glDrawArrays(mode, 0, vertexCount)
    }

    companion object {
        const val STRIDE = 12 * 4
    }
}

class MeshBuilder {
    private val data = ArrayList<Float>(1024)

    private fun vertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        u: Float, v: Float,
        r: Float, g: Float, b: Float, a: Float = 1f
    ) {
        data.add(x); data.add(y); data.add(z)
        data.add(nx); data.add(ny); data.add(nz)
        data.add(u); data.add(v)
        data.add(r); data.add(g); data.add(b); data.add(a)
    }

    fun quad(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        nx: Float, ny: Float, nz: Float,
        uScale: Float = 1f, vScale: Float = 1f,
        r: Float = 1f, g: Float = 1f, b: Float = 1f, a: Float = 1f
    ) {
        vertex(x0, y0, z0, nx, ny, nz, 0f, vScale, r, g, b, a)
        vertex(x1, y1, z1, nx, ny, nz, uScale, vScale, r, g, b, a)
        vertex(x2, y2, z2, nx, ny, nz, uScale, 0f, r, g, b, a)

        vertex(x0, y0, z0, nx, ny, nz, 0f, vScale, r, g, b, a)
        vertex(x2, y2, z2, nx, ny, nz, uScale, 0f, r, g, b, a)
        vertex(x3, y3, z3, nx, ny, nz, 0f, 0f, r, g, b, a)
    }

    fun box(
        minX: Float, minY: Float, minZ: Float,
        maxX: Float, maxY: Float, maxZ: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f, a: Float = 1f,
        uvTile: Float = 3f,
        skipBottom: Boolean = false
    ) {
        val sx = (maxX - minX) / uvTile
        val sy = (maxY - minY) / uvTile
        val sz = (maxZ - minZ) / uvTile

        // Front (+Z)
        quad(minX, minY, maxZ, maxX, minY, maxZ, maxX, maxY, maxZ, minX, maxY, maxZ, 0f, 0f, 1f, sx, sy, r, g, b, a)
        // Back (-Z)
        quad(maxX, minY, minZ, minX, minY, minZ, minX, maxY, minZ, maxX, maxY, minZ, 0f, 0f, -1f, sx, sy, r, g, b, a)
        // Right (+X)
        quad(maxX, minY, maxZ, maxX, minY, minZ, maxX, maxY, minZ, maxX, maxY, maxZ, 1f, 0f, 0f, sz, sy, r, g, b, a)
        // Left (-X)
        quad(minX, minY, minZ, minX, minY, maxZ, minX, maxY, maxZ, minX, maxY, minZ, -1f, 0f, 0f, sz, sy, r, g, b, a)
        // Top (+Y)
        quad(minX, maxY, maxZ, maxX, maxY, maxZ, maxX, maxY, minZ, minX, maxY, minZ, 0f, 1f, 0f, sx, sz, r, g, b, a)
        // Bottom (-Y)
        if (!skipBottom) {
            quad(minX, minY, minZ, maxX, minY, minZ, maxX, minY, maxZ, minX, minY, maxZ, 0f, -1f, 0f, sx, sz, r, g, b, a)
        }
    }

    fun pyramidRoof(
        cx: Float, baseY: Float, cz: Float,
        halfW: Float, halfD: Float, height: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f
    ) {
        val topY = baseY + height
        val x0 = cx - halfW; val x1 = cx + halfW
        val z0 = cz - halfD; val z1 = cz + halfD
        // Front
        tri(x0, baseY, z1, x1, baseY, z1, cx, topY, cz, 0f, 0.55f, 0.84f, r, g, b)
        // Right
        tri(x1, baseY, z1, x1, baseY, z0, cx, topY, cz, 0.84f, 0.55f, 0f, r, g, b)
        // Back
        tri(x1, baseY, z0, x0, baseY, z0, cx, topY, cz, 0f, 0.55f, -0.84f, r, g, b)
        // Left
        tri(x0, baseY, z0, x0, baseY, z1, cx, topY, cz, -0.84f, 0.55f, 0f, r, g, b)
    }

    private fun tri(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f
    ) {
        vertex(x0, y0, z0, nx, ny, nz, 0f, 1f, r, g, b, a)
        vertex(x1, y1, z1, nx, ny, nz, 1f, 1f, r, g, b, a)
        vertex(x2, y2, z2, nx, ny, nz, 0.5f, 0f, r, g, b, a)
    }

    fun cylinder(
        cx: Float, baseY: Float, cz: Float,
        radiusBottom: Float, radiusTop: Float, height: Float,
        segments: Int,
        r: Float, g: Float, b: Float, a: Float = 1f,
        closedTop: Boolean = true,
        openInside: Boolean = false
    ) {
        for (i in 0 until segments) {
            val a0 = (i.toDouble() / segments) * 2.0 * PI
            val a1 = ((i + 1).toDouble() / segments) * 2.0 * PI
            val c0 = cos(a0).toFloat(); val s0 = sin(a0).toFloat()
            val c1 = cos(a1).toFloat(); val s1 = sin(a1).toFloat()
            val x0b = cx + c0 * radiusBottom; val z0b = cz + s0 * radiusBottom
            val x1b = cx + c1 * radiusBottom; val z1b = cz + s1 * radiusBottom
            val x0t = cx + c0 * radiusTop; val z0t = cz + s0 * radiusTop
            val x1t = cx + c1 * radiusTop; val z1t = cz + s1 * radiusTop
            val nx = (c0 + c1) * 0.5f
            val nz = (s0 + s1) * 0.5f
            val u0 = i.toFloat() / segments
            val u1 = (i + 1).toFloat() / segments

            vertex(x0b, baseY, z0b, nx, 0.1f, nz, u0, 1f, r, g, b, a)
            vertex(x1b, baseY, z1b, nx, 0.1f, nz, u1, 1f, r, g, b, a)
            vertex(x1t, baseY + height, z1t, nx, 0.1f, nz, u1, 0f, r, g, b, a)
            vertex(x0b, baseY, z0b, nx, 0.1f, nz, u0, 1f, r, g, b, a)
            vertex(x1t, baseY + height, z1t, nx, 0.1f, nz, u1, 0f, r, g, b, a)
            vertex(x0t, baseY + height, z0t, nx, 0.1f, nz, u0, 0f, r, g, b, a)

            if (openInside) {
                vertex(x1b, baseY, z1b, -nx, 0.1f, -nz, u1, 1f, r, g, b, a)
                vertex(x0b, baseY, z0b, -nx, 0.1f, -nz, u0, 1f, r, g, b, a)
                vertex(x0t, baseY + height, z0t, -nx, 0.1f, -nz, u0, 0f, r, g, b, a)
                vertex(x1b, baseY, z1b, -nx, 0.1f, -nz, u1, 1f, r, g, b, a)
                vertex(x0t, baseY + height, z0t, -nx, 0.1f, -nz, u0, 0f, r, g, b, a)
                vertex(x1t, baseY + height, z1t, -nx, 0.1f, -nz, u1, 0f, r, g, b, a)
            }

            if (closedTop && radiusTop > 0.01f) {
                tri(cx, baseY + height, cz, x1t, baseY + height, z1t, x0t, baseY + height, z0t, 0f, 1f, 0f, r, g, b, a)
            }
        }
    }

    /** Smooth UV sphere centered at origin — for sculpted heads, joints, helmets, grenades, and explosions. */
    fun sphere(radius: Float, rings: Int = 10, sectors: Int = 12, r: Float = 1f, g: Float = 1f, b: Float = 1f, a: Float = 1f) {
        for (i in 0 until rings) {
            val lat0 = PI * (-0.5 + i.toDouble() / rings)
            val lat1 = PI * (-0.5 + (i + 1).toDouble() / rings)
            val y0 = sin(lat0).toFloat() * radius
            val zr0 = cos(lat0).toFloat() * radius
            val y1 = sin(lat1).toFloat() * radius
            val zr1 = cos(lat1).toFloat() * radius
            for (j in 0 until sectors) {
                val lng0 = 2.0 * PI * j.toDouble() / sectors
                val lng1 = 2.0 * PI * (j + 1).toDouble() / sectors
                val x00 = cos(lng0).toFloat() * zr0; val z00 = sin(lng0).toFloat() * zr0
                val x01 = cos(lng1).toFloat() * zr0; val z01 = sin(lng1).toFloat() * zr0
                val x10 = cos(lng0).toFloat() * zr1; val z10 = sin(lng0).toFloat() * zr1
                val x11 = cos(lng1).toFloat() * zr1; val z11 = sin(lng1).toFloat() * zr1

                // Tri 1
                vertex(x00, y0, z00, x00 / radius, y0 / radius, z00 / radius, j.toFloat() / sectors, i.toFloat() / rings, r, g, b, a)
                vertex(x10, y1, z10, x10 / radius, y1 / radius, z10 / radius, j.toFloat() / sectors, (i + 1).toFloat() / rings, r, g, b, a)
                vertex(x11, y1, z11, x11 / radius, y1 / radius, z11 / radius, (j + 1).toFloat() / sectors, (i + 1).toFloat() / rings, r, g, b, a)
                // Tri 2
                vertex(x00, y0, z00, x00 / radius, y0 / radius, z00 / radius, j.toFloat() / sectors, i.toFloat() / rings, r, g, b, a)
                vertex(x11, y1, z11, x11 / radius, y1 / radius, z11 / radius, (j + 1).toFloat() / sectors, (i + 1).toFloat() / rings, r, g, b, a)
                vertex(x01, y0, z01, x01 / radius, y0 / radius, z01 / radius, (j + 1).toFloat() / sectors, i.toFloat() / rings, r, g, b, a)
            }
        }
    }

    /** Tapered rounded limb segment along Y axis centered at origin (y in [-h/2, +h/2]). */
    fun limb(rBottom: Float, rTop: Float, height: Float, segments: Int = 10, r: Float = 1f, g: Float = 1f, b: Float = 1f, a: Float = 1f) {
        val baseY = -height * 0.5f
        cylinder(0f, baseY, 0f, rBottom, rTop, height, segments, r, g, b, a, closedTop = true)
        // Close bottom cap
        for (i in 0 until segments) {
            val a0 = (i.toDouble() / segments) * 2.0 * PI
            val a1 = ((i + 1).toDouble() / segments) * 2.0 * PI
            tri(
                0f, baseY, 0f,
                (cos(a0) * rBottom).toFloat(), baseY, (sin(a0) * rBottom).toFloat(),
                (cos(a1) * rBottom).toFloat(), baseY, (sin(a1) * rBottom).toFloat(),
                0f, -1f, 0f, r, g, b, a
            )
        }
    }

    /** Flat glowing ring in XZ plane (medkit healing aura & grenade shockwave). */
    fun ring(innerR: Float, outerR: Float, segments: Int = 28, r: Float = 1f, g: Float = 1f, b: Float = 1f, a: Float = 1f) {
        for (i in 0 until segments) {
            val a0 = (i.toDouble() / segments) * 2.0 * PI
            val a1 = ((i + 1).toDouble() / segments) * 2.0 * PI
            val c0 = cos(a0).toFloat(); val s0 = sin(a0).toFloat()
            val c1 = cos(a1).toFloat(); val s1 = sin(a1).toFloat()
            quad(
                c0 * innerR, 0f, s0 * innerR,
                c1 * innerR, 0f, s1 * innerR,
                c1 * outerR, 0f, s1 * outerR,
                c0 * outerR, 0f, s0 * outerR,
                0f, 1f, 0f, 1f, 1f, r, g, b, a
            )
        }
    }

    /** Athletic torso mesh wider at shoulders, tapered at waist, rounded octagonal profile. */
    fun athleticTorso() {
        val rings = listOf(
            Triple(-0.34f, 0.20f, 0.14f), // waist
            Triple(-0.10f, 0.22f, 0.15f), // abs
            Triple(0.16f, 0.28f, 0.17f),  // chest
            Triple(0.32f, 0.30f, 0.155f)  // shoulders
        )
        val segs = 10
        for (ri in 0 until rings.size - 1) {
            val (y0, rx0, rz0) = rings[ri]
            val (y1, rx1, rz1) = rings[ri + 1]
            for (s in 0 until segs) {
                val a0 = (s.toDouble() / segs) * 2.0 * PI
                val a1 = ((s + 1).toDouble() / segs) * 2.0 * PI
                val c0 = cos(a0).toFloat(); val s0 = sin(a0).toFloat()
                val c1 = cos(a1).toFloat(); val s1 = sin(a1).toFloat()
                val nx = (c0 + c1) * 0.5f
                val nz = (s0 + s1) * 0.5f
                quad(
                    c0 * rx0, y0, s0 * rz0,
                    c1 * rx0, y0, s1 * rz0,
                    c1 * rx1, y1, s1 * rz1,
                    c0 * rx1, y1, s0 * rz1,
                    nx, 0.12f, nz, 1f, 1f, 1f, 1f, 1f
                )
            }
        }
        // Cap top & bottom
        val (yt, rxt, rzt) = rings.last()
        val (yb, rxb, rzb) = rings.first()
        for (s in 0 until segs) {
            val a0 = (s.toDouble() / segs) * 2.0 * PI
            val a1 = ((s + 1).toDouble() / segs) * 2.0 * PI
            tri(0f, yt, 0f, cos(a1).toFloat() * rxt, yt, sin(a1).toFloat() * rzt, cos(a0).toFloat() * rxt, yt, sin(a0).toFloat() * rzt, 0f, 1f, 0f, 1f, 1f, 1f)
            tri(0f, yb, 0f, cos(a0).toFloat() * rxb, yb, sin(a0).toFloat() * rzb, cos(a1).toFloat() * rxb, yb, sin(a1).toFloat() * rzb, 0f, -1f, 0f, 1f, 1f, 1f)
        }
    }

    /** Stylish layered spiky hair crown for Free Fire streetwear characters. */
    fun spikyHair() {
        // Base cap
        cylinder(0f, 0.04f, 0.01f, 0.21f, 0.19f, 0.11f, 10, 1f, 1f, 1f)
        // Swept hair spikes pointing up & back
        val spikes = listOf(
            floatArrayOf(0f, 0.12f, -0.05f, 0.10f, 0.18f),
            floatArrayOf(-0.10f, 0.11f, 0.02f, 0.09f, 0.15f),
            floatArrayOf(0.10f, 0.11f, 0.02f, 0.09f, 0.15f),
            floatArrayOf(-0.07f, 0.10f, -0.10f, 0.08f, 0.14f),
            floatArrayOf(0.07f, 0.10f, -0.10f, 0.08f, 0.14f),
            floatArrayOf(0f, 0.12f, 0.10f, 0.09f, 0.16f),
            floatArrayOf(-0.12f, 0.09f, 0.11f, 0.08f, 0.13f),
            floatArrayOf(0.12f, 0.09f, 0.11f, 0.08f, 0.13f)
        )
        for (sp in spikes) {
            cylinder(sp[0], sp[1], sp[2], sp[3], 0.015f, sp[4], 5, 1f, 1f, 1f)
        }
    }

    /** Authentic Free Fire sculpted crystalline curved Gloo Wall with beveled base, angled panels, ribs & jagged crest. */
    fun glooWallArc(width: Float = 4.1f, height: Float = 2.48f, depth: Float = 0.92f, segments: Int = 7) {
        val baseThick = 0.44f
        val topThick = 0.22f
        val crestBoost = floatArrayOf(0.05f, 0.24f, 0.12f, 0.34f, 0.14f, 0.26f, 0.06f, 0.02f)

        for (i in 0 until segments) {
            val t0 = i.toFloat() / segments - 0.5f
            val t1 = (i + 1).toFloat() / segments - 0.5f
            val x0 = t0 * width
            val x1 = t1 * width
            val z0 = (0.25f - t0 * t0) * depth * 4f
            val z1 = (0.25f - t1 * t1) * depth * 4f

            val h0 = height * (1f - t0 * t0 * 0.42f) + crestBoost[i % crestBoost.size]
            val h1 = height * (1f - t1 * t1 * 0.42f) + crestBoost[(i + 1) % crestBoost.size]
            val leanZ = 0.16f // Slight heroic forward tilt

            // Chamfered thicker base block anchored to ground
            val baseH = 0.38f
            quad(x0, 0f, z0 + 0.12f, x1, 0f, z1 + 0.12f, x1, baseH, z1, x0, baseH, z0, 0f, 0.35f, 0.94f, 0.5f, 0.25f, 0.88f, 0.96f, 1f, 0.96f)
            quad(x1, 0f, z1 - baseThick, x0, 0f, z0 - baseThick, x0, baseH, z0 - baseThick + 0.12f, x1, baseH, z1 - baseThick + 0.12f, 0f, 0.35f, -0.94f, 0.5f, 0.25f, 0.78f, 0.90f, 1f, 0.96f)

            // Main sculpted crystal panel (front & back)
            val fShade = if (i % 2 == 0) 0.98f else 0.86f
            quad(x0, baseH, z0, x1, baseH, z1, x1, h1, z1 + leanZ, x0, h0, z0 + leanZ, 0f, 0.12f, 0.99f, 0.65f, 1f, fShade, 0.99f, 1f, 0.94f)
            quad(x1, baseH, z1 - topThick, x0, baseH, z0 - topThick, x0, h0, z0 + leanZ - topThick, x1, h1, z1 + leanZ - topThick, 0f, 0.12f, -0.99f, 0.65f, 1f, fShade * 0.82f, 0.92f, 1f, 0.94f)

            // Beveled icy top crest ridge
            quad(x0, h0, z0 + leanZ, x1, h1, z1 + leanZ, x1, h1, z1 + leanZ - topThick, x0, h0, z0 + leanZ - topThick, 0f, 1f, 0f, 0.5f, 0.2f, 1f, 1f, 1f, 0.98f)

            // Glowing vertical crystalline rib seam between slabs
            if (i > 0) {
                val ribX = x0
                val ribZ = z0 + 0.04f
                box(ribX - 0.06f, 0f, ribZ - topThick - 0.04f, ribX + 0.06f, h0 * 0.96f, ribZ + 0.09f, 0.72f, 0.95f, 1.0f, 0.98f, skipBottom = true)
            }
        }
        // End caps (beveled flanks)
        val lx = -0.5f * width; val rx = 0.5f * width
        quad(lx, 0f, -topThick, lx, 0f, 0f, lx, height * 0.88f, 0.12f, lx, height * 0.88f, -topThick + 0.12f, -1f, 0f, 0f, 0.3f, 1f, 0.82f, 0.94f, 1f, 0.95f)
        quad(rx, 0f, 0f, rx, 0f, -topThick, rx, height * 0.88f, -topThick + 0.12f, rx, height * 0.88f, 0.12f, 1f, 0f, 0f, 0.3f, 1f, 0.82f, 0.94f, 1f, 0.95f)
    }

    /** Ramp rising from minZ (y0) to maxZ (y1) along Z axis */
    fun rampZ(
        minX: Float, maxX: Float,
        minZ: Float, maxZ: Float,
        yAtMinZ: Float, yAtMaxZ: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f
    ) {
        val dz = maxZ - minZ
        val dy = yAtMaxZ - yAtMinZ
        val len = kotlin.math.sqrt(dz * dz + dy * dy).coerceAtLeast(0.001f)
        val ny = dz / len
        val nz = -dy / len
        quad(minX, yAtMinZ, minZ, maxX, yAtMinZ, minZ, maxX, yAtMaxZ, maxZ, minX, yAtMaxZ, maxZ, 0f, ny, nz, 1.5f, 2f, r, g, b)
        if (yAtMinZ > yAtMaxZ) {
            tri(minX, yAtMaxZ, minZ, minX, yAtMaxZ, maxZ, minX, yAtMinZ, minZ, -1f, 0f, 0f, r, g, b)
            tri(maxX, yAtMaxZ, maxZ, maxX, yAtMaxZ, minZ, maxX, yAtMinZ, minZ, 1f, 0f, 0f, r, g, b)
        } else {
            tri(minX, yAtMinZ, minZ, minX, yAtMinZ, maxZ, minX, yAtMaxZ, maxZ, -1f, 0f, 0f, r, g, b)
            tri(maxX, yAtMinZ, maxZ, maxX, yAtMinZ, minZ, maxX, yAtMaxZ, maxZ, 1f, 0f, 0f, r, g, b)
        }
    }

    /** Rounded athletic sneaker mesh facing -Z. */
    fun sneaker() {
        box(-0.085f, -0.055f, -0.14f, 0.085f, 0.045f, 0.09f, 1f, 1f, 1f, skipBottom = false)
        box(-0.080f, -0.02f, -0.17f, 0.080f, 0.03f, -0.09f, 1f, 1f, 1f, skipBottom = false)
    }

    /** Unit disc for contact shadows */
    fun disc(radius: Float, segments: Int, r: Float, g: Float, b: Float, a: Float) {
        for (i in 0 until segments) {
            val a0 = (i.toDouble() / segments) * 2.0 * PI
            val a1 = ((i + 1).toDouble() / segments) * 2.0 * PI
            tri(
                0f, 0f, 0f,
                (cos(a1) * radius).toFloat(), 0f, (sin(a1) * radius).toFloat(),
                (cos(a0) * radius).toFloat(), 0f, (sin(a0) * radius).toFloat(),
                0f, 1f, 0f, r, g, b, a
            )
        }
    }

    fun build(): GpuMesh = GpuMesh(data.toFloatArray())
}
