package com.virtualdroid

import com.virtualdroid.storage.GuestBackupManager
import com.virtualdroid.storage.GuestStorageManager
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class GuestBackupManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun createAndRestoreBackupPreservesGuestData() = runBlocking {
        val storage = GuestStorageManager(tempFolder.root, "backup_test")
        val backupMgr = GuestBackupManager(storage)

        val dataFile = File(storage.getAppSandboxDataDir("com.demo.app"), "files/state.json")
        dataFile.writeText("""{"ok":true}""")

        val created = backupMgr.createBackup()
        assertTrue(created.success)
        val archive = created.backupFile!!

        dataFile.delete()
        assertFalse(dataFile.exists())

        val restored = backupMgr.restoreBackup(archive)
        assertTrue(restored.success)
        assertTrue(dataFile.exists())
    }

    @Test
    fun restoreBlocksZipSlipTraversal() = runBlocking {
        val storage = GuestStorageManager(tempFolder.root, "zipslip_test")
        val backupMgr = GuestBackupManager(storage)
        val maliciousZip = File(tempFolder.root, "evil.vdbak")

        ZipOutputStream(FileOutputStream(maliciousZip)).use { zos ->
            zos.putNextEntry(ZipEntry("apps/../../escaped.txt"))
            zos.write("pwn".toByteArray())
            zos.closeEntry()
        }

        val result = backupMgr.restoreBackup(maliciousZip)
        assertFalse(result.success)
        assertFalse(File(tempFolder.root, "escaped.txt").exists())
    }
}
