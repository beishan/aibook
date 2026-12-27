package com.aibook.android.ui.design

import androidx.compose.animation.core.animateDpAsState
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp

@Composable
fun SlidingSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    icons: List<ImageVector>? = null,
    indicatorColor: Color = MaterialTheme.colorScheme.primaryContainer,
    height: Dp = 44.dp
) {
    if (options.isEmpty()) return
    val shape = RoundedCornerShape(24.dp)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .height(height)
            .padding(3.dp)
    ) {
        val segmentWidth = maxWidth / options.size
        val indicatorOffset by animateDpAsState(
            targetValue = segmentWidth * selectedIndex.coerceIn(options.indices),
            animationSpec = tween(durationMillis = 220),
            label = "segmentedIndicator"
        )
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .background(indicatorColor, RoundedCornerShape(22.dp))
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, label ->
                var focused by remember { mutableStateOf(false) }
                val selected = index == selectedIndex
                val color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight()
                        .semantics {
                            this.selected = selected
                            role = Role.Tab
                        }
                        .onFocusChanged { focused = it.isFocused }
                        .then(
                            if (focused) Modifier.border(
                                1.dp,
                                MaterialTheme.colorScheme.primary,
                                RoundedCornerShape(22.dp)
                            ) else Modifier
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelected(index) },
                    contentAlignment = Alignment.Center
                ) {
                    val icon = icons?.getOrNull(index)
                    if (icon != null) {
                        Icon(icon, contentDescription = label, modifier = Modifier.size(20.dp), tint = color)
                    } else {
                        Text(
                            text = label,
                            color = color,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            style = MaterialTheme.typography.labelLarge,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BookLayoutSwitch(
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    allowFourColumns: Boolean = false,
    compact: Boolean = false
) {
    if (allowFourColumns) {
        val modes = listOf(0, 2, 1)
        SlidingSegmentedControl(
            options = listOf("三列卡片", "四列卡片", "列表"),
            selectedIndex = modes.indexOf(selectedIndex).coerceAtLeast(0),
            onSelected = { onSelected(modes[it]) },
            modifier = modifier.width(if (compact) 96.dp else 126.dp),
            icons = listOf(Icons.Default.GridView, Icons.Default.GridOn, Icons.AutoMirrored.Filled.ViewList),
            height = if (compact) 32.dp else 44.dp
        )
        return
    }
    SlidingSegmentedControl(
        options = listOf("网格", "列表"),
        selectedIndex = selectedIndex,
        onSelected = onSelected,
        modifier = modifier.width(90.dp),
        icons = listOf(Icons.Default.GridView, Icons.AutoMirrored.Filled.ViewList)
    )
}

@Composable
internal fun ExpandableBookLayoutSwitch(
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    buttonContainerColor: Color = MaterialTheme.colorScheme.surfaceVariant
) {
    var expanded by remember { mutableStateOf(false) }
    BackHandler(expanded) { expanded = false }
    Box(modifier, contentAlignment = Alignment.CenterEnd) {
        if (expanded) {
            BookLayoutSwitch(
                selectedIndex = selectedIndex,
                onSelected = {
                    onSelected(it)
                    expanded = false
                },
                allowFourColumns = true,
                compact = true
            )
        } else {
            IconButton(
                onClick = { expanded = true },
                modifier = Modifier.size(32.dp)
                    .background(buttonContainerColor, CircleShape)
            ) {
                val icon = when (selectedIndex) {
                    1 -> Icons.AutoMirrored.Filled.ViewList
                    2 -> Icons.Default.GridOn
                    else -> Icons.Default.GridView
                }
                Icon(icon, contentDescription = "切换书籍视图", modifier = Modifier.size(20.dp))
            }
        }
    }
}

internal fun bookLayoutColumns(mode: Int): Int = when (mode) {
    1 -> 1
    2 -> 4
    else -> 3
}
