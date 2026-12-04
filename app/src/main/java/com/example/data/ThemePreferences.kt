package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode(val code: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromCode(raw: String?): ThemeMode =
            entries.firstOrNull { it.code == raw } ?: SYSTEM
    }
}

private val Context.themeDataStore by preferencesDataStore(name = "mis_gastos_preferences")

object ThemePreferences {
    private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")

    fun themeModeFlow(context: Context): Flow<ThemeMode> =
        context.applicationContext.themeDataStore.data.map { prefs ->
            ThemeMode.fromCode(prefs[KEY_THEME_MODE])
        }

    suspend fun setThemeMode(context: Context, mode: ThemeMode) {
        context.applicationContext.themeDataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = mode.code
        }
    }
}
