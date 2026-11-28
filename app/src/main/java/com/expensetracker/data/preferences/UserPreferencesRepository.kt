package com.expensetracker.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.userDataStore: DataStore<Preferences> by preferencesDataStore(name = "user_prefs")

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    val currencySymbol: Flow<String> = context.userDataStore.data.map { prefs ->
        prefs[KEY_CURRENCY_SYMBOL] ?: DEFAULT_CURRENCY
    }

    val biometricLockEnabled: Flow<Boolean> = context.userDataStore.data.map { prefs ->
        prefs[KEY_BIOMETRIC_LOCK_ENABLED] ?: true
    }

    suspend fun setCurrencySymbol(symbol: String) {
        context.userDataStore.edit { prefs ->
            prefs[KEY_CURRENCY_SYMBOL] = symbol
        }
    }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        context.userDataStore.edit { prefs ->
            prefs[KEY_BIOMETRIC_LOCK_ENABLED] = enabled
        }
    }

    companion object {
        const val DEFAULT_CURRENCY = "₹"
        private val KEY_CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
        private val KEY_BIOMETRIC_LOCK_ENABLED = booleanPreferencesKey("biometric_lock_enabled")
    }
}
