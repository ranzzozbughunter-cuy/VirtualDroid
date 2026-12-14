package com.virtualdroid.runtime.package_manager

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import com.virtualdroid.domain.model.CompatibilityStatus
import com.virtualdroid.domain.model.ValidationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipFile

class GuestInstallationValidator(private val context: Context) {

    suspend fun validateApkFile(apkFile: File): ValidationResult = withContext(Dispatchers.IO) {
        if (!apkFile.exists() || !apkFile.isFile || apkFile.length() < 100) {
            return@withContext invalidResult("APK file does not exist or is empty")
        }

        // Verify ZIP/APK structure, AndroidManifest.xml, classes.dex, and native ABIs
        val zipInspection = runCatching { inspectZipEntries(apkFile) }.getOrElse {
            return@withContext invalidResult("Invalid APK archive: ${it.message}")
        }

        if (!zipInspection.hasManifest) {
            return@withContext invalidResult("Missing AndroidManifest.xml inside APK")
        }

        val pm = context.packageManager
        val flags = PackageManager.GET_ACTIVITIES or
            PackageManager.GET_PERMISSIONS or
            PackageManager.GET_META_DATA or
            PackageManager.GET_SIGNING_CERTIFICATES

        val pkgInfo: PackageInfo? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(
                apkFile.absolutePath,
                PackageManager.PackageInfoFlags.of(flags.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
        }

        if (pkgInfo == null) {
            return@withContext invalidResult("PackageManager could not parse APK metadata")
        }

        val appInfo = pkgInfo.applicationInfo
        appInfo?.sourceDir = apkFile.absolutePath
        appInfo?.publicSourceDir = apkFile.absolutePath

        val appName = appInfo?.let {
            runCatching { pm.getApplicationLabel(it).toString() }.getOrNull()
        } ?: pkgInfo.packageName

        val versionCode = pkgInfo.longVersionCode
        val minSdk = appInfo?.minSdkVersion ?: 21
        val targetSdk = appInfo?.targetSdkVersion ?: 28
        val permissions = pkgInfo.requestedPermissions?.toList() ?: emptyList()
        val entryActivity = pkgInfo.activities?.firstOrNull()?.name

        val hasSignature = pkgInfo.signingInfo != null
        if (!hasSignature) {
            return@withContext invalidResult("APK is unsigned; unsigned packages are rejected")
        }

        if (minSdk > Build.VERSION.SDK_INT) {
            return@withContext ValidationResult(
                isValid = false,
                packageName = pkgInfo.packageName,
                appName = appName,
                versionName = pkgInfo.versionName ?: "1.0",
                versionCode = versionCode,
                minSdk = minSdk,
                targetSdk = targetSdk,
                permissions = permissions,
                nativeAbis = zipInspection.abis,
                entryActivityClass = entryActivity,
                compatibility = CompatibilityStatus.INCOMPATIBLE_SYSTEM_ONLY,
                reason = "Requires Android API $minSdk, but device is API ${Build.VERSION.SDK_INT}"
            )
        }

        val isSystemOnlyPackage = pkgInfo.packageName == "com.android.vending" ||
            pkgInfo.packageName == "com.google.android.gms" ||
            permissions.any { it == "android.permission.INSTALL_PACKAGES" || it == "android.permission.WRITE_SECURE_SETTINGS" }

        if (isSystemOnlyPackage) {
            return@withContext ValidationResult(
                isValid = false,
                packageName = pkgInfo.packageName,
                appName = appName,
                versionName = pkgInfo.versionName ?: "1.0",
                versionCode = versionCode,
                minSdk = minSdk,
                targetSdk = targetSdk,
                permissions = permissions,
                nativeAbis = zipInspection.abis,
                entryActivityClass = entryActivity,
                compatibility = CompatibilityStatus.INCOMPATIBLE_SYSTEM_ONLY,
                reason = "Requires privileged OS/GMS permissions unavailable in App-Level Sandbox"
            )
        }

        val supportedAbis = Build.SUPPORTED_ABIS.toSet()
        if (zipInspection.abis.isNotEmpty() && zipInspection.abis.none { it in supportedAbis }) {
            return@withContext ValidationResult(
                isValid = false,
                packageName = pkgInfo.packageName,
                appName = appName,
                versionName = pkgInfo.versionName ?: "1.0",
                versionCode = versionCode,
                minSdk = minSdk,
                targetSdk = targetSdk,
                permissions = permissions,
                nativeAbis = zipInspection.abis,
                entryActivityClass = entryActivity,
                compatibility = CompatibilityStatus.INCOMPATIBLE_SYSTEM_ONLY,
                reason = "Unsupported native ABIs ${zipInspection.abis}; device supports ${supportedAbis.joinToString()}"
            )
        }

        val metaKeys = appInfo?.metaData?.keySet()?.toList() ?: emptyList()
        val usesGms = metaKeys.any { it.contains("com.google.android.gms") } ||
            permissions.any { it.contains("com.google.android.c2dm") }

        val (compat, reason) = if (usesGms) {
            CompatibilityStatus.LIMITED_NO_GMS to
                "Installed in sandbox, but declares Google Play Services metadata; GMS-dependent features may not run"
        } else if (!zipInspection.hasDex) {
            CompatibilityStatus.INCOMPATIBLE_SYSTEM_ONLY to
                "Split/resource-only APK without classes.dex cannot be executed standalone"
        } else {
            CompatibilityStatus.COMPATIBLE_SANDBOX to
                "Verified signed APK with DEX bytecode and compatible ABI"
        }

        ValidationResult(
            isValid = compat != CompatibilityStatus.INCOMPATIBLE_SYSTEM_ONLY,
            packageName = pkgInfo.packageName,
            appName = appName,
            versionName = pkgInfo.versionName ?: "1.0",
            versionCode = versionCode,
            minSdk = minSdk,
            targetSdk = targetSdk,
            permissions = permissions,
            nativeAbis = zipInspection.abis,
            entryActivityClass = entryActivity,
            compatibility = compat,
            reason = reason
        )
    }

    private data class ZipInspection(
        val hasManifest: Boolean,
        val hasDex: Boolean,
        val abis: List<String>
    )

    private fun inspectZipEntries(file: File): ZipInspection {
        var hasManifest = false
        var hasDex = false
        val abis = mutableSetOf<String>()

        ZipFile(file).use { zip ->
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val name = entries.nextElement().name
                if (name == "AndroidManifest.xml") hasManifest = true
                if (name.startsWith("classes") && name.endsWith(".dex")) hasDex = true
                if (name.startsWith("lib/") && name.count { it == '/' } >= 2) {
                    val abi = name.removePrefix("lib/").substringBefore('/')
                    if (abi.isNotBlank()) abis.add(abi)
                }
            }
        }
        return ZipInspection(hasManifest, hasDex, abis.sorted())
    }

    private fun invalidResult(reason: String) = ValidationResult(
        isValid = false,
        packageName = null,
        appName = null,
        versionName = null,
        versionCode = 0L,
        minSdk = 0,
        targetSdk = 0,
        permissions = emptyList(),
        nativeAbis = emptyList(),
        entryActivityClass = null,
        compatibility = CompatibilityStatus.CORRUPTED_OR_INVALID,
        reason = reason
    )
}
