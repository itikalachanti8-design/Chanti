package com.example.engine3d

import android.opengl.Matrix
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object Math3D {

    fun setIdentity(m: FloatArray) {
        Matrix.setIdentityM(m, 0)
    }

    fun copy(src: FloatArray, dst: FloatArray) {
        System.arraycopy(src, 0, dst, 0, 16)
    }

    fun multiply(result: FloatArray, lhs: FloatArray, rhs: FloatArray) {
        Matrix.multiplyMM(result, 0, lhs, 0, rhs, 0)
    }

    fun translate(m: FloatArray, x: Float, y: Float, z: Float) {
        Matrix.translateM(m, 0, x, y, z)
    }

    fun rotateX(m: FloatArray, deg: Float) {
        if (deg != 0f) Matrix.rotateM(m, 0, deg, 1f, 0f, 0f)
    }

    fun rotateY(m: FloatArray, deg: Float) {
        if (deg != 0f) Matrix.rotateM(m, 0, deg, 0f, 1f, 0f)
    }

    fun rotateZ(m: FloatArray, deg: Float) {
        if (deg != 0f) Matrix.rotateM(m, 0, deg, 0f, 0f, 1f)
    }

    fun scale(m: FloatArray, sx: Float, sy: Float, sz: Float) {
        Matrix.scaleM(m, 0, sx, sy, sz)
    }

    fun lerp(a: Float, b: Float, t: Float): Float {
        return a + (b - a) * t.coerceIn(0f, 1f)
    }

    fun smoothStep(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }

    fun clamp(v: Float, min: Float, max: Float): Float = v.coerceIn(min, max)

    fun distance2D(x1: Float, z1: Float, x2: Float, z2: Float): Float {
        val dx = x2 - x1
        val dz = z2 - z1
        return sqrt(dx * dx + dz * dz)
    }

    fun angleDiffRad(from: Float, to: Float): Float {
        var diff = (to - from) % (2f * Math.PI.toFloat())
        if (diff > Math.PI.toFloat()) diff -= 2f * Math.PI.toFloat()
        if (diff < -Math.PI.toFloat()) diff += 2f * Math.PI.toFloat()
        return diff
    }

    fun lerpAngleRad(from: Float, to: Float, t: Float): Float {
        return from + angleDiffRad(from, to) * t.coerceIn(0f, 1f)
    }

    fun hexToRgb(hex: Long): FloatArray {
        val r = ((hex shr 16) and 0xFF) / 255f
        val g = ((hex shr 8) and 0xFF) / 255f
        val b = (hex and 0xFF) / 255f
        return floatArrayOf(r, g, b)
    }

    fun sinDeg(deg: Float): Float = sin(Math.toRadians(deg.toDouble())).toFloat()
    fun cosDeg(deg: Float): Float = cos(Math.toRadians(deg.toDouble())).toFloat()
}
