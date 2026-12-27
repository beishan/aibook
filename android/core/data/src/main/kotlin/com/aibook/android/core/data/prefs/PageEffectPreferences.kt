package com.aibook.android.core.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import com.aibook.android.core.data.repository.ServerRepository
import com.aibook.android.core.network.api.CloudViewPreference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class RippleOptions(val count: Int = 7, val speedPercent: Int = 100) {
    init {
        require(count in counts && speedPercent in speeds)
    }

    val turnMillis get() = 110000 / speedPercent
    val releaseMillis get() = 70000 / speedPercent

    companion object {
        val counts = 3..10
        val speeds = 50..150 step 25
    }
}

data class MistOptions(
    val density: Int = 55,
    val speedPercent: Int = 100,
    val layers: Int = 3,
    val drift: Int = 2
) {
    init {
        require(density in densities && speedPercent in speeds && layers in layerCounts && drift in drifts)
    }

    val turnMillis get() = 150000 / speedPercent
    val releaseMillis get() = 90000 / speedPercent

    companion object {
        val densities = 10..100 step 5
        val speeds = 50..150 step 25
        val layerCounts = 1..5
        val drifts = 1..3
    }
}

class PageEffectPreferences internal constructor(
    private val data: DataStore<Preferences>,
    private val account: Flow<String?>,
    private val server: ServerRepository?
) {
    private class Keys(id: String?) {
        private val prefix = "ripple_${id ?: "local"}"
        val count = intPreferencesKey("${prefix}_count")
        val speed = intPreferencesKey("${prefix}_speed")
        val countPending = booleanPreferencesKey("${prefix}_count_pending")
        val speedPending = booleanPreferencesKey("${prefix}_speed_pending")

        val density = intPreferencesKey("${prefix}_mist_density")
        val densityPending = booleanPreferencesKey("${prefix}_mist_density_pending")

        val mistSpeed = intPreferencesKey("${prefix}_mist_speed")
        val mistSpeedPending = booleanPreferencesKey("${prefix}_mist_speed_pending")

        val layers = intPreferencesKey("${prefix}_mist_layers")
        val layersPending = booleanPreferencesKey("${prefix}_mist_layers_pending")

        val drift = intPreferencesKey("${prefix}_mist_drift")
        val driftPending = booleanPreferencesKey("${prefix}_mist_drift_pending")

        val ink = InkSetting.entries.associateWith { field ->
            val name = "ink_${id ?: "local"}_${field.key}"
            intPreferencesKey(name) to booleanPreferencesKey("${name}_pending")
        }

        fun read(prefs: Preferences): RippleOptions {
            val defaults = RippleOptions()
            return RippleOptions(
                prefs[count]?.takeIf { it in RippleOptions.counts } ?: defaults.count,
                prefs[speed]?.takeIf { it in RippleOptions.speeds } ?: defaults.speedPercent
            )
        }
    }

    private val mutex = Mutex()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private fun <T> observe(read: Keys.(Preferences) -> T) = account.flatMapLatest { id ->
        channelFlow {
            val keys = Keys(id)
            if (id != null) launch { sync(id, keys) }
            data.data.collect { send(read(keys, it)) }
        }
    }.distinctUntilChanged()

    val options = observe { read(it) }
    val mistOptions = observe { prefs ->
        val defaults = MistOptions()
        MistOptions(
            prefs[density]?.takeIf { it in MistOptions.densities } ?: defaults.density,
            prefs[mistSpeed]?.takeIf { it in MistOptions.speeds } ?: defaults.speedPercent,
            prefs[layers]?.takeIf { it in MistOptions.layerCounts } ?: defaults.layers,
            prefs[drift]?.takeIf { it in MistOptions.drifts } ?: defaults.drift
        )
    }

    val inkOptions = observe { prefs ->
        InkOptions(ink.mapValues { (field, keys) -> prefs[keys.first] ?: field.initial })
    }

    suspend fun applyInk(values: List<Int>) {
        val fields = InkSetting.entries
        require(values.size == fields.size && fields.all { values[it.ordinal] in it.range })
        val id = account.first()
        val keys = Keys(id)
        data.edit { prefs ->
            fields.forEach { field ->
                val (key, pending) = keys.ink.getValue(field)
                prefs[key] = values[field.ordinal]
                if (id != null) prefs[pending] = true
            }
        }
        if (id != null) sync(id, keys)
    }

    suspend fun updateInk(field: InkSetting, value: Int) {
        require(value in field.range)
        val id = account.first()
        val keys = Keys(id)
        val (key, pending) = keys.ink.getValue(field)
        data.edit { prefs ->
            prefs[key] = value
            if (id != null) prefs[pending] = true
        }
        if (id != null) sync(id, keys)
    }

    suspend fun update(
        count: Int? = null,
        speedPercent: Int? = null,
        mistDensity: Int? = null,
        mistSpeed: Int? = null,
        mistLayers: Int? = null,
        mistDrift: Int? = null
    ) {
        require(count == null || count in RippleOptions.counts)
        require(speedPercent == null || speedPercent in RippleOptions.speeds)
        require(mistDensity == null || mistDensity in MistOptions.densities)
        require(mistSpeed == null || mistSpeed in MistOptions.speeds)
        require(mistLayers == null || mistLayers in MistOptions.layerCounts)
        require(mistDrift == null || mistDrift in MistOptions.drifts)
        val id = account.first()
        val keys = Keys(id)
        data.edit { prefs ->
            fun save(key: Preferences.Key<Int>, pending: Preferences.Key<Boolean>, value: Int?) {
                if (value == null) return
                prefs[key] = value
                if (id != null) prefs[pending] = true
            }
            save(keys.count, keys.countPending, count)
            save(keys.speed, keys.speedPending, speedPercent)
            save(keys.density, keys.densityPending, mistDensity)
            save(keys.mistSpeed, keys.mistSpeedPending, mistSpeed)
            save(keys.layers, keys.layersPending, mistLayers)
            save(keys.drift, keys.driftPending, mistDrift)
        }
        if (id != null) sync(id, keys)
    }

    // Merge each field independently so a delayed response cannot undo a newer edit.
    private suspend fun sync(id: String, keys: Keys) = mutex.withLock {
        val repository = server ?: return@withLock
        try {
            val before = data.data.first()
            fun pending(key: Preferences.Key<Int>, flag: Preferences.Key<Boolean>) =
                before[key]?.takeIf { before[flag] == true }
            val patch = CloudViewPreference(
                androidInkSettings = keys.ink.mapNotNull { (field, pair) ->
                    pending(pair.first, pair.second)?.let { field.key to it }
                }.toMap().takeIf { it.isNotEmpty() },
                androidRippleCount = pending(keys.count, keys.countPending),
                androidRippleSpeed = pending(keys.speed, keys.speedPending),
                androidMistDensity = pending(keys.density, keys.densityPending),
                androidMistSpeed = pending(keys.mistSpeed, keys.mistSpeedPending),
                androidMistLayers = pending(keys.layers, keys.layersPending),
                androidMistDrift = pending(keys.drift, keys.driftPending)
            )
            if (account.first() != id) return@withLock
            val api = repository.personalLibraries()
            val result = if (patch == CloudViewPreference()) api.cloudView() else api.saveCloudView(patch)
            data.edit { prefs ->
                fun merge(key: Preferences.Key<Int>, pending: Preferences.Key<Boolean>, value: Int?) {
                    if (value != null && prefs[key] == before[key] && prefs[pending] == before[pending]) {
                        prefs[key] = value
                        prefs.remove(pending)
                    }
                }
                keys.ink.forEach { (field, pair) ->
                    val value = result.androidInkSettings?.get(field.key)
                    merge(pair.first, pair.second, value?.takeIf { it in field.range })
                }
                merge(keys.density, keys.densityPending, result.androidMistDensity?.takeIf { it in MistOptions.densities })
                merge(keys.mistSpeed, keys.mistSpeedPending, result.androidMistSpeed?.takeIf { it in MistOptions.speeds })
                merge(keys.layers, keys.layersPending, result.androidMistLayers?.takeIf { it in MistOptions.layerCounts })
                merge(keys.drift, keys.driftPending, result.androidMistDrift?.takeIf { it in MistOptions.drifts })
                merge(keys.count, keys.countPending, result.androidRippleCount?.takeIf { it in RippleOptions.counts })
                merge(keys.speed, keys.speedPending, result.androidRippleSpeed?.takeIf { it in RippleOptions.speeds })
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            // Retry pending fields when the reader or the settings panel reopens.
        }
    }
}
