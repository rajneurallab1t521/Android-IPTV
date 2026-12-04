package com.iptv.player.data.downloads

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import androidx.documentfile.provider.DocumentFile
import com.iptv.player.domain.repository.DownloadStorageLocation
import java.io.File

class StorageManager(
    val offlineDir: File,
    private val externalOfflineDir: File? = null,
    private val appContext: Context? = null,
) {
    init {
        if (!offlineDir.exists()) {
            offlineDir.mkdirs()
        }
    }

    fun activeDirFor(location: DownloadStorageLocation): File {
        val dir = when (location) {
            DownloadStorageLocation.APP_EXTERNAL -> externalOfflineDir ?: offlineDir
            DownloadStorageLocation.APP_INTERNAL,
            DownloadStorageLocation.CUSTOM_SAF_FOLDER -> offlineDir
        }
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun tempFileFor(downloadId: String, location: DownloadStorageLocation = DownloadStorageLocation.APP_INTERNAL): File {
        val safeId = sanitizeId(downloadId)
        return File(activeDirFor(location), "$safeId.part")
    }

    fun finalFileFor(
        downloadId: String,
        extension: String = "mp4",
        location: DownloadStorageLocation = DownloadStorageLocation.APP_INTERNAL,
    ): File {
        val safeId = sanitizeId(downloadId)
        val safeExt = extension.lowercase().takeIf { it.matches(SAFE_EXT_REGEX) } ?: "mp4"
        return File(activeDirFor(location), "$safeId.$safeExt")
    }

    fun exportToSafFolder(
        sourceFile: File,
        treeUriString: String,
        displayTitle: String,
        extension: String,
    ): String? {
        val ctx = appContext ?: return null
        val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return null
        val treeDoc = DocumentFile.fromTreeUri(ctx, treeUri) ?: return null
        if (!treeDoc.canWrite()) return null

        val safeTitle = displayTitle.replace(Regex("[^a-zA-Z0-9._ -]"), "_").trim().ifEmpty { sourceFile.nameWithoutExtension }
        val safeExt = extension.lowercase().takeIf { it.matches(SAFE_EXT_REGEX) } ?: "mp4"
        val mime = when (safeExt) {
            "mkv" -> "video/x-matroska"
            "avi" -> "video/x-msvideo"
            "ts" -> "video/mp2t"
            else -> "video/mp4"
        }
        val targetDoc = treeDoc.createFile(mime, "$safeTitle.$safeExt") ?: return null
        return runCatching {
            ctx.contentResolver.openOutputStream(targetDoc.uri)?.use { out ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(out, bufferSize = 128 * 1024)
                }
            } ?: return null
            sourceFile.delete()
            targetDoc.uri.toString()
        }.getOrNull()
    }

    fun totalUsedBytes(): Long {
        val internal = offlineDir.listFiles()?.sumOf { if (it.isFile) it.length() else 0L } ?: 0L
        val external = externalOfflineDir?.listFiles()?.sumOf { if (it.isFile) it.length() else 0L } ?: 0L
        return internal + external
    }

    fun availableDeviceBytes(location: DownloadStorageLocation = DownloadStorageLocation.APP_INTERNAL): Long =
        runCatching {
            StatFs(activeDirFor(location).absolutePath).availableBytes
        }.getOrDefault(Long.MAX_VALUE)

    fun hasSpaceFor(
        estimatedBytes: Long?,
        location: DownloadStorageLocation = DownloadStorageLocation.APP_INTERNAL,
    ): Boolean {
        val needed = estimatedBytes ?: MIN_FREE_BUFFER_BYTES
        return availableDeviceBytes(location) > needed + MIN_FREE_BUFFER_BYTES
    }

    fun deleteFilesFor(downloadId: String, localReference: String? = null) {
        val safeId = sanitizeId(downloadId)
        listOfNotNull(offlineDir, externalOfflineDir).forEach { dir ->
            dir.listFiles()?.forEach { file ->
                if (file.name.startsWith("$safeId.")) {
                    file.delete()
                }
            }
        }
        val ctx = appContext
        if (localReference != null && localReference.startsWith("content://") && ctx != null) {
            runCatching {
                DocumentFile.fromSingleUri(ctx, Uri.parse(localReference))?.delete()
            }
        }
    }

    fun cleanOrphanedTempFiles(activeDownloadIds: Set<String>) {
        listOfNotNull(offlineDir, externalOfflineDir).forEach { dir ->
            dir.listFiles()?.forEach { file ->
                if (file.name.endsWith(".part")) {
                    val id = file.name.removeSuffix(".part")
                    if (id !in activeDownloadIds) {
                        file.delete()
                    }
                }
            }
        }
    }

    private fun sanitizeId(id: String): String {
        require(SAFE_ID_REGEX.matches(id)) { "Invalid download ID" }
        return id
    }

    companion object {
        private const val MIN_FREE_BUFFER_BYTES = 100L * 1024L * 1024L
        private val SAFE_ID_REGEX = Regex("^[a-zA-Z0-9_-]{1,64}$")
        private val SAFE_EXT_REGEX = Regex("^[a-z0-9]{1,8}$")

        fun createFromContext(context: Context): StorageManager {
            val internal = File(context.filesDir, "offline_media")
            val external = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)?.let {
                File(it, "offline_media")
            }
            return StorageManager(internal, external, context.applicationContext)
        }
    }
}
