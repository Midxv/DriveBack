package com.midxv.cloudx

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import aws.sdk.kotlin.runtime.auth.credentials.StaticCredentialsProvider
import aws.sdk.kotlin.services.s3.S3Client
import aws.sdk.kotlin.services.s3.model.*
import aws.sdk.kotlin.services.s3.presigners.presignGetObject
import aws.smithy.kotlin.runtime.auth.awscredentials.Credentials
import aws.smithy.kotlin.runtime.content.ByteStream
import aws.smithy.kotlin.runtime.content.fromFile
import aws.smithy.kotlin.runtime.net.url.Url
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.io.File
import java.text.DecimalFormat
import kotlin.time.Duration.Companion.hours

class CloudViewModel : ViewModel() {

    private var s3Client: S3Client? = null
    private var activeBucketName: String = ""

    private val uploadScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var cacheCleanupJob: Job? = null

    // PHASE 2: Bucket Stats State
    private val _bucketName = MutableStateFlow("")
    val bucketName: StateFlow<String> = _bucketName.asStateFlow()

    private val _totalStorageUsed = MutableStateFlow(0L)
    val totalStorageUsed: StateFlow<Long> = _totalStorageUsed.asStateFlow()

    private val _files = MutableStateFlow<List<CloudFile>>(emptyList())
    val files: StateFlow<List<CloudFile>> = _files.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _currentPath = MutableStateFlow("")
    val currentPath: StateFlow<String> = _currentPath.asStateFlow()

    private val _viewingFile = MutableStateFlow<CloudFile?>(null)
    val viewingFile: StateFlow<CloudFile?> = _viewingFile.asStateFlow()

    private val _transferState = MutableStateFlow("Idle")
    val transferState: StateFlow<String> = _transferState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortOrder = MutableStateFlow("Name")
    val sortOrder: StateFlow<String> = _sortOrder.asStateFlow()

    val displayedFiles: StateFlow<List<CloudFile>> = combine(_files, _searchQuery, _sortOrder) { currentFiles, query, sort ->
        var result = currentFiles
        if (query.isNotEmpty()) result = result.filter { it.name.contains(query, ignoreCase = true) }
        when (sort) {
            "Name" -> result = result.sortedBy { it.name.lowercase() }
            "Date" -> result = result.sortedByDescending { it.lastModified }
            "Size" -> result = result.sortedByDescending { it.size }
        }
        result
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    suspend fun verifyCredentials(bucketName: String, region: String, keyId: String, appKey: String): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val testClient = S3Client {
                    this.region = region
                    this.endpointUrl = Url.parse("https://s3.$region.backblazeb2.com")
                    this.credentialsProvider = StaticCredentialsProvider(Credentials(keyId, appKey))
                }
                testClient.use { client -> client.listObjectsV2(ListObjectsV2Request { bucket = bucketName; maxKeys = 1 }) }
                true
            } catch (e: Exception) {
                false
            }
        }
    }

    fun initializeAndFetch(bucketName: String, region: String, keyId: String, appKey: String) {
        activeBucketName = bucketName
        _bucketName.value = bucketName // PHASE 2

        s3Client = S3Client {
            this.region = region
            this.endpointUrl = Url.parse("https://s3.$region.backblazeb2.com")
            this.credentialsProvider = StaticCredentialsProvider(Credentials(keyId, appKey))
        }
        fetchFiles()
        fetchBucketUsage() // PHASE 2
    }

    // PHASE 2: Securely calculate total bucket size
    private fun fetchBucketUsage() {
        val client = s3Client ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                var totalSize = 0L
                var token: String? = null
                do {
                    val request = ListObjectsV2Request {
                        bucket = activeBucketName
                        continuationToken = token
                    }
                    val response = client.listObjectsV2(request)
                    response.contents?.forEach { obj ->
                        totalSize += obj.size ?: 0L
                    }
                    token = response.nextContinuationToken
                } while (token != null)

                _totalStorageUsed.value = totalSize
            } catch (e: Exception) {
                Log.e("CloudViewModel", "Failed to fetch bucket usage", e)
            }
        }
    }

    fun fetchFiles() {
        val client = s3Client ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _isLoading.value = true
            try {
                val request = ListObjectsV2Request { bucket = activeBucketName; prefix = _currentPath.value; delimiter = "/" }
                val response = client.listObjectsV2(request)
                val cloudFiles = mutableListOf<CloudFile>()

                response.commonPrefixes?.forEach { prefixObj ->
                    val folderName = prefixObj.prefix?.removeSuffix("/")?.substringAfterLast("/") ?: "Folder"
                    cloudFiles.add(CloudFile(key = prefixObj.prefix ?: "", name = folderName, size = 0L, lastModified = 0L, isFolder = true))
                }

                response.contents?.forEach { obj ->
                    val key = obj.key ?: return@forEach
                    val fileName = key.substringAfterLast("/")

                    if (!key.endsWith("/") && !fileName.startsWith(".thumb_")) {
                        val fileReq = GetObjectRequest { bucket = activeBucketName; this.key = key }
                        val fileUrl = client.presignGetObject(fileReq, 12.hours).url.toString()

                        val pathPart = if (key.contains("/")) key.substringBeforeLast("/") + "/" else ""
                        val thumbKey = "${pathPart}.thumb_$fileName.jpg"
                        val thumbReq = GetObjectRequest { bucket = activeBucketName; this.key = thumbKey }
                        val thumbUrl = client.presignGetObject(thumbReq, 12.hours).url.toString()

                        cloudFiles.add(CloudFile(key = key, name = fileName, size = obj.size ?: 0L, lastModified = obj.lastModified?.epochSeconds ?: 0L, isFolder = false, downloadUrl = fileUrl, thumbnailUrl = thumbUrl))
                    }
                }
                _files.value = cloudFiles
            } catch (e: Exception) {
                Log.e("CloudViewModel", "Error fetching files", e)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun navigateInto(folderKey: String) { _currentPath.value = folderKey; fetchFiles() }

    fun navigateUp() {
        val current = _currentPath.value
        if (current.isNotEmpty()) {
            val pathWithoutTrailingSlash = current.dropLast(1)
            _currentPath.value = if (pathWithoutTrailingSlash.contains("/")) pathWithoutTrailingSlash.substringBeforeLast("/") + "/" else ""
            fetchFiles()
        }
    }

    fun openFile(file: CloudFile) {
        cacheCleanupJob?.cancel()
        _viewingFile.value = file
    }

    fun closeFile(context: Context) {
        _viewingFile.value = null
        scheduleSmartCacheCleanup(context)
    }

    fun formatSize(size: Long): String {
        if (size <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (Math.log10(size.toDouble()) / Math.log10(1024.0)).toInt()
        return DecimalFormat("#,##0.#").format(size / Math.pow(1024.0, digitGroups.toDouble())) + " " + units[digitGroups]
    }

    fun updateSearchQuery(query: String) { _searchQuery.value = query }
    fun toggleSortOrder() { _sortOrder.value = when (_sortOrder.value) { "Name" -> "Date"; "Date" -> "Size"; else -> "Name" } }

    fun createFolder(folderName: String) {
        val client = s3Client ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _transferState.value = "Creating Folder..."
            try {
                client.putObject(PutObjectRequest { bucket = activeBucketName; key = "${_currentPath.value}$folderName/"; body = ByteStream.fromString("") })
                fetchFiles()
            } catch (e: Exception) { } finally { _transferState.value = "Idle" }
        }
    }

    fun uploadFiles(context: Context, uris: List<Uri>) {
        if (uris.isEmpty()) return
        val client = s3Client ?: return

        val serviceIntent = Intent(context, UploadForegroundService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent)
        } else {
            context.startService(serviceIntent)
        }

        uploadScope.launch {
            _isLoading.value = true
            _transferState.value = "Uploading ${uris.size} file(s)..."

            try {
                uris.map { uri ->
                    launch {
                        try {
                            val fileName = getFileName(context, uri) ?: "upload_${System.currentTimeMillis()}"
                            val isVideo = fileName.endsWith(".mp4", true) || fileName.endsWith(".mkv", true) || fileName.endsWith(".webm", true)
                            val isImage = fileName.endsWith(".jpg", true) || fileName.endsWith(".png", true) || fileName.endsWith(".jpeg", true) || fileName.endsWith(".webp", true) || fileName.endsWith(".heic", true)

                            val fullKey = "${_currentPath.value}$fileName"
                            val tempFile = File(context.cacheDir, fileName)

                            context.contentResolver.openInputStream(uri)?.use { input ->
                                tempFile.outputStream().use { output -> input.copyTo(output) }
                            }

                            if (isImage || isVideo) {
                                val thumbFile = generateSecureThumbnail(context, tempFile, isVideo)
                                if (thumbFile != null) {
                                    client.putObject(PutObjectRequest { bucket = activeBucketName; key = "${_currentPath.value}.thumb_$fileName.jpg"; body = ByteStream.fromFile(thumbFile) })
                                    thumbFile.delete()
                                }
                            }

                            client.putObject(PutObjectRequest { bucket = activeBucketName; key = fullKey; body = ByteStream.fromFile(tempFile) })

                            tempFile.delete()
                        } catch (e: Exception) {
                            Log.e("CloudViewModel", "Failed to upload file", e)
                        }
                    }
                }.forEach { it.join() }
            } finally {
                context.stopService(serviceIntent)
                _transferState.value = "Idle"
                fetchFiles()
                fetchBucketUsage() // PHASE 2: Update usage after upload
            }
        }
    }

    fun deleteFiles(keys: List<String>) {
        val client = s3Client ?: return
        if (keys.isEmpty()) return

        viewModelScope.launch(Dispatchers.IO) {
            _isLoading.value = true
            _transferState.value = "Deleting ${keys.size} item(s)..."
            try {
                keys.chunked(1000).forEach { chunk ->
                    val objectsToDelete = chunk.map { ObjectIdentifier { key = it } }
                    client.deleteObjects(DeleteObjectsRequest { bucket = activeBucketName; delete = Delete { objects = objectsToDelete } })
                }
                fetchFiles()
                fetchBucketUsage() // PHASE 2: Update usage after delete
            } catch (e: Exception) { } finally { _transferState.value = "Idle" }
        }
    }

    fun downloadSelectedFiles(context: Context, files: List<CloudFile>) {
        val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        for (file in files) {
            if (file.isFolder || file.downloadUrl.isBlank()) continue
            try {
                val request = DownloadManager.Request(Uri.parse(file.downloadUrl))
                    .setTitle(file.name).setDescription("Downloading file from CloudX")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, file.name)
                downloadManager.enqueue(request)
            } catch (e: Exception) { }
        }
    }

    private fun scheduleSmartCacheCleanup(context: Context) {
        cacheCleanupJob?.cancel()
        cacheCleanupJob = viewModelScope.launch(Dispatchers.IO) {
            delay(5 * 60 * 1000)
            try {
                context.cacheDir.deleteRecursively()
            } catch (e: Exception) { }
        }
    }

    fun clearCache(context: Context) { viewModelScope.launch(Dispatchers.IO) { context.cacheDir.deleteRecursively() } }

    private suspend fun generateSecureThumbnail(context: Context, sourceFile: File, isVideo: Boolean): File? = withContext(Dispatchers.IO) {
        try {
            val bitmap: Bitmap? = if (isVideo) {
                val retriever = MediaMetadataRetriever()
                retriever.setDataSource(sourceFile.absolutePath)
                val frame = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                retriever.release()
                frame
            } else {
                BitmapFactory.decodeFile(sourceFile.absolutePath)
            }

            if (bitmap == null) return@withContext null

            val maxSide = Math.max(bitmap.width, bitmap.height)
            val ratio = if (maxSide > 0) 300.0f / maxSide else 1f
            val scaledWidth = Math.max(1, Math.round(ratio * bitmap.width))
            val scaledHeight = Math.max(1, Math.round(ratio * bitmap.height))
            val scaledBitmap = Bitmap.createScaledBitmap(bitmap, scaledWidth, scaledHeight, true)

            val secureDir = context.getDir("secure_thumbs", Context.MODE_PRIVATE)
            val thumbFile = File(secureDir, "temp_thumb_${System.currentTimeMillis()}.jpg")
            thumbFile.outputStream().use { scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 70, it) }
            thumbFile
        } catch (e: Exception) { null }
    }

    private fun getFileName(context: Context, uri: Uri): String? {
        var result: String? = null
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) result = cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
            }
        }
        return result ?: uri.path?.substringAfterLast('/')
    }
}