package com.virtualdroid.runtime.engine

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.virtualdroid.storage.GuestStorageManager
import com.virtualdroid.ui.theme.VirtualDroidTheme
import java.io.File

/**
 * Executes inside android:process=":guest_runtime" so any DEX loading failure
 * or Guest runtime crash is contained away from the Host VirtualDroid UI process.
 */
class GuestHostActivity : ComponentActivity() {

    companion object {
        const val EXTRA_PACKAGE_NAME = "extra_pkg"
        const val EXTRA_APP_NAME = "extra_app_name"
        const val EXTRA_VERSION_NAME = "extra_version"
        const val EXTRA_APK_PATH = "extra_apk_path"
        const val EXTRA_ENTRY_CLASS = "extra_entry_class"
        const val EXTRA_SANDBOX_DIR = "extra_sandbox_dir"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Crash containment handler inside :guest_runtime process
        Thread.setDefaultUncaughtExceptionHandler { _, throwable ->
            android.util.Log.e("VirtualDroidGuest", "Guest runtime crash contained", throwable)
            finish()
        }

        val pkg = intent.getStringExtra(EXTRA_PACKAGE_NAME) ?: "unknown"
        val appName = intent.getStringExtra(EXTRA_APP_NAME) ?: pkg
        val version = intent.getStringExtra(EXTRA_VERSION_NAME) ?: "1.0"
        val apkPath = intent.getStringExtra(EXTRA_APK_PATH) ?: ""
        val entryClass = intent.getStringExtra(EXTRA_ENTRY_CLASS)
        val sandboxPath = intent.getStringExtra(EXTRA_SANDBOX_DIR)
            ?: File(filesDir, "guest/default_guest/data/$pkg").absolutePath

        val engine = GuestRuntimeEngine(this, GuestStorageManager(filesDir))
        val inspection = engine.loadDexAndInspectEntry(apkPath, File(sandboxPath), entryClass)

        setContent {
            VirtualDroidTheme {
                GuestProcessScreen(
                    appName = appName,
                    packageName = pkg,
                    versionName = version,
                    sandboxPath = sandboxPath,
                    runtimeStatus = inspection.getOrElse { "DEX Load Error: ${it.message}" },
                    isSuccess = inspection.isSuccess,
                    onExitGuestApp = { finish() }
                )
            }
        }
    }
}

@Composable
private fun GuestProcessScreen(
    appName: String,
    packageName: String,
    versionName: String,
    sandboxPath: String,
    runtimeStatus: String,
    isSuccess: Boolean,
    onExitGuestApp: () -> Unit
) {
    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Guest Runtime Process (:guest_runtime)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "$appName ($versionName)",
                style = MaterialTheme.typography.headlineSmall
            )
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Package: $packageName", style = MaterialTheme.typography.bodyMedium)
                    Text("Process PID: ${android.os.Process.myPid()}", style = MaterialTheme.typography.bodyMedium)
                    Text("Sandbox Path: $sandboxPath", style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = runtimeStatus,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isSuccess) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = "Note: Third-party Activities requiring OS ActivityThread registration or GMS cannot be rendered directly without Work Profile/OS privileges.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Button(onClick = onExitGuestApp, modifier = Modifier.fillMaxWidth()) {
                Text("Exit Guest App")
            }
        }
    }
}
