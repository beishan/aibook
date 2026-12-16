package com.aibook.android.ui.design

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

data class DetailInfoItem(
    val label: String,
    val value: String,
    val icon: ImageVector? = null,
    val onClick: (() -> Unit)? = null
)

@Composable
fun BookDetailTopBar(
    title: String? = null,
    favorite: Boolean,
    onBack: () -> Unit,
    onShare: () -> Unit,
    onFavorite: () -> Unit,
    onMore: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(52.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = DesignTokens.TextPrimary)
        }
        if (title != null) {
            Text(
                title,
                modifier = Modifier.weight(1f).padding(start = DesignTokens.Space8),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
        }
        IconButton(onClick = onShare) { Icon(Icons.Default.IosShare, contentDescription = "分享") }
        IconButton(onClick = onFavorite) {
            Icon(
                if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = if (favorite) "取消收藏" else "收藏",
                tint = if (favorite) DesignTokens.Accent else DesignTokens.TextPrimary
            )
        }
        IconButton(onClick = onMore) { Icon(Icons.Default.MoreVert, contentDescription = "更多") }
    }
}

@Composable
fun DetailPrimaryButton(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Text(
        text = label,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(
                if (enabled) DesignTokens.Accent else DesignTokens.Accent.copy(alpha = 0.42f),
                RoundedCornerShape(DesignTokens.RadiusMedium)
            )
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 15.dp),
        color = Color.White,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center
    )
}

@Composable
fun RowScope.DetailActionButton(
    icon: ImageVector,
    label: String,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.weight(1f).height(64.dp),
        shape = RoundedCornerShape(DesignTokens.RadiusMedium),
        color = DesignTokens.CardBackground,
        border = BorderStroke(1.dp, DesignTokens.Hairline)
    ) {
        Row(
            modifier = Modifier
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick
                )
                .padding(horizontal = DesignTokens.Space8),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = if (selected) DesignTokens.Accent else DesignTokens.TextPrimary)
            Text(
                label,
                modifier = Modifier.padding(start = DesignTokens.Space8),
                color = DesignTokens.TextPrimary,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
fun DetailIntroduction(
    text: String,
    card: Boolean = false
) {
    val content: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Space12)) {
            Text("简介", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(text, color = DesignTokens.TextPrimary, style = MaterialTheme.typography.bodyLarge)
        }
    }
    if (card) {
        SoftCard(color = DesignTokens.CardBackground) { content() }
    } else {
        content()
    }
}

@Composable
fun DetailInfoCard(
    items: List<DetailInfoItem>,
    title: String = "书籍信息"
) {
    SoftCard(color = DesignTokens.CardBackground) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Column(Modifier.padding(top = DesignTokens.Space8)) {
            items.forEachIndexed { index, item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            enabled = item.onClick != null,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { item.onClick?.invoke() }
                        .padding(vertical = 13.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Space8),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item.icon?.let {
                            Icon(
                                imageVector = it,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = DesignTokens.TextPrimary
                            )
                        }
                        Text(item.label, color = DesignTokens.SoftText)
                    }
                    Text(
                        item.value,
                        modifier = Modifier.weight(1f).padding(start = DesignTokens.Space16),
                        textAlign = TextAlign.End,
                        color = DesignTokens.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (index != items.lastIndex) HorizontalDivider(color = DesignTokens.Hairline)
            }
        }
    }
}

@Composable
fun DetailTag(text: String) {
    Text(
        text,
        modifier = Modifier
            .border(1.dp, DesignTokens.Hairline, RoundedCornerShape(DesignTokens.RadiusMedium))
            .background(DesignTokens.WarmCard.copy(alpha = 0.42f), RoundedCornerShape(DesignTokens.RadiusMedium))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        color = DesignTokens.TextPrimary,
        style = MaterialTheme.typography.bodyMedium
    )
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun BookDetailHero(
    title: String,
    author: String?,
    coverUrl: String?,
    category: String?,
    tags: List<String>? = null
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(Brush.linearGradient(listOf(colors.primaryContainer.copy(alpha = 0.55f), colors.surface)), shape)
            .border(1.dp, colors.outlineVariant, shape)
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BookCover(title, width = 106.dp, height = 159.dp, imageUri = coverUrl)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(author?.takeIf(String::isNotBlank) ?: "未知作者", color = colors.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("分类", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                Text(category?.takeIf(String::isNotBlank) ?: "未分类", style = MaterialTheme.typography.bodySmall)
            }
            tags?.let {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("标签", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (it.isEmpty()) Text("暂无标签", style = MaterialTheme.typography.bodySmall)
                        else it.forEach { tag -> DetailTag(tag) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun BookDetailDock(
    secondaryLabel: String,
    primaryLabel: String,
    onSecondary: () -> Unit,
    onPrimary: () -> Unit,
    secondaryEnabled: Boolean = true,
    primaryEnabled: Boolean = true
) {
    val shape = RoundedCornerShape(12.dp)
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = DesignTokens.PagePadding, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onSecondary,
                    enabled = secondaryEnabled,
                    shape = shape,
                    contentPadding = PaddingValues(horizontal = 6.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) { Text(secondaryLabel, textAlign = TextAlign.Center) }
                Button(
                    onClick = onPrimary,
                    enabled = primaryEnabled,
                    shape = shape,
                    modifier = Modifier.weight(1.45f).heightIn(min = 48.dp)
                ) { Text(primaryLabel, textAlign = TextAlign.Center) }
            }
        }
    }
}
