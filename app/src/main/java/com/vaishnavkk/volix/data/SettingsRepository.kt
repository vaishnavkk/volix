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
import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.HandleThickness
import com.vaishnavkk.volix.data.model.HudMode
import com.vaishnavkk.volix.data.model.LottiePreset
import com.vaishnavkk.volix.data.model.OverlaySettings
import com.vaishnavkk.volix.data.model.PresetSource
import com.vaishnavkk.volix.data.model.SwipePosition
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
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

    suspend fun setEdgeSide(edgeSide: EdgeSide) {
        val safeSide = if (edgeSide == EdgeSide.LEFT || edgeSide == EdgeSide.RIGHT) {
            edgeSide
        } else {
            EdgeSide.RIGHT
        }
        dataStore.edit { it[Keys.EDGE_SIDE] = safeSide.name }
    }

    suspend fun setHudMode(mode: HudMode) {
        dataStore.edit { it[Keys.HUD_MODE] = mode.name }
    }

    suspend fun setSwipePosition(position: SwipePosition) {
        dataStore.edit { it[Keys.SWIPE_POSITION] = position.name }
    }

    suspend fun setHandleThickness(thickness: HandleThickness) {
        dataStore.edit { it[Keys.HANDLE_THICKNESS] = thickness.name }
    }

    suspend fun setShowSoundSprite(enabled: Boolean) {
        dataStore.edit { it[Keys.SHOW_SOUND_SPRITE] = enabled }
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

    suspend fun setHapticsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setAutoStartOnBoot(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_START_ON_BOOT] = enabled }
    }

    suspend fun setHudTimeoutMs(timeoutMs: Long) {
        val clamped = timeoutMs.coerceIn(
            OverlaySettings.MIN_HUD_TIMEOUT_MS,
            OverlaySettings.MAX_HUD_TIMEOUT_MS
        )
        dataStore.edit { it[Keys.HUD_TIMEOUT_MS] = clamped }
    }

    suspend fun setUseMaterialYouTint(enabled: Boolean) {
        dataStore.edit { it[Keys.USE_MATERIAL_YOU_TINT] = enabled }
    }

    suspend fun setSelectedPresetId(presetId: String) {
        dataStore.edit { it[Keys.SELECTED_PRESET_ID] = presetId }
    }

    suspend fun addCustomPreset(preset: LottiePreset) {
        dataStore.edit { prefs ->
            val current = decodeCustomPresets(prefs[Keys.CUSTOM_PRESETS_JSON]).toMutableList()
            current.removeAll { it.id == preset.id }
            current.add(preset)
            prefs[Keys.CUSTOM_PRESETS_JSON] = encodeCustomPresets(current)
            prefs[Keys.SELECTED_PRESET_ID] = preset.id
        }
    }

    suspend fun removeCustomPreset(presetId: String) {
        dataStore.edit { prefs ->
            val current = decodeCustomPresets(prefs[Keys.CUSTOM_PRESETS_JSON]).toMutableList()
            current.removeAll { it.id == presetId }
            prefs[Keys.CUSTOM_PRESETS_JSON] = encodeCustomPresets(current)
            if (prefs[Keys.SELECTED_PRESET_ID] == presetId) {
                prefs[Keys.SELECTED_PRESET_ID] = LottiePreset.ID_LIQUID_BAR
            }
        }
    }

    private fun Preferences.toOverlaySettings(): OverlaySettings {
        val customPresets = decodeCustomPresets(this[Keys.CUSTOM_PRESETS_JSON])
        val selectedId = this[Keys.SELECTED_PRESET_ID] ?: LottiePreset.ID_LIQUID_BAR
        val resolvedSelectedId = if (
            selectedId in LottiePreset.BUNDLED_IDS ||
            customPresets.any { it.id == selectedId }
        ) {
            selectedId
        } else {
            LottiePreset.ID_LIQUID_BAR
        }

        val rawEdge = this[Keys.EDGE_SIDE]
        val edgeSide = rawEdge
            ?.let { name -> EdgeSide.SELECTABLE.firstOrNull { it.name == name } }
            ?: EdgeSide.RIGHT

        val rawMode = this[Keys.HUD_MODE]
        val hudMode = rawMode
            ?.let { name -> HudMode.entries.firstOrNull { it.name == name } }
            ?: HudMode.STANDARD

        val rawSwipePos = this[Keys.SWIPE_POSITION]
        val swipePosition = rawSwipePos
            ?.let { name -> SwipePosition.entries.firstOrNull { it.name == name } }
            ?: SwipePosition.CENTER

        val rawThickness = this[Keys.HANDLE_THICKNESS]
        val handleThickness = rawThickness
            ?.let { name -> HandleThickness.entries.firstOrNull { it.name == name } }
            ?: HandleThickness.STANDARD

        return OverlaySettings(
            serviceEnabled = this[Keys.SERVICE_ENABLED] ?: false,
            edgeSide = edgeSide,
            hudMode = hudMode,
            swipePosition = swipePosition,
            handleThickness = handleThickness,
            showSoundSprite = this[Keys.SHOW_SOUND_SPRITE] ?: false,
            handleOpacity = this[Keys.HANDLE_OPACITY] ?: 0.35f,
            handleColorArgb = this[Keys.HANDLE_COLOR_ARGB] ?: 0xFF6B5CE7L,
            sensitivity = this[Keys.SENSITIVITY] ?: 1.0f,
            autoDetectStream = this[Keys.AUTO_DETECT_STREAM] ?: true,
            hapticsEnabled = this[Keys.HAPTICS_ENABLED] ?: true,
            autoStartOnBoot = this[Keys.AUTO_START_ON_BOOT] ?: false,
            hudTimeoutMs = this[Keys.HUD_TIMEOUT_MS] ?: OverlaySettings.DEFAULT_HUD_TIMEOUT_MS,
            useMaterialYouTint = this[Keys.USE_MATERIAL_YOU_TINT] ?: true,
            selectedPresetId = resolvedSelectedId,
            customPresets = customPresets
        ).sanitized()
    }

    private fun encodeCustomPresets(presets: List<LottiePreset>): String {
        val array = JSONArray()
        presets.forEach { preset ->
            val obj = JSONObject()
                .put("id", preset.id)
                .put("name", preset.name)
                .put("path", preset.customFilePath ?: "")
                .put("isZip", preset.isZip)
            array.put(obj)
        }
        return array.toString()
    }

    private fun decodeCustomPresets(raw: String?): List<LottiePreset> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val path = obj.optString("path").takeIf { it.isNotBlank() } ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val name = obj.optString("name").ifBlank { "Custom Animation" }
                    add(
                        LottiePreset(
                            id = id,
                            name = name,
                            description = if (obj.optBoolean("isZip", false)) "Cached .lottie" else "Cached .json",
                            source = PresetSource.CUSTOM,
                            customFilePath = path,
                            isZip = obj.optBoolean("isZip", false)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private object Keys {
        val SERVICE_ENABLED = booleanPreferencesKey("service_enabled")
        val EDGE_SIDE = stringPreferencesKey("edge_side")
        val HUD_MODE = stringPreferencesKey("hud_mode")
        val SWIPE_POSITION = stringPreferencesKey("swipe_position")
        val HANDLE_THICKNESS = stringPreferencesKey("handle_thickness")
        val SHOW_SOUND_SPRITE = booleanPreferencesKey("show_sound_sprite")
        val HANDLE_OPACITY = floatPreferencesKey("handle_opacity")
        val HANDLE_COLOR_ARGB = longPreferencesKey("handle_color_argb")
        val SENSITIVITY = floatPreferencesKey("sensitivity")
        val AUTO_DETECT_STREAM = booleanPreferencesKey("auto_detect_stream")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val AUTO_START_ON_BOOT = booleanPreferencesKey("auto_start_on_boot")
        val HUD_TIMEOUT_MS = longPreferencesKey("hud_timeout_ms")
        val USE_MATERIAL_YOU_TINT = booleanPreferencesKey("use_material_you_tint")
        val SELECTED_PRESET_ID = stringPreferencesKey("selected_preset_id")
        val CUSTOM_PRESETS_JSON = stringPreferencesKey("custom_presets_json")
    }
}
