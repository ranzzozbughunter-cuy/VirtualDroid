package com.virtualdroid

import com.virtualdroid.storage.GuestStorageManager
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class GuestStorageManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun storageSeparationAndStatsCalculationWorkAccurately() = runBlocking {
        val manager = GuestStorageManager(tempFolder.root, guestId = "test_guest")
        val appDir = manager.getAppSandboxDataDir("com.example.demo")
        File(appDir, "files/sample.txt").writeText("hello-guest")
        manager.getApkTargetFile("com.example.demo", 1L).writeBytes(ByteArray(2048))

        val stats = manager.computeStorageStats()
        assertEquals(2048L, stats.appsBytes)
        assertTrue(stats.appDataBytes >= 11L)

        assertTrue(manager.deleteAppStorage("com.example.demo"))
        assertFalse(manager.getApkTargetFile("com.example.demo", 1L).exists())
    }

    @Test
    fun resetGuestWorkspaceClearsAllGuestFiles() = runBlocking {
        val manager = GuestStorageManager(tempFolder.root, guestId = "test_guest")
        File(manager.downloadsDir, "test.apk").writeBytes(ByteArray(512))
        assertEquals(1, manager.listDownloadedApks().size)

        manager.resetGuestWorkspace()
        assertEquals(0, manager.listDownloadedApks().size)
    }
}
