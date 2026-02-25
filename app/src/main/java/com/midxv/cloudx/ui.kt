package com.midxv.cloudx

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudXApp(viewModel: CloudViewModel, settingsManager: SettingsManager, onLogout: () -> Unit) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var currentScreen by remember { mutableStateOf("Drive") }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Observe Bucket Stats
    val bucketName by viewModel.bucketName.collectAsState()
    val totalStorageUsed by viewModel.totalStorageUsed.collectAsState()

    // PHASE 4: System Back Button logic fixes
    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }
    BackHandler(enabled = currentScreen == "Settings" && !drawerState.isOpen) {
        currentScreen = "Drive"
    }

    // PHASE 3: Auto Update Checker (Runs once every 3 days)
    LaunchedEffect(Unit) {
        val lastCheck = settingsManager.getLastUpdateCheck()
        val currentTime = System.currentTimeMillis()
        val threeDaysInMillis = 3L * 24 * 60 * 60 * 1000

        if (currentTime - lastCheck > threeDaysInMillis) {
            viewModel.checkForUpdates(context, manualCheck = false)
            settingsManager.setLastUpdateCheck(currentTime)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.width(280.dp),
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                windowInsets = WindowInsets.safeDrawing // Notch Safe
            ) {
                Spacer(Modifier.height(16.dp))

                // Header Area
                Text(
                    text = "CloudX",
                    modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 4.dp),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )

                // Storage Info Display
                if (bucketName.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.CloudQueue, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(text = bucketName, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(text = "Used: ${viewModel.formatSize(totalStorageUsed)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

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

                // Support Button
                NavigationDrawerItem(
                    icon = { Icon(Icons.Outlined.HelpOutline, null) },
                    label = { Text("Support (GitHub)") },
                    selected = false,
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/midxv/driveback"))
                        context.startActivity(intent)
                        scope.launch { drawerState.close() }
                    }
                )

                Spacer(Modifier.weight(1f)) // Pushes the copyright text to the bottom

                // Copyright Footer (Updated to v1.1)
                Text(
                    text = "© ${Calendar.getInstance().get(Calendar.YEAR)} CloudX by midxv v1.1",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(16.dp)
                        .align(Alignment.CenterHorizontally)
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    ) {
        // SMOOTH ANIMATED SCREEN TRANSITIONS
        AnimatedContent(
            targetState = currentScreen,
            transitionSpec = {
                // Fades in and slides up slightly, while the old screen fades out and slides down
                (fadeIn(animationSpec = tween(300)) + slideInVertically(animationSpec = tween(300)) { height -> height / 8 })
                    .togetherWith(fadeOut(animationSpec = tween(300)) + slideOutVertically(animationSpec = tween(300)) { height -> -height / 8 })
            },
            label = "ScreenTransition"
        ) { targetScreen ->
            if (targetScreen == "Settings") {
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
                Home(
                    viewModel = viewModel,
                    settingsManager = settingsManager,
                    drawerState = drawerState
                )
            }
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
    var biometricLock by remember { mutableStateOf(settingsManager.isBiometricLockEnabled()) } // PHASE 4
    var maxCacheSize by remember { mutableFloatStateOf(settingsManager.getCacheSize().toFloat()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .padding(16.dp)
    ) {
        // PHASE 4: Security Settings
        Text("Security", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Biometric App Lock")
            Switch(checked = biometricLock, onCheckedChange = { biometricLock = it; settingsManager.setBiometricLock(it) })
        }
        Spacer(Modifier.height(24.dp))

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

        Spacer(Modifier.height(24.dp))

        // PHASE 3 & 4: Manual Update Checker Button (Updated to v1.1)
        Text("About", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { viewModel.checkForUpdates(context, manualCheck = true) },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
            shape = RoundedCornerShape(8.dp)
        ) {
            Icon(Icons.Outlined.SystemUpdate, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Check for Updates (v1.1)")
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