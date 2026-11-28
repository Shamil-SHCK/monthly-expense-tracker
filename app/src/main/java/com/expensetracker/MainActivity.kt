package com.expensetracker

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.expensetracker.data.preferences.UserPreferencesRepository
import com.expensetracker.ui.navigation.ExpenseNavGraph
import com.expensetracker.ui.security.BiometricLockGate
import com.expensetracker.ui.theme.ExpenseTrackerTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var userPreferencesRepository: UserPreferencesRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // FLAG_SECURE: blocks screenshots, screen recording, and Recent Apps thumbnails
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        setContent {
            ExpenseTrackerTheme {
                val lockEnabled by userPreferencesRepository.biometricLockEnabled
                    .collectAsStateWithLifecycle(initialValue = null)

                val currentLockSetting = lockEnabled
                if (currentLockSetting == null) {
                    Surface(modifier = Modifier.fillMaxSize()) {}
                } else {
                    BiometricLockGate(lockEnabled = currentLockSetting) { onLockNow ->
                        ExpenseNavGraph(onLockNow = onLockNow)
                    }
                }
            }
        }
    }
}
