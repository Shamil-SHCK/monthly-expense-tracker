package com.expensetracker.data.security

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton

private val Context.securityDataStore: DataStore<Preferences> by preferencesDataStore(name = "security_prefs")

/**
 * Manages the 256-bit SQLCipher database passphrase using Google Tink backed by
 * the Android Keystore, persisting the encrypted passphrase in Jetpack DataStore.
 */
@Singleton
class DatabaseKeyManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val mutex = Mutex()

    private val aead: Aead by lazy {
        AeadConfig.register()
        AndroidKeysetManager.Builder()
            .withSharedPref(context, KEYSET_NAME, KEYSET_PREF_FILE)
            .withKeyTemplate(KeyTemplates.get("AES256_GCM"))
            .withMasterKeyUri(MASTER_KEY_URI)
            .build()
            .keysetHandle
            .getPrimitive(Aead::class.java)
    }

    /**
     * Returns the 32-byte SQLCipher passphrase, generating and persisting a new
     * Tink-encrypted passphrase on first launch.
     */
    suspend fun getOrCreatePassphrase(): ByteArray = mutex.withLock {
        val prefs = context.securityDataStore.data.first()
        val encodedCiphertext = prefs[KEY_ENCRYPTED_DB_PASSPHRASE]
        if (encodedCiphertext != null) {
            val ciphertext = Base64.decode(encodedCiphertext, Base64.NO_WRAP)
            return@withLock aead.decrypt(ciphertext, ASSOCIATED_DATA)
        }

        val passphrase = ByteArray(PASSPHRASE_LENGTH_BYTES).also {
            SecureRandom().nextBytes(it)
        }
        val ciphertext = aead.encrypt(passphrase, ASSOCIATED_DATA)
        val encoded = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        context.securityDataStore.edit { mutablePrefs ->
            mutablePrefs[KEY_ENCRYPTED_DB_PASSPHRASE] = encoded
        }
        passphrase
    }

    companion object {
        private const val KEYSET_NAME = "expense_tracker_tink_keyset"
        private const val KEYSET_PREF_FILE = "expense_tracker_tink_keyset_prefs"
        private const val MASTER_KEY_URI = "android-keystore://expense_tracker_master_key"
        private const val PASSPHRASE_LENGTH_BYTES = 32
        private val ASSOCIATED_DATA = "expense_tracker_sqlcipher_passphrase_v1".toByteArray(Charsets.UTF_8)
        private val KEY_ENCRYPTED_DB_PASSPHRASE = stringPreferencesKey("encrypted_db_passphrase")
    }
}
