package com.tfassbender.bucketlist.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Persists the session token in DataStore, encrypted with [cipher] (an Android Keystore key, doc/tech_stack.md).
 * The password is never stored. A token that can't be decrypted counts as "logged out".
 */
class SessionStore(
    private val dataStore: DataStore<Preferences>,
    private val cipher: SecretCipher,
) {
    /** Keystore and crypto work happens off the main thread. */
    suspend fun token(): String? = withContext(Dispatchers.IO) {
        dataStore.data.map { prefs -> prefs[KEY_TOKEN]?.let(cipher::decryptOrNull)?.takeIf { it.isNotBlank() } }.first()
    }

    suspend fun save(token: String) {
        val encrypted = withContext(Dispatchers.IO) { cipher.encrypt(token) }
        dataStore.edit { it[KEY_TOKEN] = encrypted }
    }

    suspend fun clear() {
        dataStore.edit { it.remove(KEY_TOKEN) }
    }

    private companion object {
        val KEY_TOKEN = stringPreferencesKey("session_token_encrypted")
    }
}
