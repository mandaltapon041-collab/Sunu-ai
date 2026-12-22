package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class WebSearchService {
    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    suspend fun search(query: String): List<WebSearchResult> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        val results = mutableListOf<WebSearchResult>()

        // 1. DuckDuckGo Instant Answer API (zero-key live results)
        runCatching {
            val req = Request.Builder()
                .url("https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1")
                .addHeader("User-Agent", "SunuAiUltraPro/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val absText = json.optString("AbstractText")
                    val absUrl = json.optString("AbstractURL")
                    val heading = json.optString("Heading").ifBlank { trimmed }
                    if (absText.isNotBlank() && absUrl.isNotBlank()) {
                        results.add(WebSearchResult(heading, absText, absUrl))
                    }
                    val related = json.optJSONArray("RelatedTopics") ?: JSONArray()
                    for (i in 0 until minOf(related.length(), 4)) {
                        val item = related.optJSONObject(i) ?: continue
                        val text = item.optString("Text")
                        val url = item.optString("FirstURL")
                        if (text.isNotBlank() && url.isNotBlank()) {
                            results.add(
                                WebSearchResult(
                                    title = text.substringBefore(" - ").take(80),
                                    snippet = text.take(240),
                                    url = url
                                )
                            )
                        }
                    }
                }
            }
        }

        // 2. Wikipedia OpenSearch API (zero-key live factual results)
        runCatching {
            val req = Request.Builder()
                .url("https://en.wikipedia.org/w/api.php?action=opensearch&search=$encoded&limit=4&namespace=0&format=json")
                .addHeader("User-Agent", "SunuAiUltraPro/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val arr = JSONArray(resp.body?.string().orEmpty())
                    val titles = arr.optJSONArray(1) ?: JSONArray()
                    val descs = arr.optJSONArray(2) ?: JSONArray()
                    val urls = arr.optJSONArray(3) ?: JSONArray()
                    for (i in 0 until minOf(titles.length(), urls.length())) {
                        val url = urls.optString(i)
                        if (url.isNotBlank() && results.none { it.url == url }) {
                            val title = titles.optString(i)
                            val desc = descs.optString(i).ifBlank { "Live Wikipedia reference for $title" }
                            results.add(WebSearchResult(title, desc, url))
                        }
                    }
                }
            }
        }

        results.take(6)
    }

    fun formatForPrompt(results: List<WebSearchResult>): String =
        if (results.isEmpty()) ""
        else results.mapIndexed { idx, r ->
            "[${idx + 1}] ${r.title}\n${r.snippet}\nURL: ${r.url}"
        }.joinToString("\n\n")
}
