package com.vaishnavkk.volix

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BundledLottieJsonTest {

    @Test
    fun allSixGoodLockLottiePresetsHaveValidCompositionStructure() {
        val expected = listOf(
            Triple("src/main/res/raw/wave_liquid_bar.json", 140, 320),
            Triple("src/main/res/raw/sound_assistant_bar.json", 140, 320),
            Triple("src/main/res/raw/minimal_vertical_liquid_bar.json", 140, 320),
            Triple("src/main/res/raw/pulsing_speaker_icon.json", 200, 200),
            Triple("src/main/res/raw/equalizer_glow_bar.json", 140, 320),
            Triple("src/main/res/raw/minimal_neon_pill.json", 140, 320)
        )

        expected.forEach { (path, expectedWidth, expectedHeight) ->
            val file = File(path).let { if (it.exists()) it else File("app/$path") }
            assertTrue("Missing bundled Lottie file: $path", file.exists())

            val json = JSONObject(file.readText())
            val version = json.getString("v")
            assertTrue("Unexpected Lottie version $version in $path", version == "5.7.4" || version == "5.8.0")
            assertEquals(60.0, json.getDouble("fr"), 0.001)
            assertEquals(0.0, json.getDouble("ip"), 0.001)
            assertEquals(60.0, json.getDouble("op"), 0.001)
            assertEquals(expectedWidth, json.getInt("w"))
            assertEquals(expectedHeight, json.getInt("h"))
            assertTrue("Expected at least 2 layers in $path", json.getJSONArray("layers").length() >= 2)
        }
    }
}
