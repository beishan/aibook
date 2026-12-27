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
import com.aibook.android.core.data.prefs.MistOptions
import com.aibook.android.core.data.prefs.RippleOptions
import com.aibook.android.core.data.prefs.PageEffectPreferences
import com.aibook.android.di.ServiceLocator
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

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
    Slider(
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
