package com.aibook.android.core.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aibook.android.core.data.security.PassthroughSecretCipher
import com.aibook.android.core.data.security.SecretCipher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.serverConfigStore: DataStore<Preferences> by preferencesDataStore(name = "server_config")

class ServerConfigStore(
    private val context: Context,
    private val secretCipher: SecretCipher = PassthroughSecretCipher
) {

    internal val readerFiles get() = java.io.File(context.noBackupFilesDir, "reader-cache")

    private object Keys {
        val SERVER_URL = stringPreferencesKey("server_url")
        val JWT_TOKEN = stringPreferencesKey("jwt_token")
        val AUTH_PASSWORD = stringPreferencesKey("auth_password")
        val USERNAME = stringPreferencesKey("username")
        val EMAIL = stringPreferencesKey("email")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only_sync")
        val PERSONALIZED_RECOMMENDATIONS = booleanPreferencesKey("personalized_recommendations")
        val USAGE_STATISTICS = booleanPreferencesKey("usage_statistics")
        val LAST_PROGRESS_SYNC_AT = longPreferencesKey("last_progress_sync_at")
        val LAST_PROGRESS_SYNC_ERROR = stringPreferencesKey("last_progress_sync_error")
    }

    val serverUrl: Flow<String> = context.serverConfigStore.data.map { it[Keys.SERVER_URL] ?: "" }
    val jwtToken: Flow<String?> = context.serverConfigStore.data.map { preferences ->
        preferences[Keys.JWT_TOKEN]?.let { stored ->
            runCatching { secretCipher.decrypt(stored) }.getOrNull()
        }
    }
    val username: Flow<String?> = context.serverConfigStore.data.map { it[Keys.USERNAME] }
    val email: Flow<String?> = context.serverConfigStore.data.map { it[Keys.EMAIL] }
    val wifiOnlySync: Flow<Boolean> = context.serverConfigStore.data.map { it[Keys.WIFI_ONLY] ?: true }
    val personalizedRecommendations: Flow<Boolean> =
        context.serverConfigStore.data.map { it[Keys.PERSONALIZED_RECOMMENDATIONS] ?: true }
    val usageStatistics: Flow<Boolean> =
        context.serverConfigStore.data.map { it[Keys.USAGE_STATISTICS] ?: true }
    val pendingProgressCount: Flow<Int> = context.serverConfigStore.data.map { preferences ->
        preferences.asMap().keys.count { it.name.matches(Regex("pending_progress_\\d+_(?:v(?:\\d+|primary)_)?total_percent")) }
    }
    val lastProgressSyncAt: Flow<Long?> = context.serverConfigStore.data.map { it[Keys.LAST_PROGRESS_SYNC_AT] }
    val lastProgressSyncError: Flow<String?> = context.serverConfigStore.data.map { it[Keys.LAST_PROGRESS_SYNC_ERROR] }

    val isLoggedIn: Flow<Boolean> = jwtToken.map { !it.isNullOrBlank() }

    suspend fun setServerUrl(url: String) {
        context.serverConfigStore.edit { it[Keys.SERVER_URL] = url }
    }

    suspend fun setAuth(token: String, username: String?, email: String?, password: String) {
        context.serverConfigStore.edit { prefs ->
            prefs[Keys.JWT_TOKEN] = secretCipher.encrypt(token)
            prefs[Keys.AUTH_PASSWORD] = secretCipher.encrypt(password)
            if (username != null) prefs[Keys.USERNAME] = username
            if (email != null) prefs[Keys.EMAIL] = email
        }
    }

    suspend fun authCredentials(): AuthCredentials? {
        val preferences = context.serverConfigStore.data.first()
        val username = preferences[Keys.USERNAME]?.takeIf(String::isNotBlank) ?: return null
        val password = preferences[Keys.AUTH_PASSWORD]
            ?.let { stored -> runCatching { secretCipher.decrypt(stored) }.getOrNull() }
            ?.takeIf(String::isNotBlank)
            ?: return null
        return AuthCredentials(username, password)
    }

    suspend fun clearAuth() {
        context.serverConfigStore.edit { prefs ->
            prefs.remove(Keys.JWT_TOKEN)
            prefs.remove(Keys.AUTH_PASSWORD)
            prefs.remove(Keys.USERNAME)
            prefs.remove(Keys.EMAIL)
        }
    }

    suspend fun setWifiOnlySync(enabled: Boolean) {
        context.serverConfigStore.edit { it[Keys.WIFI_ONLY] = enabled }
    }

    suspend fun setPersonalizedRecommendations(enabled: Boolean) {
        context.serverConfigStore.edit { it[Keys.PERSONALIZED_RECOMMENDATIONS] = enabled }
    }

    suspend fun setUsageStatistics(enabled: Boolean) {
        context.serverConfigStore.edit { it[Keys.USAGE_STATISTICS] = enabled }
    }

    suspend fun tokenSync(): String? {
        return jwtToken.first()
    }

    suspend fun migratePlaintextToken() {
        val stored = context.serverConfigStore.data.first()[Keys.JWT_TOKEN] ?: return
        if (!secretCipher.isEncrypted(stored)) {
            context.serverConfigStore.edit { it[Keys.JWT_TOKEN] = secretCipher.encrypt(stored) }
        }
    }

    suspend fun savePendingReadingProgress(
        bookId: Long,
        versionId: Long?,
        chapter: String?,
        chapterTitle: String?,
        chapterProgress: Int,
        totalProgress: Int,
        locator: String? = null
    ) {
        context.serverConfigStore.edit { prefs ->
            val prefix = progressPrefix(bookId, versionId)
            if (versionId == null) prefs.remove(longPreferencesKey("${prefix}version_id"))
            else prefs[longPreferencesKey("${prefix}version_id")] = versionId
            if (chapter == null) prefs.remove(stringPreferencesKey("${prefix}chapter"))
            else prefs[stringPreferencesKey("${prefix}chapter")] = chapter
            if (chapterTitle == null) prefs.remove(stringPreferencesKey("${prefix}title"))
            else prefs[stringPreferencesKey("${prefix}title")] = chapterTitle
            prefs[intPreferencesKey("${prefix}chapter_percent")] = chapterProgress
            prefs[intPreferencesKey("${prefix}total_percent")] = totalProgress
            if (locator == null) prefs.remove(stringPreferencesKey("${prefix}locator"))
            else prefs[stringPreferencesKey("${prefix}locator")] = locator
            prefs[stringPreferencesKey("${prefix}saved_at")] = System.currentTimeMillis().toString()
        }
    }

    suspend fun pendingReadingProgress(bookId: Long, versionId: Long? = null): PendingReadingProgress? {
        val prefs = context.serverConfigStore.data.first()
        val currentPrefix = progressPrefix(bookId, versionId)
        val legacyPrefix = "pending_progress_${bookId}_"
        val prefix = if (prefs[intPreferencesKey("${currentPrefix}total_percent")] != null) {
            currentPrefix
        } else if (prefs[longPreferencesKey("${legacyPrefix}version_id")] == versionId) {
            legacyPrefix
        } else return null
        val totalKey = intPreferencesKey("${prefix}total_percent")
        val total = prefs[totalKey] ?: return null
        return PendingReadingProgress(
            bookId = bookId,
            versionId = prefs[longPreferencesKey("${prefix}version_id")],
            chapter = prefs[stringPreferencesKey("${prefix}chapter")],
            chapterTitle = prefs[stringPreferencesKey("${prefix}title")],
            chapterProgress = prefs[intPreferencesKey("${prefix}chapter_percent")] ?: total,
            totalProgress = total,
            locator = prefs[stringPreferencesKey("${prefix}locator")],
            savedAtEpochMillis = prefs[stringPreferencesKey("${prefix}saved_at")]
                ?.toLongOrNull()
                ?: 0L
        )
    }

    suspend fun clearPendingReadingProgress(bookId: Long, versionId: Long? = null, expected: Long? = null) {
        context.serverConfigStore.edit { prefs ->
            val prefix = progressPrefix(bookId, versionId)
            val storedAt = prefs[stringPreferencesKey(prefix + "saved_at")]?.toLongOrNull()
            if (expected != null && storedAt != null && storedAt != expected) return@edit
            prefs.remove(longPreferencesKey(prefix + "version_id"))
            prefs.remove(stringPreferencesKey("${prefix}chapter"))
            prefs.remove(stringPreferencesKey("${prefix}title"))
            prefs.remove(intPreferencesKey("${prefix}chapter_percent"))
            prefs.remove(intPreferencesKey("${prefix}total_percent"))
            prefs.remove(stringPreferencesKey("${prefix}locator"))
            prefs.remove(stringPreferencesKey("${prefix}saved_at"))
            val legacyPrefix = "pending_progress_${bookId}_"
            if (prefs[longPreferencesKey("${legacyPrefix}version_id")] == versionId) {
                prefs.asMap().keys.filter { it.name.startsWith(legacyPrefix)
                    && it.name.removePrefix(legacyPrefix) in listOf(
                        "version_id", "chapter", "title", "chapter_percent", "total_percent", "locator", "saved_at"
                    ) }
                    .forEach { prefs.remove(it) }
            }
        }
    }

    suspend fun pendingReadingProgresses(): List<PendingReadingProgress> {
        val preferences = context.serverConfigStore.data.first()
        return preferences.asMap().keys.mapNotNull { key ->
            val match = Regex("pending_progress_(\\d+)_(?:v(\\d+|primary)_)?total_percent")
                .matchEntire(key.name) ?: return@mapNotNull null
            val bookId = match.groupValues[1].toLongOrNull() ?: return@mapNotNull null
            val versionId = if (match.groupValues[2].isEmpty()) {
                preferences[longPreferencesKey("pending_progress_${bookId}_version_id")]
            } else match.groupValues[2].toLongOrNull()
            pendingReadingProgress(bookId, versionId)
        }.distinctBy { it.bookId to it.versionId }
    }

    suspend fun clearAllPendingReadingProgress() {
        pendingReadingProgresses().forEach { clearPendingReadingProgress(it.bookId, it.versionId) }
    }

    private fun progressPrefix(bookId: Long, versionId: Long?): String =
        "pending_progress_${bookId}_v${versionId ?: "primary"}_"

    suspend fun markProgressSyncSuccess(timestamp: Long = System.currentTimeMillis()) {
        context.serverConfigStore.edit { prefs ->
            prefs[Keys.LAST_PROGRESS_SYNC_AT] = timestamp
            prefs.remove(Keys.LAST_PROGRESS_SYNC_ERROR)
        }
    }

    suspend fun markProgressSyncFailure(message: String) {
        context.serverConfigStore.edit { prefs ->
            prefs[Keys.LAST_PROGRESS_SYNC_ERROR] = message.take(200)
        }
    }
}

data class AuthCredentials(
    val username: String,
    val password: String
)

data class PendingReadingProgress(
    val bookId: Long,
    val versionId: Long?,
    val chapter: String?,
    val chapterTitle: String?,
    val chapterProgress: Int,
    val totalProgress: Int,
    val locator: String?,
    val savedAtEpochMillis: Long
)
