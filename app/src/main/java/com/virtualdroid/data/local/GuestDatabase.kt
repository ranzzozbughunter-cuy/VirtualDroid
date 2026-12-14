package com.virtualdroid.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.virtualdroid.domain.model.CompatibilityStatus
import com.virtualdroid.domain.model.GuestAppRecord
import com.virtualdroid.domain.model.InstallHistoryRecord
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "guest_apps")
data class GuestAppEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val apkPath: String,
    val apkSizeBytes: Long,
    val sha256: String,
    val permissionsSerialized: String,
    val nativeAbisSerialized: String,
    val compatibility: String,
    val compatibilityNotes: String,
    val entryActivityClass: String?,
    val installedAt: Long,
    val lastLaunchedAt: Long?
) {
    fun toDomain(verifiedOnDisk: Boolean): GuestAppRecord = GuestAppRecord(
        packageName = packageName,
        appName = appName,
        versionName = versionName,
        versionCode = versionCode,
        minSdk = minSdk,
        targetSdk = targetSdk,
        apkPath = apkPath,
        apkSizeBytes = apkSizeBytes,
        sha256 = sha256,
        permissions = if (permissionsSerialized.isBlank()) emptyList() else permissionsSerialized.split("|"),
        nativeAbis = if (nativeAbisSerialized.isBlank()) emptyList() else nativeAbisSerialized.split("|"),
        compatibility = runCatching { CompatibilityStatus.valueOf(compatibility) }
            .getOrDefault(CompatibilityStatus.CORRUPTED_OR_INVALID),
        compatibilityNotes = compatibilityNotes,
        entryActivityClass = entryActivityClass,
        installedAt = installedAt,
        lastLaunchedAt = lastLaunchedAt,
        isVerifiedOnDisk = verifiedOnDisk
    )

    companion object {
        fun fromDomain(record: GuestAppRecord): GuestAppEntity = GuestAppEntity(
            packageName = record.packageName,
            appName = record.appName,
            versionName = record.versionName,
            versionCode = record.versionCode,
            minSdk = record.minSdk,
            targetSdk = record.targetSdk,
            apkPath = record.apkPath,
            apkSizeBytes = record.apkSizeBytes,
            sha256 = record.sha256,
            permissionsSerialized = record.permissions.joinToString("|"),
            nativeAbisSerialized = record.nativeAbis.joinToString("|"),
            compatibility = record.compatibility.name,
            compatibilityNotes = record.compatibilityNotes,
            entryActivityClass = record.entryActivityClass,
            installedAt = record.installedAt,
            lastLaunchedAt = record.lastLaunchedAt
        )
    }
}

@Entity(tableName = "install_history")
data class InstallHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appName: String,
    val versionName: String,
    val action: String,
    val statusDetail: String,
    val timestamp: Long
) {
    fun toDomain(): InstallHistoryRecord = InstallHistoryRecord(
        id = id,
        packageName = packageName,
        appName = appName,
        versionName = versionName,
        action = action,
        statusDetail = statusDetail,
        timestamp = timestamp
    )
}

@Dao
interface GuestAppDao {
    @Query("SELECT * FROM guest_apps ORDER BY installedAt DESC")
    fun observeAll(): Flow<List<GuestAppEntity>>

    @Query("SELECT * FROM guest_apps ORDER BY installedAt DESC")
    suspend fun getAll(): List<GuestAppEntity>

    @Query("SELECT * FROM guest_apps WHERE packageName = :packageName LIMIT 1")
    suspend fun getByPackage(packageName: String): GuestAppEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: GuestAppEntity)

    @Query("UPDATE guest_apps SET lastLaunchedAt = :timestamp WHERE packageName = :packageName")
    suspend fun updateLastLaunched(packageName: String, timestamp: Long)

    @Query("DELETE FROM guest_apps WHERE packageName = :packageName")
    suspend fun deleteByPackage(packageName: String)

    @Query("DELETE FROM guest_apps")
    suspend fun clearAll()
}

@Dao
interface InstallHistoryDao {
    @Query("SELECT * FROM install_history ORDER BY timestamp DESC LIMIT 100")
    fun observeRecent(): Flow<List<InstallHistoryEntity>>

    @Insert
    suspend fun insert(entity: InstallHistoryEntity)

    @Query("DELETE FROM install_history")
    suspend fun clearAll()
}

@Database(
    entities = [GuestAppEntity::class, InstallHistoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class GuestDatabase : RoomDatabase() {
    abstract fun guestAppDao(): GuestAppDao
    abstract fun installHistoryDao(): InstallHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: GuestDatabase? = null

        fun getInstance(context: Context): GuestDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    GuestDatabase::class.java,
                    "virtualdroid_guest_registry.db"
                ).build().also { INSTANCE = it }
            }
    }
}
