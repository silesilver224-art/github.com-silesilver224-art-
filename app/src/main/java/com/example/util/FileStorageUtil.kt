package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

data class StorageSummary(
    val artworkBytes: Long,
    val audioBytes: Long,
    val databaseBytes: Long
) {
    val totalBytes: Long get() = artworkBytes + audioBytes + databaseBytes
}

object FileStorageUtil {
    private const val ARTWORK_DIR = "studio_artwork"
    private const val AUDIO_DIR = "studio_audio"

    fun hasNetworkConnection(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun isPlayableAudioFile(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        val file = File(path)
        return file.exists() && file.isFile && file.length() > 0L
    }

    suspend fun saveArtworkBitmap(context: Context, bitmap: Bitmap): String =
        withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, ARTWORK_DIR).apply { mkdirs() }
            val file = File(dir, "cover_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            file.absolutePath
        }

    suspend fun importArtworkFromUri(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val mime = context.contentResolver.getType(uri).orEmpty()
                val ext = when {
                    mime.contains("png", ignoreCase = true) -> "png"
                    mime.contains("webp", ignoreCase = true) -> "webp"
                    else -> "jpg"
                }
                val dir = File(context.filesDir, ARTWORK_DIR).apply { mkdirs() }
                val dest = File(dir, "cover_import_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.$ext")
                val input = context.contentResolver.openInputStream(uri)
                    ?: error("Could not read selected image.")
                input.use { src ->
                    FileOutputStream(dest).use { dst ->
                        src.copyTo(dst)
                    }
                }
                if (dest.length() <= 0L) {
                    dest.delete()
                    error("Selected image file was empty.")
                }
                dest.absolutePath
            }
        }

    suspend fun exportTextToUri(context: Context, content: String, destinationUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val output = context.contentResolver.openOutputStream(destinationUri)
                    ?: error("Could not open destination file for writing.")
                output.bufferedWriter(Charsets.UTF_8).use { writer ->
                    writer.write(content)
                }
                Unit
            }
        }

    suspend fun importAudioFromUri(context: Context, uri: Uri): Result<Pair<String, String>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val displayName = queryDisplayName(context, uri) ?: "track_${System.currentTimeMillis()}.mp3"
                val ext = displayName.substringAfterLast('.', "mp3")
                    .lowercase(Locale.US)
                    .filter { it.isLetterOrDigit() }
                    .ifBlank { "mp3" }
                val dir = File(context.filesDir, AUDIO_DIR).apply { mkdirs() }
                val dest = File(dir, "audio_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.$ext")
                val input = context.contentResolver.openInputStream(uri)
                    ?: error("Could not read selected audio file.")
                input.use { src ->
                    FileOutputStream(dest).use { dst ->
                        src.copyTo(dst)
                    }
                }
                if (dest.length() <= 0L) {
                    dest.delete()
                    error("Selected audio file was empty.")
                }
                dest.absolutePath to displayName
            }
        }

    suspend fun exportFileToUri(context: Context, sourcePath: String, destinationUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val sourceFile = File(sourcePath)
                if (!sourceFile.exists() || sourceFile.length() <= 0L) {
                    error("Source file no longer exists on device.")
                }
                val output = context.contentResolver.openOutputStream(destinationUri)
                    ?: error("Could not open destination file for writing.")
                sourceFile.inputStream().use { input ->
                    output.use { out -> input.copyTo(out) }
                }
                Unit
            }
        }

    suspend fun exportBitmapToUri(context: Context, bitmap: Bitmap, destinationUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val output = context.contentResolver.openOutputStream(destinationUri)
                    ?: error("Could not open destination file for writing.")
                output.use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                        error("Failed to encode artwork image.")
                    }
                }
                Unit
            }
        }

    fun deleteIfPrivateFile(context: Context, path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val file = File(path)
            val root = context.filesDir.canonicalPath.trimEnd(File.separatorChar) + File.separator
            if (file.canonicalPath.startsWith(root) && file.exists()) {
                file.delete()
            }
        }
    }

    suspend fun getStorageSummary(context: Context): StorageSummary = withContext(Dispatchers.IO) {
        val artworkDir = File(context.filesDir, ARTWORK_DIR)
        val audioDir = File(context.filesDir, AUDIO_DIR)
        val dbFile = context.getDatabasePath("personally_music_library.db")
        StorageSummary(
            artworkBytes = dirSize(artworkDir),
            audioBytes = dirSize(audioDir),
            databaseBytes = if (dbFile.exists()) dbFile.length() else 0L
        )
    }

    fun getFileDetails(path: String?): String {
        if (path.isNullOrBlank()) return "No audio file attached"
        val file = File(path)
        if (!file.exists() || file.length() <= 0L) return "Audio file missing or empty on device"
        val ext = file.extension.uppercase(Locale.US).ifBlank { "AUDIO" }
        return "$ext · ${formatBytes(file.length())}"
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        return String.format(Locale.US, "%.2f GB", mb / 1024.0)
    }

    private fun dirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }
}
