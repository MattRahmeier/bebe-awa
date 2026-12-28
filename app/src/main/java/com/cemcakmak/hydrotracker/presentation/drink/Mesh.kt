package com.cemcakmak.hydrotracker.presentation.drink

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

// Pure geometry: y is up, the axis of revolution is y, the objects span y = -1..1.

const val GLASS: Byte = 0
const val LABEL: Byte = 1
const val SOLID: Byte = 2
const val WATER: Byte = 3
const val SURFACE: Byte = 4

private const val TAU = (2 * PI).toFloat()
private const val WATER_SEGMENTS = 24
private const val WATER_RINGS = 8
const val WAVE_AMPLITUDE = 0.025f

/** Preallocated quad mesh, refilled in place. */
class Mesh(maxVertices: Int = 900, val maxQuads: Int = 900) {
    val x = FloatArray(maxVertices)
    val y = FloatArray(maxVertices)
    val z = FloatArray(maxVertices)
    val quads = IntArray(maxQuads * 4)
    val kind = ByteArray(maxQuads)
    var vertexCount = 0
        private set
    var quadCount = 0
        private set

    fun clear() {
        vertexCount = 0
        quadCount = 0
    }

    fun vertex(vx: Float, vy: Float, vz: Float) {
        x[vertexCount] = vx
        y[vertexCount] = vy
        z[vertexCount] = vz
        vertexCount++
    }

    fun quad(a: Int, b: Int, c: Int, d: Int, k: Byte) {
        val i = quadCount * 4
        quads[i] = a
        quads[i + 1] = b
        quads[i + 2] = c
        quads[i + 3] = d
        kind[quadCount] = k
        quadCount++
    }

    /** Joins two rings of [segments] vertices starting at [lower] and [upper]; faces outward. */
    fun band(lower: Int, upper: Int, segments: Int, k: Byte) {
        for (j in 0 until segments) {
            val n = (j + 1) % segments
            quad(lower + j, lower + n, upper + n, upper + j, k)
        }
    }
}

/**
 * A container: [profile] is (y, radius) pairs from bottom to top. [ribs]/[ribDepth] flute the wall
 * inside [ribRange], so the spin is visible.
 */
class Vessel(
    val profile: FloatArray,
    val segments: Int,
    val waterBottom: Float,
    val waterTop: Float,
    val ribs: Int = 0,
    val ribDepth: Float = 0f,
    val ribRange: ClosedFloatingPointRange<Float> = -1f..1f,
    val label: ClosedFloatingPointRange<Float>? = null,
    val capFrom: Float = 2f,
    val spout: Float = 0f,
    /** Handle from y to y, bulging out this far, opposite the spout. */
    val handle: FloatArray? = null,
)

fun radiusAt(profile: FloatArray, y: Float): Float {
    if (y <= profile[0]) return profile[1]
    var i = 2
    while (i < profile.size) {
        if (y <= profile[i]) {
            val t = (y - profile[i - 2]) / (profile[i] - profile[i - 2])
            return profile[i - 1] + (profile[i + 1] - profile[i - 1]) * t
        }
        i += 2
    }
    return profile[profile.size - 1]
}

/** Order matches the names in DrinkScene: glass, bottle, gallon, mug, carafe. */
val VESSELS = listOf(
    Vessel(
        profile = floatArrayOf(-0.95f, 0.40f, -0.82f, 0.42f, -0.5f, 0.455f, -0.1f, 0.50f, 0.3f, 0.54f, 0.65f, 0.575f, 0.9f, 0.60f),
        segments = 14, waterBottom = -0.82f, waterTop = 0.8f,
        ribs = 7, ribDepth = 0.05f, ribRange = -0.95f..0.3f,
    ),
    Vessel(
        profile = floatArrayOf(
            -1f, 0.30f, -0.92f, 0.37f, -0.5f, 0.37f, -0.3f, 0.31f, -0.1f, 0.37f, 0f, 0.38f, 0.38f, 0.38f,
            0.55f, 0.34f, 0.7f, 0.17f, 0.8f, 0.15f, 0.81f, 0.19f, 1f, 0.18f,
        ),
        segments = 24, waterBottom = -0.95f, waterTop = 0.62f,
        ribs = 8, ribDepth = 0.07f, ribRange = -0.92f..-0.5f,
        label = 0f..0.38f, capFrom = 0.81f,
    ),
    Vessel(
        profile = floatArrayOf(
            -1f, 0.56f, -0.9f, 0.64f, -0.62f, 0.64f, -0.56f, 0.59f, -0.5f, 0.64f, -0.22f, 0.64f, 0.26f, 0.64f,
            0.32f, 0.59f, 0.38f, 0.64f, 0.52f, 0.62f, 0.72f, 0.40f, 0.8f, 0.18f, 0.88f, 0.16f, 0.89f, 0.21f, 1f, 0.20f,
        ),
        segments = 24, waterBottom = -0.95f, waterTop = 0.6f,
        ribs = 12, ribDepth = 0.035f, ribRange = -0.9f..-0.56f,
        label = -0.22f..0.26f, capFrom = 0.89f,
    ),
    Vessel(
        profile = floatArrayOf(-0.75f, 0.50f, -0.65f, 0.56f, -0.35f, 0.56f, 0f, 0.56f, 0.35f, 0.56f, 0.62f, 0.57f, 0.72f, 0.60f),
        segments = 20, waterBottom = -0.65f, waterTop = 0.62f,
        ribs = 10, ribDepth = 0.035f, ribRange = -0.65f..0.35f,
        handle = floatArrayOf(-0.45f, 0.48f, 0.42f),
    ),
    Vessel(
        profile = floatArrayOf(
            -0.95f, 0.38f, -0.85f, 0.52f, -0.6f, 0.66f, -0.3f, 0.66f, 0f, 0.52f, 0.25f, 0.34f, 0.45f, 0.29f,
            0.65f, 0.30f, 0.8f, 0.36f, 0.92f, 0.42f,
        ),
        segments = 20, waterBottom = -0.88f, waterTop = 0.5f,
        ribs = 10, ribDepth = 0.04f, ribRange = -0.85f..0f,
        spout = 0.2f,
        handle = floatArrayOf(-0.2f, 0.72f, 0.36f),
    ),
)

private fun wallRadius(v: Vessel, y: Float, angle: Float): Float {
    var r = radiusAt(v.profile, y)
    if (v.ribs > 0 && y in v.ribRange) r *= 1f - v.ribDepth * max(0f, cos(angle * v.ribs))
    // the lip is pulled out on one side only
    if (v.spout > 0f && y > 0.75f) r += v.spout * (y - 0.75f) / 0.17f * max(0f, cos(angle)).pow(8)
    return r
}

fun buildVessel(v: Vessel, mesh: Mesh) {
    mesh.clear()
    val n = v.segments
    val rings = v.profile.size / 2
    for (i in 0 until rings) {
        val y = v.profile[i * 2]
        for (j in 0 until n) {
            val a = TAU * j / n
            val r = wallRadius(v, y, a)
            mesh.vertex(r * cos(a), y, r * sin(a))
        }
    }
    for (i in 0 until rings - 1) {
        val y0 = v.profile[i * 2]
        val y1 = v.profile[i * 2 + 2]
        for (j in 0 until n) {
            val next = (j + 1) % n
            val kind = when {
                y0 >= v.capFrom -> SOLID
                // the label covers only part of the way round
                v.label != null && y0 >= v.label.start && y1 <= v.label.endInclusive && j < n * 0.6f -> LABEL
                else -> GLASS
            }
            mesh.quad(i * n + j, i * n + next, (i + 1) * n + next, (i + 1) * n + j, kind)
        }
    }
    v.handle?.let { buildHandle(v, it[0], it[1], it[2], mesh) }
}

private fun buildHandle(v: Vessel, fromY: Float, toY: Float, reach: Float, mesh: Mesh) {
    val steps = 10
    val sides = 6
    val tube = 0.07f
    val start = mesh.vertexCount
    val r0 = radiusAt(v.profile, fromY)
    val r1 = radiusAt(v.profile, toY)
    for (i in 0..steps) {
        val t = i.toFloat() / steps
        val bulge = sin(t * PI.toFloat())
        val cr = r0 + (r1 - r0) * t + reach * bulge
        val cy = fromY + (toY - fromY) * t
        // direction of the centre line in the (radius, y) plane, and its normal
        val dr = r1 - r0 + reach * PI.toFloat() * cos(t * PI.toFloat())
        val dy = toY - fromY
        val len = kotlin.math.hypot(dr, dy)
        val nr = dy / len
        val ny = -dr / len
        for (s in 0 until sides) {
            val a = TAU * s / sides
            // on the -x side, opposite the spout
            mesh.vertex(-(cr + nr * tube * cos(a)), cy + ny * tube * cos(a), tube * sin(a))
        }
    }
    for (i in 0 until steps) mesh.band(start + i * sides, start + (i + 1) * sides, sides, SOLID)
}

/** Height of the flat water surface for a fill [level] in 0..1. */
fun waterHeight(v: Vessel, level: Float): Float =
    v.waterBottom + (v.waterTop - v.waterBottom) * level.coerceIn(0f, 1f)

/** The water body inside [v], filled to [level], with a slow wave on top moving with [time]. */
fun buildWater(v: Vessel, level: Float, time: Float, mesh: Mesh) {
    mesh.clear()
    if (level <= 0f) return
    val top = waterHeight(v, level)
    val amplitude = minOf(WAVE_AMPLITUDE, abs(top - v.waterBottom) / 2)
    val n = WATER_SEGMENTS
    fun ring(y: Float, radius: Float, wave: Float) {
        for (j in 0 until n) {
            val a = TAU * j / n
            val lift = amplitude * wave * sin(a * 2 + time * 1.6f)
            mesh.vertex(radius * cos(a), y + lift, radius * sin(a))
        }
    }
    for (i in 0..WATER_RINGS) {
        val t = i.toFloat() / WATER_RINGS
        val y = v.waterBottom + (top - v.waterBottom) * t
        ring(y, radiusAt(v.profile, y) * 0.9f, if (i == WATER_RINGS) 1f else 0f)
    }
    for (i in 0 until WATER_RINGS) mesh.band(i * n, (i + 1) * n, n, WATER)
    // surface: rim -> middle -> centre
    val rim = WATER_RINGS * n
    val radius = radiusAt(v.profile, top) * 0.9f
    val middle = mesh.vertexCount
    ring(top, radius * 0.55f, 0.55f)
    val centre = mesh.vertexCount
    ring(top, 0f, 0f)
    mesh.band(rim, middle, n, SURFACE)
    mesh.band(middle, centre, n, SURFACE)
}
