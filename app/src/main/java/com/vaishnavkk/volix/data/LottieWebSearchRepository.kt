package com.vaishnavkk.volix.data

import com.vaishnavkk.volix.data.model.LottiePreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class WebLottieResult(
    val id: String,
    val name: String,
    val author: String,
    val downloadUrl: String,
    val isDotLottie: Boolean
)

/**
 * Lightweight zero-dependency client for searching public LottieFiles animations via their
 * public GraphQL endpoint and downloading validated `.json` / `.lottie` assets into local
 * app storage via [LottieFileManager].
 */
class LottieWebSearchRepository(
    private val lottieFileManager: LottieFileManager
) {

    suspend fun searchAnimations(query: String): Result<List<WebLottieResult>> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) {
                return@withContext Result.success(emptyList())
            }

            runCatching {
                val connection = (URL(GRAPHQL_ENDPOINT).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", USER_AGENT)
                }

                try {
                    val payload = buildGraphQlPayload(trimmed)
                    OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                        writer.write(payload)
                        writer.flush()
                    }

                    val code = connection.responseCode
                    val stream = if (code in 200..299) {
                        connection.inputStream
                    } else {
                        connection.errorStream
                    }
                    val responseBody = stream?.use { input ->
                        BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
                    }.orEmpty()

                    if (code !in 200..299) {
                        throw IllegalStateException("Search failed (HTTP $code). Check your internet connection or paste a direct .json / .lottie URL.")
                    }

                    parseSearchResponse(responseBody)
                } finally {
                    connection.disconnect()
                }
            }
        }

    suspend fun downloadAndCache(result: WebLottieResult): Result<LottiePreset> {
        return lottieFileManager.importFromUrl(
            urlString = result.downloadUrl,
            suggestedName = result.name,
            preferZip = result.isDotLottie
        )
    }

    suspend fun importDirectUrl(urlString: String): Result<LottiePreset> {
        val cleanUrl = urlString.trim()
        if (!cleanUrl.startsWith("https://", ignoreCase = true) &&
            !cleanUrl.startsWith("http://", ignoreCase = true)
        ) {
            return Result.failure(IllegalArgumentException("Enter a valid http:// or https:// animation URL."))
        }
        val pathName = runCatching {
            URL(cleanUrl).path.substringAfterLast('/').substringBeforeLast('.')
        }.getOrNull().orEmpty().ifBlank { "Web Animation" }
        val isZip = cleanUrl.lowercase().substringBefore('?').endsWith(".lottie") ||
            cleanUrl.lowercase().substringBefore('?').endsWith(".zip")
        return lottieFileManager.importFromUrl(
            urlString = cleanUrl,
            suggestedName = pathName,
            preferZip = isZip
        )
    }

    companion object {
        private const val GRAPHQL_ENDPOINT = "https://graphql.lottiefiles.com/2022-08"
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 12_000
        private const val USER_AGENT = "Volix-Android/1.0.6"

        internal fun buildGraphQlPayload(query: String, first: Int = 18): String {
            val gql = """
                query SearchPublicAnimations(${'$'}query: String!, ${'$'}first: Int!) {
                  searchPublicAnimations(query: ${'$'}query, first: ${'$'}first) {
                    edges {
                      node {
                        id
                        name
                        jsonUrl
                        lottieUrl
                        createdBy {
                          name
                        }
                      }
                    }
                  }
                }
            """.trimIndent()
            return JSONObject()
                .put("query", gql)
                .put(
                    "variables",
                    JSONObject()
                        .put("query", query)
                        .put("first", first.coerceIn(1, 30))
                )
                .toString()
        }

        internal fun parseSearchResponse(rawJson: String): List<WebLottieResult> {
            val root = JSONObject(rawJson)
            val errors = root.optJSONArray("errors")
            if (errors != null && errors.length() > 0 && root.optJSONObject("data") == null) {
                val message = errors.optJSONObject(0)?.optString("message").orEmpty()
                    .ifBlank { "LottieFiles search returned an error." }
                throw IllegalStateException(message)
            }
            val edges = root
                .optJSONObject("data")
                ?.optJSONObject("searchPublicAnimations")
                ?.optJSONArray("edges")
                ?: return emptyList()

            return buildList {
                for (i in 0 until edges.length()) {
                    val node = edges.optJSONObject(i)?.optJSONObject("node") ?: continue
                    val id = node.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val name = node.optString("name").ifBlank { "Lottie Animation" }.take(40)
                    val author = node.optJSONObject("createdBy")
                        ?.optString("name")
                        ?.ifBlank { "Community" }
                        ?: "Community"
                    val jsonUrl = node.optString("jsonUrl").takeIf { it.startsWith("http") }
                    val lottieUrl = node.optString("lottieUrl").takeIf { it.startsWith("http") }
                    val chosenUrl = jsonUrl ?: lottieUrl ?: continue
                    val isZip = jsonUrl == null && lottieUrl != null
                    add(
                        WebLottieResult(
                            id = id,
                            name = name,
                            author = author,
                            downloadUrl = chosenUrl,
                            isDotLottie = isZip
                        )
                    )
                }
            }
        }
    }
}
