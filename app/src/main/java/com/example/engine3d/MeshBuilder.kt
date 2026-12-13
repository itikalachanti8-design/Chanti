package com.example.engine3d

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class GpuMesh(
    val vao: Int,
    val vbo: Int,
    val ibo: Int,
    val indexCount: Int
) {
    fun draw() {
        GLES30.glBindVertexArray(vao)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_SHORT, 0)
    }

    fun release() {
        GLES30.glDeleteVertexArrays(1, intArrayOf(vao), 0)
        GLES30.glDeleteBuffers(2, intArrayOf(vbo, ibo), 0)
    }
}

object MeshBuilder {

    // Vertex format: pos(3) + normal(3) + uv(2) = 8 floats
    private fun upload(vertices: FloatArray, indices: ShortArray): GpuMesh {
        val vaos = IntArray(1)
        val bufs = IntArray(2)
        GLES30.glGenVertexArrays(1, vaos, 0)
        GLES30.glGenBuffers(2, bufs, 0)

        val vBuf: FloatBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                put(vertices)
                position(0)
            }
        val iBuf: ShortBuffer = ByteBuffer.allocateDirect(indices.size * 2)
            .order(ByteOrder.nativeOrder()).asShortBuffer().apply {
                put(indices)
                position(0)
            }

        GLES30.glBindVertexArray(vaos[0])
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, bufs[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vertices.size * 4, vBuf, GLES30.GL_STATIC_DRAW)

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, bufs[1])
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, indices.size * 2, iBuf, GLES30.GL_STATIC_DRAW)

        val stride = 8 * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 6 * 4)

        GLES30.glBindVertexArray(0)
        return GpuMesh(vaos[0], bufs[0], bufs[1], indices.size)
    }

    fun createSphere(rings: Int = 18, sectors: Int = 24, sx: Float = 1f, sy: Float = 1f, sz: Float = 1f): GpuMesh {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()
        for (r in 0..rings) {
            val v = r.toFloat() / rings
            val phi = v * PI.toFloat()
            val sinPhi = sin(phi)
            val cosPhi = cos(phi)
            for (s in 0..sectors) {
                val u = s.toFloat() / sectors
                val theta = u * 2f * PI.toFloat()
                val nx = cos(theta) * sinPhi
                val ny = cosPhi
                val nz = sin(theta) * sinPhi
                val len = sqrt(nx * nx / (sx * sx) + ny * ny / (sy * sy) + nz * nz / (sz * sz)).coerceAtLeast(0.001f)
                verts.add(nx * sx)
                verts.add(ny * sy)
                verts.add(nz * sz)
                verts.add((nx / sx) / len)
                verts.add((ny / sy) / len)
                verts.add((nz / sz) / len)
                verts.add(u)
                verts.add(v)
            }
        }
        val row = sectors + 1
        for (r in 0 until rings) {
            for (s in 0 until sectors) {
                val i0 = (r * row + s).toShort()
                val i1 = (r * row + s + 1).toShort()
                val i2 = ((r + 1) * row + s).toShort()
                val i3 = ((r + 1) * row + s + 1).toShort()
                inds.add(i0); inds.add(i2); inds.add(i1)
                inds.add(i1); inds.add(i2); inds.add(i3)
            }
        }
        return upload(verts.toFloatArray(), inds.toShortArray())
    }

    /**
     * Sculpted human-like muscular torso: broad V-taper shoulders, defined chest pectorals, narrow athletic waist.
     * Origin at bottom (waist/pelvis join), height = 0.62m upward.
     */
    fun createMuscularTorso(): GpuMesh {
        val rings = 18
        val sectors = 26
        val height = 0.62f
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()

        for (r in 0..rings) {
            val t = r.toFloat() / rings // 0 = waist, 1 = collar/shoulders
            val y = t * height
            // V-taper profile: waist narrower, chest & lats broad, collar rounds in
            val widthX = when {
                t < 0.35f -> 0.19f + 0.04f * (t / 0.35f)
                t < 0.78f -> 0.23f + 0.13f * ((t - 0.35f) / 0.43f)
                else -> 0.36f * (1f - 0.38f * ((t - 0.78f) / 0.22f))
            }
            val depthZ = when {
                t < 0.35f -> 0.14f + 0.02f * (t / 0.35f)
                t < 0.78f -> 0.16f + 0.06f * ((t - 0.35f) / 0.43f)
                else -> 0.22f * (1f - 0.36f * ((t - 0.78f) / 0.22f))
            }

            for (s in 0..sectors) {
                val u = s.toFloat() / sectors
                val theta = u * 2f * PI.toFloat()
                val ct = cos(theta)
                val st = sin(theta)

                // Sculpt pectoral chest bulge on front (+Z) at t in [0.55..0.85]
                var zMod = depthZ
                if (st > 0.15f && t in 0.48f..0.88f) {
                    val pecCenter = sin(((t - 0.48f) / 0.40f) * PI.toFloat())
                    val pecSplit = 1f - 0.30f * kotlin.math.exp(-ct * ct * 18f)
                    zMod += 0.045f * st * pecCenter * pecSplit
                }
                // Sculpt back lats ridge on rear (-Z)
                if (st < -0.1f && t in 0.42f..0.85f) {
                    val latWave = sin(((t - 0.42f) / 0.43f) * PI.toFloat())
                    zMod += 0.025f * (-st) * latWave
                }

                val px = ct * widthX
                val pz = st * zMod
                val nx = ct / widthX
                val nz = st / zMod
                val ny = if (t > 0.84f) 0.45f else if (t < 0.08f) -0.35f else 0f
                val nLen = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.001f)

                verts.add(px); verts.add(y); verts.add(pz)
                verts.add(nx / nLen); verts.add(ny / nLen); verts.add(nz / nLen)
                verts.add(u); verts.add(t)
            }
        }
        val row = sectors + 1
        for (r in 0 until rings) {
            for (s in 0 until sectors) {
                val i0 = (r * row + s).toShort()
                val i1 = (r * row + s + 1).toShort()
                val i2 = ((r + 1) * row + s).toShort()
                val i3 = ((r + 1) * row + s + 1).toShort()
                inds.add(i0); inds.add(i1); inds.add(i2)
                inds.add(i1); inds.add(i3); inds.add(i2)
            }
        }
        return upload(verts.toFloatArray(), inds.toShortArray())
    }

    /**
     * Sculpted muscular limb segment extending downward from (0,0,0) to (0,-length,0),
     * with realistic muscle belly bulge (bicep/tricep or quad/calf).
     */
    fun createMuscularLimb(
        topR: Float,
        bellyR: Float,
        bottomR: Float,
        length: Float,
        bellyPos: Float = 0.42f,
        sectors: Int = 18
    ): GpuMesh {
        val rings = 12
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()
        for (r in 0..rings) {
            val t = r.toFloat() / rings
            val y = -t * length
            val baseR = Math3D.lerp(topR, bottomR, t)
            val bulge = kotlin.math.exp(-((t - bellyPos) * (t - bellyPos)) / 0.07f) * (bellyR - baseR).coerceAtLeast(0f)
            val rad = if (r == 0 || r == rings) baseR * 0.72f else baseR + bulge
            for (s in 0..sectors) {
                val u = s.toFloat() / sectors
                val theta = u * 2f * PI.toFloat()
                val nx = cos(theta)
                val nz = sin(theta)
                val ny = if (r == 0) 0.5f else if (r == rings) -0.5f else 0f
                val nLen = sqrt(nx * nx + ny * ny + nz * nz)
                verts.add(nx * rad); verts.add(y); verts.add(nz * rad)
                verts.add(nx / nLen); verts.add(ny / nLen); verts.add(nz / nLen)
                verts.add(u); verts.add(t)
            }
        }
        val row = sectors + 1
        for (r in 0 until rings) {
            for (s in 0 until sectors) {
                val i0 = (r * row + s).toShort()
                val i1 = (r * row + s + 1).toShort()
                val i2 = ((r + 1) * row + s).toShort()
                val i3 = ((r + 1) * row + s + 1).toShort()
                inds.add(i0); inds.add(i2); inds.add(i1)
                inds.add(i1); inds.add(i2); inds.add(i3)
            }
        }
        return upload(verts.toFloatArray(), inds.toShortArray())
    }

    fun createBox(sx: Float = 1f, sy: Float = 1f, sz: Float = 1f): GpuMesh {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val v = floatArrayOf(
            // Front (+Z)
            -hx, -hy, hz, 0f, 0f, 1f, 0f, 0f,
            hx, -hy, hz, 0f, 0f, 1f, 1f, 0f,
            hx, hy, hz, 0f, 0f, 1f, 1f, 1f,
            -hx, hy, hz, 0f, 0f, 1f, 0f, 1f,
            // Back (-Z)
            hx, -hy, -hz, 0f, 0f, -1f, 0f, 0f,
            -hx, -hy, -hz, 0f, 0f, -1f, 1f, 0f,
            -hx, hy, -hz, 0f, 0f, -1f, 1f, 1f,
            hx, hy, -hz, 0f, 0f, -1f, 0f, 1f,
            // Left (-X)
            -hx, -hy, -hz, -1f, 0f, 0f, 0f, 0f,
            -hx, -hy, hz, -1f, 0f, 0f, 1f, 0f,
            -hx, hy, hz, -1f, 0f, 0f, 1f, 1f,
            -hx, hy, -hz, -1f, 0f, 0f, 0f, 1f,
            // Right (+X)
            hx, -hy, hz, 1f, 0f, 0f, 0f, 0f,
            hx, -hy, -hz, 1f, 0f, 0f, 1f, 0f,
            hx, hy, -hz, 1f, 0f, 0f, 1f, 1f,
            hx, hy, hz, 1f, 0f, 0f, 0f, 1f,
            // Top (+Y)
            -hx, hy, hz, 0f, 1f, 0f, 0f, 0f,
            hx, hy, hz, 0f, 1f, 0f, 1f, 0f,
            hx, hy, -hz, 0f, 1f, 0f, 1f, 1f,
            -hx, hy, -hz, 0f, 1f, 0f, 0f, 1f,
            // Bottom (-Y)
            -hx, -hy, -hz, 0f, -1f, 0f, 0f, 0f,
            hx, -hy, -hz, 0f, -1f, 0f, 1f, 0f,
            hx, -hy, hz, 0f, -1f, 0f, 1f, 1f,
            -hx, -hy, hz, 0f, -1f, 0f, 0f, 1f
        )
        val idx = shortArrayOf(
            0, 1, 2, 0, 2, 3,
            4, 5, 6, 4, 6, 7,
            8, 9, 10, 8, 10, 11,
            12, 13, 14, 12, 14, 15,
            16, 17, 18, 16, 18, 19,
            20, 21, 22, 20, 22, 23
        )
        return upload(v, idx)
    }

    fun createCylinder(radiusTop: Float, radiusBottom: Float, height: Float, sectors: Int = 18): GpuMesh {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()
        val half = height * 0.5f
        for (r in 0..1) {
            val y = if (r == 0) -half else half
            val rad = if (r == 0) radiusBottom else radiusTop
            for (s in 0..sectors) {
                val u = s.toFloat() / sectors
                val theta = u * 2f * PI.toFloat()
                val nx = cos(theta)
                val nz = sin(theta)
                verts.add(nx * rad); verts.add(y); verts.add(nz * rad)
                verts.add(nx); verts.add(0f); verts.add(nz)
                verts.add(u); verts.add(r.toFloat())
            }
        }
        val row = sectors + 1
        for (s in 0 until sectors) {
            val i0 = s.toShort()
            val i1 = (s + 1).toShort()
            val i2 = (row + s).toShort()
            val i3 = (row + s + 1).toShort()
            inds.add(i0); inds.add(i1); inds.add(i2)
            inds.add(i1); inds.add(i3); inds.add(i2)
        }
        return upload(verts.toFloatArray(), inds.toShortArray())
    }

    fun createCone(radius: Float, height: Float, sectors: Int = 16): GpuMesh {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()
        // Base ring
        for (s in 0..sectors) {
            val u = s.toFloat() / sectors
            val theta = u * 2f * PI.toFloat()
            val nx = cos(theta)
            val nz = sin(theta)
            verts.add(nx * radius); verts.add(0f); verts.add(nz * radius)
            verts.add(nx); verts.add(0.35f); verts.add(nz)
            verts.add(u); verts.add(0f)
        }
        // Tip vertex
        val tipIndex = (sectors + 1).toShort()
        verts.add(0f); verts.add(height); verts.add(0f)
        verts.add(0f); verts.add(1f); verts.add(0f)
        verts.add(0.5f); verts.add(1f)

        for (s in 0 until sectors) {
            inds.add(s.toShort()); inds.add((s + 1).toShort()); inds.add(tipIndex)
        }
        return upload(verts.toFloatArray(), inds.toShortArray())
    }

    /**
     * Builds a stylized 3D spectator mesh for instanced rendering (torso + raised arms + head + optional banner).
     * Vertex format for crowd shader: pos(3) + normal(3) = 6 floats.
     */
    fun createCrowdSpectatorGeometry(withBanner: Boolean): Pair<FloatArray, ShortArray> {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()

        fun addBox(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float) {
            val base = (verts.size / 6).toShort()
            val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
            val box = floatArrayOf(
                cx - hx, cy - hy, cz + hz, 0f, 0f, 1f,
                cx + hx, cy - hy, cz + hz, 0f, 0f, 1f,
                cx + hx, cy + hy, cz + hz, 0f, 0f, 1f,
                cx - hx, cy + hy, cz + hz, 0f, 0f, 1f,
                cx + hx, cy - hy, cz - hz, 0f, 0f, -1f,
                cx - hx, cy - hy, cz - hz, 0f, 0f, -1f,
                cx - hx, cy + hy, cz - hz, 0f, 0f, -1f,
                cx + hx, cy + hy, cz - hz, 0f, 0f, -1f,
                cx - hx, cy + hy, cz + hz, 0f, 1f, 0f,
                cx + hx, cy + hy, cz + hz, 0f, 1f, 0f,
                cx + hx, cy + hy, cz - hz, 0f, 1f, 0f,
                cx - hx, cy + hy, cz - hz, 0f, 1f, 0f
            )
            for (f in box) verts.add(f)
            val idx = shortArrayOf(
                0, 1, 2, 0, 2, 3,
                4, 5, 6, 4, 6, 7,
                8, 9, 10, 8, 10, 11
            )
            for (i in idx) inds.add((base + i).toShort())
        }

        // Torso
        addBox(0f, 0.34f, 0f, 0.34f, 0.42f, 0.20f)
        // Head
        addBox(0f, 0.72f, 0f, 0.20f, 0.22f, 0.20f)
        // Left & right raised cheering arms
        addBox(-0.22f, 0.62f, 0.04f, 0.10f, 0.34f, 0.10f)
        addBox(0.22f, 0.62f, 0.04f, 0.10f, 0.34f, 0.10f)
        if (withBanner) {
            // Cheering animal support sign held high above head
            addBox(0f, 1.08f, 0.04f, 0.62f, 0.28f, 0.04f)
        }
        return verts.toFloatArray() to inds.toShortArray()
    }
}
