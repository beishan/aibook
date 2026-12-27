package com.aibook.android.feature.reader

import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.aibook.android.core.model.ReadingBackdrop
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

private val chapterPrefix = Regex("""^(第[^\s]{1,12}?[章节回卷部篇])\s*(.+)$""")

internal fun headingText(title: String) = buildAnnotatedString {
    val match = chapterPrefix.matchEntire(title.trim())
    if (match == null) {
        append(title)
    } else {
        withStyle(SpanStyle(fontSize = 13.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Medium)) {
            append("—  " + match.groupValues[1] + "  —")
        }
        append('\n')
        append(match.groupValues[2])
    }
}

internal fun headingStyle(family: FontFamily) = TextStyle(
    fontSize = 27.sp,
    lineHeight = 36.sp,
    fontFamily = family,
    fontWeight = FontWeight.Bold,
    textAlign = TextAlign.Center
)

@Composable
internal fun ChapterHeading(
    title: String,
    style: TextStyle,
    color: Color,
    minimum: Dp,
    backdrop: ReadingBackdrop
) {
    val scene = backdrop.scene
    val frame = Modifier.fillMaxWidth().heightIn(min = minimum)
    Box(
        if (scene == null && backdrop.photoId == null) frame.defaultHills(color) else frame,
        contentAlignment = Alignment.Center
    ) {
        if (scene != null) {
            Image(
                painterResource(scene.art), null,
                modifier = Modifier.align(Alignment.BottomCenter)
                    .widthIn(max = minimum * 2.48f)
                    .fillMaxWidth()
                    .height(minimum),
                contentScale = ContentScale.Crop,
                alignment = Alignment.BottomCenter,
                alpha = backdrop.opacity / 100f
            )
        }
        Text(remember(title) { headingText(title) }, style = style, color = color)
    }
}

private fun Modifier.defaultHills(color: Color) = drawWithCache {
    val w = size.width
    val h = size.height
    val ink = if (color.luminance() > 0.45f) Color(0xFF96B8AE) else Color(0xFF395F58)
    val random = Random(27)
    val ridges = List(5) { layer ->
        Path().apply {
            moveTo(0f, h)
            for (i in 0..360) {
                val x = i / 360f
                val peak = abs(x - 0.5f) * (1.15f - layer * 0.21f)
                val detail = sin(i / 18f + layer * 2) * 0.04f +
                    sin(i / 6f + layer) * 0.02f + random.nextFloat() * 0.038f
                lineTo(x * w, (0.84f + layer * 0.023f - peak + detail) * h)
            }
            lineTo(w, h)
            close()
        }
    }
    val wash = Brush.verticalGradient(0f to ink, 0.85f to ink.copy(alpha = 0.5f), 1f to Color.Transparent)
    onDrawBehind {
        drawCircle(Color(0xBFD07850), minOf(h * 0.09f, 13.dp.toPx()), Offset(w * 0.79f, h * 0.32f))
        ridges.forEachIndexed { index, path -> drawPath(path, wash, alpha = 0.16f + index * 0.08f) }
    }
}
