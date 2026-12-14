package com.virtualdroid.runtime.package_manager

import android.content.Context
import android.net.Uri
import com.virtualdroid.data.local.GuestAppDao
import com.virtualdroid.data.local.GuestAppEntity
import com.virtualdroid.data.local.InstallHistoryDao
import com.virtualdroid.data.local.InstallHistoryEntity
import com.virtualdroid.domain.model.GuestAppRecord
import com.virtualdroid.domain.model.InstallHistoryRecord
import com.virtualdroid.storage.GuestStorageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class InstallOutcome(
    val success: Boolean,
    val appRecord: GuestAppRecord? = null,
    val message: String
)

class GuestPackageManager(
    private val context: Context,
    private val storageManager: GuestStorageManager,
    private val validator: GuestInstallationValidator,
    private val appDao: GuestAppDao,
    private val historyDao: InstallHistoryDao
) {
    fun observeInstalledApps(): Flow<List<GuestAppRecord>> =
        appDao.observeAll().map { entities ->
            entities.map { entity ->
                val existsOnDisk = File(entity.apkPath).let { it.exists() && it.isFile && it.length() > 0 }
                entity.toDomain(verifiedOnDisk = existsOnDisk)
            }
        }

    fun observeInstallHistory(): Flow<List<InstallHistoryRecord>> =
        historyDao.observeRecent().map { list -> list.map { it.toDomain() } }

    suspend fun installFromUri(uri: Uri): InstallOutcome = withContext(Dispatchers.IO) {
        val tempFile = File(storageManager.cacheDir, "staging_${System.currentTimeMillis()}.apk")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output -> input.copyTo(output) }
            } ?: return@withContext InstallOutcome(false, message = "Cannot open selected APK URI")

            installFromLocalFile(tempFile, deleteSourceOnSuccess = true)
        } catch (e: Exception) {
            tempFile.delete()
            InstallOutcome(false, message = "Failed to read APK: ${e.message}")
        }
    }

    suspend fun installFromLocalFile(
        sourceFile: File,
        deleteSourceOnSuccess: Boolean = false
    ): InstallOutcome = withContext(Dispatchers.IO) {
        val validation = validator.validateApkFile(sourceFile)
        val pkgName = validation.packageName ?: "unknown.package"
        val appName = validation.appName ?: sourceFile.nameWithoutExtension
        val verName = validation.versionName ?: "0.0"

        if (!validation.isValid) {
            if (deleteSourceOnSuccess) sourceFile.delete()
            historyDao.insert(
                InstallHistoryEntity(
                    packageName = pkgName,
                    appName = appName,
                    versionName = verName,
                    action = "FAILED",
                    statusDetail = validation.reason,
                    timestamp = System.currentTimeMillis()
                )
            )
            return@withContext InstallOutcome(false, message = validation.reason)
        }

        val targetApk = storageManager.getApkTargetFile(pkgName, validation.versionCode)
        sourceFile.copyTo(targetApk, overwrite = true)
        if (deleteSourceOnSuccess) {
            sourceFile.delete()
        }

        // Pre-create isolated Guest data directories for this package
        storageManager.getAppSandboxDataDir(pkgName)

        val sha256 = storageManager.computeSha256(targetApk)
        val now = System.currentTimeMillis()
        val record = GuestAppRecord(
            packageName = pkgName,
            appName = appName,
            versionName = verName,
            versionCode = validation.versionCode,
            minSdk = validation.minSdk,
            targetSdk = validation.targetSdk,
            apkPath = targetApk.absolutePath,
            apkSizeBytes = targetApk.length(),
            sha256 = sha256,
            permissions = validation.permissions,
            nativeAbis = validation.nativeAbis,
            compatibility = validation.compatibility,
            compatibilityNotes = validation.reason,
            entryActivityClass = validation.entryActivityClass,
            installedAt = now,
            lastLaunchedAt = null,
            isVerifiedOnDisk = true
        )

        appDao.upsert(GuestAppEntity.fromDomain(record))
        historyDao.insert(
            InstallHistoryEntity(
                packageName = pkgName,
                appName = appName,
                versionName = verName,
                action = "INSTALL",
                statusDetail = validation.reason,
                timestamp = now
            )
        )

        InstallOutcome(
            success = true,
            appRecord = record,
            message = "Installed $appName ($verName) into Guest sandbox"
        )
    }

    suspend fun uninstallApp(packageName: String): Boolean = withContext(Dispatchers.IO) {
        val existing = appDao.getByPackage(packageName) ?: return@withContext false
        storageManager.deleteAppStorage(packageName)
        appDao.deleteByPackage(packageName)
        historyDao.insert(
            InstallHistoryEntity(
                packageName = existing.packageName,
                appName = existing.appName,
                versionName = existing.versionName,
                action = "UNINSTALL",
                statusDetail = "Removed APK and isolated Guest app data",
                timestamp = System.currentTimeMillis()
            )
        )
        true
    }

    suspend fun markLaunched(packageName: String) = withContext(Dispatchers.IO) {
        appDao.updateLastLaunched(packageName, System.currentTimeMillis())
    }
}
