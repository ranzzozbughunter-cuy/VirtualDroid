package com.virtualdroid.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.virtualdroid.domain.model.GuestProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.guestDataStore: DataStore<Preferences> by preferencesDataStore(name = "guest_preferences")

class GuestPreferences(private val context: Context) {

    private object Keys {
        val GUEST_ID = stringPreferencesKey("guest_id")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val WALLPAPER_INDEX = intPreferencesKey("wallpaper_index")
        val NETWORK_ENABLED = booleanPreferencesKey("network_enabled")
        val JAVASCRIPT_ENABLED = booleanPreferencesKey("javascript_enabled")
        val CREATED_AT = longPreferencesKey("created_at")
    }

    val profileFlow: Flow<GuestProfile> = context.guestDataStore.data.map { prefs ->
        GuestProfile(
            id = prefs[Keys.GUEST_ID] ?: "default_guest",
            displayName = prefs[Keys.DISPLAY_NAME] ?: "Guest Workspace",
            wallpaperIndex = prefs[Keys.WALLPAPER_INDEX] ?: 0,
            networkEnabled = prefs[Keys.NETWORK_ENABLED] ?: true,
            javascriptEnabled = prefs[Keys.JAVASCRIPT_ENABLED] ?: true,
            createdAt = prefs[Keys.CREATED_AT] ?: System.currentTimeMillis()
        )
    }

    suspend fun updateDisplayName(name: String) {
        context.guestDataStore.edit { prefs ->
            prefs[Keys.DISPLAY_NAME] = name.trim().ifEmpty { "Guest Workspace" }
        }
    }

    suspend fun updateWallpaper(index: Int) {
        context.guestDataStore.edit { prefs ->
            prefs[Keys.WALLPAPER_INDEX] = index.coerceIn(0, 3)
        }
    }

    suspend fun setNetworkEnabled(enabled: Boolean) {
        context.guestDataStore.edit { prefs ->
            prefs[Keys.NETWORK_ENABLED] = enabled
        }
    }

    suspend fun setJavascriptEnabled(enabled: Boolean) {
        context.guestDataStore.edit { prefs ->
            prefs[Keys.JAVASCRIPT_ENABLED] = enabled
        }
    }

    suspend fun resetPreferences() {
        context.guestDataStore.edit { prefs ->
            prefs.clear()
            prefs[Keys.GUEST_ID] = "default_guest"
            prefs[Keys.DISPLAY_NAME] = "Guest Workspace"
            prefs[Keys.CREATED_AT] = System.currentTimeMillis()
        }
    }
}
