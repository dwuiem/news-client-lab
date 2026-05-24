package com.example.newsclientlab

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class NewsRepository(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    suspend fun fetchFromNetwork(): List<Article> = withContext(Dispatchers.IO) {
        Log.d(LOG_TAG, "Requesting $API_URL")
        val url = URL(API_URL)
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.doInput = true
            connection.setRequestProperty("Accept", "application/json")
            connection.connect()

            val code = connection.responseCode
            Log.d(LOG_TAG, "Response code $code")
            if (code != HttpURLConnection.HTTP_OK) {
                throw RuntimeException("HTTP $code")
            }

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val articles = parseArticles(body)
            saveCache(articles)
            Log.d(LOG_TAG, "Loaded ${articles.size} articles")
            articles
        } finally {
            connection.disconnect()
        }
    }

    fun loadCached(): List<Article> {
        val raw = prefs.getString(KEY_ARTICLES, null) ?: return emptyList()
        val parsed = runCatching { parseArticles(raw) }.getOrDefault(emptyList())
        if (parsed.isEmpty()) prefs.edit().remove(KEY_ARTICLES).apply()
        return parsed
    }

    private fun saveCache(articles: List<Article>) {
        val jsonArray = JSONArray()
        articles.forEach { article ->
            val jsonObject = JSONObject()
                .put("id", article.id)
                .put("title", article.title)
                .put("summary", article.summary)
                .put("news_site", article.source)
                .put("url", article.url)
                .put("image_url", article.imageUrl)
                .put("published_at", article.publishedAt)
            jsonArray.put(jsonObject)
        }
        val wrapper = JSONObject().put("results", jsonArray)
        prefs.edit().putString(KEY_ARTICLES, wrapper.toString()).apply()
    }

    private fun parseArticles(body: String): List<Article> {
        val root = JSONObject(body)
        val array = root.optJSONArray("results") ?: return emptyList()
        val result = mutableListOf<Article>()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            result.add(
                Article(
                    id = item.optLong("id", index.toLong()),
                    title = item.optString("title").orEmpty(),
                    summary = item.optString("summary").orEmpty(),
                    source = item.optString("news_site").orEmpty(),
                    url = item.optString("url").orEmpty(),
                    imageUrl = item.optString("image_url").orEmpty(),
                    publishedAt = item.optString("published_at").orEmpty()
                )
            )
        }
        return result
    }

    private companion object {
        const val API_URL = "https://api.spaceflightnewsapi.net/v4/articles/?limit=30"
        const val PREFS_NAME = "news_client_prefs"
        const val KEY_ARTICLES = "articles"
        const val TIMEOUT_MS = 15_000
        const val LOG_TAG = "NewsClient"
    }
}
