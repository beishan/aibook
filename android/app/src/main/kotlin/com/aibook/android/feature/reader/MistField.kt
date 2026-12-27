package com.aibook.android.feature.reader

import com.aibook.android.core.data.prefs.MistOptions
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.random.Random

// Tileable value noise sampled at different scales and velocities for each layer.
private object Vapor {
    private val random = Random(413)
    private val values = FloatArray(128 * 128) { random.nextFloat() * 2f - 1f }

    private fun at(x: Int, y: Int) = values[((y and 127) shl 7) + (x and 127)]

    fun sample(x: Float, y: Float): Float {
        val i = floor(x).toInt()
        val j = floor(y).toInt()
        val u = smooth(x - i)
        val v = smooth(y - j)
        val a = at(i, j) * (1f - u) + at(i + 1, j) * u
        val b = at(i, j + 1) * (1f - u) + at(i + 1, j + 1) * u
        return a + (b - a) * v
    }
}

private fun smooth(value: Float): Float {
    val t = value.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

// Only the two soft masks use this small grid. Both text pages stay at screen resolution.
internal class MistField(val width: Int, val height: Int) {
    val reveal = IntArray(width * height)
    val fog = IntArray(width * height)

    fun render(
        originX: Float,
        originY: Float,
        turn: Float,
        seconds: Float,
        options: MistOptions,
        shadow: Int,
        light: Int
    ) {
        val progress = abs(turn).coerceIn(0f, 1f)
        val direction = if (turn < 0f) -1f else 1f
        val drift = -direction * width * 0.2f
        val center = originX + drift * progress
        val end = originX + drift
        val reach = hypot(max(abs(end), abs(width - end)), max(originY, height - originY))
        val span = minOf(width, height).toFloat()
        val band = span * 0.22f
        val radius = (reach + band * 1.6f) * progress
        val fade = smooth(progress * 10f) * smooth((1f - progress) * 6f)
        val time = seconds * options.drift * 0.24f
        val zoom = 4.5f / span

        for (y in 0 until height) {
            for (x in 0 until width) {
                val index = y * width + x
                val delta = (radius - hypot(x - center, y - originY)) / band
                if (abs(delta) >= 1.6f || progress == 0f || progress == 1f) {
                    reveal[index] = if (progress > 0f && delta > 0f) -1 else 0
                    fog[index] = 0
                    continue
                }
                var cloud = 0f
                var weight = 1f
                var frequency = zoom
                for (layer in 0 until options.layers) {
                    val flow = time * (1f + 0.42f * layer)
                    val u = x * frequency + direction * flow + layer * 13f
                    val v = y * frequency + flow * 0.68f
                    cloud += Vapor.sample(u + cloud * 0.64f, v - cloud * 0.53f) * weight
                    frequency *= 1.87f
                    weight *= 0.56f
                }
                val texture = (cloud * 0.66f).coerceIn(-1f, 1f)
                val edge = delta + texture * 0.52f * fade
                val visible = smooth(0.5f + edge * 1.6f) * smooth(progress * 15f)
                reveal[index] = (255f * visible).toInt() shl 24
                val veil = smooth(1f - abs(edge))
                val density = options.density * 0.01f * (1.7f + texture * 0.94f)
                val alpha = (veil * density * fade).coerceIn(0f, 1f)
                val tint = mixRgb(shadow, light, smooth(0.48f + texture * 0.68f + edge * 0.27f))
                fog[index] = ((255f * alpha).toInt() shl 24) or tint
            }
        }
    }

    private fun mixRgb(a: Int, b: Int, fraction: Float): Int {
        fun channel(shift: Int): Int {
            val start = (a shr shift) and 255
            val end = (b shr shift) and 255
            return (start + (end - start) * fraction).toInt() shl shift
        }
        return channel(16) or channel(8) or channel(0)
    }
}
