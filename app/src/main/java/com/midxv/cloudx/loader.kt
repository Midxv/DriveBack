package com.midxv.cloudx

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.URL

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CustomMediaViewer(files: List<CloudFile>, initialFile: CloudFile, onClose: () -> Unit) {
    // Filter out folders so we only swipe through actual media/files
    val mediaFiles = remember(files) { files.filter { !it.isFolder } }
    val initialIndex = remember(mediaFiles, initialFile) { mediaFiles.indexOf(initialFile).coerceAtLeast(0) }
    val pagerState = rememberPagerState(initialPage = initialIndex, pageCount = { mediaFiles.size })

    // State for Immersive Mode (Tap to hide/show UI)
    var showUI by remember { mutableStateOf(true) }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = true)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            // Swipeable Pager for Media
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { showUI = !showUI } // Toggle immersive mode
                    )
            ) { page ->
                val file = mediaFiles[page]
                val isCurrentPage = pagerState.currentPage == page
                MediaPage(file = file, isCurrentPage = isCurrentPage)
            }

            // Modern MD3 Overlay UI
            AnimatedVisibility(
                visible = showUI,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                val currentFile = mediaFiles.getOrNull(pagerState.currentPage)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.8f), Color.Transparent)
                            )
                        )
                        .safeDrawingPadding()
                        .padding(horizontal = 16.dp, vertical = 16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .background(Color.White.copy(alpha = 0.15f), RoundedCornerShape(50))
                                .size(42.dp)
                        ) {
                            Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentFile?.name ?: "",
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${pagerState.currentPage + 1} of ${mediaFiles.size}",
                                color = Color.White.copy(alpha = 0.7f),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MediaPage(file: CloudFile, isCurrentPage: Boolean) {
    val fileNameLower = file.name.lowercase()
    val isVideo = fileNameLower.endsWith(".mp4") || fileNameLower.endsWith(".mkv") || fileNameLower.endsWith(".webm") || fileNameLower.endsWith(".mov")
    val isImage = fileNameLower.endsWith(".jpg") || fileNameLower.endsWith(".png") || fileNameLower.endsWith(".jpeg") || fileNameLower.endsWith(".webp") || fileNameLower.endsWith(".heic")
    val isPdf = fileNameLower.endsWith(".pdf")

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when {
            isVideo -> {
                if (isCurrentPage) {
                    val context = LocalContext.current
                    val exoPlayer = remember {
                        ExoPlayer.Builder(context).build().apply {
                            setMediaItem(MediaItem.fromUri(file.downloadUrl))
                            prepare()
                            playWhenReady = true
                        }
                    }
                    DisposableEffect(Unit) {
                        onDispose {
                            exoPlayer.stop()
                            exoPlayer.release()
                        }
                    }
                    AndroidView(factory = { ctx -> PlayerView(ctx).apply { player = exoPlayer } }, modifier = Modifier.fillMaxSize())
                } else {
                    // Show thumbnail with a play button icon for background/inactive pages to save memory
                    AsyncImage(model = file.thumbnailUrl ?: file.downloadUrl, contentDescription = file.name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                    Box(modifier = Modifier.background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(50)).padding(12.dp)) {
                        Icon(Icons.Filled.PlayCircleFilled, contentDescription = "Play", modifier = Modifier.size(64.dp), tint = Color.White)
                    }
                }
            }
            isImage -> {
                AsyncImage(model = file.downloadUrl, contentDescription = file.name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
            }
            isPdf -> {
                if (isCurrentPage) {
                    NativePdfViewer(url = file.downloadUrl)
                } else {
                    Icon(Icons.Outlined.PictureAsPdf, null, modifier = Modifier.size(80.dp), tint = Color.White)
                }
            }
            else -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.InsertDriveFile, null, modifier = Modifier.size(80.dp), tint = Color.White)
                    Spacer(Modifier.height(16.dp))
                    Text("Preview not available", color = Color.White)
                    Text(file.name, color = Color.Gray, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun NativePdfViewer(url: String) {
    var pdfFile by remember { mutableStateOf<File?>(null) }
    var pageCount by remember { mutableIntStateOf(0) }
    var renderer by remember { mutableStateOf<PdfRenderer?>(null) }
    val context = LocalContext.current

    LaunchedEffect(url) {
        withContext(Dispatchers.IO) {
            try {
                val connection = URL(url).openConnection()
                connection.connect()
                val input = connection.getInputStream()
                val file = File(context.cacheDir, "temp_render.pdf")
                val output = FileOutputStream(file)
                input.copyTo(output)
                output.close()
                input.close()
                pdfFile = file
            } catch (e: Exception) { }
        }
    }

    if (pdfFile != null) {
        DisposableEffect(pdfFile) {
            val pfd = ParcelFileDescriptor.open(pdfFile!!, ParcelFileDescriptor.MODE_READ_ONLY)
            val pdfRenderer = PdfRenderer(pfd)
            renderer = pdfRenderer
            pageCount = pdfRenderer.pageCount
            onDispose {
                pdfRenderer.close()
                pfd.close()
                pdfFile?.delete()
            }
        }

        LazyColumn(modifier = Modifier.fillMaxSize().background(Color.DarkGray)) {
            items(pageCount) { index ->
                var bitmap by remember { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(index) {
                    withContext(Dispatchers.IO) {
                        renderer?.let { r ->
                            val page = r.openPage(index)
                            val w = context.resources.displayMetrics.widthPixels
                            val h = (w.toFloat() / page.width * page.height).toInt()
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            page.close()
                            bitmap = bmp
                        }
                    }
                }
                if (bitmap != null) {
                    Image(bitmap = bitmap!!.asImageBitmap(), contentDescription = "Page $index", modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), contentScale = ContentScale.FillWidth)
                } else {
                    Box(modifier = Modifier.fillMaxWidth().height(400.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = MaterialTheme.colorScheme.primary) }
                }
            }
        }
    } else {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = Color.White)
                Spacer(Modifier.height(16.dp))
                Text("Downloading PDF securely...", color = Color.White)
            }
        }
    }
}