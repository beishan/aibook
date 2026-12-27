package com.aibook.android.feature.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aibook.android.core.data.prefs.InkOptions
import com.aibook.android.core.data.prefs.InkSetting
import com.aibook.android.core.data.prefs.MistOptions
import com.aibook.android.core.data.prefs.PageEffectPreferences
import com.aibook.android.core.data.prefs.RippleOptions
import com.aibook.android.di.ServiceLocator
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
private fun rememberPageEffectPreferences(): PageEffectPreferences {
    val context = LocalContext.current.applicationContext
    return remember(context) { ServiceLocator.get(context).readerSettingsStore.pageEffectPreferences }
}

@Composable
internal fun currentRippleOptions(): RippleOptions {
    val options by rememberPageEffectPreferences().options.collectAsStateWithLifecycle(RippleOptions())
    return options
}

@Composable
internal fun RippleControls() {
    val preferences = rememberPageEffectPreferences()
    val options = currentRippleOptions()
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxWidth()) {
        EffectSlider("涟漪", "圈数", options.count, RippleOptions.counts, { "$it 圈" }) { count ->
            scope.launch { preferences.update(count = count) }
        }
        EffectSlider("涟漪", "速度", options.speedPercent, RippleOptions.speeds, {
            if (it == 100) "1×" else "${it / 100f}×"
        }) { speed ->
            scope.launch { preferences.update(speedPercent = speed) }
        }
    }
}

@Composable
internal fun currentMistOptions(): MistOptions {
    val options by rememberPageEffectPreferences().mistOptions.collectAsStateWithLifecycle(MistOptions())
    return options
}

@Composable
internal fun MistControls() {
    val preferences = rememberPageEffectPreferences()
    val options = currentMistOptions()
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxWidth()) {
        EffectSlider("云雾", "浓度", options.density, MistOptions.densities, { "$it%" }) {
            scope.launch { preferences.update(mistDensity = it) }
        }
        EffectSlider("云雾", "速度", options.speedPercent, MistOptions.speeds, {
            if (it == 100) "1×" else "${it / 100f}×"
        }) {
            scope.launch { preferences.update(mistSpeed = it) }
        }
        EffectSlider("云雾", "层数", options.layers, MistOptions.layerCounts, { "$it 层" }) {
            scope.launch { preferences.update(mistLayers = it) }
        }
        EffectSlider("云雾", "飘动强度", options.drift, MistOptions.drifts, {
            when (it) {
                1 -> "轻柔"
                2 -> "适中"
                else -> "明显"
            }
        }) {
            scope.launch { preferences.update(mistDrift = it) }
        }
    }
}

@Composable
internal fun currentInkOptions(): InkOptions {
    val options by rememberPageEffectPreferences().inkOptions.collectAsStateWithLifecycle(InkOptions())
    return options
}

@Composable
internal fun InkControls() {
    val preferences = rememberPageEffectPreferences()
    val options = currentInkOptions()
    val scope = rememberCoroutineScope()
    fun save(field: InkSetting, value: Int) {
        scope.launch { preferences.updateInk(field, value) }
    }

    @Composable
    fun choice(title: String, field: InkSetting, labels: List<String>) {
        Text(title)
        EffectSegments(labels, options[field]) { save(field, it) }
    }

    Column(Modifier.fillMaxWidth()) {
        choice("水墨风格", InkSetting.STYLE, listOf("滴墨", "泼墨", "挥毫"))
        EffectSlider("水墨", "墨色浓度", options[InkSetting.DENSITY], InkSetting.DENSITY.range, { "$it%" }) {
            save(InkSetting.DENSITY, it)
        }
        EffectSlider("水墨", "晕染速度", options[InkSetting.SPEED], InkSetting.SPEED.range, {
            if (it == 100) "1×" else (it / 100f).toString() + "×"
        }) {
            save(InkSetting.SPEED, it)
        }
        choice("边缘渗透", InkSetting.EDGE, listOf("轻微", "适中", "丰富"))
        choice("飞溅墨点", InkSetting.SPLATTER, listOf("关闭", "少量", "适中", "丰富"))
        choice("墨水颜色", InkSetting.COLOR, listOf("自动", "黑墨", "青墨", "棕墨", "朱砂"))
    }
}

@Composable
private fun EffectSlider(
    effect: String,
    title: String,
    value: Int,
    range: IntProgression,
    format: (Int) -> String,
    onCommit: (Int) -> Unit
) {
    var draft by remember(value) { mutableIntStateOf(value) }
    val label = format(draft)
    Row(Modifier.fillMaxWidth()) {
        Text(title, Modifier.weight(1f))
        Text(label, color = MaterialTheme.colorScheme.primary)
    }
    ReadingSlider(
        value = draft.toFloat(),
        onValueChange = { draft = it.roundToInt() },
        onValueChangeFinished = { if (draft != value) onCommit(draft) },
        valueRange = range.first.toFloat()..range.last.toFloat(),
        steps = range.count() - 2,
        modifier = Modifier.semantics {
            contentDescription = "$effect$title"
            stateDescription = label
        }
    )
}
