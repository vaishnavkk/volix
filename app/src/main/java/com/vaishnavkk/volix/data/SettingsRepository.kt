package com.vaishnavkk.volix.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vaishnavkk.volix.data.model.AppThemeMode
import com.vaishnavkk.volix.data.model.AutoHideDelay
import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.HandleThickness
import com.vaishnavkk.volix.data.model.OverlaySettings
import com.vaishnavkk.volix.data.model.SwipePosition
import com.vaishnavkk.volix.data.model.VolumeStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "volix_settings"
)

class SettingsRepository(context: Context) {

    private val dataStore = context.applicationContext.settingsDataStore

    val settingsFlow: Flow<OverlaySettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs -> prefs.toOverlaySettings() }

    suspend fun setServiceEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.SERVICE_ENABLED] = enabled }
    }

    suspend fun setVolumeStyle(style: VolumeStyle) {
        dataStore.edit { it[Keys.VOLUME_STYLE] = style.name }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setEdgeSide(edgeSide: EdgeSide) {
        val safeSide = if (edgeSide == EdgeSide.LEFT || edgeSide == EdgeSide.RIGHT) {
            edgeSide
        } else {
            EdgeSide.RIGHT
        }
        dataStore.edit { it[Keys.EDGE_SIDE] = safeSide.name }
    }

    suspend fun setSwipePosition(position: SwipePosition) {
        dataStore.edit { it[Keys.SWIPE_POSITION] = position.name }
    }

    suspend fun setHandleThickness(thickness: HandleThickness) {
        dataStore.edit { it[Keys.HANDLE_THICKNESS] = thickness.name }
    }

    suspend fun setShowBuddy(enabled: Boolean) {
        dataStore.edit { it[Keys.SHOW_BUDDY] = enabled }
    }

    suspend fun setHandleOpacity(opacity: Float) {
        dataStore.edit { it[Keys.HANDLE_OPACITY] = opacity.coerceIn(0f, 1f) }
    }

    suspend fun setHandleColorArgb(argb: Long) {
        dataStore.edit { it[Keys.HANDLE_COLOR_ARGB] = argb }
    }

    suspend fun setSensitivity(sensitivity: Float) {
        dataStore.edit {
            it[Keys.SENSITIVITY] = sensitivity.coerceIn(
                OverlaySettings.MIN_SENSITIVITY,
                OverlaySettings.MAX_SENSITIVITY
            )
        }
    }

    suspend fun setAutoDetectStream(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_DETECT_STREAM] = enabled }
    }

    suspend fun setAutoStartOnBoot(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_START_ON_BOOT] = enabled }
    }

    suspend fun setAutoHideDelay(delay: AutoHideDelay) {
        dataStore.edit { it[Keys.AUTO_HIDE_DELAY] = delay.name }
    }

    private fun Preferences.toOverlaySettings(): OverlaySettings {
        val rawStyle = this[Keys.VOLUME_STYLE]
        val volumeStyle = rawStyle
            ?.let { name -> VolumeStyle.entries.firstOrNull { it.name == name } }
            ?: run {
                // Gracefully migrate legacy v1.x preset selection when upgrading
                when (this[Keys.LEGACY_PRESET_ID]) {
                    "bundled_liquid_bar" -> VolumeStyle.LIQUID_BAR
                    "bundled_sound_assistant" -> VolumeStyle.ONE_UI
                    else -> VolumeStyle.IOS
                }
            }

        val themeMode = this[Keys.THEME_MODE]
            ?.let { name -> AppThemeMode.entries.firstOrNull { it.name == name } }
            ?: AppThemeMode.SYSTEM

        val edgeSide = this[Keys.EDGE_SIDE]
            ?.let { name -> EdgeSide.SELECTABLE.firstOrNull { it.name == name } }
            ?: EdgeSide.RIGHT

        val swipePosition = this[Keys.SWIPE_POSITION]
            ?.let { name -> SwipePosition.entries.firstOrNull { it.name == name } }
            ?: SwipePosition.CENTER

        val handleThickness = this[Keys.HANDLE_THICKNESS]
            ?.let { name -> HandleThickness.entries.firstOrNull { it.name == name } }
            ?: HandleThickness.STANDARD

        val autoHideDelay = this[Keys.AUTO_HIDE_DELAY]
            ?.let { name -> AutoHideDelay.entries.firstOrNull { it.name == name } }
            ?: AutoHideDelay.MEDIUM

        return OverlaySettings(
            serviceEnabled = this[Keys.SERVICE_ENABLED] ?: false,
            volumeStyle = volumeStyle,
            themeMode = themeMode,
            edgeSide = edgeSide,
            swipePosition = swipePosition,
            handleThickness = handleThickness,
            showBuddy = this[Keys.SHOW_BUDDY] ?: false,
            handleOpacity = this[Keys.HANDLE_OPACITY] ?: 0.45f,
            handleColorArgb = this[Keys.HANDLE_COLOR_ARGB] ?: 0xFFFF5722L,
            sensitivity = this[Keys.SENSITIVITY] ?: 1.0f,
            autoDetectStream = this[Keys.AUTO_DETECT_STREAM] ?: true,
            autoStartOnBoot = this[Keys.AUTO_START_ON_BOOT] ?: false,
            autoHideDelay = autoHideDelay
        ).sanitized()
    }

    private object Keys {
        val SERVICE_ENABLED = booleanPreferencesKey("service_enabled")
        val VOLUME_STYLE = stringPreferencesKey("volume_style")
        val LEGACY_PRESET_ID = stringPreferencesKey("selected_preset_id")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val EDGE_SIDE = stringPreferencesKey("edge_side")
        val SWIPE_POSITION = stringPreferencesKey("swipe_position")
        val HANDLE_THICKNESS = stringPreferencesKey("handle_thickness")
        val SHOW_BUDDY = booleanPreferencesKey("show_sound_sprite")
        val HANDLE_OPACITY = floatPreferencesKey("handle_opacity")
        val HANDLE_COLOR_ARGB = longPreferencesKey("handle_color_argb")
        val SENSITIVITY = floatPreferencesKey("sensitivity")
        val AUTO_DETECT_STREAM = booleanPreferencesKey("auto_detect_stream")
        val AUTO_START_ON_BOOT = booleanPreferencesKey("auto_start_on_boot")
        val AUTO_HIDE_DELAY = stringPreferencesKey("auto_hide_delay")
    }
}
