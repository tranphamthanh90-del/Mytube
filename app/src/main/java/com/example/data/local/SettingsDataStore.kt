package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppSettings
import com.example.data.model.QualityId
import com.example.data.model.ThemeId
import com.example.data.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.myTubeSettingsDataStore by preferencesDataStore(name = "mytube_tpt_settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val QUALITY_ID = stringPreferencesKey("quality_id")
        val USE_NO_COOKIE = booleanPreferencesKey("use_no_cookie")
        val AUTO_SKIP_ERROR = booleanPreferencesKey("auto_skip_error")
        val INITIAL_SEEDED = booleanPreferencesKey("initial_seeded")
        val PROFILE_NAME = stringPreferencesKey("profile_name")
        val PROFILE_HANDLE = stringPreferencesKey("profile_handle")
        val PROFILE_AVATAR_URI = stringPreferencesKey("profile_avatar_uri")
    }

    val settingsFlow: Flow<AppSettings> = context.myTubeSettingsDataStore.data.map { prefs ->
        AppSettings(
            themeId = ThemeId.fromKey(prefs[Keys.THEME_ID]),
            quality = QualityId.fromKey(prefs[Keys.QUALITY_ID]),
            useNoCookie = prefs[Keys.USE_NO_COOKIE] ?: true,
            autoSkipError = prefs[Keys.AUTO_SKIP_ERROR] ?: true
        )
    }

    val profileFlow: Flow<UserProfile> = context.myTubeSettingsDataStore.data.map { prefs ->
        UserProfile(
            displayName = prefs[Keys.PROFILE_NAME]?.takeIf { it.isNotBlank() } ?: "Trần Thành",
            handle = prefs[Keys.PROFILE_HANDLE]?.takeIf { it.isNotBlank() } ?: "@mytube",
            avatarUri = prefs[Keys.PROFILE_AVATAR_URI]?.takeIf { it.isNotBlank() }
        )
    }

    val isInitialSeeded: Flow<Boolean> = context.myTubeSettingsDataStore.data.map { prefs ->
        prefs[Keys.INITIAL_SEEDED] ?: false
    }

    suspend fun markInitialSeeded() {
        context.myTubeSettingsDataStore.edit { it[Keys.INITIAL_SEEDED] = true }
    }

    suspend fun setTheme(themeId: ThemeId) {
        context.myTubeSettingsDataStore.edit { it[Keys.THEME_ID] = themeId.key }
    }

    suspend fun setQuality(quality: QualityId) {
        context.myTubeSettingsDataStore.edit { it[Keys.QUALITY_ID] = quality.key }
    }

    suspend fun setUseNoCookie(enabled: Boolean) {
        context.myTubeSettingsDataStore.edit { it[Keys.USE_NO_COOKIE] = enabled }
    }

    suspend fun setAutoSkipError(enabled: Boolean) {
        context.myTubeSettingsDataStore.edit { it[Keys.AUTO_SKIP_ERROR] = enabled }
    }

    suspend fun updateProfile(displayName: String, handle: String, avatarUri: String?) {
        context.myTubeSettingsDataStore.edit { prefs ->
            prefs[Keys.PROFILE_NAME] = displayName.trim().ifEmpty { "Trần Thành" }
            val normalizedHandle = handle.trim().let {
                if (it.isEmpty()) "@mytube" else if (it.startsWith("@")) it else "@$it"
            }
            prefs[Keys.PROFILE_HANDLE] = normalizedHandle
            if (avatarUri.isNullOrBlank()) {
                prefs.remove(Keys.PROFILE_AVATAR_URI)
            } else {
                prefs[Keys.PROFILE_AVATAR_URI] = avatarUri
            }
        }
    }
}
