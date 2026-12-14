package com.virtualdroid.feature.applications

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.virtualdroid.domain.model.DownloadedApkItem
import com.virtualdroid.domain.model.GuestAppRecord
import com.virtualdroid.domain.model.InstallHistoryRecord
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GuestAppManagerScreen(
    installedApps: List<GuestAppRecord>,
    downloadedApks: List<DownloadedApkItem>,
    installHistory: List<InstallHistoryRecord>,
    onInstallFromUri: (Uri) -> Unit,
    onInstallDownloadedApk: (String) -> Unit,
    onLaunchApp: (GuestAppRecord) -> Unit,
    onUninstallApp: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var inspectedApp by remember { mutableStateOf<GuestAppRecord?>(null) }

    val apkPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onInstallFromUri(uri)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Guest App Manager", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "Manual APK installation only (no Host auto-scan)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(onClick = { apkPicker.launch(arrayOf("application/vnd.android.package-archive", "*/*")) }) {
                Text("Install APK")
            }
        }

        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Installed (${installedApps.size})") })
            Tab(selected = selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Downloads (${downloadedApks.size})") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("History") })
        }

        when (selectedTab) {
            0 -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (installedApps.isEmpty()) {
                        item {
                            Text(
                                "No Guest apps installed yet. Use 'Install APK' or download an APK from the Guest Chromium Browser.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    } else {
                        items(installedApps, key = { it.packageName }) { app ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("${app.appName} (${app.versionName})", style = MaterialTheme.typography.titleMedium)
                                    Text(app.packageName, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        text = "Status: ${app.compatibility.name} | Disk verified: ${app.isVerifiedOnDisk}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (app.isVerifiedOnDisk) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = { onLaunchApp(app) }, enabled = app.isVerifiedOnDisk) {
                                            Text("Launch")
                                        }
                                        OutlinedButton(onClick = { inspectedApp = app }) {
                                            Text("Details")
                                        }
                                        TextButton(onClick = { onUninstallApp(app.packageName) }) {
                                            Text("Uninstall")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (downloadedApks.isEmpty()) {
                        item {
                            Text("No APKs in Guest Downloads folder.", style = MaterialTheme.typography.bodyMedium)
                        }
                    } else {
                        items(downloadedApks, key = { it.filePath }) { item ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(item.fileName, style = MaterialTheme.typography.titleMedium)
                                    Text("Size: ${item.sizeBytes / 1024} KB", style = MaterialTheme.typography.bodySmall)
                                    Button(onClick = { onInstallDownloadedApk(item.filePath) }) {
                                        Text("Validate & Install")
                                    }
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(installHistory, key = { it.id }) { event ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${event.action}: ${event.appName} (${event.versionName})", fontWeight = FontWeight.SemiBold)
                                Text(event.packageName, style = MaterialTheme.typography.bodySmall)
                                Text(event.statusDetail, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(event.timestamp)),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    inspectedApp?.let { app ->
        AlertDialog(
            onDismissRequest = { inspectedApp = null },
            title = { Text(app.appName) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Package: ${app.packageName}")
                    Text("Version: ${app.versionName} (${app.versionCode})")
                    Text("SDK: min ${app.minSdk} / target ${app.targetSdk}")
                    Text("ABIs: ${if (app.nativeAbis.isEmpty()) "Universal DEX" else app.nativeAbis.joinToString()}")
                    Text("Size: ${app.apkSizeBytes / 1024} KB")
                    Text("SHA-256: ${app.sha256.take(16)}...")
                    Text("Permissions (${app.permissions.size}): ${app.permissions.take(5).joinToString()}")
                    Text("Notes: ${app.compatibilityNotes}")
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectedApp = null }) { Text("Close") }
            }
        )
    }
}
