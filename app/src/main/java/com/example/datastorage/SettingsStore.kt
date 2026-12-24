package com.example.datastorage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.AppPreferences
import com.example.core.ExportFps
import com.example.core.ExportQuality
import com.example.core.ExportResolution
import com.example.core.PreviewQuality
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "animation_renderer_prefs",
)

class SettingsStore(private val context: Context) {

    private object Keys {
        val previewQuality = stringPreferencesKey("preview_quality")
        val defaultExportRes = stringPreferencesKey("default_export_res")
        val defaultExportFps = stringPreferencesKey("default_export_fps")
        val defaultExportQuality = stringPreferencesKey("default_export_quality")
        val hardwareAccel = booleanPreferencesKey("hardware_accel")
        val autoSave = booleanPreferencesKey("auto_save")
        val showMaskGuides = booleanPreferencesKey("show_mask_guides")
    }

    val preferencesFlow: Flow<AppPreferences> = context.studioDataStore.data.map { prefs ->
        AppPreferences(
            previewQuality = prefs[Keys.previewQuality]?.let {
                runCatching { PreviewQuality.valueOf(it) }.getOrNull()
            } ?: PreviewQuality.BALANCED,
            defaultExportResolution = prefs[Keys.defaultExportRes]?.let {
                runCatching { ExportResolution.valueOf(it) }.getOrNull()
            } ?: ExportResolution.RES_1080P,
            defaultExportFps = prefs[Keys.defaultExportFps]?.let {
                runCatching { ExportFps.valueOf(it) }.getOrNull()
            } ?: ExportFps.FPS_30,
            defaultExportQuality = prefs[Keys.defaultExportQuality]?.let {
                runCatching { ExportQuality.valueOf(it) }.getOrNull()
            } ?: ExportQuality.HIGH,
            hardwareAcceleration = prefs[Keys.hardwareAccel] ?: true,
            autoSaveEnabled = prefs[Keys.autoSave] ?: true,
            showMaskGuides = prefs[Keys.showMaskGuides] ?: true,
        )
    }

    suspend fun update(transform: (AppPreferences) -> AppPreferences) {
        context.studioDataStore.edit { prefs ->
            val current = AppPreferences(
                previewQuality = prefs[Keys.previewQuality]?.let {
                    runCatching { PreviewQuality.valueOf(it) }.getOrNull()
                } ?: PreviewQuality.BALANCED,
                defaultExportResolution = prefs[Keys.defaultExportRes]?.let {
                    runCatching { ExportResolution.valueOf(it) }.getOrNull()
                } ?: ExportResolution.RES_1080P,
                defaultExportFps = prefs[Keys.defaultExportFps]?.let {
                    runCatching { ExportFps.valueOf(it) }.getOrNull()
                } ?: ExportFps.FPS_30,
                defaultExportQuality = prefs[Keys.defaultExportQuality]?.let {
                    runCatching { ExportQuality.valueOf(it) }.getOrNull()
                } ?: ExportQuality.HIGH,
                hardwareAcceleration = prefs[Keys.hardwareAccel] ?: true,
                autoSaveEnabled = prefs[Keys.autoSave] ?: true,
                showMaskGuides = prefs[Keys.showMaskGuides] ?: true,
            )
            val next = transform(current)
            prefs[Keys.previewQuality] = next.previewQuality.name
            prefs[Keys.defaultExportRes] = next.defaultExportResolution.name
            prefs[Keys.defaultExportFps] = next.defaultExportFps.name
            prefs[Keys.defaultExportQuality] = next.defaultExportQuality.name
            prefs[Keys.hardwareAccel] = next.hardwareAcceleration
            prefs[Keys.autoSave] = next.autoSaveEnabled
            prefs[Keys.showMaskGuides] = next.showMaskGuides
        }
    }
}
