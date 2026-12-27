package com.aibook.android.feature.reader

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.aibook.android.core.model.PageTurnMode
import com.aibook.android.ui.design.SlidingSegmentedControl

@Composable
internal fun PageTurnSelector(selected: PageTurnMode, onSelect: (PageTurnMode) -> Unit) {
    val modes = PageTurnMode.entries
    EffectSegments(
        labels = listOf("仿真", "滑动", "覆盖", "平移", "上下", "涟漪", "云雾", "水墨"),
        selected = selected.ordinal,
        onSelect = { onSelect(modes[it]) }
    )
    when (selected) {
        PageTurnMode.RIPPLE -> RippleControls()
        PageTurnMode.MIST -> MistControls()
        PageTurnMode.INK -> InkControls()
        else -> Unit
    }
}

@Composable
internal fun EffectSegments(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val focus = LocalFocusManager.current
    val scroll = rememberScrollState()
    BoxWithConstraints(Modifier.padding(vertical = 8.dp)) {
        val cell = maxOf(maxWidth / labels.size, 52.dp * LocalDensity.current.fontScale)
        val target = with(LocalDensity.current) { (cell * selected + cell / 2 - maxWidth / 2).roundToPx() }
        LaunchedEffect(target) {
            scroll.animateScrollTo(target.coerceAtLeast(0))
        }
        SlidingSegmentedControl(
            options = labels,
            selectedIndex = selected,
            onSelected = onSelect,
            modifier = Modifier
                .horizontalScroll(scroll)
                .width(cell * labels.size)
                .onPreviewKeyEvent { event ->
                    val step = when (event.key) {
                        Key.DirectionLeft -> -1
                        Key.DirectionRight -> 1
                        else -> return@onPreviewKeyEvent false
                    }
                    if (event.type == KeyEventType.KeyDown) {
                        val next = selected + step
                        if (next in labels.indices) {
                            focus.moveFocus(if (step < 0) FocusDirection.Left else FocusDirection.Right)
                            onSelect(next)
                        }
                    }
                    true
                }
        )
    }
}
