package com.midxv.cloudx

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import aws.sdk.kotlin.services.s3.S3Client
import aws.sdk.kotlin.services.s3.model.PutObjectRequest
import aws.smithy.kotlin.runtime.content.ByteStream
import aws.smithy.kotlin.runtime.content.fromFile
import aws.smithy.kotlin.runtime.net.url.Url
import java.io.File

class UploadWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val fileUriString = inputData.getString("FILE_URI") ?: return Result.failure()
        val fileName = inputData.getString("FILE_NAME") ?: "uploaded_file"

        return try {
            val file = getFileFromUri(applicationContext, Uri.parse(fileUriString))
            if (file == null || !file.exists()) {
                Log.e("UploadWorker", "File not found")
                return Result.failure()
            }

            // TODO: Replace with your actual Backblaze Application Key, Key ID, and Bucket Name
            val bucketName = "your-b2-bucket-name"
            val region = "us-west-004" // e.g., us-west-004

            // Initialize S3 Client pointing to Backblaze B2
            val s3Client = S3Client {
                this.region = region
                // Backblaze uses S3 compatible endpoints
                this.endpointUrl = Url.parse("https://s3.$region.backblazeb2.com")
                // Note: Credentials should ideally be provided via a secure provider or environment
                // credentialsProvider = StaticCredentialsProvider(Credentials("KEY_ID", "APPLICATION_KEY"))
            }

            // Upload the file
            s3Client.use { client ->
                val request = PutObjectRequest {
                    bucket = bucketName
                    key = fileName
                    body = ByteStream.fromFile(file)
                }

                client.putObject(request)
                Log.d("UploadWorker", "Upload successful: $fileName")
            }

            Result.success()
        } catch (e: Exception) {
            Log.e("UploadWorker", "Error uploading file", e)
            Result.retry()
        }
    }

    // Helper function to resolve URI to a standard File object (Simplified for example)
    private fun getFileFromUri(context: Context, uri: Uri): File? {
        // Implementation depends on whether you are copying streams to a temp cache file
        // or resolving an absolute path. For scoped storage, copy stream to context.cacheDir
        val tempFile = File(context.cacheDir, "temp_upload_file")
        context.contentResolver.openInputStream(uri)?.use { input ->
            tempFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        return tempFile
    }
}