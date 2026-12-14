package com.tfassbender.bucketlist.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.tfassbender.bucketlist.domain.Theme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Small settings remembered on this device, like the web app's localStorage keys: the space shown on the
 * home page (`bucketlist.currentSpace`) and the last theme, used before the account is loaded
 * (`bucketlist.theme`). The language is remembered by AppCompat (per-app locales).
 */
class DevicePreferences(private val dataStore: DataStore<Preferences>) {

    val currentSpaceId: Flow<String?> = dataStore.data.map { it[KEY_CURRENT_SPACE] }.distinctUntilChanged()

    val theme: Flow<Theme> = dataStore.data.map { Theme.fromValue(it[KEY_THEME]) ?: Theme.SYSTEM }.distinctUntilChanged()

    suspend fun setCurrentSpaceId(spaceId: String?) {
        dataStore.edit { if (spaceId == null) it.remove(KEY_CURRENT_SPACE) else it[KEY_CURRENT_SPACE] = spaceId }
    }

    suspend fun setTheme(theme: Theme) {
        dataStore.edit { it[KEY_THEME] = theme.value }
    }

    private companion object {
        val KEY_CURRENT_SPACE = stringPreferencesKey("current_space")
        val KEY_THEME = stringPreferencesKey("theme")
    }
}
