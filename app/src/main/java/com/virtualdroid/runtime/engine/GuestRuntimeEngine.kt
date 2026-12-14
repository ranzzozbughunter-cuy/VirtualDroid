package com.virtualdroid.runtime.engine

import android.content.Context
import android.content.Intent
import com.virtualdroid.domain.model.GuestAppRecord
import com.virtualdroid.storage.GuestStorageManager
import dalvik.system.DexClassLoader
import java.io.File

data class GuestLaunchResult(
    val launched: Boolean,
    val message: String
)

class GuestRuntimeEngine(
    private val context: Context,
    private val storageManager: GuestStorageManager
) {
    fun launchInIsolatedProcess(app: GuestAppRecord): GuestLaunchResult {
        val apkFile = File(app.apkPath)
        if (!apkFile.exists() || !apkFile.isFile) {
            return GuestLaunchResult(false, "APK missing on disk: ${app.apkPath}")
        }

        val intent = Intent(context, GuestHostActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(GuestHostActivity.EXTRA_PACKAGE_NAME, app.packageName)
            putExtra(GuestHostActivity.EXTRA_APP_NAME, app.appName)
            putExtra(GuestHostActivity.EXTRA_VERSION_NAME, app.versionName)
            putExtra(GuestHostActivity.EXTRA_APK_PATH, app.apkPath)
            putExtra(GuestHostActivity.EXTRA_ENTRY_CLASS, app.entryActivityClass)
            putExtra(
                GuestHostActivity.EXTRA_SANDBOX_DIR,
                storageManager.getAppSandboxDataDir(app.packageName).absolutePath
            )
        }
        context.startActivity(intent)
        return GuestLaunchResult(true, "Launched ${app.appName} in isolated :guest_runtime process")
    }

    fun loadDexAndInspectEntry(
        apkPath: String,
        sandboxDir: File,
        entryClassName: String?
    ): Result<String> = runCatching {
        val optDir = File(sandboxDir, "odex").apply { mkdirs() }
        val libDir = File(sandboxDir, "native_libs").apply { mkdirs() }
        val loader = DexClassLoader(
            apkPath,
            optDir.absolutePath,
            libDir.absolutePath,
            context.classLoader
        )
        val guestCtx = GuestContextWrapper(context, sandboxDir, loader)
        if (!entryClassName.isNullOrBlank()) {
            val loadedClass = loader.loadClass(entryClassName)
            "Loaded class ${loadedClass.name} | Isolated filesDir=${guestCtx.filesDir.absolutePath}"
        } else {
            "DEX loaded cleanly | Isolated filesDir=${guestCtx.filesDir.absolutePath}"
        }
    }
}
