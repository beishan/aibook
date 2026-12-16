package com.aibook.android.feature.settings

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.aibook.android.core.data.prefs.ReaderSettingsStore
import com.aibook.android.core.data.prefs.ServerConfigStore
import com.aibook.android.core.data.repository.ServerRepository
import com.aibook.android.core.model.AccentColor
import com.aibook.android.core.model.AppThemeMode
import com.aibook.android.core.model.ReaderTheme
import com.aibook.android.core.model.PageTurnMode
import com.aibook.android.di.ServiceLocator
import com.aibook.android.background.BackgroundWorkScheduler
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import kotlinx.coroutines.CancellationException
import com.aibook.android.core.network.api.InvalidLoginResponseException
import retrofit2.HttpException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val serverUrl: String = "",
    val isLoggedIn: Boolean = false,
    val username: String? = null,
    val wifiOnlySync: Boolean = true,
    val personalizedRecommendations: Boolean = true,
    val usageStatistics: Boolean = true,
    val fontScale: Float = 1.0f,
    val lineHeight: Float = 1.45f,
    val readerTheme: ReaderTheme = ReaderTheme.PAPER,
    val appThemeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val accentColor: AccentColor = AccentColor.ORANGE,
    val pageTurnMode: PageTurnMode = PageTurnMode.SIMULATION,
    val loginFormUsername: String = "",
    val loginFormPassword: String = "",
    val isLoggingIn: Boolean = false,
    val isSavingServerUrl: Boolean = false,
    val loginMessage: String? = null,
    val serverUrlMessage: String? = null,
    val serverUrlInput: String = "",
    val pendingProgressCount: Int = 0,
    val lastProgressSyncAt: Long? = null,
    val progressSyncError: String? = null,
    val progressSyncMessage: String? = null
)

class SettingsViewModel(
    private val app: Application,
    private val serverRepository: ServerRepository,
    private val readerSettingsStore: ReaderSettingsStore,
    private val serverConfigStore: ServerConfigStore
) : ViewModel() {

    private val _state = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            serverRepository.serverUrl.collect { url ->
                _state.update { it.copy(serverUrl = url) }
            }
        }
        viewModelScope.launch {
            serverRepository.isLoggedIn.collect { loggedIn ->
                _state.update { it.copy(isLoggedIn = loggedIn) }
            }
        }
        viewModelScope.launch {
            serverRepository.username.collect { username ->
                _state.update { it.copy(username = username) }
            }
        }
        viewModelScope.launch {
            serverConfigStore.wifiOnlySync.collect { wifiOnly ->
                _state.update { it.copy(wifiOnlySync = wifiOnly) }
            }
        }
        viewModelScope.launch {
            serverConfigStore.personalizedRecommendations.collect { enabled ->
                _state.update { it.copy(personalizedRecommendations = enabled) }
            }
        }
        viewModelScope.launch {
            serverConfigStore.usageStatistics.collect { enabled ->
                _state.update { it.copy(usageStatistics = enabled) }
            }
        }
        viewModelScope.launch {
            serverRepository.pendingProgressCount.collect { count ->
                _state.update { it.copy(pendingProgressCount = count) }
            }
        }
        viewModelScope.launch {
            serverRepository.lastProgressSyncAt.collect { timestamp ->
                _state.update { it.copy(lastProgressSyncAt = timestamp) }
            }
        }
        viewModelScope.launch {
            serverRepository.lastProgressSyncError.collect { error ->
                _state.update { it.copy(progressSyncError = error) }
            }
        }
        viewModelScope.launch {
            readerSettingsStore.fontScale.collect { scale ->
                _state.update { it.copy(fontScale = scale) }
            }
        }
        viewModelScope.launch {
            readerSettingsStore.lineHeight.collect { height ->
                _state.update { it.copy(lineHeight = height) }
            }
        }
        viewModelScope.launch {
            readerSettingsStore.theme.collect { theme ->
                _state.update { it.copy(readerTheme = theme) }
            }
        }
        viewModelScope.launch {
            readerSettingsStore.appThemeMode.collect { mode ->
                _state.update { it.copy(appThemeMode = mode) }
            }
        }
        viewModelScope.launch {
            readerSettingsStore.accentColor.collect { color ->
                _state.update { it.copy(accentColor = color) }
            }
        }
        viewModelScope.launch {
            readerSettingsStore.pageTurnMode.collect { mode ->
                _state.update { it.copy(pageTurnMode = mode) }
            }
        }
    }

    fun updateServerUrlInput(value: String) {
        _state.update { it.copy(serverUrlInput = value, serverUrlMessage = null) }
    }

    fun saveServerUrl() {
        val form = _state.value
        if (form.isLoggingIn || form.isSavingServerUrl) return
        val url = form.serverUrlInput.trim()
        if (url.isBlank()) {
            _state.update { it.copy(serverUrlMessage = "请输入云端服务地址") }
            return
        }
        _state.update { it.copy(isSavingServerUrl = true) }
        viewModelScope.launch {
            try {
                serverRepository.setServerUrl(url)
                    .onSuccess { normalized ->
                        _state.update {
                            it.copy(
                                serverUrlInput = normalized,
                                serverUrlMessage = "云端地址已保存；如地址发生变化，请重新登录"
                            )
                        }
                    }
                    .onFailure { error ->
                        _state.update { it.copy(serverUrlMessage = error.message ?: "云端地址无效") }
                    }
            } finally {
                _state.update { it.copy(isSavingServerUrl = false) }
            }
        }
    }

    fun updateLoginUsername(value: String) {
        _state.update { it.copy(loginFormUsername = value) }
    }

    fun updateLoginPassword(value: String) {
        _state.update { it.copy(loginFormPassword = value) }
    }

    fun login() {
        val form = _state.value
        if (form.isLoggingIn || form.isSavingServerUrl) return
        val url = form.serverUrlInput.trim()
        if (url.isBlank()) {
            _state.update { it.copy(loginMessage = "请输入云端服务地址") }
            return
        }
        if (form.loginFormUsername.isBlank() || form.loginFormPassword.isBlank()) {
            _state.update { it.copy(loginMessage = "请输入用户名和密码") }
            return
        }
        _state.update { it.copy(isLoggingIn = true, loginMessage = null, serverUrlMessage = null) }
        viewModelScope.launch {
            try {
                serverRepository.login(form.loginFormUsername, form.loginFormPassword, serverUrl = url)
                    .onSuccess {
                        _state.update { current ->
                            current.copy(loginMessage = null, loginFormPassword = "")
                        }
                        BackgroundWorkScheduler.syncProgressNow(app, _state.value.wifiOnlySync)
                    }.onFailure { error ->
                        if (error is CancellationException) throw error
                        _state.update { it.copy(loginMessage = cloudLoginError(error)) }
                    }
            } finally {
                _state.update { it.copy(isLoggingIn = false) }
            }
        }
    }

    fun logout() {
        viewModelScope.launch { serverRepository.logout() }
    }

    fun setWifiOnlySync(enabled: Boolean) {
        viewModelScope.launch {
            serverConfigStore.setWifiOnlySync(enabled)
            BackgroundWorkScheduler.configureProgressSync(app, enabled)
        }
    }

    fun syncReadingProgressNow() {
        if (!_state.value.isLoggedIn) {
            _state.update { it.copy(progressSyncMessage = "请先登录云端账号") }
            return
        }
        BackgroundWorkScheduler.syncProgressNow(app, _state.value.wifiOnlySync)
        _state.update { it.copy(progressSyncMessage = "已提交同步任务，将在网络条件满足后执行") }
    }

    fun setPersonalizedRecommendations(enabled: Boolean) {
        viewModelScope.launch { serverConfigStore.setPersonalizedRecommendations(enabled) }
    }

    fun setUsageStatistics(enabled: Boolean) {
        viewModelScope.launch { serverConfigStore.setUsageStatistics(enabled) }
    }

    fun setFontScale(value: Float) {
        viewModelScope.launch { readerSettingsStore.setFontScale(value) }
    }

    fun setLineHeight(value: Float) {
        viewModelScope.launch { readerSettingsStore.setLineHeight(value) }
    }

    fun setReaderTheme(theme: ReaderTheme) {
        viewModelScope.launch { readerSettingsStore.setTheme(theme) }
    }

    fun setAppThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { readerSettingsStore.setAppThemeMode(mode) }
    }

    fun setAccentColor(color: AccentColor) {
        viewModelScope.launch { readerSettingsStore.setAccentColor(color) }
    }

    fun setPageTurnMode(mode: PageTurnMode) {
        viewModelScope.launch { readerSettingsStore.setPageTurnMode(mode) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as Application
                val locator = ServiceLocator.get(app)
                SettingsViewModel(app, locator.serverRepository, locator.readerSettingsStore, locator.serverConfigStore)
            }
        }
    }
}


internal fun cloudLoginError(error: Throwable): String = when (error) {
    is HttpException -> when (error.code()) {
        400 -> "登录请求格式不符合服务端要求，请检查用户名和服务版本"
        401 -> "用户名或密码错误"
        403 -> "服务端拒绝登录，请检查访问权限或反向代理配置"
        404, 405 -> "此地址找不到登录接口，请检查云端地址和端口"
        429 -> "登录尝试过多，请稍后重试"
        in 500..599 -> "云端服务当前异常（HTTP ${error.code()}）"
        else -> "云端登录请求失败（HTTP ${error.code()}）"
    }
    is UnknownHostException -> "无法解析云端地址，请检查地址和当前网络"
    is ConnectException, is SocketTimeoutException -> "无法连接云端服务，请检查手机网络、服务地址和端口"
    is SSLException -> "无法验证云端 HTTPS 连接，请检查证书和服务地址"
    is InvalidLoginResponseException -> "云端返回了无法识别的登录响应，请检查服务地址和端口"
    is IllegalArgumentException -> error.message ?: "请检查云端服务地址"
    else -> "登录失败，请检查云端连接后重试"
}
