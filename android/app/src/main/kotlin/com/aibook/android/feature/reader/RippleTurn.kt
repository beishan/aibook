package com.aibook.android.feature.reader

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import com.aibook.android.core.data.prefs.RippleOptions
import kotlin.math.sqrt
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

// Keep the wave front close to a constant speed across the middle of the page.
private val pageEffectEasing = CubicBezierEasing(0.25f, 0.16f, 0.75f, 0.88f)
internal class PageEffectTiming(turnMillis: Int, releaseMillis: Int) {
    constructor(options: RippleOptions) : this(options.turnMillis, options.releaseMillis)

    val turn = tween<Float>(durationMillis = turnMillis, easing = pageEffectEasing)
    val release = tween<Float>(durationMillis = releaseMillis, easing = pageEffectEasing)
}

internal data class RippleFrame(
    val x: Float,
    val y: Float,
    val radius: Float,
    val spacing: Float,
    val strength: Float,
    val count: Int,
    val bandWidth: Float
) {
    // Inverse of the shader's quadratic phase. The band widens as the front advances.
    fun ringRadius(index: Int): Float {
        val phase = (index + 0.5f) / count
        val depth = (sqrt(0.62f * 0.62f + 1.52f * phase) - 0.62f) / 0.76f
        return radius - depth * bandWidth
    }
}

internal fun rippleFrame(
    width: Float,
    height: Float,
    originX: Float,
    originY: Float,
    turn: Float,
    count: Int = RippleOptions().count
): RippleFrame {
    val progress = abs(turn).coerceIn(0f, 1f)
    // Shift the expanding circle slightly towards the destination.
    val drift = -width * 0.18f * turn.coerceIn(-1f, 1f)
    val x = originX + drift
    val spacing = minOf(width, height) * 0.065f
    val fullBand = spacing * count
    val endX = originX - (if (turn < 0) -1 else 1) * width * 0.18f
    val distance = hypot(max(abs(endX), abs(width - endX)), max(originY, height - originY))
    return RippleFrame(
        x, originY,
        (distance + fullBand) * progress,
        spacing,
        minOf(progress * 12f, (1f - progress) * 5f, 1f),
        count,
        fullBand * (0.55f + 0.45f * progress)
    )
}

@Composable
internal fun rippleLayer(frame: RippleFrame, incoming: Boolean): Modifier {
    if (Build.VERSION.SDK_INT >= 33 && LocalView.current.isHardwareAccelerated) {
        val shader = remember { runCatching { RuntimeShader(WAVE) }.getOrNull() }
        if (shader != null) return refract(shader, frame, incoming)
    }
    if (!incoming) return Modifier
    return Modifier.graphicsLayer {
        compositingStrategy = CompositingStrategy.Offscreen
    }.drawWithContent {
        drawContent()
        val center = Offset(frame.x, frame.y)
        val radius = frame.radius.coerceAtLeast(0.01f)
        val edge = (1f - frame.spacing / radius).coerceAtLeast(0f)
        drawRect(
            brush = Brush.radialGradient(
                edge to Color.White.copy(alpha = (radius / frame.spacing).coerceAtMost(1f)),
                1f to Color.Transparent,
                center = center,
                radius = radius
            ),
            blendMode = BlendMode.DstIn
        )
        repeat(frame.count) { index ->
            val ring = frame.ringRadius(index)
            if (ring > 0f) {
                val alpha = frame.strength * (0.105f - 0.07f * index / frame.count)
                val stroke = Stroke(frame.spacing * 0.09f)
                drawCircle(Color.White.copy(alpha), ring, center, style = stroke)
                drawCircle(Color.Black.copy(alpha * 0.55f), ring + stroke.width, center, style = stroke)
            }
        }
    }
}

@RequiresApi(33)
private fun refract(shader: RuntimeShader, frame: RippleFrame, incoming: Boolean) =
    Modifier.graphicsLayer {
        shader.setFloatUniform("center", frame.x, frame.y)
        shader.setFloatUniform("radius", frame.radius)
        shader.setFloatUniform("spacing", frame.spacing)
        shader.setFloatUniform("bandWidth", frame.bandWidth)
        shader.setFloatUniform("ringCount", frame.count.toFloat())
        shader.setFloatUniform("strength", frame.strength)
        shader.setFloatUniform("incoming", if (incoming) 1f else 0f)
        renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "page").asComposeRenderEffect()
    }

private const val WAVE = """
    uniform shader page;
    uniform float2 center;
    uniform float radius;
    uniform float spacing;
    uniform float ringCount;
    uniform float bandWidth;
    uniform float strength;
    uniform float incoming;

    half4 main(float2 p) {
        float2 delta = p - center;
        float dist = length(delta);
        float reveal = smoothstep(0.0, spacing, radius - dist);
        float depth = clamp((radius - dist) / bandWidth, 0.0, 1.0);
        float phase = ringCount * depth * (0.62 + 0.38 * depth);
        float envelope = smoothstep(0.0, 0.3, phase)
            * (1.0 - smoothstep(ringCount - 0.5, ringCount, phase))
            * (1.0 - 0.65 * depth) * strength;
        float wave = sin(phase * 6.2831853) * envelope;
        float2 offset = delta / max(dist, 1.0) * wave * 2.3;
        half4 pixel = page.eval(p + offset);
        pixel.rgb = mix(pixel.rgb, half3(1.0), max(wave, 0.0) * 0.12);
        pixel.rgb *= 1.0 + min(wave, 0.0) * 0.065;
        return pixel * mix(1.0, reveal, incoming);
    }
"""
