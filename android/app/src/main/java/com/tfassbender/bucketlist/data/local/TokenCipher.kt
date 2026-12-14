package com.tfassbender.bucketlist.data.local

import android.content.Context
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import java.security.GeneralSecurityException
import java.util.Base64

/** Encrypts secrets before they are stored; [decryptOrNull] gives null for anything it can't decrypt. */
interface SecretCipher {
    fun encrypt(plainText: String): String
    fun decryptOrNull(encoded: String): String?
}

/**
 * Encrypts the session token with Tink (AES-256-GCM) before it goes into DataStore (doc/tech_stack.md,
 * "Android app"). Tink keeps its keyset in a private SharedPreferences file, itself encrypted with a master
 * key in the Android Keystore, so the key never lies in plain text on the device. Nothing is backed up
 * (data_extraction_rules.xml), and on another device the Keystore key doesn't exist anyway.
 */
class TokenCipher(context: Context) : SecretCipher {

    private val aead: Aead by lazy {
        AeadConfig.register()
        AndroidKeysetManager.Builder()
            .withSharedPref(context, KEYSET_NAME, KEYSET_PREFS)
            .withKeyTemplate(KeyTemplates.get("AES256_GCM"))
            .withMasterKeyUri(MASTER_KEY_URI)
            .build()
            .keysetHandle
            .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    }

    override fun encrypt(plainText: String): String =
        Base64.getEncoder().encodeToString(aead.encrypt(plainText.toByteArray(Charsets.UTF_8), ASSOCIATED_DATA))

    /** Returns null if the value can't be decrypted (e.g. the Keystore key was lost). */
    override fun decryptOrNull(encoded: String): String? = try {
        String(aead.decrypt(Base64.getDecoder().decode(encoded), ASSOCIATED_DATA), Charsets.UTF_8)
    } catch (_: GeneralSecurityException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    private companion object {
        const val KEYSET_NAME = "session_token_keyset"
        const val KEYSET_PREFS = "bucketlist_crypto"
        const val MASTER_KEY_URI = "android-keystore://bucketlist_session_master_key"
        val ASSOCIATED_DATA = "session_token".toByteArray(Charsets.UTF_8)
    }
}
