package com.zerrio.app.source

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Fetches plugin repository indexes over HTTP.
 * Supports both:
 *  - LNReader v3.0.0 array format (`plugins.min.json`)
 *  - Zerrio object index format (`index.json`)
 */
class ExtensionRepoManager(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun normalizeRepoUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        // Convert GitHub blob URLs to raw.githubusercontent.com automatically
        return if (trimmed.contains("github.com/") && trimmed.contains("/blob/")) {
            trimmed
                .replace("https://github.com/", "https://raw.githubusercontent.com/")
                .replace("http://github.com/", "https://raw.githubusercontent.com/")
                .replace("/blob/", "/")
        } else {
            trimmed
        }
    }

    suspend fun fetchRepoIndex(indexUrl: String): Result<ExtensionRepoIndex> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmedUrl = normalizeRepoUrl(indexUrl)
            val request = Request.Builder()
                .url(trimmedUrl)
                .header("User-Agent", "Zerrio/0.1.0 (Android)")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("HTTP ${response.code}: failed to fetch repo index")
                }
                val body = response.body?.string()?.trim() ?: error("Empty response body")
                parseRepoJson(trimmedUrl, body)
            }
        }
    }

    suspend fun fetchRepoRawAndParse(indexUrl: String): Result<Pair<String, ExtensionRepoIndex>> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmedUrl = normalizeRepoUrl(indexUrl)
            val request = Request.Builder()
                .url(trimmedUrl)
                .header("User-Agent", "Zerrio/0.1.0 (Android)")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("HTTP ${response.code}: failed to fetch repo index")
                }
                val body = response.body?.string()?.trim() ?: error("Empty response body")
                body to parseRepoJson(trimmedUrl, body)
            }
        }
    }

    fun parseRepoJson(sourceUrl: String, body: String): ExtensionRepoIndex {
        return if (body.startsWith("[")) {
            val entries = json.decodeFromString(ListSerializer(LnReaderPluginEntry.serializer()), body)
            val repoName = if (sourceUrl.contains("LNReader/lnreader-plugins", ignoreCase = true)) {
                DefaultRepos.LNREADER_NAME
            } else {
                sourceUrl.substringAfterLast('/').ifBlank { "Plugin Repository" }
            }
            ExtensionRepoIndex(
                name = repoName,
                version = 3,
                plugins = entries.map { e ->
                    ExtensionManifest(
                        id = e.id,
                        name = e.name,
                        lang = e.lang,
                        version = e.version,
                        baseUrl = e.site,
                        scriptUrl = e.url,
                        iconUrl = e.iconUrl,
                        description = e.site
                    )
                }
            )
        } else {
            json.decodeFromString(ExtensionRepoIndex.serializer(), body)
        }
    }
}

class SourceRegistry {
    private val sources = linkedMapOf<String, NovelSource>()

    init {
        register(com.zerrio.app.source.builtins.FreeWebNovelSource())
        register(com.zerrio.app.source.builtins.NovelBuddySource())
        register(com.zerrio.app.source.builtins.AllNovelFullSource())
        register(com.zerrio.app.source.builtins.ReadNovelFullSource())
    }

    fun register(source: NovelSource) {
        sources[source.id] = source
    }

    fun unregister(id: String) {
        sources.remove(id)
    }

    fun get(id: String): NovelSource? = sources[id]

    fun all(): List<NovelSource> = sources.values.toList()
}
