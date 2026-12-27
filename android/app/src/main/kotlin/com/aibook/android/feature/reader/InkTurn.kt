package com.aibook.android.feature.reader

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntSize
import com.aibook.android.core.data.prefs.InkOptions
import com.aibook.android.core.data.prefs.InkSetting
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.delay

private fun pigmentColor(paper: Color, choice: Int): Color {
    val dark = paper.luminance() < 0.2f
    val ink = when (choice) {
        1 -> Color(0xff151618)
        2 -> Color(0xff164947)
        3 -> Color(0xff593626)
        4 -> Color(0xffae3426)
        else -> when {
            dark -> Color(0xffaeb7c5)
            paper.green > paper.red -> Color(0xff1c4540)
            paper.red - paper.blue > 0.06f -> Color(0xff44291e)
            else -> Color(0xff191b20)
        }
    }
    return if (dark && choice != 0) lerp(ink, Color(0xffbec6d1), 0.35f) else ink
}

@Composable
internal fun InkContact(origin: Offset, paper: Color, options: InkOptions) {
    val growth = remember(origin) { Animatable(0f) }
    LaunchedEffect(growth) {
        growth.animateTo(1f, tween(180))
    }
    val ink = pigmentColor(paper, options[InkSetting.COLOR])
    Canvas(Modifier.fillMaxSize()) {
        val radius = (3f + 12f * growth.value).dp.toPx()
        val wash = ink.copy(alpha = options[InkSetting.DENSITY] / 100f)
        drawCircle(
            brush = Brush.radialGradient(
                0f to wash,
                0.46f to wash.copy(alpha = wash.alpha * 0.8f),
                1f to Color.Transparent,
                center = origin,
                radius = radius
            ),
            radius = radius,
            center = origin
        )
    }
}

private class InkMask(val width: Int, val height: Int) {
    private val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val image = bitmap.asImageBitmap()

    fun upload(pixels: IntArray) {
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
    }
}

private class InkBuffers(val field: InkField) {
    val reveal = InkMask(field.width, field.height)
    val bleed = InkMask(field.width, field.height)
    val pigment = InkMask(field.width, field.height)
    private var lastFrame: Any? = null
    private var lastHold = -1f

    fun update(frame: Any, hold: Float, draw: InkField.() -> Unit) {
        if (lastFrame === frame && lastHold == hold) return
        field.draw()
        reveal.upload(field.reveal)
        bleed.upload(field.bleed)
        pigment.upload(field.pigment)
        lastFrame = frame
        lastHold = hold
    }
}

@Composable
internal fun InkTransition(
    width: Float,
    height: Float,
    origin: Offset,
    turn: Float,
    paper: Color,
    options: InkOptions,
    bend: Float,
    speed: Float,
    pages: @Composable (Modifier, Modifier) -> Unit
) {
    val direction = if (turn < 0f) 1f else -1f
    val scale = 288f / maxOf(width, height, 1f)
    val seed = remember { Random.nextInt() }
    val buffers = remember(width, height, origin, direction, options) {
        InkBuffers(
            InkField(
                (width * scale).roundToInt().coerceAtLeast(1),
                (height * scale).roundToInt().coerceAtLeast(1),
                origin.x * scale, origin.y * scale, direction, options, seed
            )
        )
    }
    val hold = remember { mutableFloatStateOf(0f) }
    // Cap seepage at a narrow fringe. A stationary finger must never turn the page.
    LaunchedEffect(turn) {
        // Let the advancing front catch up with the wet edge without snapping it back.
        val residual = hold.floatValue * 0.9f
        hold.floatValue = residual
        delay(90)
        val start = withFrameNanos { it }
        while (hold.floatValue < 1f) {
            hold.floatValue = withFrameNanos {
                (residual + (it - start) / 950_000_000f).coerceAtMost(1f)
            }
        }
    }
    val color = pigmentColor(paper, options[InkSetting.COLOR]).toArgb()
    val frame = Any()
    val update = {
        val amount = hold.floatValue
        buffers.update(frame, amount) {
            render(abs(turn), amount, bend, speed, color)
        }
    }
    val dark = paper.luminance() < 0.2f
    pages(
        inkPage(buffers, false, dark, direction, update),
        inkPage(buffers, true, dark, direction, update)
    )
}

@Composable
private fun inkPage(
    buffers: InkBuffers,
    incoming: Boolean,
    dark: Boolean,
    direction: Float,
    update: () -> Unit
): Modifier {
    val page = rememberGraphicsLayer()
    val paint = remember(dark) {
        Paint().apply { blendMode = if (dark) BlendMode.Lighten else BlendMode.Darken }
    }
    val layer = if (incoming) Modifier.graphicsLayer {
        compositingStrategy = CompositingStrategy.Offscreen
    } else Modifier
    return layer.drawWithContent {
        update()
        val target = IntSize(size.width.roundToInt(), size.height.roundToInt())
        page.record { this@drawWithContent.drawContent() }
        drawLayer(page)

        // Spread the actual glyph edges only inside the wet band, never the settled text.
        drawContext.canvas.saveLayer(Rect(Offset.Zero, size), paint)
        try {
            val amount = if (incoming) -0.75f else 1.15f
            translate(direction * amount * density, amount * 0.45f * density) { drawLayer(page) }
            drawImage(buffers.bleed.image, dstSize = target, blendMode = BlendMode.DstIn)
        } finally {
            drawContext.canvas.restore()
        }
        if (incoming) {
            drawImage(buffers.reveal.image, dstSize = target, blendMode = BlendMode.DstIn)
            drawImage(buffers.pigment.image, dstSize = target)
        }
    }
}
