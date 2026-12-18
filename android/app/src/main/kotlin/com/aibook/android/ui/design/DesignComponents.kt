package com.aibook.android.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage

/** Apply inside the scroll container, or to the fixed header when only the body scrolls. */
@Composable
internal fun Modifier.statusBarContentPadding(): Modifier =
    padding(top = LocalFloatingBarContentPadding.current.calculateTopPadding())

@Composable
fun DesignPage(
    title: String,
    modifier: Modifier = Modifier,
    centerTitle: Boolean = false,
    navigation: @Composable RowScope.() -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    compactHeader: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val topPadding = when {
        title.isEmpty() -> 0.dp
        compactHeader -> DesignTokens.Space4
        else -> DesignTokens.Space16
    }
    val headerTopPadding = if (compactHeader) 0.dp else DesignTokens.Space8
    val headerBottomPadding = if (compactHeader) DesignTokens.Space4 else DesignTokens.Space16
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.background)
            .statusBarContentPadding()
            .padding(horizontal = DesignTokens.PagePadding, vertical = topPadding)
    ) {
        if (title.isNotEmpty()) {
            if (centerTitle) {
                Box(Modifier.fillMaxWidth().padding(top = headerTopPadding, bottom = headerBottomPadding)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, content = navigation)
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), content = actions)
                    }
                    Text(
                        text = title,
                        modifier = Modifier.align(Alignment.Center),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = headerTopPadding, bottom = headerBottomPadding),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, content = navigation)
                    Text(
                        text = title,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), content = actions)
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), content = actions)
            }
        }
        content()
    }
}

@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    contentPadding: Dp = DesignTokens.Space16,
    elevation: Dp = DesignTokens.SoftShadow,
    content: @Composable ColumnScope.() -> Unit
) {
    val containerColor = if (color == Color.Unspecified) MaterialTheme.colorScheme.surface else color
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(DesignTokens.CardRadius),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = elevation)
    ) {
        Column(Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun SectionHeader(title: String, trailing: String? = null, onTrailingClick: (() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        trailing?.let {
            Text(
                it,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge,
                modifier = if (onTrailingClick != null) Modifier.clickable(onClick = onTrailingClick) else Modifier
            )
        }
    }
}

@Composable
fun BookCover(
    title: String,
    modifier: Modifier = Modifier,
    width: Dp? = 88.dp,
    height: Dp = 128.dp,
    imageUri: String? = null,
    brush: Brush = Brush.verticalGradient(listOf(Color(0xFF28323A), Color(0xFF0F1418))),
    placeholderTitleMaxLength: Int = 6,
    placeholderMaxLines: Int = 3,
    placeholderTextStyle: TextStyle? = null
) {
    val context = LocalContext.current
    val configuredRadius = context.getSharedPreferences("appearance_settings", android.content.Context.MODE_PRIVATE)
        .getFloat("cover_radius", DesignTokens.RadiusSmall.value)
        .coerceIn(0f, DesignTokens.RadiusLarge.value)
        .dp
    val sizeModifier = if (width != null) Modifier.size(width, height) else Modifier.fillMaxWidth().height(height)

    if (!imageUri.isNullOrBlank()) {
        AsyncImage(
            model = imageUri,
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .then(sizeModifier)
                .clip(RoundedCornerShape(configuredRadius))
                .background(brush, RoundedCornerShape(configuredRadius))
        )
        return
    }

    Box(
        modifier = modifier
            .then(sizeModifier)
            .background(brush, RoundedCornerShape(configuredRadius))
            .padding(10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title.take(placeholderTitleMaxLength),
            color = Color.White,
            style = placeholderTextStyle ?: MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = placeholderMaxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
internal fun BookCardTitle(
    title: String,
    fontWeight: FontWeight = FontWeight.Bold,
    style: TextStyle = MaterialTheme.typography.bodyLarge
) {
    Text(
        text = title.replace('\n', ' ').replace('\r', ' '),
        modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE),
        fontWeight = if (LocalColdWhiteTheme.current) FontWeight.Normal else fontWeight,
        style = style,
        maxLines = 1,
        softWrap = false
    )
}

@Composable
internal fun BoxScope.BookCoverLabels(
    author: String?,
    format: String?,
    category: String? = null,
    leadingBadge: (@Composable () -> Unit)? = null,
    trailingBadge: (@Composable () -> Unit)? = null
) {
    val authorLabel = author?.trim()?.takeIf { it.isNotEmpty() && it != "未知作者" }
    val formatLabel = format?.trim()?.takeIf(String::isNotEmpty)
    val categoryLabel = category?.trim()?.takeIf { it.isNotEmpty() && !it.equals(formatLabel, ignoreCase = true) }

    if (authorLabel != null || leadingBadge != null || trailingBadge != null) {
        Row(
            modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            leadingBadge?.invoke()
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                authorLabel?.let { BookCoverLabel(it) }
            }
            trailingBadge?.invoke()
        }
    }
    if (formatLabel != null || categoryLabel != null) {
        Column(
            modifier = Modifier.align(Alignment.BottomStart).padding(4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            formatLabel?.let {
                val label = if (it.equals("STRUCTURED", ignoreCase = true) || it == "结构化章节") "S" else it
                BookCoverLabel(label)
            }
            categoryLabel?.let { BookCoverLabel(it) }
        }
    }
}

@Composable
private fun BookCoverLabel(text: String) {
    Text(
        text = text,
        modifier = Modifier
            .background(Color.Black.copy(alpha = 0.78f), RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp),
        color = Color.White,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
fun SourceBadge(text: String, source: String = text) {
    val color = when {
        source.equals("OPDS", ignoreCase = true) -> DesignTokens.OpdsGreen
        source.equals("云端", ignoreCase = true) || source.equals("后端", ignoreCase = true) || source.equals("远程", ignoreCase = true) -> DesignTokens.Warning
        else -> DesignTokens.Accent
    }
    Surface(
        color = color.copy(alpha = 0.12f),
        contentColor = color,
        shape = RoundedCornerShape(DesignTokens.RadiusSmall)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun CoverSourceBadge(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        color = Color.White,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Medium
    )
}

@Composable
fun WarmProgress(progress: Float, modifier: Modifier = Modifier) {
    LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = modifier.height(5.dp),
        color = DesignTokens.Accent,
        trackColor = DesignTokens.Hairline,
        gapSize = 0.dp,
        drawStopIndicator = {}
    )
}

@Composable
fun SpacerSmall() {
    Spacer(Modifier.height(8.dp))
}
