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

class RipplePreferences internal constructor(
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
    val options = account.flatMapLatest { id ->
        channelFlow {
            val keys = Keys(id)
            if (id != null) launch { sync(id, keys) }
            data.data.collect { send(keys.read(it)) }
        }
    }.distinctUntilChanged()

    suspend fun update(count: Int? = null, speedPercent: Int? = null) {
        require(count == null || count in RippleOptions.counts)
        require(speedPercent == null || speedPercent in RippleOptions.speeds)
        val id = account.first()
        val keys = Keys(id)
        data.edit { prefs ->
            if (count != null) {
                prefs[keys.count] = count
                if (id != null) prefs[keys.countPending] = true
            }
            if (speedPercent != null) {
                prefs[keys.speed] = speedPercent
                if (id != null) prefs[keys.speedPending] = true
            }
        }
        if (id != null) sync(id, keys)
    }

    // Merge each field independently so a delayed response cannot undo a newer edit.
    private suspend fun sync(id: String, keys: Keys) = mutex.withLock {
        val repository = server ?: return@withLock
        try {
            val before = data.data.first()
            val count = before[keys.count]?.takeIf { before[keys.countPending] == true }
            val speed = before[keys.speed]?.takeIf { before[keys.speedPending] == true }
            if (account.first() != id) return@withLock
            val api = repository.personalLibraries()
            val result = if (count == null && speed == null) {
                api.cloudView()
            } else {
                api.saveCloudView(
                    CloudViewPreference(androidRippleCount = count, androidRippleSpeed = speed)
                )
            }
            data.edit { prefs ->
                fun merge(key: Preferences.Key<Int>, pending: Preferences.Key<Boolean>, value: Int?) {
                    if (value != null && prefs[key] == before[key] && prefs[pending] == before[pending]) {
                        prefs[key] = value
                        prefs.remove(pending)
                    }
                }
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
