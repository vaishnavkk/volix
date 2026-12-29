package com.vaishnavkk.volix

import com.vaishnavkk.volix.data.LottieWebSearchRepository
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LottieWebSearchRepositoryTest {

    @Test
    fun buildGraphQlPayloadIncludesQueryAndClampedFirstCount() {
        val payload = JSONObject(LottieWebSearchRepository.buildGraphQlPayload("wave", first = 50))
        val vars = payload.getJSONObject("variables")
        assertEquals("wave", vars.getString("query"))
        assertEquals(30, vars.getInt("first"))
        assertTrue(payload.getString("query").contains("searchPublicAnimations"))
    }

    @Test
    fun parseSearchResponseExtractsJsonAndDotLottieResultsCleanly() {
        val raw = """
            {
              "data": {
                "searchPublicAnimations": {
                  "edges": [
                    {
                      "node": {
                        "id": "101",
                        "name": "Liquid Volume",
                        "jsonUrl": "https://cdn.example.com/liquid.json",
                        "lottieUrl": "https://cdn.example.com/liquid.lottie",
                        "createdBy": { "name": "Designer A" }
                      }
                    },
                    {
                      "node": {
                        "id": "102",
                        "name": "Pulse Speaker",
                        "lottieUrl": "https://cdn.example.com/speaker.lottie",
                        "createdBy": { "name": "Designer B" }
                      }
                    },
                    {
                      "node": {
                        "id": "103",
                        "name": "No Url Item"
                      }
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        val results = LottieWebSearchRepository.parseSearchResponse(raw)
        assertEquals(2, results.size)

        assertEquals("101", results[0].id)
        assertEquals("Liquid Volume", results[0].name)
        assertEquals("Designer A", results[0].author)
        assertEquals("https://cdn.example.com/liquid.json", results[0].downloadUrl)
        assertFalse(results[0].isDotLottie)

        assertEquals("102", results[1].id)
        assertEquals("https://cdn.example.com/speaker.lottie", results[1].downloadUrl)
        assertTrue(results[1].isDotLottie)
    }
}
