package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppLanguage
import com.example.model.MeasurementUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.eventStructDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "eventstruct_preferences"
)

data class UserPreferences(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val displayUnit: MeasurementUnit = MeasurementUnit.FEET,
    val darkMonochrome: Boolean = false,           // Crisp White & Black default, toggleable to Matte Black & White
    val defaultGridSpacingMm: Double = 762.0,      // 2.5 ft reference grid
    val preferredMoveStepMm: Double = 304.8,       // 1 ft preferred directional step (customizable to any value)
    val snapToGrid: Boolean = false,               // FREE MOVEMENT by default! Zero grid-line restriction unless user enables Grid Snap
    val snapToNodes: Boolean = true,
    val showGrid: Boolean = true
)

class UserPreferencesRepository(private val dataStore: DataStore<Preferences>) {

    constructor(context: Context) : this(context.applicationContext.eventStructDataStore)

    private object Keys {
        val LANGUAGE = stringPreferencesKey("app_language")
        val DISPLAY_UNIT = stringPreferencesKey("display_unit")
        val DARK_MONOCHROME = booleanPreferencesKey("dark_monochrome_v2")
        val DEFAULT_GRID_MM = doublePreferencesKey("default_grid_mm_v2")
        val PREFERRED_MOVE_STEP_MM = doublePreferencesKey("preferred_move_step_mm")
        val SNAP_GRID_V2 = booleanPreferencesKey("snap_to_grid_v2")
        val SNAP_NODES = booleanPreferencesKey("snap_to_nodes")
        val SHOW_GRID = booleanPreferencesKey("show_grid")
    }

    val preferencesFlow: Flow<UserPreferences> = dataStore.data.map { prefs ->
        UserPreferences(
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
            displayUnit = MeasurementUnit.fromCode(prefs[Keys.DISPLAY_UNIT]),
            darkMonochrome = prefs[Keys.DARK_MONOCHROME] ?: false,
            defaultGridSpacingMm = prefs[Keys.DEFAULT_GRID_MM] ?: 762.0,
            preferredMoveStepMm = prefs[Keys.PREFERRED_MOVE_STEP_MM] ?: 304.8,
            snapToGrid = prefs[Keys.SNAP_GRID_V2] ?: false,
            snapToNodes = prefs[Keys.SNAP_NODES] ?: true,
            showGrid = prefs[Keys.SHOW_GRID] ?: true
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        dataStore.edit { it[Keys.LANGUAGE] = language.isoCode }
    }

    suspend fun setDisplayUnit(unit: MeasurementUnit) {
        dataStore.edit { it[Keys.DISPLAY_UNIT] = unit.code }
    }

    suspend fun setDarkMonochrome(dark: Boolean) {
        dataStore.edit { it[Keys.DARK_MONOCHROME] = dark }
    }

    suspend fun setDefaultGridSpacingMm(spacingMm: Double) {
        if (spacingMm >= 10.0) {
            dataStore.edit { it[Keys.DEFAULT_GRID_MM] = spacingMm }
        }
    }

    suspend fun setPreferredMoveStepMm(stepMm: Double) {
        if (stepMm > 0.5) {
            dataStore.edit { it[Keys.PREFERRED_MOVE_STEP_MM] = stepMm }
        }
    }

    suspend fun setSnapToGrid(enabled: Boolean) {
        dataStore.edit { it[Keys.SNAP_GRID_V2] = enabled }
    }

    suspend fun setSnapToNodes(enabled: Boolean) {
        dataStore.edit { it[Keys.SNAP_NODES] = enabled }
    }

    suspend fun setShowGrid(enabled: Boolean) {
        dataStore.edit { it[Keys.SHOW_GRID] = enabled }
    }
}
