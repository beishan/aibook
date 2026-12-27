package com.aibook.android.feature.reader

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntSize
import com.aibook.android.core.data.prefs.MistOptions
import kotlin.math.roundToInt

private class MistBuffers(width: Int, height: Int) {
    val field = MistField(width, height)
    private val mask = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    private val cloud = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val reveal = mask.asImageBitmap()
    val haze = cloud.asImageBitmap()

    fun upload() {
        mask.setPixels(field.reveal, 0, field.width, 0, 0, field.width, field.height)
        cloud.setPixels(field.fog, 0, field.width, 0, 0, field.width, field.height)
    }
}

@Composable
internal fun mistLayer(
    width: Float,
    height: Float,
    origin: Offset,
    turn: Float,
    paper: Color,
    options: MistOptions
): Modifier {
    val scale = 176f / maxOf(width, height, 1f)
    val buffers = remember(width, height) {
        MistBuffers((width * scale).roundToInt().coerceAtLeast(1), (height * scale).roundToInt().coerceAtLeast(1))
    }
    val night = paper.luminance() < 0.2f
    val shadow = lerp(paper, Color(0xFF243044), if (night) 0.52f else 0.19f).toArgb()
    val light = lerp(paper, if (night) Color(0xFF63748D) else Color.White, 0.62f).toArgb()
    val elapsed = remember { mutableFloatStateOf(0f) }

    // Read time only during drawing. Holding the page still never advances the pager.
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        var previous = start
        while (true) {
            val now = withFrameNanos { it }
            if (now - previous >= 32_000_000L) {
                elapsed.floatValue = (now - start) / 1_000_000_000f
                previous = now
            }
        }
    }

    return Modifier.graphicsLayer {
        compositingStrategy = CompositingStrategy.Offscreen
    }.drawWithContent {
        drawContent()
        buffers.field.render(
            origin.x * scale, origin.y * scale, turn, elapsed.floatValue,
            options, shadow, light
        )
        buffers.upload()
        val target = IntSize(size.width.roundToInt(), size.height.roundToInt())
        drawImage(
            image = buffers.reveal,
            dstSize = target,
            blendMode = BlendMode.DstIn,
            filterQuality = FilterQuality.Low
        )
        drawImage(image = buffers.haze, dstSize = target, filterQuality = FilterQuality.Low)
    }
}
