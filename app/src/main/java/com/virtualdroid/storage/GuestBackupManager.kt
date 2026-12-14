package com.virtualdroid.storage

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupResult(
    val success: Boolean,
    val backupFile: File? = null,
    val sha256: String? = null,
    val message: String
)

class GuestBackupManager(private val storageManager: GuestStorageManager) {

    suspend fun createBackup(): BackupResult = withContext(Dispatchers.IO) {
        runCatching {
            val timestamp = System.currentTimeMillis()
            val backupFile = File(storageManager.backupsDir, "virtualdroid_guest_$timestamp.vdbak")
            val sourceDirs = listOf(
                "apps" to storageManager.appsDir,
                "data" to storageManager.appDataRootDir
            )

            ZipOutputStream(BufferedOutputStream(FileOutputStream(backupFile))).use { zos ->
                sourceDirs.forEach { (prefix, dir) ->
                    if (dir.exists()) {
                        dir.walkTopDown().filter { it.isFile }.forEach { file ->
                            val relPath = "$prefix/" + file.relativeTo(dir).path.replace(File.separatorChar, '/')
                            zos.putNextEntry(ZipEntry(relPath))
                            FileInputStream(file).use { fis -> fis.copyTo(zos) }
                            zos.closeEntry()
                        }
                    }
                }
            }

            val sha = storageManager.computeSha256(backupFile)
            BackupResult(
                success = true,
                backupFile = backupFile,
                sha256 = sha,
                message = "Backup saved: ${backupFile.name}"
            )
        }.getOrElse { err ->
            BackupResult(
                success = false,
                message = "Backup failed: ${err.message ?: "Unknown error"}"
            )
        }
    }

    suspend fun restoreBackup(backupFile: File): BackupResult = withContext(Dispatchers.IO) {
        if (!backupFile.exists() || !backupFile.isFile) {
            return@withContext BackupResult(success = false, message = "Backup file not found")
        }

        runCatching {
            val canonicalApps = storageManager.appsDir.canonicalFile
            val canonicalData = storageManager.appDataRootDir.canonicalFile

            ZipInputStream(BufferedInputStream(FileInputStream(backupFile))).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val targetRoot = when {
                            entry.name.startsWith("apps/") -> canonicalApps
                            entry.name.startsWith("data/") -> canonicalData
                            else -> null
                        }
                        if (targetRoot != null) {
                            val relName = entry.name.substringAfter('/')
                            val outFile = File(targetRoot, relName).canonicalFile
                            // Zip-Slip path traversal protection
                            if (!outFile.path.startsWith(targetRoot.path + File.separator)) {
                                throw SecurityException("Blocked Zip-Slip entry: ${entry.name}")
                            }
                            outFile.parentFile?.mkdirs()
                            FileOutputStream(outFile).use { fos -> zis.copyTo(fos) }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            BackupResult(
                success = true,
                backupFile = backupFile,
                sha256 = storageManager.computeSha256(backupFile),
                message = "Restored from ${backupFile.name}"
            )
        }.getOrElse { err ->
            BackupResult(
                success = false,
                message = "Restore failed: ${err.message ?: "Corrupted archive"}"
            )
        }
    }
}
