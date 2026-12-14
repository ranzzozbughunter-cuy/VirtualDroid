package com.virtualdroid.runtime.engine

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import java.io.File

/**
 * Isolates file, cache, database, and SharedPreferences paths for a Guest package
 * inside files/guest/<guestId>/data/<packageName>/ so Guest code cannot access Host storage.
 */
class GuestContextWrapper(
    base: Context,
    private val sandboxRootDir: File,
    private val guestClassLoader: ClassLoader
) : ContextWrapper(base) {

    private val isolatedFilesDir = File(sandboxRootDir, "files").apply { mkdirs() }
    private val isolatedCacheDir = File(sandboxRootDir, "cache").apply { mkdirs() }
    private val isolatedDbDir = File(sandboxRootDir, "databases").apply { mkdirs() }

    override fun getFilesDir(): File = isolatedFilesDir

    override fun getCacheDir(): File = isolatedCacheDir

    override fun getCodeCacheDir(): File = File(sandboxRootDir, "code_cache").apply { mkdirs() }

    override fun getDir(name: String?, mode: Int): File {
        val safeName = (name ?: "default").replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(sandboxRootDir, "app_$safeName").apply { mkdirs() }
    }

    override fun getDatabasePath(name: String?): File {
        val safeName = (name ?: "guest.db").replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(isolatedDbDir, safeName)
    }

    override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences {
        val safeName = (name ?: "default").replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return super.getSharedPreferences("guest_pref_$safeName", MODE_PRIVATE)
    }

    override fun getClassLoader(): ClassLoader = guestClassLoader
}
