package com.vaishnavkk.volix

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BundledLottieJsonTest {

    @Test
    fun onlyMinimalVerticalLiquidBarRemainsBundledAndValid() {
        val rawDir = File("src/main/res/raw").let { if (it.exists()) it else File("app/src/main/res/raw") }
        assertTrue("Missing res/raw directory", rawDir.exists())
        val jsonFiles = rawDir.listFiles { _, name -> name.endsWith(".json") }?.map { it.name }.orEmpty()
        assertEquals(listOf("minimal_vertical_liquid_bar.json"), jsonFiles)

        val file = File(rawDir, "minimal_vertical_liquid_bar.json")
        val json = JSONObject(file.readText())
        val version = json.getString("v")
        assertTrue("Expected Lottie version 5.7.4 or 5.8.0, got $version", version == "5.7.4" || version == "5.8.0")
        assertTrue("Expected layers inside Liquid Bar", json.getJSONArray("layers").length() >= 3)
    }
}
