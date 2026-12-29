package com.vaishnavkk.volix

import com.vaishnavkk.volix.data.model.AudioStreamType
import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.service.LottieMaterialYouTinter
import com.vaishnavkk.volix.service.logic.VolixStateController
import com.vaishnavkk.volix.service.logic.VolumeStepMapper
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class StandardLiquidBarStressTest {

    @Test
    fun allSixBundledPresetsHaveContinuousMonotonicKeyframes() {
        val paths = listOf(
            "src/main/res/raw/wave_liquid_bar.json",
            "src/main/res/raw/sound_assistant_bar.json",
            "src/main/res/raw/minimal_vertical_liquid_bar.json",
            "src/main/res/raw/pulsing_speaker_icon.json",
            "src/main/res/raw/equalizer_glow_bar.json",
            "src/main/res/raw/minimal_neon_pill.json"
        )

        paths.forEach { path ->
            val file = resolveRawFile(path)
            val json = JSONObject(file.readText())
            assertKeyframesValid(json, file.name)
        }
    }

    @Test
    fun standardLiquidBarNeverOverflowsDetachesReversesOrBleedsCorners() {
        val json = JSONObject(resolveRawFile("src/main/res/raw/minimal_vertical_liquid_bar.json").readText())
        val layerArr = json.getJSONArray("layers")
        val layers = (0 until layerArr.length()).associate { i ->
            val obj = layerArr.getJSONObject(i)
            obj.getString("nm") to obj
        }

        // Verify static capsule alpha mattes immediately precede Peak Glow and Liquid Fill
        val liquidIdx = (0 until layerArr.length()).first { layerArr.getJSONObject(it).getString("nm") == "Liquid Fill" }
        val liquidLayer = layerArr.getJSONObject(liquidIdx)
        val liquidMatte = layerArr.getJSONObject(liquidIdx - 1)
        assertEquals(1, liquidMatte.getInt("td"))
        assertEquals(1, liquidLayer.getInt("tt"))
        assertEquals(liquidMatte.getInt("ind"), liquidLayer.getInt("tp"))

        val track = layers.getValue("Track Background")
            .getJSONArray("shapes").getJSONObject(0)
            .getJSONArray("it").getJSONObject(0)
        val cx = track.getJSONObject("p").getJSONArray("k").getDouble(0)
        val cy = track.getJSONObject("p").getJSONArray("k").getDouble(1)
        val outerW = track.getJSONObject("s").getJSONArray("k").getDouble(0)
        val outerH = track.getJSONObject("s").getJSONArray("k").getDouble(1)
        val outerR = track.getJSONObject("r").getDouble("k")

        val matteRect = liquidMatte.getJSONArray("shapes").getJSONObject(0).getJSONArray("it").getJSONObject(0)
        val innerW = matteRect.getJSONObject("s").getJSONArray("k").getDouble(0)
        val innerH = matteRect.getJSONObject("s").getJSONArray("k").getDouble(1)
        val innerR = matteRect.getJSONObject("r").getDouble("k")
        assertTrue("Matte must sit concentrically inside outer pill", innerW <= outerW - 15.0 && innerH <= outerH - 15.0)

        val fillBarItems = liquidLayer
            .getJSONArray("shapes").getJSONObject(0)
            .getJSONArray("it")
        val pill = fillBarItems.getJSONObject(0)
        val pillP = pill.getJSONObject("p")
        val pillS = pill.getJSONObject("s")
        val pillR = pill.getJSONObject("r").getDouble("k")
        assertEquals("Alpha-matted fill rect must use r=0 to prevent low-volume pinching", 0.0, pillR, 0.001)
        val gradOpacity = fillBarItems.getJSONObject(1).getJSONObject("o")

        val crestItems = layers.getValue("Liquid Crest")
            .getJSONArray("shapes").getJSONObject(0)
            .getJSONArray("it")
        val crestEll = crestItems.getJSONObject(0)
        val crestP = crestEll.getJSONObject("p")
        val crestS = crestEll.getJSONObject("s")
        val crestOpacity = crestItems.getJSONObject(1).getJSONObject("o")

        val bubbles = layers.getValue("Rising Bubbles").getJSONArray("shapes")

        var prevHeight = -1.0
        for (step in 0..240) {
            val frame = step * 0.25
            val frac = frame / 60.0

            val p = evalKeyframe(pillP, frame)
            val s = evalKeyframe(pillS, frame)
            val gOp = evalKeyframe(gradOpacity, frame)[0]
            val w = s[0]
            val h = s[1]
            val pTop = p[1] - h / 2.0
            val pBot = p[1] + h / 2.0
            val expectedTop = 292.0 - 264.0 * frac

            assertEquals("Liquid fill must remain full cavity width at frame $frame", innerW, w, 0.01)
            assertTrue("Height reversed at frame $frame: $prevHeight -> $h", h + 0.01 >= prevHeight)
            prevHeight = h

            assertTrue("Bottom drifted at frame $frame: $pBot", abs(pBot - 292.0) <= 0.2)
            if (frame >= 1.0) {
                assertTrue(
                    "Non-linear liquid surface at frame $frame: actual=$pTop expected=$expectedTop",
                    abs(pTop - expectedTop) <= 1.0
                )
            }
            if (frame == 0.0) {
                assertEquals("Zero volume must be completely transparent", 0.0, gOp, 0.01)
            }

            // Matte capsule stays strictly inside outer track with >= 7.5px inset
            if (step == 0) {
                var worstSdf = Double.NEGATIVE_INFINITY
                for (sx in listOf(-1.0, 1.0)) {
                    for (sy in listOf(-1.0, 1.0)) {
                        val ccx = cx + sx * (innerW / 2.0 - innerR)
                        val ccy = cy + sy * (innerH / 2.0 - innerR)
                        for (ai in 0..6) {
                            val ang = (Math.PI / 2.0) * (ai / 6.0)
                            val px = ccx + sx * innerR * cos(ang)
                            val py = ccy + sy * innerR * sin(ang)
                            worstSdf = max(worstSdf, sdfOuterPill(px, py, cx, cy, outerW, outerH, outerR))
                        }
                    }
                }
                assertTrue("Matte corner bleed (worstSdf=$worstSdf must be <= -7.5)", worstSdf <= -7.5)
            }

            val cp = evalKeyframe(crestP, frame)
            val cs = evalKeyframe(crestS, frame)
            val cOp = evalKeyframe(crestOpacity, frame)[0]
            if (cOp > 1.0 && frame >= 3.0) {
                assertTrue(
                    "Crest detached at frame $frame: crestY=${cp[1]} pillTop=$pTop",
                    abs((cp[1] - 4.5) - max(28.0, pTop)) <= 4.0
                )
                val leftSdf = sdfOuterPill(cp[0] - cs[0] / 2.0, cp[1], cx, cy, outerW, outerH, outerR)
                val rightSdf = sdfOuterPill(cp[0] + cs[0] / 2.0, cp[1], cx, cy, outerW, outerH, outerR)
                assertTrue("Crest breached capsule at frame $frame: left=$leftSdf right=$rightSdf", leftSdf <= -7.5 && rightSdf <= -7.5)
            }

            for (bi in 0 until bubbles.length()) {
                val bItems = bubbles.getJSONObject(bi).getJSONArray("it")
                val bp = evalKeyframe(bItems.getJSONObject(0).getJSONObject("p"), frame)
                val bs = evalKeyframe(bItems.getJSONObject(0).getJSONObject("s"), frame)
                val bOp = evalKeyframe(bItems.getJSONObject(1).getJSONObject("o"), frame)[0]
                if (bOp > 2.0) {
                    assertTrue(
                        "Bubble ${bi + 1} breached liquid surface at frame $frame",
                        bp[1] - bs[1] / 2.0 >= pTop + 2.0
                    )
                    assertTrue(
                        "Bubble ${bi + 1} breached track bottom at frame $frame",
                        bp[1] + bs[1] / 2.0 <= 290.0
                    )
                }
            }
        }
    }

    @Test
    fun nanAndInfinityInputsAreSanitizedSafely() {
        val controller = VolixStateController()
        controller.onDragStart(Float.NaN, AudioStreamType.MUSIC)
        assertEquals(0f, controller.state.value.volumeFraction, 0.0001f)

        controller.onDragScrub(Float.POSITIVE_INFINITY)
        assertEquals(0f, controller.state.value.volumeFraction, 0.0001f)

        val mapped = VolumeStepMapper.mapDragToVolume(
            anchorProgress = Float.NaN,
            deltaX = Float.NaN,
            deltaY = Float.NEGATIVE_INFINITY,
            edgeSide = EdgeSide.RIGHT,
            travelRangePx = Float.NaN,
            sensitivity = Float.POSITIVE_INFINITY,
            minVolume = 0,
            maxVolume = 15
        )
        assertTrue(mapped.progress.isFinite())
        assertEquals(0, mapped.step)

        assertEquals(0, VolumeStepMapper.progressToStep(Float.NaN, 0, 15))
        assertEquals(
            0xFF808080.toInt(),
            LottieMaterialYouTinter.resolveSpeakerColor(
                Float.NaN,
                0xFF808080.toInt(),
                0xFF00AAFF.toInt(),
                0xFFFFFFFF.toInt()
            )
        )
    }

    private fun resolveRawFile(path: String): File =
        File(path).let { if (it.exists()) it else File("app/$path") }.also {
            assertTrue("Missing file: $path", it.exists())
        }

    private fun assertKeyframesValid(node: Any, path: String) {
        when (node) {
            is JSONObject -> {
                if (node.optInt("a", 0) == 1 && node.optJSONArray("k") != null) {
                    val kfs = node.getJSONArray("k")
                    for (i in 0 until kfs.length() - 1) {
                        val k0 = kfs.getJSONObject(i)
                        val k1 = kfs.getJSONObject(i + 1)
                        assertTrue(
                            "Non-monotonic time at $path[$i]: ${k0.getDouble("t")} >= ${k1.getDouble("t")}",
                            k0.getDouble("t") < k1.getDouble("t")
                        )
                        val endVal = k0.optJSONArray("e")
                        val nextStartVal = k1.optJSONArray("s")
                        if (endVal != null && nextStartVal != null) {
                            assertEquals(
                                "Keyframe jump at $path[$i]: e=$endVal != next.s=$nextStartVal",
                                endVal.toString(),
                                nextStartVal.toString()
                            )
                        }
                        if (k0.has("o") && k0.has("i")) {
                            val ox = k0.getJSONObject("o").optJSONArray("x")
                            val ix = k0.getJSONObject("i").optJSONArray("x")
                            if (ox != null) {
                                for (d in 0 until ox.length()) {
                                    val x = ox.getDouble(d)
                                    assertTrue("Bezier o.x out of [0,1] at $path[$i]: $x", x in 0.0..1.0)
                                }
                            }
                            if (ix != null) {
                                for (d in 0 until ix.length()) {
                                    val x = ix.getDouble(d)
                                    assertTrue("Bezier i.x out of [0,1] at $path[$i]: $x", x in 0.0..1.0)
                                }
                            }
                        }
                    }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    assertKeyframesValid(node.get(key), "$path.$key")
                }
            }

            is JSONArray -> {
                for (i in 0 until node.length()) {
                    assertKeyframesValid(node.get(i), "$path[$i]")
                }
            }
        }
    }

    private fun evalKeyframe(prop: JSONObject, frame: Double): DoubleArray {
        if (prop.optInt("a", 0) == 0) {
            val k = prop.getJSONArray("k")
            return DoubleArray(k.length()) { k.getDouble(it) }
        }
        val kfs = prop.getJSONArray("k")
        val first = kfs.getJSONObject(0)
        if (frame <= first.getDouble("t")) {
            val s = first.getJSONArray("s")
            return DoubleArray(s.length()) { s.getDouble(it) }
        }
        val last = kfs.getJSONObject(kfs.length() - 1)
        if (frame >= last.getDouble("t")) {
            val s = last.getJSONArray("s")
            return DoubleArray(s.length()) { s.getDouble(it) }
        }
        for (i in 0 until kfs.length() - 1) {
            val k0 = kfs.getJSONObject(i)
            val k1 = kfs.getJSONObject(i + 1)
            val t0 = k0.getDouble("t")
            val t1 = k1.getDouble("t")
            if (frame in t0..t1) {
                val ratio = (frame - t0) / (t1 - t0)
                val s = k0.getJSONArray("s")
                val e = k0.getJSONArray("e")
                return DoubleArray(s.length()) { d -> s.getDouble(d) + (e.getDouble(d) - s.getDouble(d)) * ratio }
            }
        }
        val s = last.getJSONArray("s")
        return DoubleArray(s.length()) { s.getDouble(it) }
    }

    private fun sdfOuterPill(
        x: Double,
        y: Double,
        cx: Double,
        cy: Double,
        outerW: Double,
        outerH: Double,
        outerR: Double
    ): Double {
        val hx = outerW / 2.0 - outerR
        val hy = outerH / 2.0 - outerR
        val dx = max(abs(x - cx) - hx, 0.0)
        val dy = max(abs(y - cy) - hy, 0.0)
        val inside = min(max(abs(x - cx) - hx, abs(y - cy) - hy), 0.0)
        return hypot(dx, dy) + inside - outerR
    }
}
