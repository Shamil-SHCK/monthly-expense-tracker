package com.expensetracker.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.expensetracker.data.preferences.UserPreferencesRepository
import com.expensetracker.data.security.EncryptedBackupManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject

data class SettingsUiState(
    val currencySymbol: String = UserPreferencesRepository.DEFAULT_CURRENCY,
    val biometricLockEnabled: Boolean = true
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val backupManager: EncryptedBackupManager
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        userPreferencesRepository.currencySymbol,
        userPreferencesRepository.biometricLockEnabled
    ) { currency, biometric ->
        SettingsUiState(
            currencySymbol = currency,
            biometricLockEnabled = biometric
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    fun setCurrencySymbol(symbol: String) {
        viewModelScope.launch {
            userPreferencesRepository.setCurrencySymbol(symbol)
        }
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setBiometricLockEnabled(enabled)
        }
    }

    suspend fun exportEncryptedBackup(outputStream: OutputStream, password: String) =
        withContext(Dispatchers.IO) {
            backupManager.exportBackup(outputStream, password)
        }

    suspend fun restoreEncryptedBackup(inputStream: InputStream, password: String): Int =
        withContext(Dispatchers.IO) {
            backupManager.restoreBackup(inputStream, password)
        }
}
