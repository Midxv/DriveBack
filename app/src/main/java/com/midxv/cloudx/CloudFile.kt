package com.midxv.cloudx

data class CloudFile(
    val key: String,
    val name: String,
    val size: Long,
    val lastModified: Long,
    val isFolder: Boolean = false,
    val downloadUrl: String = "",
    val thumbnailUrl: String? = null // Holds the lightweight image URL
) {
    val isVideo: Boolean
        get() = name.endsWith(".mp4", ignoreCase = true) ||
                name.endsWith(".mkv", ignoreCase = true) ||
                name.endsWith(".webm", ignoreCase = true)||
                name.endsWith(".mov", true)

    val isImage: Boolean
        get() = name.endsWith(".jpg", ignoreCase = true) ||
                name.endsWith(".png", ignoreCase = true) ||
                name.endsWith(".jpeg", ignoreCase = true) ||
                name.endsWith(".webp", ignoreCase = true) ||
                name.endsWith(".heic", ignoreCase = true) // NEW: HEIC Support
}