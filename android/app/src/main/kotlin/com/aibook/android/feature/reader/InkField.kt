package com.aibook.android.feature.reader

import com.aibook.android.core.data.prefs.InkOptions
import com.aibook.android.core.data.prefs.InkSetting
import com.aibook.android.core.data.prefs.InkStyle
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private fun ease(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

// Keep the paper grain fixed during a turn, including when dragging backwards.
private class PaperGrain(random: Random) {
    private val values = FloatArray(64 * 64) { random.nextFloat() * 2f - 1f }

    private fun at(x: Int, y: Int) = values[(x and 63) + ((y and 63) shl 6)]

    fun sample(x: Float, y: Float): Float {
        val i = floor(x).toInt()
        val j = floor(y).toInt()
        val u = ease(x - i)
        val v = ease(y - j)
        val a = at(i, j) * (1f - u) + at(i + 1, j) * u
        val b = at(i, j + 1) * (1f - u) + at(i + 1, j + 1) * u
        return a + (b - a) * v
    }
}

internal class InkField(
    val width: Int,
    val height: Int,
    private val originX: Float,
    private val originY: Float,
    private val direction: Float,
    private val options: InkOptions,
    seed: Int
) {
    private val span = min(width, height).toFloat()
    private val style = options.style
    private val strength = options[InkSetting.DENSITY] / 100f
    private val roughness = 0.35f + options[InkSetting.EDGE] * 0.325f
    private val arrival = FloatArray(width * height)
    private val grain = FloatArray(arrival.size)
    private val bristles = FloatArray(arrival.size)
    private val band = when (style) {
        InkStyle.DROP -> 0.135f
        InkStyle.SPLASH -> 0.19f
        InkStyle.BRUSH -> 0.16f
    }
    private var reach = 0f
    val reveal = IntArray(arrival.size)
    val pigment = IntArray(arrival.size)
    val bleed = IntArray(arrival.size)

    private data class Drop(val x: Float, val y: Float, val start: Float, val size: Float)
    private val drops: List<Drop>

    init {
        val random = Random(seed)
        val noise = PaperGrain(random)
        val count = options[InkSetting.SPLATTER] * (if (style == InkStyle.SPLASH) 9 else 4)
        drops = List(count) { i ->
            val angle = random.nextFloat() * 4.6f - 2.3f
            val radius = (0.08f + random.nextFloat() * 0.38f) * span
            Drop(
                originX + radius * cos(angle) * direction,
                originY + radius * sin(angle),
                if (i < count / 2) 0f else random.nextFloat() * 0.43f,
                (0.009f + random.nextFloat() * 0.029f) * span
            )
        }
        for (y in 0 until height) {
            for (x in 0 until width) {
                val i = y * width + x
                val dx = direction * (x - originX) / span
                val dy = (y - originY) / span
                val r = hypot(dx, dy)
                val pool = noise.sample(dx * 5f, dy * 5f)
                val fiber = noise.sample(dx * 24f + pool, dy * 52f)
                val veins = noise.sample(dx * 75f, dy * 91f)
                val irregular = roughness * (0.052f * pool + 0.022f * fiber + 0.013f * veins)
                val start = ease(r * 8f)
                grain[i] = (0.48f * pool + 0.32f * fiber + 0.2f * veins)
                val distance = when (style) {
                    InkStyle.DROP -> r - 0.2f * dx
                    InkStyle.SPLASH -> {
                        val scale = 1f / max(0.035f, r)
                        val lobes = noise.sample(6f * dx * scale, 6f * dy * scale)
                        val jet = max(0f, lobes) * max(0f, lobes)
                        r - 0.29f * dx - min(r * 0.56f, 0.26f) * (jet + 0.28f * pool)
                    }
                    InkStyle.BRUSH -> {
                        val across = abs(dy - 0.12f * sin(4.1f * dx))
                        val along = max(dx, -0.5f * dx)
                        val strand = noise.sample(dx * 2f, dy * 115f)
                        bristles[i] = strand
                        hypot(along, across * 0.58f) + (strand * 0.055f + pool * 0.04f) * start
                    }
                }
                arrival[i] = max(0f, distance - irregular * start)
                reach = max(reach, arrival[i])
            }
        }
    }

    fun render(progress: Float, hold: Float, bend: Float, speed: Float, color: Int) {
        val p = progress.coerceIn(0f, 1f)
        if (p == 0f || p == 1f) {
            reveal.fill(if (p == 0f) 0 else -1)
            pigment.fill(0)
            bleed.fill(0)
            return
        }
        val front = p * (reach + band * 1.35f)
        val fade = ease(p * 22f) * ease((1f - p) * 7f)
        val seep = ease(hold) * roughness * 0.048f * fade
        val brush = style == InkStyle.BRUSH
        val dry = if (brush) 0.48f + 0.52f * speed.coerceIn(0f, 1f) else 0f
        for (x in 0 until width) {
            val length = (x - originX) * direction / span
            val shift = if (brush) {
                (bend.coerceIn(-0.32f, 0.32f) * span * ease(length * 2f) * fade).toInt()
            } else 0
            for (y in 0 until height) {
                val i = y * width + x
                val source = if (shift == 0) i else (y - shift).coerceIn(0, height - 1) * width + x
                val texture = grain[source]
                val delta = (front - arrival[source] + seep * (1f + texture)) / band
                if (delta < -1f || delta > 1.2f) {
                    reveal[i] = if (delta > 0f) -1 else 0
                    pigment[i] = 0
                    bleed[i] = 0
                    continue
                }
                val white = dry * ease((bristles[source] - 0.12f) * 1.8f)
                val exposed = ease((delta - 0.12f + white * 0.23f) * 1.9f)
                reveal[i] = (255f * exposed).toInt() shl 24
                val wash = 0.39f * ease(1f - abs(delta) * 0.9f)
                val core = 0.88f * ease(1f - abs(delta - 0.19f) * 2.2f)
                val rim = 0.23f * ease(1f - abs(delta + 0.48f) * 9f)
                val opacity = (wash + core + rim) * (1f + texture * 0.53f) * (1f - white)
                val alpha = (strength * opacity * fade).coerceIn(0f, 1f)
                pigment[i] = ((alpha * 255f).toInt() shl 24) or (color and 0xffffff)
                bleed[i] = (ease(1f - abs(delta - 0.17f) * 1.85f) * fade * strength * 210f).toInt() shl 24
            }
        }
        for (drop in drops) {
            val age = (p - drop.start) / 0.22f
            if (age <= 0f || age >= 1f) continue
            val size = drop.size * (0.5f + ease(age) + seep * 5f)
            val cx = drop.x + drop.start * width * direction * 1.4f
            val cy = drop.y
            for (y in max(0, (cy - size).toInt())..min(height - 1, (cy + size).toInt())) {
                for (x in max(0, (cx - size).toInt())..min(width - 1, (cx + size).toInt())) {
                    val edge = ease(2f - 2f * hypot(x - cx, y - cy) / size)
                    val alpha = (255f * strength * fade * edge * (1f - ease(age))).toInt()
                    val i = y * width + x
                    if (alpha > (pigment[i] ushr 24)) {
                        pigment[i] = (alpha shl 24) or (color and 0xffffff)
                    }
                }
            }
        }
    }
}
