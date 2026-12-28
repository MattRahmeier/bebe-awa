package com.cemcakmak.hydrotracker.presentation.drink

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private const val TILT = 0.32f
private const val CAMERA = 5f

/** Software renderer: rotate, project, painter-sort and shade. Nothing is allocated per frame. */
class VesselRenderer(private val vessel: Vessel) {
    private val body = Mesh().also { buildVessel(vessel, it) }
    private val water = Mesh()
    private val capacity = body.maxQuads + water.maxQuads

    private val screen = FloatArray((body.x.size + water.x.size) * 2)
    private val view = FloatArray((body.x.size + water.x.size) * 3)
    private val keys = LongArray(capacity)
    private val colors = IntArray(capacity)
    private val path = Path()
    // no anti-alias: translucent neighbours would show seams
    private val paint = Paint().apply { style = Paint.Style.FILL }

    fun draw(canvas: Canvas, width: Float, height: Float, angle: Float, level: Float, time: Float) {
        buildWater(vessel, level, time, water)
        val scale = minOf(width / 2.2f, height / 2.5f)
        val c = cos(angle)
        val s = sin(angle)
        project(body, 0, width, height, scale, c, s)
        project(water, body.vertexCount, width, height, scale, c, s)

        var count = 0
        count = shade(body, 0, 0, count)
        count = shade(water, body.vertexCount, body.quadCount, count)
        keys.sort(0, count)

        for (i in 0 until count) {
            val q = (keys[i] and 0xFFFF).toInt()
            val isBody = q < body.quadCount
            val mesh = if (isBody) body else water
            val base = (if (isBody) q else q - body.quadCount) * 4
            val offset = if (isBody) 0 else body.vertexCount
            path.rewind()
            for (k in 0 until 4) {
                val p = (mesh.quads[base + k] + offset) * 2
                if (k == 0) path.moveTo(screen[p], screen[p + 1]) else path.lineTo(screen[p], screen[p + 1])
            }
            path.close()
            paint.color = colors[q]
            canvas.drawPath(path, paint)
        }
    }

    private fun project(mesh: Mesh, offset: Int, width: Float, height: Float, scale: Float, c: Float, s: Float) {
        val ct = cos(TILT)
        val st = sin(TILT)
        for (i in 0 until mesh.vertexCount) {
            val x = mesh.x[i] * c + mesh.z[i] * s
            val z0 = mesh.z[i] * c - mesh.x[i] * s
            // tilt the top towards the viewer
            val y = mesh.y[i] * ct - z0 * st
            val z = mesh.y[i] * st + z0 * ct
            val v = offset + i
            view[v * 3] = x
            view[v * 3 + 1] = y
            view[v * 3 + 2] = z
            val perspective = CAMERA / (CAMERA - z) * scale
            screen[v * 2] = width / 2 + x * perspective
            screen[v * 2 + 1] = height / 2 - y * perspective
        }
    }

    private fun shade(mesh: Mesh, offset: Int, firstQuad: Int, start: Int): Int {
        var count = start
        for (q in 0 until mesh.quadCount) {
            val a = (mesh.quads[q * 4] + offset) * 3
            val b = (mesh.quads[q * 4 + 1] + offset) * 3
            val cc = (mesh.quads[q * 4 + 2] + offset) * 3
            val d = (mesh.quads[q * 4 + 3] + offset) * 3
            // cross product of the diagonals, which survives collapsed edges
            val ux = view[cc] - view[a]
            val uy = view[cc + 1] - view[a + 1]
            val uz = view[cc + 2] - view[a + 2]
            val vx = view[b] - view[d]
            val vy = view[b + 1] - view[d + 1]
            val vz = view[b + 2] - view[d + 2]
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val length = sqrt(nx * nx + ny * ny + nz * nz)
            if (length < 1e-6f) continue
            nx /= length
            ny /= length
            nz /= length
            val kind = mesh.kind[q]
            val front = nz > 0f
            // water is opaque enough that its far side would only muddy it
            if (kind == WATER && !front) continue
            if (!front) {
                nx = -nx
                ny = -ny
                nz = -nz
            }
            val depth = (view[a + 2] + view[b + 2] + view[cc + 2] + view[d + 2]) / 4f

            val diffuse = (nx * -0.45f + ny * 0.55f + nz * 0.70f).coerceAtLeast(0f)
            // half vector between the light and the viewer
            var spec = (nx * -0.244f + ny * 0.298f + nz * 0.923f).coerceAtLeast(0f)
            repeat(5) { spec *= spec }
            val light = 0.45f + 0.55f * diffuse
            val rim = 1f - abs(nz)
            val index = firstQuad + q
            colors[index] = when (kind) {
                LABEL -> color(if (front) 0.95f else 0.6f, 20f, 184f, 166f, light, spec * 0.3f)
                SOLID -> color(0.95f, 120f, 190f, 235f, light, spec * 0.4f)
                WATER -> color(0.72f, 30f, 144f, 235f, light, spec * 0.3f)
                SURFACE -> color(0.85f, 130f, 210f, 250f, light, spec * 0.2f)
                else -> color(
                    (if (front) 0.14f else 0.10f) + rim * 0.34f + spec * 0.35f,
                    175f, 220f, 245f, light, spec * 0.6f,
                )
            }
            // draw order: handle behind, back wall, water, front wall, handle in front
            val handle = kind == SOLID && vessel.handle != null
            val layer = when {
                handle -> if (depth < 0f) 0L else 4L
                kind == WATER || kind == SURFACE -> 2L
                front -> 3L
                else -> 1L
            }
            keys[count++] = (layer shl 40) or (((depth + 8f) * 100_000).toLong() shl 16) or index.toLong()
        }
        return count
    }

    private fun color(alpha: Float, r: Float, g: Float, b: Float, light: Float, spec: Float): Int {
        fun channel(v: Float) = (v * light + 255f * spec).toInt().coerceIn(0, 255)
        return ((alpha.coerceIn(0f, 1f) * 255).toInt() shl 24) or
            (channel(r) shl 16) or (channel(g) shl 8) or channel(b)
    }
}
