package com.aibook.android.feature.server

import android.app.Application
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.aibook.android.core.network.api.CloudViewPreference
import com.aibook.android.di.ServiceLocator
import com.aibook.android.ui.design.bookLayoutColumns
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val cloudModes = listOf("card", "list", "compact-card")

internal class CloudLayout(
    private val save: (CloudViewPreference) -> Unit
) {
    var index by mutableIntStateOf(0)
        private set
    val columns get() = bookLayoutColumns(index)
    var initialized = false
        private set

    fun restore(preference: CloudViewPreference) {
        if (initialized) return
        index = cloudModes.indexOf(preference.androidCloudViewMode).coerceAtLeast(0)
        initialized = true
    }

    fun select(mode: Int) {
        index = mode
        initialized = true
        save(CloudViewPreference(cloudModes[mode]))
    }
}

// Share the selection across navigation entries, cancelling pending writes on account change.
@Composable
internal fun rememberCloudLayout(): CloudLayout {
    val app = LocalContext.current.applicationContext as Application
    val repository = remember(app) { ServiceLocator.get(app).serverRepository }
    val server by repository.serverUrl.collectAsState(initial = "")
    val username by repository.username.collectAsState(initial = null)
    val loggedIn by repository.isLoggedIn.collectAsState(initial = false)
    return key(server, username, loggedIn) {
        val scope = rememberCoroutineScope()
        remember {
            val writes = Mutex()
            CloudLayout { preference ->
                scope.launch {
                    try {
                        writes.withLock {
                            val saved = repository.personalLibraries().saveCloudView(preference)
                            check(saved == preference)
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        Toast.makeText(app, "视图已切换，未能同步到账户", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
}
