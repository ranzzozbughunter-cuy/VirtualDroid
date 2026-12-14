package com.virtualdroid.ui

import android.app.Application
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebStorage
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.virtualdroid.VirtualDroidApp
import com.virtualdroid.data.local.InstallHistoryEntity
import com.virtualdroid.domain.model.DownloadedApkItem
import com.virtualdroid.domain.model.GuestAppRecord
import com.virtualdroid.domain.model.GuestProfile
import com.virtualdroid.domain.model.GuestStorageStats
import com.virtualdroid.domain.model.InstallHistoryRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class GuestViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as VirtualDroidApp

    val profile: StateFlow<GuestProfile> = app.preferences.profileFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GuestProfile())

    val installedApps: StateFlow<List<GuestAppRecord>> = app.packageManager.observeInstalledApps()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val installHistory: StateFlow<List<InstallHistoryRecord>> = app.packageManager.observeInstallHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _storageStats = MutableStateFlow(GuestStorageStats(0, 0, 0, 0, 0))
    val storageStats: StateFlow<GuestStorageStats> = _storageStats.asStateFlow()

    private val _downloadedApks = MutableStateFlow<List<DownloadedApkItem>>(emptyList())
    val downloadedApks: StateFlow<List<DownloadedApkItem>> = _downloadedApks.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    init {
        refreshStorageAndDownloads()
    }

    fun refreshStorageAndDownloads() {
        viewModelScope.launch {
            _storageStats.value = app.storageManager.computeStorageStats()
            _downloadedApks.value = app.storageManager.listDownloadedApks()
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun installApkFromUri(uri: Uri) {
        viewModelScope.launch {
            val outcome = app.packageManager.installFromUri(uri)
            _statusBanner.value = outcome.message
            refreshStorageAndDownloads()
        }
    }

    fun installDownloadedApk(filePath: String) {
        viewModelScope.launch {
            val file = File(filePath)
            val outcome = app.packageManager.installFromLocalFile(file, deleteSourceOnSuccess = false)
            _statusBanner.value = outcome.message
            refreshStorageAndDownloads()
        }
    }

    fun uninstallApp(packageName: String) {
        viewModelScope.launch {
            val removed = app.packageManager.uninstallApp(packageName)
            _statusBanner.value = if (removed) {
                "Uninstalled $packageName and cleared sandbox data"
            } else {
                "Package $packageName not found"
            }
            refreshStorageAndDownloads()
        }
    }

    fun launchGuestApp(record: GuestAppRecord) {
        viewModelScope.launch {
            val result = app.runtimeEngine.launchInIsolatedProcess(record)
            if (result.launched) {
                app.packageManager.markLaunched(record.packageName)
            }
            _statusBanner.value = result.message
        }
    }

    fun updateWallpaper(index: Int) {
        viewModelScope.launch { app.preferences.updateWallpaper(index) }
    }

    fun updateGuestName(name: String) {
        viewModelScope.launch { app.preferences.updateDisplayName(name) }
    }

    fun setNetworkEnabled(enabled: Boolean) {
        viewModelScope.launch { app.preferences.setNetworkEnabled(enabled) }
    }

    fun setJavascriptEnabled(enabled: Boolean) {
        viewModelScope.launch { app.preferences.setJavascriptEnabled(enabled) }
    }

    fun clearCache() {
        viewModelScope.launch {
            app.storageManager.clearGuestCache()
            _statusBanner.value = "Guest cache cleared"
            refreshStorageAndDownloads()
        }
    }

    fun createBackup() {
        viewModelScope.launch {
            val result = app.backupManager.createBackup()
            _statusBanner.value = result.message
            refreshStorageAndDownloads()
        }
    }

    fun restoreLatestBackup() {
        viewModelScope.launch {
            val latest = app.storageManager.backupsDir.listFiles()
                ?.filter { it.isFile && it.name.endsWith(".vdbak") }
                ?.maxByOrNull { it.lastModified() }
            if (latest == null) {
                _statusBanner.value = "No backup archive found in Guest backups"
                return@launch
            }
            val result = app.backupManager.restoreBackup(latest)
            _statusBanner.value = result.message
            refreshStorageAndDownloads()
        }
    }

    fun resetGuestEnvironment() {
        viewModelScope.launch {
            app.storageManager.resetGuestWorkspace()
            app.database.guestAppDao().clearAll()
            app.database.installHistoryDao().clearAll()
            app.database.installHistoryDao().insert(
                InstallHistoryEntity(
                    packageName = "system.guest",
                    appName = "Guest Environment",
                    versionName = "1.0.0",
                    action = "RESET",
                    statusDetail = "Workspace wiped and re-initialized",
                    timestamp = System.currentTimeMillis()
                )
            )
            app.preferences.resetPreferences()
            runCatching {
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
                WebStorage.getInstance().deleteAllData()
            }
            _statusBanner.value = "Guest workspace, browser data, and registry reset"
            refreshStorageAndDownloads()
        }
    }

    fun getDownloadsDir(): File = app.storageManager.downloadsDir
}
