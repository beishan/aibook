package com.aibook.android.feature.reader

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.aibook.android.core.model.ReadingMotion
import kotlin.math.*

// Observe the same stream as the reader. Never consume, capture or delay a gesture.
internal fun Modifier.observeWeather(touch: WeatherTouch?): Modifier {
    if (touch == null) return this
    return pointerInput(touch) {
        try {
            awaitPointerEventScope {
                var multiple = false
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.singleOrNull()
                    if (change == null) multiple = true
                    if (!multiple && change != null && change.pressed) {
                        touch.contact(change.position / density)
                    } else {
                        touch.release()
                    }
                    if (event.changes.none { it.pressed }) multiple = false
                }
            }
        } finally {
            touch.release()
        }
    }
}

// Main-thread, draw-only state. A bounded trail keeps even high-frequency stylus input cheap.
internal class WeatherTouch(private val motion: ReadingMotion, level: Int) {
    val power = when (level) {
        0 -> 0.55f
        2 -> 1.55f
        else -> 1f
    }

    class Mark {
        var origin = Offset.Zero
        var age = 3f
        var drift = Offset.Zero
        var phase = 0f
    }

    val trail = Array(22) { Mark() }
    private var cursor = 0
    private var finger: Offset? = null
    private var lastMark = Offset.Zero
    private var velocity = Offset.Zero
    private var still = 0f
    private var elapsed = 0f
    private var lastFrame = 0L
    // Primitive storage avoids boxing every particle twice per frame.
    private val offsets = FloatArray(MAX_PARTICLES * 2)
    private val speeds = FloatArray(MAX_PARTICLES * 2)
    private val updatedAt = LongArray(MAX_PARTICLES)
    var gust = 0f
        private set
    var dt = 0f
        private set
    val activity get() = (1f - (elapsed - 4f) / 5f).coerceIn(0f, 1f)

    fun contact(at: Offset) {
        val old = finger
        finger = at
        elapsed = 0f
        if (old == null) {
            still = 0f
            velocity = Offset.Zero
            mark(at)
            return
        }
        val movement = at - old
        if (movement.getDistanceSquared() > 0.5f) still = 0f
        velocity = velocity * 0.6f + movement * 22f
        if ((at - lastMark).getDistanceSquared() > 18f * 18f) mark(at)
    }

    private fun mark(at: Offset) {
        val slot = trail[cursor]
        cursor = (cursor + 1) % trail.size
        slot.origin = at
        slot.age = 0f
        slot.phase = cursor * 2.4f
        slot.drift = velocity / max(1f, velocity.getDistance() / 400f)
        lastMark = at
    }

    fun release() {
        finger = null
    }

    fun pageWind(direction: Int) {
        gust = direction.coerceIn(-1, 1) * power * 430f
        elapsed = 0f
    }

    fun tick(now: Long) {
        dt = if (lastFrame == 0L) 0f else ((now - lastFrame) / 1e9f).coerceIn(0f, 0.07f)
        lastFrame = now
        gust *= exp(-dt * 2.4f)
        velocity *= exp(-dt * 9f)
        for (m in trail) m.age += dt
        val pos = finger
        if (pos == null) {
            elapsed += dt
        } else {
            still += dt
            if (trail[(cursor + trail.lastIndex) % trail.size].age > 0.24f) mark(pos)
        }
    }

    fun displacement(index: Int, position: Offset, depth: Float): Offset {
        val i = index * 2
        val offset = Offset(offsets[i], offsets[i + 1])
        if (updatedAt[index] == lastFrame) return offset
        updatedAt[index] = lastFrame
        var force = Offset(gust * (1.5f + depth * 2f), 0f)
        val pos = finger
        if (pos != null) {
            val delta = position + offset - pos
            val distance = max(1f, delta.getDistance())
            val near = (1f - distance / 155f).coerceAtLeast(0f)
            val radial = delta / distance
            val tangent = Offset(-radial.y, radial.x)
            val response = when (motion) {
                ReadingMotion.FIREFLIES -> if (still > 0.15f) {
                    val reach = (1f - distance / 270f).coerceAtLeast(0f)
                    radial * ((24f + depth * 24f - distance) * 26f * reach) + tangent * (180f * near)
                } else radial * (1550f * near)
                ReadingMotion.SNOW -> (tangent * 1550f + radial * ((46f - distance) * 7f)) * near
                ReadingMotion.FOG -> radial * (1150f * near)
                else -> (radial * 480f + velocity * 2f) * near
            }
            force += response * power
        }
        val previous = Offset(speeds[i], speeds[i + 1])
        val speed = (previous + (force - offset * 8f) * dt) * exp(-dt * 4.5f)
        speeds[i] = speed.x
        speeds[i + 1] = speed.y
        val result = offset + speed * dt
        offsets[i] = result.x
        offsets[i + 1] = result.y
        return result
    }

    companion object {
        const val MAX_PARTICLES = 180
    }
}
