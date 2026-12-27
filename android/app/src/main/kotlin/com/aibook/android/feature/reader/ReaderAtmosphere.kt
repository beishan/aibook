package com.aibook.android.feature.reader

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil3.compose.AsyncImage
import com.aibook.android.R
import com.aibook.android.core.model.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.*
import kotlin.random.Random

internal val ReadingScene.art: Int get() = when (this) {
    ReadingScene.JIANGNAN -> R.drawable.reading_rain
    ReadingScene.MOON -> R.drawable.reading_moon
    ReadingScene.AUTUMN -> R.drawable.reading_autumn
    ReadingScene.CLOUDS -> R.drawable.reading_mist
    ReadingScene.WINTER -> R.drawable.reading_snow
    ReadingScene.SPRING -> R.drawable.reading_spring
}

internal fun rgbColor(rgb: Int) = Color(rgb or 0xff000000.toInt())

internal fun readingPaper(settings: ReaderSettings): ReaderPalette {
    val b = settings.backdrop
    val standard = readerColors(settings.theme)
    val scene = b.scene?.takeIf { it.theme == settings.theme }
    val paper = (b.paper ?: scene?.paper)?.let(::rgbColor) ?: standard.background
    val auto = when {
        b.paper != null -> if (paper.luminance() > 0.18f) Color(0xff15201d) else Color(0xfffff7e7)
        scene != null -> rgbColor(scene.ink)
        else -> standard.foreground
    }
    return standard.copy(
        background = paper,
        foreground = b.ink?.let(::rgbColor) ?: auto
    )
}

@Composable
internal fun PhotoPaper(
    id: String,
    vm: ReaderViewModel,
    backdrop: ReadingBackdrop,
    modifier: Modifier,
    thumbnail: Boolean = false
) {
    val uri by remember(id, vm) { vm.photoUri(id) }.collectAsState(initial = null)
    var failed by remember(uri) { mutableStateOf(false) }
    Box(modifier, contentAlignment = Alignment.Center) {
        if (uri != null && !failed) {
            AsyncImage(
                model = uri,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                alpha = backdrop.opacity / 100f * if (backdrop.protectText && !thumbnail) 0.32f else 1f,
                contentScale = ContentScale.Crop,
                onError = { failed = true }
            )
        } else if (thumbnail) {
            androidx.compose.material3.Text("重新选图", color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
internal fun PagePaper(settings: ReaderSettings, vm: ReaderViewModel) {
    val backdrop = settings.backdrop
    backdrop.photoId?.let { PhotoPaper(it, vm, backdrop, Modifier.fillMaxSize()) }
    backdrop.scene?.let { scene ->
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Image(
                painterResource(scene.art), null,
                modifier = Modifier.fillMaxWidth().height(130.dp),
                contentScale = ContentScale.FillBounds,
                alpha = backdrop.opacity * 0.0015f
            )
        }
    }
}

private data class Particle(val x: Float, val y: Float, val depth: Float, val phase: Float)

private val particles = Random(758).run {
    List(WeatherTouch.MAX_PARTICLES) { Particle(nextFloat(), nextFloat(), nextFloat(), nextFloat() * 6.28f) }
}

private val leaf = Path().apply {
    moveTo(0f, 7f)
    lineTo(-4f, 0f)
    lineTo(-6f, -5f)
    lineTo(-1f, -4f)
    lineTo(0f, -9f)
    lineTo(2f, -4f)
    lineTo(6f, -5f)
    lineTo(3f, 0f)
    close()
}

private val petal = Path().apply {
    moveTo(0f, 5f)
    quadraticTo(-7f, -2f, -1f, -5f)
    lineTo(0f, -3f)
    lineTo(2f, -5f)
    quadraticTo(6f, -2f, 0f, 5f)
    close()
}

// Draw-only state updates keep the page measurement and the pointer input tree out of the frame loop.
@Composable
internal fun ReaderWeather(settings: ReaderSettings, touch: WeatherTouch?, modifier: Modifier) {
    val b = settings.backdrop
    if (!b.animated) return
    val night = readingPaper(settings).background.luminance() < 0.18f
    val owner = LocalLifecycleOwner.current
    val seconds = remember(b.motion) { mutableFloatStateOf(0f) }
    val speed = when (b.speed) { 0 -> 0.55f; 1 -> 1f; else -> 1.7f }
    LaunchedEffect(owner, seconds, speed, touch) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val duration = coroutineContext[MotionDurationScale]
            var last = withFrameNanos { it }
            while (isActive) {
                if (duration?.scaleFactor == 0f) {
                    seconds.floatValue = 0f
                    delay(800)
                    continue
                }
                withFrameNanos { now ->
                    touch?.tick(now)
                    val pace = if (touch == null) 1f else 0.32f + 0.68f * touch.activity
                    seconds.floatValue += (now - last).coerceAtMost(80_000_000L) / 1e9f * speed * pace
                    last = now
                }
                delay(25)
            }
        }
    }
    val count = when (b.motion) {
        ReadingMotion.STILL -> 0
        ReadingMotion.RAIN -> WeatherTouch.MAX_PARTICLES
        ReadingMotion.FOG -> 14
        ReadingMotion.LEAVES -> 32
        ReadingMotion.PETALS -> 44
        ReadingMotion.SNOW -> 135
        ReadingMotion.FIREFLIES -> 54
    }
    val strength = b.strength / 100f
    val glow = remember { Brush.radialGradient(listOf(Color(0xffffed92), Color.Transparent), Offset.Zero, 14f) }
    val fog = remember(night) {
        Brush.radialGradient(listOf(if (night) Color(0xff95abba) else Color.White, Color.Transparent), Offset.Zero, 148f)
    }
    val trailFog = remember(night) {
        val tint = if (night) Color(0xffb6cad6) else Color(0xff82a3ab)
        Brush.radialGradient(listOf(tint, Color.Transparent), Offset.Zero, 148f)
    }
    Canvas(modifier) {
        val time = seconds.floatValue
        if (time == 0f || size.minDimension <= 0f) return@Canvas
        val w = size.width / density
        val h = size.height / density
        scale(density, pivot = Offset.Zero) {
            repeat((count * sqrt(strength)).roundToInt()) { i ->
                val p = particles[i]
                val z = p.depth
                val a = p.phase
                var x = w * p.x
                var y = h * p.y
                when (b.motion) {
                    ReadingMotion.RAIN -> {
                        y = (y + time * (136 + 156 * z)) % h
                        x = (x + w * 3 - y * 0.17f) % w
                    }
                    ReadingMotion.FOG -> {
                        x = (p.x * (w + 300) + time * (7 + 8 * z)) % (w + 300) - 150
                        val band = if (touch != null && i % 3 == 0) h else min(h, 245f)
                        y = p.y * band + cos(time * 0.5f + a) * 7
                    }
                    ReadingMotion.FIREFLIES -> {
                        x += sin(time * 0.6f + a) * 26
                        y += cos(time * 0.8f + a) * 19
                    }
                    else -> {
                        y = (y + time * (13 + z * 23)) % h
                        x = (x + w * 3 + sin(time * 0.77f + a) * 21 - y * 0.2f) % w
                    }
                }
                if (touch != null) {
                    val drift = touch.displacement(i, Offset(x, y), z)
                    x += drift.x
                    y += drift.y
                }
                val edge = min(min(x, w - x), min(y, h - y))
                val protection = if (b.protectText) 1f - ((edge - 10) / 40).coerceIn(0f, 1f) * 0.85f else 1f
                val alpha = protection * (0.18f + strength * 0.82f) * (0.35f + z * 0.65f)
                translate(x, y) {
                    when (b.motion) {
                        ReadingMotion.RAIN -> drawLine(
                            if (night) Color(0xffbbdcee) else Color(0xff366e79),
                            Offset.Zero, Offset(-1.6f - 2 * z + (touch?.gust ?: 0f) * 0.014f, 10 + 12 * z), 0.5f + z * 0.5f,
                            alpha = alpha * 0.55f
                        )
                        ReadingMotion.FOG -> scale(1f, 0.14f, Offset.Zero) {
                            drawCircle(fog, 148f, Offset.Zero, alpha = alpha * 0.6f)
                        }
                        ReadingMotion.FIREFLIES -> {
                            val pulse = alpha * (0.65f + sin(time * 2 + a) * 0.34f)
                            drawCircle(glow, 14f, Offset.Zero, alpha = pulse)
                            drawCircle(Color(0xfffff4ad), 1 + z, Offset.Zero, alpha = pulse)
                        }
                        ReadingMotion.SNOW -> drawCircle(Color.White, 1 + 2 * z, Offset.Zero, alpha)
                        ReadingMotion.PETALS, ReadingMotion.LEAVES -> rotate(time * 54 + a * 57, Offset.Zero) {
                            val blossom = b.motion == ReadingMotion.PETALS
                            val color = if (blossom) Color(0xffdf7f93)
                                else if (i % 2 == 0) Color(0xffc24616) else Color(0xffdc852b)
                            scale(0.5f + z, 0.6f + abs(sin(time + a)) * 0.5f, Offset.Zero) {
                                drawPath(if (blossom) petal else leaf, color, alpha)
                            }
                        }
                        ReadingMotion.STILL -> Unit
                    }
                }
            }
            if (touch != null) drawWeatherTrail(touch, b, night, glow, trailFog)
        }
    }
}

private fun DrawScope.drawWeatherTrail(
    touch: WeatherTouch,
    b: ReadingBackdrop,
    night: Boolean,
    glow: Brush,
    fog: Brush
) {
    val power = touch.power
    val amount = sqrt(b.strength / 100f) * (0.55f + power * 0.35f)
    val width = size.width / density
    val height = size.height / density
    for (mark in touch.trail) {
        val age = mark.age
        if (age >= 1.8f) continue
        val x = mark.origin.x
        val y = mark.origin.y
        val edge = min(min(x, width - x), min(y, height - y))
        val protection = if (b.protectText && edge > 24f) 0.46f else 1f
        val fade = (1f - age / 1.8f) * amount * protection
        val angle = mark.phase
        val reach = (1f - exp(-age * 4f)) * power
        translate(x, y) {
            when (b.motion) {
                ReadingMotion.RAIN -> scale(1f, 0.53f, Offset.Zero) {
                    repeat(3) { ring ->
                        val t = age - ring * 0.17f
                        if (t > 0f) {
                            val radius = (3f + t * (63 - ring * 6)) * power
                            drawCircle(
                                if (night) Color(0xff8ed6eb) else Color(0xff29776b),
                                radius, Offset.Zero, fade * 0.68f, style = Stroke(1.2f)
                            )
                            drawCircle(Color.White, radius + 1.5f, Offset.Zero, fade * 0.65f, style = Stroke(1f))
                        }
                    }
                }
                ReadingMotion.FOG -> {
                    val gap = (18f + 55f * sin(age * PI.toFloat() / 1.8f)) * power
                    for (side in -1..1 step 2) {
                        translate(side * gap, side * sin(angle) * 15f) {
                            scale(0.55f, 0.25f, Offset.Zero) {
                                drawCircle(fog, 148f, Offset.Zero, fade * 0.42f)
                            }
                        }
                    }
                }
                ReadingMotion.FIREFLIES, ReadingMotion.SNOW -> {
                    val snow = b.motion == ReadingMotion.SNOW
                    repeat(if (snow) 5 else 2) { i ->
                        val a = angle + i * 2.4f + age * (if (snow) 5f else 1.6f)
                        val r = 10f + (if (snow) 36f else 23f) * reach * (0.8f + 0.25f * cos(i + angle))
                        val pos = Offset(cos(a) * r, sin(a) * r + if (snow) age * 30f else 0f)
                        if (snow) {
                            drawCircle(Color(0xff8eb3cc), 2.6f, pos, fade)
                            drawCircle(Color.White, 2.1f, pos - Offset(0.3f, 0.4f), fade)
                        } else {
                            translate(pos.x, pos.y) {
                                drawCircle(glow, 14f, Offset.Zero, fade)
                                drawCircle(Color(0xfffff4ad), 1.9f, Offset.Zero, fade)
                            }
                        }
                    }
                }
                ReadingMotion.LEAVES, ReadingMotion.PETALS -> {
                    val blossom = b.motion == ReadingMotion.PETALS
                    val dx = (mark.drift.x * 0.14f + 25f * sin(angle + age * 3)) * reach
                    val dy = (mark.drift.y * 0.08f - 22f) * reach + age * 48
                    translate(dx, dy) {
                        rotate(angle * 57 + age * 145, Offset.Zero) {
                            drawPath(
                                if (blossom) petal else leaf,
                                if (blossom) Color(0xffd76881) else Color(0xffbd4816),
                                fade
                            )
                        }
                    }
                }
                ReadingMotion.STILL -> Unit
            }
        }
    }
}
