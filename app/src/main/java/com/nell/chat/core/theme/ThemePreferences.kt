package com.nell.chat.core.theme

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(name = "theme_preferences")

@Singleton
class ThemePreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private val PRIMARY_COLOR_KEY = longPreferencesKey("primary_color")
        private val MESSAGE_TEXT_SIZE_KEY = floatPreferencesKey("message_text_size")
        private val CHAT_WALLPAPER_KEY = stringPreferencesKey("chat_wallpaper")
        private val DARK_MODE_KEY = booleanPreferencesKey("dark_mode")
        private val USE_SYSTEM_THEME_KEY = booleanPreferencesKey("use_system_theme")
        
        // Default values
        const val DEFAULT_PRIMARY_COLOR = 0xFF2AABEE // Telegram Blue
        const val DEFAULT_MESSAGE_TEXT_SIZE = 16f
    }
    
    val primaryColor: Flow<Long> = context.themeDataStore.data.map { prefs ->
        prefs[PRIMARY_COLOR_KEY] ?: DEFAULT_PRIMARY_COLOR
    }
    
    val messageTextSize: Flow<Float> = context.themeDataStore.data.map { prefs ->
        prefs[MESSAGE_TEXT_SIZE_KEY] ?: DEFAULT_MESSAGE_TEXT_SIZE
    }
    
    val chatWallpaper: Flow<String?> = context.themeDataStore.data.map { prefs ->
        prefs[CHAT_WALLPAPER_KEY]
    }
    
    val isDarkMode: Flow<Boolean> = context.themeDataStore.data.map { prefs ->
        prefs[DARK_MODE_KEY] ?: false
    }
    
    val useSystemTheme: Flow<Boolean> = context.themeDataStore.data.map { prefs ->
        prefs[USE_SYSTEM_THEME_KEY] ?: true
    }
    
    suspend fun setPrimaryColor(color: Long) {
        context.themeDataStore.edit { prefs ->
            prefs[PRIMARY_COLOR_KEY] = color
        }
    }
    
    suspend fun setMessageTextSize(size: Float) {
        context.themeDataStore.edit { prefs ->
            prefs[MESSAGE_TEXT_SIZE_KEY] = size.coerceIn(12f, 24f)
        }
    }
    
    suspend fun setChatWallpaper(uri: String?) {
        context.themeDataStore.edit { prefs ->
            if (uri != null) {
                prefs[CHAT_WALLPAPER_KEY] = uri
            } else {
                prefs.remove(CHAT_WALLPAPER_KEY)
            }
        }
    }
    
    suspend fun setDarkMode(enabled: Boolean) {
        context.themeDataStore.edit { prefs ->
            prefs[DARK_MODE_KEY] = enabled
        }
    }
    
    suspend fun setUseSystemTheme(enabled: Boolean) {
        context.themeDataStore.edit { prefs ->
            prefs[USE_SYSTEM_THEME_KEY] = enabled
        }
    }
}

data class ThemeSettings(
    val primaryColor: Long = ThemePreferences.DEFAULT_PRIMARY_COLOR,
    val messageTextSize: Float = ThemePreferences.DEFAULT_MESSAGE_TEXT_SIZE,
    val chatWallpaper: String? = null,
    val isDarkMode: Boolean = false,
    val useSystemTheme: Boolean = true
)
