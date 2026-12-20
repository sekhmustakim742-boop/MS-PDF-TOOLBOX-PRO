package com.example.core.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.model.FileSortMode
import com.example.core.model.UserPrefs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "ms_pdf_prefs")

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val DEFAULT_QUALITY = intPreferencesKey("default_quality")
        val DEFAULT_PAGE_SIZE = stringPreferencesKey("default_page_size")
        val AUTO_BACKUP = booleanPreferencesKey("auto_backup")
        val LAST_BACKUP = longPreferencesKey("last_backup")
        val IS_GRID_VIEW = booleanPreferencesKey("is_grid_view")
        val SORT_MODE = stringPreferencesKey("sort_mode")
    }

    val prefsFlow: Flow<UserPrefs> = context.dataStore.data.map { p ->
        UserPrefs(
            themeMode = p[Keys.THEME_MODE] ?: "dark",
            languageCode = p[Keys.LANGUAGE_CODE] ?: "en",
            defaultQuality = p[Keys.DEFAULT_QUALITY] ?: 75,
            defaultPageSize = p[Keys.DEFAULT_PAGE_SIZE] ?: "A4",
            autoBackupEnabled = p[Keys.AUTO_BACKUP] ?: false,
            lastBackupEpochMs = p[Keys.LAST_BACKUP] ?: 0L,
            isGridView = p[Keys.IS_GRID_VIEW] ?: false,
            sortMode = p[Keys.SORT_MODE] ?: FileSortMode.DATE_DESC.name
        )
    }

    suspend fun setThemeMode(mode: String) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode }
    }

    suspend fun setLanguageCode(code: String) {
        context.dataStore.edit { it[Keys.LANGUAGE_CODE] = code }
    }

    suspend fun setDefaultQuality(quality: Int) {
        context.dataStore.edit { it[Keys.DEFAULT_QUALITY] = quality.coerceIn(10, 100) }
    }

    suspend fun setDefaultPageSize(size: String) {
        context.dataStore.edit { it[Keys.DEFAULT_PAGE_SIZE] = size }
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_BACKUP] = enabled }
    }

    suspend fun setLastBackupTime(epochMs: Long) {
        context.dataStore.edit { it[Keys.LAST_BACKUP] = epochMs }
    }

    suspend fun setGridView(isGrid: Boolean) {
        context.dataStore.edit { it[Keys.IS_GRID_VIEW] = isGrid }
    }

    suspend fun setSortMode(mode: String) {
        context.dataStore.edit { it[Keys.SORT_MODE] = mode }
    }
}
