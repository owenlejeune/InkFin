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
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "inkfin_prefs")

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val SERVER_URL = stringPreferencesKey("server_url")
        val USERNAME = stringPreferencesKey("username")
        val ACCESS_TOKEN = stringPreferencesKey("access_token")
        val USER_ID = stringPreferencesKey("user_id")
        val IS_RIGHT_TO_LEFT = booleanPreferencesKey("is_right_to_left")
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

    suspend fun clearAuth() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.ACCESS_TOKEN)
            prefs.remove(Keys.USER_ID)
        }
    }
}
