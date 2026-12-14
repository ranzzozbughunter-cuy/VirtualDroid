package com.virtualdroid

import android.app.Application
import android.os.Build
import android.webkit.WebView
import com.virtualdroid.data.local.GuestDatabase
import com.virtualdroid.data.local.GuestPreferences
import com.virtualdroid.runtime.engine.GuestRuntimeEngine
import com.virtualdroid.runtime.package_manager.GuestInstallationValidator
import com.virtualdroid.runtime.package_manager.GuestPackageManager
import com.virtualdroid.storage.GuestBackupManager
import com.virtualdroid.storage.GuestStorageManager

class VirtualDroidApp : Application() {

    lateinit var storageManager: GuestStorageManager
        private set
    lateinit var backupManager: GuestBackupManager
        private set
    lateinit var database: GuestDatabase
        private set
    lateinit var preferences: GuestPreferences
        private set
    lateinit var validator: GuestInstallationValidator
        private set
    lateinit var packageManager: GuestPackageManager
        private set
    lateinit var runtimeEngine: GuestRuntimeEngine
        private set

    override fun onCreate() {
        super.onCreate()

        // Isolate Chromium WebView data directory per process
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val processName = getProcessName()
            val suffix = if (processName.endsWith(":guest_runtime")) "guest_runtime" else "guest_browser"
            runCatching { WebView.setDataDirectorySuffix(suffix) }
        }

        storageManager = GuestStorageManager(filesDir)
        backupManager = GuestBackupManager(storageManager)
        database = GuestDatabase.getInstance(this)
        preferences = GuestPreferences(this)
        validator = GuestInstallationValidator(this)
        packageManager = GuestPackageManager(
            context = this,
            storageManager = storageManager,
            validator = validator,
            appDao = database.guestAppDao(),
            historyDao = database.installHistoryDao()
        )
        runtimeEngine = GuestRuntimeEngine(this, storageManager)
    }
}
