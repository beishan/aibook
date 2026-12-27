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
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

// Keep the wave front close to a constant speed across the middle of the page.
private val rippleEasing = CubicBezierEasing(0.25f, 0.16f, 0.75f, 0.88f)
internal val rippleTurnSpec = tween<Float>(durationMillis = 1100, easing = rippleEasing)
internal val rippleReleaseSpec = tween<Float>(durationMillis = 700, easing = rippleEasing)

internal data class RippleFrame(
    val x: Float,
    val y: Float,
    val radius: Float,
    val spacing: Float,
    val strength: Float
)

internal fun rippleFrame(
    width: Float,
    height: Float,
    originX: Float,
    originY: Float,
    turn: Float
): RippleFrame {
    val progress = abs(turn).coerceIn(0f, 1f)
    // Shift the expanding circle slightly towards the destination.
    val drift = -width * 0.18f * turn.coerceIn(-1f, 1f)
    val x = originX + drift
    val spacing = minOf(width, height) * 0.075f
    val endX = originX - (if (turn < 0) -1 else 1) * width * 0.18f
    val distance = hypot(max(abs(endX), abs(width - endX)), max(originY, height - originY))
    return RippleFrame(
        x, originY,
        (distance + spacing * 4f) * progress,
        spacing,
        minOf(progress * 12f, (1f - progress) * 5f, 1f)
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
        repeat(4) { index ->
            val ring = radius - frame.spacing * (index + 0.5f)
            if (ring > 0f) {
                val alpha = frame.strength * (4 - index) * 0.024f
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
        shader.setFloatUniform("strength", frame.strength)
        shader.setFloatUniform("incoming", if (incoming) 1f else 0f)
        renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "page").asComposeRenderEffect()
    }

private const val WAVE = """
    uniform shader page;
    uniform float2 center;
    uniform float radius;
    uniform float spacing;
    uniform float strength;
    uniform float incoming;

    half4 main(float2 p) {
        float2 delta = p - center;
        float dist = length(delta);
        float phase = (radius - dist) / spacing;
        float reveal = smoothstep(0.0, 1.0, phase);
        float envelope = smoothstep(0.0, 0.45, phase)
            * (1.0 - smoothstep(0.5, 4.0, phase)) * strength;
        float wave = sin(phase * 6.2831853) * envelope;
        float2 offset = delta / max(dist, 1.0) * wave * 2.3;
        half4 pixel = page.eval(p + offset);
        pixel.rgb = mix(pixel.rgb, half3(1.0), max(wave, 0.0) * 0.12);
        pixel.rgb *= 1.0 + min(wave, 0.0) * 0.065;
        return pixel * mix(1.0, reveal, incoming);
    }
"""
