package com.midxv.cloudx

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshContainer
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun Home(
    viewModel: CloudViewModel,
    settingsManager: SettingsManager,
    drawerState: DrawerState
) {
    val context = LocalContext.current

    val displayedFiles by viewModel.displayedFiles.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val sortOrder by viewModel.sortOrder.collectAsState()
    val currentPath by viewModel.currentPath.collectAsState()
    val viewingFile by viewModel.viewingFile.collectAsState()
    val transferState by viewModel.transferState.collectAsState()

    var gridColumns by remember { mutableIntStateOf(settingsManager.getGridColumns()) }
    var showFabMenu by remember { mutableStateOf(false) }
    var showFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var selectedKeys by remember { mutableStateOf(setOf<String>()) }

    val isSelectionMode = selectedKeys.isNotEmpty()
    val scope = rememberCoroutineScope()
    val pullRefreshState = rememberPullToRefreshState()

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(contract = ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) viewModel.uploadFiles(context, uris)
    }

    BackHandler(enabled = isSelectionMode || currentPath.isNotEmpty() || viewingFile != null) {
        if (isSelectionMode) selectedKeys = emptySet()
        else if (viewingFile != null) viewModel.closeFile(context)
        else if (currentPath.isNotEmpty()) viewModel.navigateUp()
    }

    if (pullRefreshState.isRefreshing) {
        LaunchedEffect(true) { viewModel.fetchFiles(); pullRefreshState.endRefresh() }
    }

    viewingFile?.let { file -> MediaViewerDialog(file = file, onClose = { viewModel.closeFile(context) }) }

    if (showFolderDialog) {
        AlertDialog(
            onDismissRequest = { showFolderDialog = false },
            title = { Text("New Folder") },
            text = { OutlinedTextField(value = newFolderName, onValueChange = { newFolderName = it }, label = { Text("Folder Name") }, singleLine = true) },
            confirmButton = { TextButton(onClick = { if (newFolderName.isNotBlank()) viewModel.createFolder(newFolderName); showFolderDialog = false; newFolderName = "" }) { Text("Create") } },
            dismissButton = { TextButton(onClick = { showFolderDialog = false }) { Text("Cancel") } }
        )
    }

    Scaffold(
        topBar = {
            Crossfade(targetState = isSelectionMode, label = "TopBarAnimation") { selectionActive ->
                if (selectionActive) {
                    TopAppBar(
                        title = { Text("${selectedKeys.size} Selected") },
                        navigationIcon = { IconButton(onClick = { selectedKeys = emptySet() }) { Icon(Icons.Filled.Close, "Cancel") } },
                        actions = {
                            IconButton(onClick = { selectedKeys = if (selectedKeys.size == displayedFiles.size) emptySet() else displayedFiles.map { it.key }.toSet() }) { Icon(Icons.Filled.SelectAll, "All") }
                            IconButton(onClick = { viewModel.downloadSelectedFiles(context, displayedFiles.filter { it.key in selectedKeys }); selectedKeys = emptySet() }) { Icon(Icons.Filled.Download, "Download") }
                            IconButton(onClick = { viewModel.deleteFiles(selectedKeys.toList()); selectedKeys = emptySet() }) { Icon(Icons.Filled.Delete, "Delete") }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primaryContainer, titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer, actionIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer)
                    )
                } else {
                    Surface(shadowElevation = 2.dp, color = MaterialTheme.colorScheme.surface) {
                        Column {
                            // PHASE 1: Replaced statusBarsPadding with safeDrawingPadding to completely avoid notches
                            Row(modifier = Modifier.fillMaxWidth().safeDrawingPadding().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (currentPath.isNotEmpty()) IconButton(onClick = { viewModel.navigateUp() }) { Icon(Icons.Filled.ArrowBack, "Back") }
                                else IconButton(onClick = { scope.launch { drawerState.open() } }) { Icon(Icons.Filled.Menu, "Menu") }

                                OutlinedTextField(
                                    value = searchQuery, onValueChange = { viewModel.updateSearchQuery(it) }, modifier = Modifier.weight(1f).height(48.dp),
                                    placeholder = { Text("Search...", style = MaterialTheme.typography.bodyMedium) }, leadingIcon = { Icon(Icons.Filled.Search, null, modifier = Modifier.size(20.dp)) }, shape = RoundedCornerShape(24.dp), singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = Color.Transparent, focusedBorderColor = Color.Transparent, unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant, focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant)
                                )
                                IconButton(onClick = { viewModel.toggleSortOrder() }) { Icon(Icons.Filled.Sort, "Sort", tint = MaterialTheme.colorScheme.primary) }
                                IconButton(onClick = { gridColumns = when(gridColumns) { 1 -> 4; 4 -> 6; else -> 1 }; settingsManager.setGridColumns(gridColumns) }) { Icon(if (gridColumns == 1) Icons.Filled.GridView else Icons.Filled.ViewList, "View", tint = MaterialTheme.colorScheme.tertiary) }
                            }
                            if (currentPath.isNotEmpty()) Text(text = "Root / ${currentPath.dropLast(1).replace("/", " / ")}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            val fabScale by animateFloatAsState(targetValue = if (isSelectionMode) 0f else 1f, label = "fabScale")
            if (fabScale > 0f) {
                Box(modifier = Modifier.scale(fabScale)) {
                    ExtendedFloatingActionButton(onClick = { showFabMenu = true }, icon = { Icon(Icons.Filled.Add, "Add") }, text = { Text("New") }, containerColor = MaterialTheme.colorScheme.primaryContainer)
                    DropdownMenu(expanded = showFabMenu, onDismissRequest = { showFabMenu = false }) {
                        DropdownMenuItem(text = { Text("Create Folder") }, leadingIcon = { Icon(Icons.Outlined.CreateNewFolder, null) }, onClick = { showFabMenu = false; showFolderDialog = true })
                        DropdownMenuItem(text = { Text("Upload Files") }, leadingIcon = { Icon(Icons.Outlined.UploadFile, null) }, onClick = { showFabMenu = false; filePickerLauncher.launch("*/*") })
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding).nestedScroll(pullRefreshState.nestedScrollConnection)) {
            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp)) {

                Column(modifier = Modifier.fillMaxWidth().animateContentSize()) {
                    if (transferState != "Idle") {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
                        Text(transferState, style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.CenterHorizontally))
                    }
                }

                val contentState = if (isLoading && displayedFiles.isEmpty()) "Loading" else if (displayedFiles.isEmpty()) "Empty" else "List"
                Crossfade(targetState = contentState, label = "MainContent") { state ->
                    when (state) {
                        "Loading" -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                        "Empty" -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Empty Folder", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        "List" -> {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(gridColumns),
                                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize().padding(top = 8.dp)
                            ) {
                                items(items = displayedFiles, key = { it.key }) { file ->
                                    val isSelected = selectedKeys.contains(file.key)
                                    FileCard(
                                        file = file, columns = gridColumns, isSelected = isSelected, isSelectionMode = isSelectionMode,
                                        formatSize = { viewModel.formatSize(it) },
                                        onClick = { if (isSelectionMode) { selectedKeys = if (isSelected) selectedKeys - file.key else selectedKeys + file.key } else { if (file.isFolder) viewModel.navigateInto(file.key) else viewModel.openFile(file) } },
                                        onLongClick = { if (!isSelectionMode) selectedKeys = selectedKeys + file.key }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            PullToRefreshContainer(state = pullRefreshState, modifier = Modifier.align(Alignment.TopCenter))
        }
    }
}

@Composable
fun MediaViewerDialog(file: CloudFile, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = true)) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            if (file.isVideo) {
                val context = LocalContext.current
                val exoPlayer = remember { ExoPlayer.Builder(context).build().apply { setMediaItem(MediaItem.fromUri(file.downloadUrl)); prepare(); playWhenReady = true } }
                DisposableEffect(Unit) { onDispose { exoPlayer.stop(); exoPlayer.release() } }
                AndroidView(factory = { ctx -> PlayerView(ctx).apply { player = exoPlayer } }, modifier = Modifier.fillMaxSize())
            } else if (file.isImage) {
                AsyncImage(model = file.downloadUrl, contentDescription = file.name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
            } else {
                Column(modifier = Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.InsertDriveFile, null, modifier = Modifier.size(80.dp), tint = Color.White)
                    Spacer(Modifier.height(16.dp))
                    Text("Preview not available", color = Color.White)
                    Text(file.name, color = Color.Gray)
                }
            }

            // PHASE 1: Added safeDrawingPadding to ensure the close button isn't hidden under the notch
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .safeDrawingPadding()
                    .padding(16.dp)
                    .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(50))
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileCard(file: CloudFile, columns: Int, isSelected: Boolean, isSelectionMode: Boolean, formatSize: (Long) -> String, onClick: () -> Unit, onLongClick: () -> Unit, modifier: Modifier = Modifier) {
    val cardHeight = when(columns) { 1 -> 64.dp; 4 -> 90.dp; else -> 70.dp }
    val backgroundColor by animateColorAsState(if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant, label = "ColorAnim")

    Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = backgroundColor), modifier = modifier.fillMaxWidth().height(cardHeight).clip(RoundedCornerShape(12.dp)).combinedClickable(onClick = onClick, onLongClick = onLongClick)) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (columns == 1) {
                Row(modifier = Modifier.fillMaxSize().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                        if (file.isFolder) Icon(Icons.Filled.Folder, null, tint = MaterialTheme.colorScheme.primary)
                        else if (file.isImage || file.isVideo) AsyncImage(model = file.thumbnailUrl ?: file.downloadUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        else Icon(Icons.Outlined.InsertDriveFile, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(file.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (file.isFolder) "Folder" else formatSize(file.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Box(modifier = Modifier.animateContentSize()) {
                        if (isSelectionMode) {
                            RadioButton(selected = isSelected, onClick = null, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize().padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                        if (file.isFolder) Icon(Icons.Filled.Folder, null, tint = MaterialTheme.colorScheme.primary)
                        else if (file.isImage || file.isVideo) AsyncImage(model = file.thumbnailUrl ?: file.downloadUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        else Icon(Icons.Outlined.InsertDriveFile, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(file.name, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
                }

                Box(modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).animateContentSize()) {
                    if (isSelectionMode) {
                        Icon(imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked, contentDescription = "Select", tint = if (isSelected) MaterialTheme.colorScheme.primary else Color.LightGray, modifier = Modifier.size(20.dp).background(Color.White.copy(alpha = 0.6f), RoundedCornerShape(50)))
                    }
                }
            }
        }
    }
}