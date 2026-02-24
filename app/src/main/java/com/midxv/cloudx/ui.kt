package com.midxv.cloudx

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudXApp(viewModel: CloudViewModel, settingsManager: SettingsManager, onLogout: () -> Unit) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var currentScreen by remember { mutableStateOf("Drive") }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.width(280.dp),
                drawerContainerColor = MaterialTheme.colorScheme.surface
            ) {
                Spacer(Modifier.height(24.dp))
                Text(
                    text = "CloudX",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                HorizontalDivider()
                NavigationDrawerItem(
                    icon = { Icon(Icons.Outlined.Folder, null) },
                    label = { Text("My Drive") },
                    selected = currentScreen == "Drive",
                    onClick = {
                        currentScreen = "Drive"
                        scope.launch { drawerState.close() }
                    }
                )
                NavigationDrawerItem(
                    icon = { Icon(Icons.Outlined.Settings, null) },
                    label = { Text("Settings") },
                    selected = currentScreen == "Settings",
                    onClick = {
                        currentScreen = "Settings"
                        scope.launch { drawerState.close() }
                    }
                )
            }
        }
    ) {
        if (currentScreen == "Settings") {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("Settings") },
                        navigationIcon = {
                            IconButton(onClick = { currentScreen = "Drive" }) {
                                Icon(Icons.Filled.ArrowBack, "Back")
                            }
                        }
                    )
                }
            ) { innerPadding ->
                SettingsScreen(
                    settingsManager = settingsManager,
                    viewModel = viewModel,
                    context = context,
                    innerPadding = innerPadding,
                    onLogout = onLogout
                )
            }
        } else {
            // This properly calls your Home.kt file!
            Home(
                viewModel = viewModel,
                settingsManager = settingsManager,
                drawerState = drawerState
            )
        }
    }
}

@Composable
fun SettingsScreen(
    settingsManager: SettingsManager,
    viewModel: CloudViewModel,
    context: android.content.Context,
    innerPadding: PaddingValues,
    onLogout: () -> Unit
) {
    var wifiOnly by remember { mutableStateOf(settingsManager.isWifiOnly()) }
    var isDarkTheme by remember { mutableStateOf(settingsManager.isDarkTheme()) }
    var maxCacheSize by remember { mutableFloatStateOf(settingsManager.getCacheSize().toFloat()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .padding(16.dp)
    ) {
        Text("Network Preferences", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Transfer Only on Wi-Fi")
            Switch(checked = wifiOnly, onCheckedChange = { wifiOnly = it; settingsManager.setWifiOnly(it) })
        }

        Spacer(Modifier.height(24.dp))

        Text("Appearance", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Dark Theme (Gray/Blue/Red)")
            Switch(checked = isDarkTheme, onCheckedChange = { isDarkTheme = it; settingsManager.setDarkTheme(it) })
        }

        Spacer(Modifier.height(24.dp))

        Text("Storage & Cache", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        Text("Max Cache Size: ${maxCacheSize.toInt()} MB", style = MaterialTheme.typography.bodyMedium)
        Slider(
            value = maxCacheSize,
            onValueChange = { maxCacheSize = it },
            onValueChangeFinished = { settingsManager.setCacheSize(maxCacheSize.toInt()) },
            valueRange = 100f..2000f,
            steps = 19
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { viewModel.clearCache(context) },
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text("Clear All Cache")
        }

        Spacer(Modifier.weight(1f))

        OutlinedButton(
            onClick = onLogout,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
        ) {
            Text("Logout & Clear Credentials")
        }
    }
}