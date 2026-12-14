package com.virtualdroid

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.virtualdroid.feature.applications.GuestAppManagerScreen
import com.virtualdroid.feature.browser.GuestChromiumBrowserScreen
import com.virtualdroid.feature.launcher.GuestLauncherScreen
import com.virtualdroid.feature.settings.GuestSettingsScreen
import com.virtualdroid.ui.GuestViewModel
import com.virtualdroid.ui.theme.VirtualDroidTheme

private enum class GuestRoute(val label: String) {
    LAUNCHER("Launcher"),
    BROWSER("Chromium"),
    APPS("Apps"),
    SETTINGS("Settings")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            VirtualDroidTheme {
                val vm: GuestViewModel = viewModel()
                val profile by vm.profile.collectAsState()
                val apps by vm.installedApps.collectAsState()
                val history by vm.installHistory.collectAsState()
                val storage by vm.storageStats.collectAsState()
                val downloads by vm.downloadedApks.collectAsState()
                val banner by vm.statusBanner.collectAsState()

                var route by remember { mutableStateOf(GuestRoute.LAUNCHER) }
                val snackbarHostState = remember { SnackbarHostState() }

                LaunchedEffect(banner) {
                    val msg = banner
                    if (msg != null) {
                        snackbarHostState.showSnackbar(msg)
                        vm.clearStatusBanner()
                    }
                }

                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(
                                selected = route == GuestRoute.LAUNCHER,
                                onClick = { route = GuestRoute.LAUNCHER },
                                icon = { Icon(Icons.Default.Home, contentDescription = null) },
                                label = { Text("Launcher") }
                            )
                            NavigationBarItem(
                                selected = route == GuestRoute.BROWSER,
                                onClick = { route = GuestRoute.BROWSER },
                                icon = { Icon(Icons.Default.Public, contentDescription = null) },
                                label = { Text("Chromium") }
                            )
                            NavigationBarItem(
                                selected = route == GuestRoute.APPS,
                                onClick = {
                                    vm.refreshStorageAndDownloads()
                                    route = GuestRoute.APPS
                                },
                                icon = { Icon(Icons.Default.Apps, contentDescription = null) },
                                label = { Text("Apps") }
                            )
                            NavigationBarItem(
                                selected = route == GuestRoute.SETTINGS,
                                onClick = {
                                    vm.refreshStorageAndDownloads()
                                    route = GuestRoute.SETTINGS
                                },
                                icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                label = { Text("Settings") }
                            )
                        }
                    }
                ) { innerPadding ->
                    androidx.compose.foundation.layout.Box(modifier = Modifier.padding(innerPadding)) {
                        when (route) {
                            GuestRoute.LAUNCHER -> GuestLauncherScreen(
                                profile = profile,
                                installedApps = apps,
                                storageStats = storage,
                                onOpenBrowser = { route = GuestRoute.BROWSER },
                                onOpenAppManager = { route = GuestRoute.APPS },
                                onOpenSettings = { route = GuestRoute.SETTINGS },
                                onLaunchApp = vm::launchGuestApp
                            )
                            GuestRoute.BROWSER -> GuestChromiumBrowserScreen(
                                networkEnabled = profile.networkEnabled,
                                javascriptEnabled = profile.javascriptEnabled,
                                downloadsDir = vm.getDownloadsDir(),
                                onDownloadCompleted = { msg ->
                                    vm.refreshStorageAndDownloads()
                                    vm.clearStatusBanner()
                                    route = GuestRoute.APPS
                                },
                                onStatusMessage = { /* Handled via snackbar if needed */ }
                            )
                            GuestRoute.APPS -> GuestAppManagerScreen(
                                installedApps = apps,
                                downloadedApks = downloads,
                                installHistory = history,
                                onInstallFromUri = vm::installApkFromUri,
                                onInstallDownloadedApk = vm::installDownloadedApk,
                                onLaunchApp = vm::launchGuestApp,
                                onUninstallApp = vm::uninstallApp
                            )
                            GuestRoute.SETTINGS -> GuestSettingsScreen(
                                profile = profile,
                                storageStats = storage,
                                installedCount = apps.size,
                                onUpdateName = vm::updateGuestName,
                                onUpdateWallpaper = vm::updateWallpaper,
                                onToggleNetwork = vm::setNetworkEnabled,
                                onToggleJavascript = vm::setJavascriptEnabled,
                                onClearCache = vm::clearCache,
                                onCreateBackup = vm::createBackup,
                                onRestoreLatestBackup = vm::restoreLatestBackup,
                                onResetGuest = vm::resetGuestEnvironment
                            )
                        }
                    }
                }
            }
        }
    }
}
