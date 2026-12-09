package com.owenlejeune.inkfin.core.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.owenlejeune.inkfin.core.domain.model.ServerConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "inkfin_prefs")

data class LocalBookProgress(
    val currentPage: Int,
    val totalPages: Int
) {
    val percentage: Double
        get() = if (totalPages > 0) {
            ((currentPage + 1).toDouble() / totalPages.toDouble() * 100.0).coerceIn(0.0, 100.0)
        } else {
            0.0
        }
}

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val SERVER_URL = stringPreferencesKey("server_url")
        val USERNAME = stringPreferencesKey("username")
        val ACCESS_TOKEN = stringPreferencesKey("access_token")
        val USER_ID = stringPreferencesKey("user_id")
        val IS_RIGHT_TO_LEFT = booleanPreferencesKey("is_right_to_left")
        const val PROGRESS_PREFIX = "book_progress_"

        fun bookProgressKey(bookId: String) = stringPreferencesKey("$PROGRESS_PREFIX$bookId")
    }

    val serverConfigFlow: Flow<ServerConfig> = context.dataStore.data.map { prefs ->
        ServerConfig(
            serverUrl = prefs[Keys.SERVER_URL] ?: "",
            username = prefs[Keys.USERNAME] ?: "",
            token = prefs[Keys.ACCESS_TOKEN],
            userId = prefs[Keys.USER_ID]
        )
    }

    val isRightToLeftFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.IS_RIGHT_TO_LEFT] ?: false
    }

    val localBookProgressFlow: Flow<Map<String, LocalBookProgress>> = context.dataStore.data.map { prefs ->
        val result = mutableMapOf<String, LocalBookProgress>()
        prefs.asMap().forEach { (key, value) ->
            if (key.name.startsWith(Keys.PROGRESS_PREFIX) && value is String) {
                val bookId = key.name.removePrefix(Keys.PROGRESS_PREFIX)
                parseProgress(value)?.let { result[bookId] = it }
            }
        }
        result
    }

    suspend fun saveServerConfig(serverUrl: String, username: String, token: String, userId: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SERVER_URL] = serverUrl
            prefs[Keys.USERNAME] = username
            prefs[Keys.ACCESS_TOKEN] = token
            prefs[Keys.USER_ID] = userId
        }
    }

    suspend fun setRightToLeft(isRtl: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.IS_RIGHT_TO_LEFT] = isRtl
        }
    }

    suspend fun saveLocalBookProgress(bookId: String, currentPage: Int, totalPages: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.bookProgressKey(bookId)] = "${currentPage.coerceAtLeast(0)}/${totalPages.coerceAtLeast(0)}"
        }
    }

    suspend fun getLocalBookProgress(bookId: String): LocalBookProgress? {
        val raw = context.dataStore.data.first()[Keys.bookProgressKey(bookId)] ?: return null
        return parseProgress(raw)
    }

    suspend fun clearAuth() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.ACCESS_TOKEN)
            prefs.remove(Keys.USER_ID)
            val progressKeys = prefs.asMap().keys.filter { it.name.startsWith(Keys.PROGRESS_PREFIX) }
            progressKeys.forEach { prefs.remove(it) }
        }
    }

    private fun parseProgress(serialized: String): LocalBookProgress? {
        val parts = serialized.split('/')
        if (parts.size != 2) return null
        val page = parts[0].toIntOrNull() ?: return null
        val total = parts[1].toIntOrNull() ?: return null
        return LocalBookProgress(currentPage = page, totalPages = total)
    }
}
