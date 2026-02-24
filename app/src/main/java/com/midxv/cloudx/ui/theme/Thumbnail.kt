package com.midxv.cloudx.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.midxv.cloudx.CloudFile

@Composable
fun FileThumbnail(file: CloudFile, modifier: Modifier = Modifier) {
    val context = LocalContext.current

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (file.isImage || file.isVideo) {

            // Just fetches the lightweight .thumb_ file!
            val request = ImageRequest.Builder(context)
                .data(file.thumbnailUrl)
                .crossfade(true)
                .build()

            AsyncImage(
                model = request,
                contentDescription = file.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            if (file.isVideo) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.PlayCircle, "Play Video", modifier = Modifier.size(36.dp), tint = Color.White)
                }
            }

        } else {
            // Generic icons for PDFs, Zips, and Documents
            val icon = when {
                file.name.endsWith(".pdf", ignoreCase = true) -> Icons.Outlined.PictureAsPdf
                file.name.endsWith(".zip", ignoreCase = true) || file.name.endsWith(".rar", ignoreCase = true) -> Icons.Outlined.FolderZip
                else -> Icons.Outlined.InsertDriveFile
            }
            Icon(icon, "File", modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}