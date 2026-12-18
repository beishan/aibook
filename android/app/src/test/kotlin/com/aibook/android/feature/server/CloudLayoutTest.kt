package com.aibook.android.feature.server

import com.aibook.android.core.network.api.CloudViewPreference
import kotlin.test.Test
import kotlin.test.assertEquals

class CloudLayoutTest {
    @Test
    fun eachSelectionRestoresTheSameColumnCount() {
        val saved = mutableListOf<CloudViewPreference>()
        val layout = CloudLayout { saved.add(it) }
        assertEquals(3, layout.columns)
        listOf("card" to 3, "list" to 1, "compact-card" to 4).forEachIndexed { index, (mode, columns) ->
            layout.select(index)
            assertEquals(columns, layout.columns)
            assertEquals(mode, saved.last().androidCloudViewMode)
            val restored = CloudLayout { error("Restoring must not write preferences") }
            restored.restore(saved.last())
            assertEquals(columns, restored.columns)
            assertEquals(index, restored.index)
        }
    }

    @Test
    fun delayedPreferenceCannotReplaceTheCurrentSelection() {
        val layout = CloudLayout {}
        layout.select(2)
        layout.restore(CloudViewPreference("list"))
        assertEquals(4, layout.columns)
    }

    @Test
    fun missingOrUnknownPreferenceUsesThreeColumns() {
        for (mode in listOf(null, "unknown")) {
            val layout = CloudLayout {}
            layout.restore(CloudViewPreference(mode))
            assertEquals(3, layout.columns)
        }
    }
}
