package com.vaishnavkk.volix.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.HudPosition
import com.vaishnavkk.volix.data.model.LottiePreset
import com.vaishnavkk.volix.data.model.OrientationProfile
import com.vaishnavkk.volix.data.model.OverlaySettings
import com.vaishnavkk.volix.data.model.PresetSource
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
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs -> prefs.toOverlaySettings() }

    suspend fun setServiceEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.SERVICE_ENABLED] = enabled }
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

    suspend fun setHudScale(scale: Float) {
        val clamped = scale.coerceIn(
            OverlaySettings.MIN_HUD_SCALE,
            OverlaySettings.MAX_HUD_SCALE
        )
        dataStore.edit { it[Keys.HUD_SCALE] = clamped }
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

    suspend fun updatePortraitProfile(profile: OrientationProfile) {
        val sanitized = profile.sanitized()
        dataStore.edit { prefs -> writeProfile(prefs, PortraitKeys, sanitized) }
    }

    suspend fun updateLandscapeProfile(profile: OrientationProfile) {
        val sanitized = profile.sanitized()
        dataStore.edit { prefs -> writeProfile(prefs, LandscapeKeys, sanitized) }
    }

    private fun Preferences.toOverlaySettings(): OverlaySettings {
        val customPresets = decodeCustomPresets(this[Keys.CUSTOM_PRESETS_JSON])
        val selectedId = this[Keys.SELECTED_PRESET_ID] ?: LottiePreset.ID_LIQUID_BAR
        val resolvedSelectedId = if (
            selectedId == LottiePreset.ID_LIQUID_BAR ||
            selectedId == LottiePreset.ID_SPEAKER ||
            customPresets.any { it.id == selectedId }
        ) {
            selectedId
        } else {
            LottiePreset.ID_LIQUID_BAR
        }

        return OverlaySettings(
            serviceEnabled = this[Keys.SERVICE_ENABLED] ?: false,
            autoDetectStream = this[Keys.AUTO_DETECT_STREAM] ?: true,
            hapticsEnabled = this[Keys.HAPTICS_ENABLED] ?: true,
            autoStartOnBoot = this[Keys.AUTO_START_ON_BOOT] ?: false,
            hudTimeoutMs = (this[Keys.HUD_TIMEOUT_MS] ?: OverlaySettings.DEFAULT_HUD_TIMEOUT_MS)
                .coerceIn(
                    OverlaySettings.MIN_HUD_TIMEOUT_MS,
                    OverlaySettings.MAX_HUD_TIMEOUT_MS
                ),
            hudScale = (this[Keys.HUD_SCALE] ?: OverlaySettings.DEFAULT_HUD_SCALE)
                .coerceIn(
                    OverlaySettings.MIN_HUD_SCALE,
                    OverlaySettings.MAX_HUD_SCALE
                ),
            useMaterialYouTint = this[Keys.USE_MATERIAL_YOU_TINT] ?: true,
            selectedPresetId = resolvedSelectedId,
            customPresets = customPresets,
            portraitProfile = readProfile(this, PortraitKeys, OrientationProfile.DEFAULT_PORTRAIT),
            landscapeProfile = readProfile(this, LandscapeKeys, OrientationProfile.DEFAULT_LANDSCAPE)
        )
    }

    private fun readProfile(
        prefs: Preferences,
        keys: ProfileKeys,
        defaults: OrientationProfile
    ): OrientationProfile {
        val edgeSide = prefs[keys.edgeSide]
            ?.let { raw -> EdgeSide.entries.firstOrNull { it.name == raw } }
            ?: defaults.edgeSide
        val hudPosition = prefs[keys.hudPosition]
            ?.let { raw -> HudPosition.entries.firstOrNull { it.name == raw } }
            ?: defaults.hudPosition

        return OrientationProfile(
            enabled = prefs[keys.enabled] ?: defaults.enabled,
            edgeSide = edgeSide,
            positionPercent = prefs[keys.positionPercent] ?: defaults.positionPercent,
            handleLengthDp = prefs[keys.handleLengthDp] ?: defaults.handleLengthDp,
            handleThicknessDp = prefs[keys.handleThicknessDp] ?: defaults.handleThicknessDp,
            handleOpacity = prefs[keys.handleOpacity] ?: defaults.handleOpacity,
            handleColorArgb = prefs[keys.handleColorArgb] ?: defaults.handleColorArgb,
            sensitivity = prefs[keys.sensitivity] ?: defaults.sensitivity,
            hudSizeDp = prefs[keys.hudSizeDp] ?: defaults.hudSizeDp,
            hudPosition = hudPosition
        ).sanitized()
    }

    private fun writeProfile(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        keys: ProfileKeys,
        profile: OrientationProfile
    ) {
        prefs[keys.enabled] = profile.enabled
        prefs[keys.edgeSide] = profile.edgeSide.name
        prefs[keys.positionPercent] = profile.positionPercent
        prefs[keys.handleLengthDp] = profile.handleLengthDp
        prefs[keys.handleThicknessDp] = profile.handleThicknessDp
        prefs[keys.handleOpacity] = profile.handleOpacity
        prefs[keys.handleColorArgb] = profile.handleColorArgb
        prefs[keys.sensitivity] = profile.sensitivity
        prefs[keys.hudSizeDp] = profile.hudSizeDp
        prefs[keys.hudPosition] = profile.hudPosition.name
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
        val AUTO_DETECT_STREAM = booleanPreferencesKey("auto_detect_stream")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val AUTO_START_ON_BOOT = booleanPreferencesKey("auto_start_on_boot")
        val HUD_TIMEOUT_MS = longPreferencesKey("hud_timeout_ms")
        val HUD_SCALE = floatPreferencesKey("hud_scale")
        val USE_MATERIAL_YOU_TINT = booleanPreferencesKey("use_material_you_tint")
        val SELECTED_PRESET_ID = stringPreferencesKey("selected_preset_id")
        val CUSTOM_PRESETS_JSON = stringPreferencesKey("custom_presets_json")
    }

    private class ProfileKeys(prefix: String) {
        val enabled = booleanPreferencesKey("${prefix}_enabled")
        val edgeSide = stringPreferencesKey("${prefix}_edge_side")
        val positionPercent = floatPreferencesKey("${prefix}_position_percent")
        val handleLengthDp = intPreferencesKey("${prefix}_handle_length_dp")
        val handleThicknessDp = intPreferencesKey("${prefix}_handle_thickness_dp")
        val handleOpacity = floatPreferencesKey("${prefix}_handle_opacity")
        val handleColorArgb = longPreferencesKey("${prefix}_handle_color_argb")
        val sensitivity = floatPreferencesKey("${prefix}_sensitivity")
        val hudSizeDp = intPreferencesKey("${prefix}_hud_size_dp")
        val hudPosition = stringPreferencesKey("${prefix}_hud_position")
    }

    private companion object {
        val PortraitKeys = ProfileKeys("portrait")
        val LandscapeKeys = ProfileKeys("landscape")
    }
}
