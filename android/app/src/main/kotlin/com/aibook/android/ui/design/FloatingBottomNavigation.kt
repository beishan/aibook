package com.aibook.android.ui.design

import android.os.Build
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.State
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

internal val LocalFloatingBarContentPadding = staticCompositionLocalOf { PaddingValues() }

internal data class FloatingNavigationItem(val label: String, val icon: ImageVector? = null)

private val compactNavigationItemHeight = 48.dp
private val compactNavigationInnerPadding = 2.dp
internal val compactFloatingNavigationHeight = compactNavigationItemHeight

@Composable
internal fun FloatingBottomNavigation(
    items: List<FloatingNavigationItem>,
    selectedIndex: Int,
    pageLayer: GraphicsLayer,
    pagePosition: State<Offset>,
    onSelected: (Int) -> Unit
) {
    FloatingGlassNavigation(
        items = items,
        selectedIndex = selectedIndex,
        pageLayer = pageLayer,
        pagePosition = pagePosition,
        onSelected = onSelected,
        modifier = Modifier.windowInsetsPadding(
            WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
        )
    )
}

@Composable
internal fun FloatingGlassNavigation(
    items: List<FloatingNavigationItem>,
    selectedIndex: Int,
    pageLayer: GraphicsLayer,
    pagePosition: State<Offset>,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    if (items.isEmpty()) return
    val coldWhite = LocalColdWhiteTheme.current
    val colors = MaterialTheme.colorScheme
    val light = colors.surface.luminance() > 0.5f
    val itemHeight = if (compact) compactNavigationItemHeight else 49.dp
    val innerPadding = if (compact) compactNavigationInnerPadding else 4.dp
    val outerPadding = if (compact) 0.dp else 7.dp
    val highlight = Color.White.copy(alpha = if (light) 0.92f else 0.20f)
    val lens = Brush.verticalGradient(
        listOf(
            lerp(colors.primaryContainer, Color.White, if (light) 0.55f else 0.14f)
                .copy(alpha = if (compact) 0.90f else 0.76f),
            colors.primaryContainer.copy(alpha = if (compact) 0.84f else 0.45f),
            colors.primaryContainer.copy(alpha = if (compact) 0.92f else 0.70f)
        )
    )
    val select by rememberUpdatedState(onSelected)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    Box(
        modifier = modifier.fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = outerPadding),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth()
                .floatingGlass(pageLayer, pagePosition, compact)
                .padding(horizontal = innerPadding, vertical = if (compact) 0.dp else innerPadding)
                .height(itemHeight)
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
                            .clip(CircleShape)
                            .background(lens)
                            .drawWithCache {
                                val reflectionAlpha = when {
                                    compact && !light -> if (dragPosition != null) 0.28f else 0.14f
                                    dragPosition != null -> 0.90f
                                    else -> 0.62f
                                }
                                val reflection = Brush.radialGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = reflectionAlpha),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width * 0.39f, 0f),
                                    radius = size.width * 0.68f
                                )
                                onDrawBehind { drawRect(reflection) }
                            }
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
                            when {
                                coldWhite && tinted -> colors.primary
                                coldWhite -> colors.onSurfaceVariant
                                tinted -> colors.onPrimaryContainer
                                else -> colors.onSurface
                            },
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
                            item.icon?.let { icon ->
                                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
                            }
                            Text(
                                item.label,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 1.dp),
                                color = tint,
                                textAlign = TextAlign.Center,
                                fontWeight = when {
                                    compact && tinted -> FontWeight.Bold
                                    tinted -> FontWeight.SemiBold
                                    compact -> FontWeight.SemiBold
                                    else -> FontWeight.Normal
                                },
                                style = if (item.icon == null) {
                                    MaterialTheme.typography.labelLarge
                                } else {
                                    MaterialTheme.typography.labelSmall
                                },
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

@Composable
internal fun FloatingGlassIconButton(
    icon: ImageVector,
    label: String,
    expanded: Boolean,
    pageLayer: GraphicsLayer,
    pagePosition: State<Offset>,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(compactNavigationItemHeight)
            .floatingGlass(pageLayer, pagePosition, compact = true),
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = if (expanded) colors.primaryContainer.copy(alpha = 0.84f) else Color.Transparent,
            contentColor = if (expanded) colors.onPrimaryContainer else colors.onSurface
        )
    ) {
        Icon(icon, contentDescription = label)
    }
}

@Composable
internal fun Modifier.floatingGlass(
    pageLayer: GraphicsLayer,
    pagePosition: State<Offset>,
    compact: Boolean,
    popupShape: Shape? = null
): Modifier {
    val shape = popupShape ?: CircleShape
    val colors = MaterialTheme.colorScheme
    val light = colors.surface.luminance() > 0.5f
    val highlight = Color.White.copy(alpha = if (light) 0.92f else 0.20f)
    val rim = Brush.verticalGradient(
        listOf(highlight, colors.outline.copy(alpha = if (light) 0.25f else 0.40f))
    )
    val glass = Brush.verticalGradient(
        listOf(
            lerp(colors.surface, Color.White, if (light) 0.62f else 0.13f).copy(alpha = if (light) 0.60f else 0.72f),
            colors.surface.copy(alpha = if (light) 0.41f else 0.64f),
            colors.surfaceVariant.copy(alpha = if (light) 0.60f else 0.72f)
        )
    )
    val backdrop = rememberGraphicsLayer()
    var glassPosition by remember { mutableStateOf(Offset.Zero) }

    return this
        .shadow(
            elevation = 7.dp,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = 0.20f),
            spotColor = Color.Black.copy(alpha = 0.24f)
        )
        .clip(shape)
        .onGloballyPositioned {
            glassPosition = if (popupShape == null) it.positionInRoot() else it.positionOnScreen()
        }
        .drawWithCache {
            val radius = 3.dp.toPx()
            val modern = Build.VERSION.SDK_INT >= 33 && popupShape == null
            backdrop.renderEffect = when {
                modern -> glassRefraction(size.width, size.height, radius)
                Build.VERSION.SDK_INT >= 31 -> BlurEffect(radius, radius, TileMode.Clamp)
                else -> null
            }
            val layerSize = IntSize(size.width.roundToInt(), size.height.roundToInt())
            onDrawWithContent {
                val sampleOffset = pagePosition.value - glassPosition
                backdrop.record(this, layoutDirection, layerSize) {
                    val magnification = if (modern) 1f else 1.045f
                    scale(magnification, magnification) {
                        translate(sampleOffset.x, sampleOffset.y) { drawLayer(pageLayer) }
                    }
                }
                drawLayer(backdrop)
                if (compact) drawRect(colors.surface.copy(alpha = 0.62f))
                drawRect(glass)
                drawContent()
            }
        }
        .border(1.dp, rim, shape)
}

@androidx.annotation.RequiresApi(33)
private fun glassRefraction(width: Float, height: Float, blurRadius: Float): androidx.compose.ui.graphics.RenderEffect {
    val shader = RuntimeShader(
        """
        uniform shader backdrop;
        uniform float2 bounds;

        half4 main(float2 position) {
            float radius = bounds.y * 0.5;
            float2 centerLine = float2(clamp(position.x, radius, bounds.x - radius), radius);
            float2 outward = position - centerLine;
            float distanceToCenter = length(outward);
            float edge = smoothstep(radius * 0.52, radius, distanceToCenter);
            return backdrop.eval(position - outward * (0.045 + 0.17 * edge));
        }
        """.trimIndent()
    )
    shader.setFloatUniform("bounds", width, height)
    return RenderEffect.createChainEffect(
        RenderEffect.createRuntimeShaderEffect(shader, "backdrop"),
        RenderEffect.createBlurEffect(blurRadius, blurRadius, Shader.TileMode.CLAMP)
    ).asComposeRenderEffect()
}
