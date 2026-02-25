package com.midxv.cloudx

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import com.midxv.cloudx.ui.theme.CloudXTheme

class MainActivity : FragmentActivity() { // FragmentActivity is strictly required for BiometricPrompt
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val settingsManager = SettingsManager(this)

        setContent {
            var isDarkTheme by remember { mutableStateOf(settingsManager.isDarkTheme()) }
            var isAuthenticated by remember { mutableStateOf(!settingsManager.isBiometricLockEnabled()) }
            var showRetryButton by remember { mutableStateOf(false) }

            DisposableEffect(Unit) {
                val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                    if (key == "DARK_THEME") isDarkTheme = settingsManager.isDarkTheme()
                }
                val prefs = applicationContext.getSharedPreferences("CloudX_Prefs", Context.MODE_PRIVATE)
                prefs.registerOnSharedPreferenceChangeListener(listener)
                onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
            }

            // Function to trigger the Biometric Prompt natively
            fun authenticate() {
                val executor = ContextCompat.getMainExecutor(this@MainActivity)
                val biometricPrompt = BiometricPrompt(this@MainActivity, executor,
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                            isAuthenticated = true
                            showRetryButton = false
                        }
                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                            // Fix: Instead of closing the app, show the retry screen
                            showRetryButton = true
                            Toast.makeText(this@MainActivity, "Authentication required to access files.", Toast.LENGTH_SHORT).show()
                        }
                    })

                val promptInfo = BiometricPrompt.PromptInfo.Builder()
                    .setTitle("Unlock CloudX")
                    .setSubtitle("Confirm your identity to access your cloud files")
                    .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                    .build()

                biometricPrompt.authenticate(promptInfo)
            }

            // Trigger automatically on app launch if enabled
            LaunchedEffect(Unit) {
                if (settingsManager.isBiometricLockEnabled() && !isAuthenticated) {
                    authenticate()
                }
            }

            CloudXTheme(darkTheme = isDarkTheme) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if (isAuthenticated) {
                        val viewModel: CloudViewModel = viewModel()
                        var isLoggedIn by remember { mutableStateOf(settingsManager.hasCredentials()) }

                        if (isLoggedIn) {
                            LaunchedEffect(Unit) {
                                viewModel.initializeAndFetch(
                                    bucketName = settingsManager.getBucketName(),
                                    region = settingsManager.getRegion(),
                                    keyId = settingsManager.getKeyId(),
                                    appKey = settingsManager.getAppKey()
                                )
                            }
                            CloudXApp(
                                viewModel = viewModel,
                                settingsManager = settingsManager,
                                onLogout = { settingsManager.logout(); isLoggedIn = false }
                            )
                        } else {
                            SetupScreen(
                                viewModel = viewModel,
                                onCredentialsSaved = { bucket, region, keyId, appKey ->
                                    settingsManager.saveCredentials(bucket, region, keyId, appKey)
                                    isLoggedIn = true
                                }
                            )
                        }
                    } else {
                        // Locked State UI
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            if (showRetryButton) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = "Locked",
                                        modifier = Modifier.size(64.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text("App is locked", style = MaterialTheme.typography.titleLarge)
                                    Spacer(modifier = Modifier.height(24.dp))
                                    Button(
                                        onClick = { authenticate() },
                                        shape = MaterialTheme.shapes.medium
                                    ) {
                                        Text("Unlock App")
                                    }
                                }
                            } else {
                                CircularProgressIndicator()
                            }
                        }
                    }
                }
            }
        }
    }
}