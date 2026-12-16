package com.aibook.android.ui.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

internal data class FloatingNavigationItem(val label: String, val icon: ImageVector)

@Composable
internal fun FloatingBottomNavigation(
    items: List<FloatingNavigationItem>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit
) {
    if (items.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val light = colors.surface.luminance() > 0.5f
    val highlight = Color.White.copy(alpha = if (light) 0.92f else 0.20f)
    val rim = Brush.verticalGradient(
        listOf(highlight, colors.outline.copy(alpha = if (light) 0.25f else 0.40f))
    )
    val glass = Brush.verticalGradient(
        listOf(
            lerp(colors.surface, Color.White, if (light) 0.62f else 0.13f).copy(alpha = 0.91f),
            colors.surface.copy(alpha = 0.79f),
            colors.surfaceVariant.copy(alpha = 0.91f)
        )
    )
    val lens = Brush.verticalGradient(
        listOf(
            lerp(colors.primaryContainer, Color.White, if (light) 0.55f else 0.14f),
            colors.primaryContainer.copy(alpha = 0.84f),
            colors.primaryContainer
        )
    )
    val select by rememberUpdatedState(onSelected)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    Box(
        modifier = Modifier.fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth()
                .shadow(7.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.20f),
                    spotColor = Color.Black.copy(alpha = 0.24f))
                .clip(CircleShape)
                .background(glass)
                .border(1.dp, rim, CircleShape)
                .padding(4.dp)
                .height(54.dp)
                .selectableGroup()
        ) {
            val slot = maxWidth / items.size
            var dragPosition by remember(items.size, rtl) { mutableStateOf<Float?>(null) }
            val position = dragPosition ?: selectedIndex.coerceIn(items.indices).toFloat()
            val offset by animateDpAsState(
                targetValue = slot * position,
                animationSpec = if (dragPosition != null) snap() else spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "floatingNavigationLens"
            )
            Box(
                modifier = Modifier.fillMaxSize().pointerInput(items.size, rtl) {
                    fun positionFor(x: Float): Float {
                        val logicalX = if (rtl) size.width - x else x
                        return (logicalX / size.width * items.size - 0.5f)
                            .coerceIn(0f, items.lastIndex.toFloat())
                    }
                    detectHorizontalDragGestures(
                        onDragStart = { dragPosition = positionFor(it.x) },
                        onDragCancel = { dragPosition = null },
                        onDragEnd = {
                            val target = dragPosition?.roundToInt()
                            dragPosition = null
                            if (target != null) select(target)
                        }
                    ) { change, _ ->
                        change.consume()
                        dragPosition = positionFor(change.position.x)
                    }
                }
            ) {
                if (selectedIndex in items.indices || dragPosition != null) {
                    Box(
                        Modifier.align(Alignment.CenterStart)
                            .offset(x = offset)
                            .width(slot)
                            .fillMaxHeight()
                            .padding(horizontal = 1.dp)
                            .background(lens, CircleShape)
                            .border(1.dp, highlight, CircleShape)
                    )
                }
                Row(Modifier.fillMaxSize()) {
                    items.forEachIndexed { index, item ->
                        val interaction = remember { MutableInteractionSource() }
                        val focused by interaction.collectIsFocusedAsState()
                        val selected = selectedIndex == index
                        val tinted = (dragPosition?.roundToInt() ?: selectedIndex) == index
                        val tint by animateColorAsState(
                            if (tinted) colors.onPrimaryContainer else colors.onSurface,
                            label = "floatingNavigationIcon"
                        )
                        Column(
                            modifier = Modifier.weight(1f).fillMaxHeight()
                                .then(if (focused) Modifier.border(1.dp, colors.primary, CircleShape) else Modifier)
                                .selectable(
                                    selected = selected,
                                    role = Role.Tab,
                                    interactionSource = interaction,
                                    indication = null,
                                    onClick = { select(index) }
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
                        ) {
                            Icon(item.icon, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
                            Text(
                                item.label,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 1.dp),
                                color = tint,
                                textAlign = TextAlign.Center,
                                fontWeight = if (tinted) FontWeight.SemiBold else FontWeight.Normal,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
