package com.virtualdroid.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.virtualdroid.domain.model.GuestProfile
import com.virtualdroid.domain.model.GuestStorageStats

@Composable
fun GuestSettingsScreen(
    profile: GuestProfile,
    storageStats: GuestStorageStats,
    installedCount: Int,
    onUpdateName: (String) -> Unit,
    onUpdateWallpaper: (Int) -> Unit,
    onToggleNetwork: (Boolean) -> Unit,
    onToggleJavascript: (Boolean) -> Unit,
    onClearCache: () -> Unit,
    onCreateBackup: () -> Unit,
    onRestoreLatestBackup: () -> Unit,
    onResetGuest: () -> Unit
) {
    var nameDraft by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var showResetConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Guest Settings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        // Guest Information
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Guest Information", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    label = { Text("Workspace Name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Button(onClick = { onUpdateName(nameDraft) }) {
                    Text("Save Name")
                }
                Text("Wallpaper Theme", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Ocean", "Emerald", "Violet", "Slate").forEachIndexed { idx, label ->
                        OutlinedButton(onClick = { onUpdateWallpaper(idx) }) {
                            Text(if (profile.wallpaperIndex == idx) "* $label" else label)
                        }
                    }
                }
            }
        }

        // Storage Usage
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Guest Storage Usage", style = MaterialTheme.typography.titleMedium)
                Text("Installed APKs ($installedCount): ${storageStats.appsBytes / 1024} KB")
                Text("Isolated App Data: ${storageStats.appDataBytes / 1024} KB")
                Text("Guest Cache: ${storageStats.cacheBytes / 1024} KB")
                Text("Browser Downloads: ${storageStats.downloadsBytes / 1024} KB")
                Text("Backups: ${storageStats.backupsBytes / 1024} KB")
                Text("Total Guest Footprint: ${storageStats.totalBytes / 1024} KB", fontWeight = FontWeight.SemiBold)
                OutlinedButton(onClick = onClearCache) {
                    Text("Clear Guest Cache")
                }
            }
        }

        // Network & Browser Controls
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Network & Chromium Browser", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Allow Guest Network Access")
                    Switch(checked = profile.networkEnabled, onCheckedChange = onToggleNetwork)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Enable Browser JavaScript")
                    Switch(checked = profile.javascriptEnabled, onCheckedChange = onToggleJavascript)
                }
            }
        }

        // Permission Overview
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Permission Overview", style = MaterialTheme.typography.titleMedium)
                Text("Host Permissions: INTERNET, ACCESS_NETWORK_STATE")
                Text("Host App Scanning: Disabled (No QUERY_ALL_PACKAGES)")
                Text("Storage Boundary: files/guest/${profile.id}/")
            }
        }

        // Backup and Restore
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Backup and Restore", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onCreateBackup) { Text("Create Backup") }
                    OutlinedButton(onClick = onRestoreLatestBackup) { Text("Restore Latest") }
                }
            }
        }

        // Reset Guest
        Button(
            onClick = { showResetConfirm = true },
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Reset Guest Environment")
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset Guest?") },
            text = { Text("This wipes all Guest APKs, sandboxed app data, browser cookies/storage, and installation history.") },
            confirmButton = {
                TextButton(onClick = {
                    showResetConfirm = false
                    onResetGuest()
                }) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
