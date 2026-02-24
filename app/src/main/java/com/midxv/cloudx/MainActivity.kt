package com.midxv.cloudx

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.midxv.cloudx.ui.theme.CloudXTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val settingsManager = SettingsManager(this)

        setContent {
            var isDarkTheme by remember { mutableStateOf(settingsManager.isDarkTheme()) }

            DisposableEffect(Unit) {
                val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                    if (key == "DARK_THEME") isDarkTheme = settingsManager.isDarkTheme()
                }
                val prefs = applicationContext.getSharedPreferences("CloudX_Prefs", Context.MODE_PRIVATE)
                prefs.registerOnSharedPreferenceChangeListener(listener)
                onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
            }

            CloudXTheme(darkTheme = isDarkTheme) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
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
                }
            }
        }
    }
}