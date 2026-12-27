package com.aibook.android.core.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class RipplePreferencesTest {
    @Test
    fun restoresSettingsAfterReopen() = runTest {
        val file = Files.createTempDirectory("ripple-options").resolve("test.preferences_pb").toFile()
        val data = PreferenceDataStoreFactory.create(scope = backgroundScope, produceFile = { file })
        val guest = MutableStateFlow<String?>(null)
        PageEffectPreferences(data, guest, null).update(count = 9, speedPercent = 75)
        assertEquals(RippleOptions(9, 75), PageEffectPreferences(data, guest, null).options.first())
    }

    @Test
    fun keepsIndependentValuesForEachAccountAndGuest() = runTest {
        val data = object : DataStore<Preferences> {
            override val data = MutableStateFlow(emptyPreferences())

            override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
                data.value = transform(data.value)
                return data.value
            }
        }
        val account = MutableStateFlow<String?>(null)
        val preferences = PageEffectPreferences(data, account, null)
        assertEquals(RippleOptions(7, 100), preferences.options.first())
        preferences.update(count = 3)
        account.value = "reader-a"
        preferences.update(speedPercent = 50)
        preferences.update(count = 10)
        preferences.update(mistDensity = 70, mistSpeed = 75, mistDrift = 3)
        preferences.update(mistLayers = 5)
        preferences.updateInk(InkSetting.STYLE, 2)
        preferences.updateInk(InkSetting.SPEED, 75)
        assertEquals(InkStyle.BRUSH, preferences.inkOptions.first().style)
        assertEquals(2400, preferences.inkOptions.first().turnMillis)
        assertFailsWith<IllegalArgumentException> { preferences.updateInk(InkSetting.DENSITY, 71) }
        assertEquals(MistOptions(70, 75, 5, 3), preferences.mistOptions.first())
        account.value = "reader-b"
        assertEquals(InkStyle.DROP, preferences.inkOptions.first().style)
        assertEquals(1800, preferences.inkOptions.first().turnMillis)
        assertEquals(MistOptions(), preferences.mistOptions.first())
        assertEquals(RippleOptions(), preferences.options.first())
        account.value = "reader-a"
        assertEquals(MistOptions(70, 75, 5, 3), preferences.mistOptions.first())
        assertFailsWith<IllegalArgumentException> { preferences.update(mistLayers = 0) }
        assertEquals(RippleOptions(10, 50), PageEffectPreferences(data, account, null).options.first())
        assertEquals(InkStyle.BRUSH, preferences.inkOptions.first().style)
        account.value = null
        assertEquals(RippleOptions(3, 100), preferences.options.first())
        assertFailsWith<IllegalArgumentException> { preferences.update(count = 11) }
        assertFailsWith<IllegalArgumentException> { preferences.update(speedPercent = 80) }
    }
}
