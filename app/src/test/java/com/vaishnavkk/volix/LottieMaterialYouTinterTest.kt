package com.vaishnavkk.volix

import com.vaishnavkk.volix.service.LottieMaterialYouTinter
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LottieMaterialYouTinterTest {

    @Test
    fun resolveSpeakerColorMatchesKeyframesAndClampsRange() {
        val muted = 0xFF808080.toInt()
        val active = 0xFF00AAFF.toInt()
        val peak = 0xFFFFFFFF.toInt()

        assertEquals(muted, LottieMaterialYouTinter.resolveSpeakerColor(-0.5f, muted, active, peak))
        assertEquals(muted, LottieMaterialYouTinter.resolveSpeakerColor(0f, muted, active, peak))
        assertEquals(active, LottieMaterialYouTinter.resolveSpeakerColor(0.25f, muted, active, peak))
        assertEquals(peak, LottieMaterialYouTinter.resolveSpeakerColor(1f, muted, active, peak))
        assertEquals(peak, LottieMaterialYouTinter.resolveSpeakerColor(1.8f, muted, active, peak))
    }

    @Test
    fun overlaySettingsDefaultsUseMaterialYouTintToTrue() {
        assertTrue(com.vaishnavkk.volix.data.model.OverlaySettings().useMaterialYouTint)
    }

    @Test
    fun shouldApplyDynamicTintOnlyWhenEnabledAndBundled() {
        assertTrue(
            LottieMaterialYouTinter.shouldApplyDynamicTint(
                rawResId = R.raw.minimal_vertical_liquid_bar,
                enabled = true
            )
        )
        assertTrue(
            LottieMaterialYouTinter.shouldApplyDynamicTint(
                rawResId = R.raw.pulsing_speaker_icon,
                enabled = true
            )
        )
        org.junit.Assert.assertFalse(
            LottieMaterialYouTinter.shouldApplyDynamicTint(
                rawResId = R.raw.minimal_vertical_liquid_bar,
                enabled = false
            )
        )
        org.junit.Assert.assertFalse(
            LottieMaterialYouTinter.shouldApplyDynamicTint(
                rawResId = R.raw.pulsing_speaker_icon,
                enabled = false
            )
        )
        org.junit.Assert.assertFalse(
            LottieMaterialYouTinter.shouldApplyDynamicTint(
                rawResId = null,
                enabled = true
            )
        )
        org.junit.Assert.assertFalse(
            LottieMaterialYouTinter.shouldApplyDynamicTint(
                rawResId = 999999,
                enabled = true
            )
        )
    }

    @Test
    fun liquidBarKeypathsExistInBundledJson() {
        val json = loadRawJson("src/main/res/raw/minimal_vertical_liquid_bar.json")
        val allLiquidKeypaths =
            LottieMaterialYouTinter.LIQUID_BAR_GRADIENT_KEYPATHS +
                LottieMaterialYouTinter.LIQUID_BAR_COLOR_KEYPATHS +
                LottieMaterialYouTinter.LIQUID_BAR_STROKE_KEYPATHS

        allLiquidKeypaths.forEach { (layer, group, shape) ->
            assertTrue(
                "Missing keypath ($layer, $group, $shape) in minimal_vertical_liquid_bar.json",
                hasKeypath(json, layer, group, shape)
            )
        }
    }

    @Test
    fun pulsingSpeakerKeypathsExistInBundledJson() {
        val json = loadRawJson("src/main/res/raw/pulsing_speaker_icon.json")
        val allSpeakerKeypaths =
            LottieMaterialYouTinter.SPEAKER_COLOR_KEYPATHS +
                LottieMaterialYouTinter.SPEAKER_STROKE_KEYPATHS

        allSpeakerKeypaths.forEach { (layer, group, shape) ->
            assertTrue(
                "Missing keypath ($layer, $group, $shape) in pulsing_speaker_icon.json",
                hasKeypath(json, layer, group, shape)
            )
        }
    }

    private fun loadRawJson(path: String): JSONObject {
        val file = File(path).let { if (it.exists()) it else File("app/$path") }
        assertTrue("Missing bundled Lottie file: $path", file.exists())
        return JSONObject(file.readText())
    }

    private fun hasKeypath(
        json: JSONObject,
        layerName: String,
        groupName: String,
        shapeName: String
    ): Boolean {
        val layers = json.optJSONArray("layers") ?: return false
        for (i in 0 until layers.length()) {
            val layer = layers.getJSONObject(i)
            if (layer.optString("nm") != layerName) continue
            val shapes = layer.optJSONArray("shapes") ?: continue
            for (j in 0 until shapes.length()) {
                val group = shapes.getJSONObject(j)
                if (group.optString("nm") != groupName) continue
                val items = group.optJSONArray("it") ?: continue
                for (k in 0 until items.length()) {
                    val item = items.getJSONObject(k)
                    if (item.optString("nm") == shapeName) return true
                }
            }
        }
        return false
    }
}
