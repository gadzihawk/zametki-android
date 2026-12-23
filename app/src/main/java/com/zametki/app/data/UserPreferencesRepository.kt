package com.zametki.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "zametki_settings")

data class AppSettings(
    val isDarkTheme: Boolean = true,
    val isGridLayout: Boolean = true,
    val hasSeededDemo: Boolean = false
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val IS_DARK_THEME = booleanPreferencesKey("is_dark_theme")
        val IS_GRID_LAYOUT = booleanPreferencesKey("is_grid_layout")
        val HAS_SEEDED_DEMO = booleanPreferencesKey("has_seeded_demo")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            isDarkTheme = prefs[Keys.IS_DARK_THEME] ?: true,
            isGridLayout = prefs[Keys.IS_GRID_LAYOUT] ?: true,
            hasSeededDemo = prefs[Keys.HAS_SEEDED_DEMO] ?: false
        )
    }

    suspend fun getSettingsOnce(): AppSettings = settingsFlow.first()

    suspend fun setDarkTheme(isDark: Boolean) {
        context.dataStore.edit { it[Keys.IS_DARK_THEME] = isDark }
    }

    suspend fun setGridLayout(isGrid: Boolean) {
        context.dataStore.edit { it[Keys.IS_GRID_LAYOUT] = isGrid }
    }

    suspend fun markDemoSeeded() {
        context.dataStore.edit { it[Keys.HAS_SEEDED_DEMO] = true }
    }
}
