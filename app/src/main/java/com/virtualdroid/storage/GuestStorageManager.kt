package com.virtualdroid.storage

import com.virtualdroid.domain.model.DownloadedApkItem
import com.virtualdroid.domain.model.GuestStorageStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

class GuestStorageManager(
    private val hostFilesDir: File,
    private val guestId: String = "default_guest"
) {
    val guestRootDir: File
        get() = File(hostFilesDir, "guest/$guestId").apply { mkdirs() }

    val appsDir: File
        get() = File(guestRootDir, "apps").apply { mkdirs() }

    val appDataRootDir: File
        get() = File(guestRootDir, "data").apply { mkdirs() }

    val cacheDir: File
        get() = File(guestRootDir, "cache").apply { mkdirs() }

    val downloadsDir: File
        get() = File(guestRootDir, "downloads").apply { mkdirs() }

    val backupsDir: File
        get() = File(guestRootDir, "backups").apply { mkdirs() }

    fun getAppSandboxDataDir(packageName: String): File {
        val safePkg = sanitizePackageName(packageName)
        return File(appDataRootDir, safePkg).apply {
            File(this, "files").mkdirs()
            File(this, "cache").mkdirs()
            File(this, "shared_prefs").mkdirs()
            File(this, "databases").mkdirs()
        }
    }

    fun getApkTargetFile(packageName: String, versionCode: Long): File {
        val safePkg = sanitizePackageName(packageName)
        return File(appsDir, "${safePkg}_v${versionCode}.apk")
    }

    suspend fun computeStorageStats(): GuestStorageStats = withContext(Dispatchers.IO) {
        GuestStorageStats(
            appsBytes = directorySizeBytes(appsDir),
            appDataBytes = directorySizeBytes(appDataRootDir),
            cacheBytes = directorySizeBytes(cacheDir),
            downloadsBytes = directorySizeBytes(downloadsDir),
            backupsBytes = directorySizeBytes(backupsDir)
        )
    }

    suspend fun listDownloadedApks(): List<DownloadedApkItem> = withContext(Dispatchers.IO) {
        downloadsDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".apk", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            ?.map {
                DownloadedApkItem(
                    fileName = it.name,
                    filePath = it.absolutePath,
                    sizeBytes = it.length(),
                    downloadedAt = it.lastModified()
                )
            } ?: emptyList()
    }

    suspend fun deleteAppStorage(packageName: String): Boolean = withContext(Dispatchers.IO) {
        val safePkg = sanitizePackageName(packageName)
        val dataDir = File(appDataRootDir, safePkg)
        val dataDeleted = if (dataDir.exists()) dataDir.deleteRecursively() else true
        val apkDeleted = appsDir.listFiles()
            ?.filter { it.name.startsWith("${safePkg}_") }
            ?.all { it.delete() } ?: true
        dataDeleted && apkDeleted
    }

    suspend fun clearGuestCache(): Boolean = withContext(Dispatchers.IO) {
        cacheDir.deleteRecursively()
        cacheDir.mkdirs()
    }

    suspend fun resetGuestWorkspace(): Boolean = withContext(Dispatchers.IO) {
        val deleted = guestRootDir.deleteRecursively()
        guestRootDir.mkdirs()
        appsDir
        appDataRootDir
        cacheDir
        downloadsDir
        backupsDir
        deleted
    }

    fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            var bytesRead = input.read(buffer)
            while (bytesRead != -1) {
                digest.update(buffer, 0, bytesRead)
                bytesRead = input.read(buffer)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun directorySizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        var total = 0L
        dir.walkTopDown().forEach { file ->
            if (file.isFile) {
                total += file.length()
            }
        }
        return total
    }

    private fun sanitizePackageName(packageName: String): String =
        packageName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
}
