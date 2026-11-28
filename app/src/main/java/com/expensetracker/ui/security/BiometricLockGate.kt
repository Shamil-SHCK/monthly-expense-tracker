package com.expensetracker.ui.security

import android.os.SystemClock
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

private const val GRACE_PERIOD_MS = 30_000L
private const val ALLOWED_AUTHENTICATORS = BIOMETRIC_STRONG or DEVICE_CREDENTIAL

@Composable
fun BiometricLockGate(
    lockEnabled: Boolean,
    onLockStateChanged: ((() -> Unit) -> Unit)? = null,
    content: @Composable (onLockNow: () -> Unit) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val lifecycleOwner = LocalLifecycleOwner.current

    var isLocked by rememberSaveable { mutableStateOf(lockEnabled) }
    var authError by remember { mutableStateOf<String?>(null) }
    var backgroundedAtElapsed by rememberSaveable { mutableStateOf<Long?>(null) }
    var promptActive by remember { mutableStateOf(false) }

    // If user disables biometric lock in Settings, ensure we don't stay locked
    LaunchedEffect(lockEnabled) {
        if (!lockEnabled) {
            isLocked = false
            authError = null
        }
    }

    val triggerPrompt: () -> Unit = remember(activity, lockEnabled) {
        {
            if (activity != null && lockEnabled && !promptActive) {
                val biometricManager = BiometricManager.from(activity)
                val canAuth = biometricManager.canAuthenticate(ALLOWED_AUTHENTICATORS)
                if (canAuth == BiometricManager.BIOMETRIC_SUCCESS) {
                    promptActive = true
                    authError = null
                    val executor = ContextCompat.getMainExecutor(activity)
                    val prompt = BiometricPrompt(
                        activity,
                        executor,
                        object : BiometricPrompt.AuthenticationCallback() {
                            override fun onAuthenticationSucceeded(
                                result: BiometricPrompt.AuthenticationResult
                            ) {
                                promptActive = false
                                isLocked = false
                                authError = null
                            }

                            override fun onAuthenticationError(
                                errorCode: Int,
                                errString: CharSequence
                            ) {
                                promptActive = false
                                authError = errString.toString()
                            }

                            override fun onAuthenticationFailed() {
                                authError = "Authentication failed. Try again."
                            }
                        }
                    )
                    val promptInfo = BiometricPrompt.PromptInfo.Builder()
                        .setTitle("Unlock Expense Tracker")
                        .setSubtitle("Verify your identity to access your private ledger")
                        .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
                        .build()
                    prompt.authenticate(promptInfo)
                } else {
                    // Device has no biometric or screen lock enrolled; unlock to avoid lockout
                    isLocked = false
                    authError = null
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner, lockEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    if (lockEnabled) {
                        backgroundedAtElapsed = SystemClock.elapsedRealtime()
                    }
                }
                Lifecycle.Event.ON_START -> {
                    val stoppedAt = backgroundedAtElapsed
                    if (lockEnabled && stoppedAt != null) {
                        val elapsed = SystemClock.elapsedRealtime() - stoppedAt
                        if (elapsed >= GRACE_PERIOD_MS) {
                            isLocked = true
                        }
                    }
                    backgroundedAtElapsed = null
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(isLocked, lockEnabled) {
        if (isLocked && lockEnabled) {
            triggerPrompt()
        }
    }

    val lockNow: () -> Unit = remember(lockEnabled) {
        {
            if (lockEnabled) {
                isLocked = true
            }
        }
    }

    LaunchedEffect(lockNow) {
        onLockStateChanged?.invoke(lockNow)
    }

    if (isLocked && lockEnabled) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Locked",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(64.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Expense Tracker Locked",
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = authError ?: "Authenticate with biometrics or device PIN to continue.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (authError != null) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(onClick = triggerPrompt) {
                    Text("Unlock")
                }
            }
        }
    } else {
        content(lockNow)
    }
}
