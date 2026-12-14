package com.virtualdroid.domain.model

enum class CompatibilityStatus {
    COMPATIBLE_SANDBOX,
    LIMITED_NO_GMS,
    INCOMPATIBLE_SYSTEM_ONLY,
    CORRUPTED_OR_INVALID
}

data class GuestProfile(
    val id: String = "default_guest",
    val displayName: String = "Guest Workspace",
    val wallpaperIndex: Int = 0,
    val networkEnabled: Boolean = true,
    val javascriptEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

data class GuestAppRecord(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val apkPath: String,
    val apkSizeBytes: Long,
    val sha256: String,
    val permissions: List<String>,
    val nativeAbis: List<String>,
    val compatibility: CompatibilityStatus,
    val compatibilityNotes: String,
    val entryActivityClass: String?,
    val installedAt: Long,
    val lastLaunchedAt: Long? = null,
    val isVerifiedOnDisk: Boolean = true
)

data class InstallHistoryRecord(
    val id: Long = 0,
    val packageName: String,
    val appName: String,
    val versionName: String,
    val action: String, // INSTALL, UNINSTALL, FAILED, RESET
    val statusDetail: String,
    val timestamp: Long
)

data class GuestStorageStats(
    val appsBytes: Long,
    val appDataBytes: Long,
    val cacheBytes: Long,
    val downloadsBytes: Long,
    val backupsBytes: Long
) {
    val totalBytes: Long
        get() = appsBytes + appDataBytes + cacheBytes + downloadsBytes + backupsBytes
}

data class ValidationResult(
    val isValid: Boolean,
    val packageName: String?,
    val appName: String?,
    val versionName: String?,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val permissions: List<String>,
    val nativeAbis: List<String>,
    val entryActivityClass: String?,
    val compatibility: CompatibilityStatus,
    val reason: String
)

data class DownloadedApkItem(
    val fileName: String,
    val filePath: String,
    val sizeBytes: Long,
    val downloadedAt: Long
)
