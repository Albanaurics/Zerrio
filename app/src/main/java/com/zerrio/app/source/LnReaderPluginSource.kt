package com.zerrio.app.source

import com.zerrio.app.data.model.InstalledPluginEntity
import com.zerrio.app.data.model.NovelStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.io.File

/**
 * Adapts an installed LNReader v3.0.0 `.js` plugin to Zerrio's [NovelSource] interface.
 */
class LnReaderPluginSource(
    private val entity: InstalledPluginEntity,
    private val runtime: LnReaderJsRuntime
) : NovelSource {
    override val id: String = entity.id
    override val name: String = entity.name
    override val lang: String = entity.lang
    override val baseUrl: String = entity.baseUrl

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private var cachedScript: String? = null

    private suspend fun getScript(): String = withContext(Dispatchers.IO) {
        cachedScript ?: File(entity.localScriptPath).readText().also { cachedScript = it }
    }

    override suspend fun fetchFilters(): List<PluginFilterDef> {
        val raw = runCatching { runtime.getPluginFiltersJson(id, getScript()) }.getOrDefault("{}")
        val obj = runCatching { json.decodeFromString(JsonObject.serializer(), raw) }.getOrNull()
            ?: return emptyList()
        return obj.entries.mapNotNull { (key, value) ->
            val fObj = runCatching { value.jsonObject }.getOrNull() ?: return@mapNotNull null
            val label = fObj["label"]?.jsonPrimitive?.content ?: key
            val typeStr = fObj["type"]?.jsonPrimitive?.content.orEmpty()
            val filterType = when (typeStr.lowercase()) {
                "picker" -> PluginFilterType.PICKER
                "text", "textinput" -> PluginFilterType.TEXT
                "switch" -> PluginFilterType.SWITCH
                "checkbox", "checkboxgroup" -> PluginFilterType.CHECKBOX
                "xcheckbox", "excludablecheckboxgroup" -> PluginFilterType.XCHECKBOX
                else -> PluginFilterType.PICKER
            }
            val defaultVal = when (val dv = fObj["value"]) {
                null -> ""
                is JsonObject -> ""
                is JsonArray -> ""
                else -> dv.jsonPrimitive.booleanOrNull?.toString() ?: dv.jsonPrimitive.content
            }
            val opts = runCatching {
                fObj["options"]?.jsonArray?.mapNotNull { optElem ->
                    val optObj = optElem.jsonObject
                    val ol = optObj["label"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val ov = optObj["value"]?.jsonPrimitive?.content ?: ""
                    FilterOption(label = ol, value = ov)
                }.orEmpty()
            }.getOrDefault(emptyList())

            PluginFilterDef(
                key = key,
                label = label,
                type = filterType,
                defaultValue = defaultVal,
                options = opts
            )
        }
    }

    override suspend fun fetchPopular(page: Int): List<RemoteNovel> {
        val raw = runtime.callPlugin(id, getScript(), "popularNovels", "[$page, { \"showLatestNovels\": false }]")
        return parseNovelList(raw)
    }

    override suspend fun fetchPopular(page: Int, filters: Map<String, Any>): List<RemoteNovel> {
        val filtersJson = JSONObject()
        filters.forEach { (k, v) ->
            when (v) {
                is Boolean -> filtersJson.put(k, v)
                is Collection<*> -> filtersJson.put(k, JSONArray(v))
                is Map<*, *> -> {
                    val obj = JSONObject()
                    v.forEach { (mk, mv) ->
                        obj.put(mk.toString(), if (mv is Collection<*>) JSONArray(mv) else mv)
                    }
                    filtersJson.put(k, obj)
                }
                else -> filtersJson.put(k, v.toString())
            }
        }
        val opts = JSONObject()
            .put("showLatestNovels", false)
            .put("filters", filtersJson)
        val raw = runtime.callPlugin(id, getScript(), "popularNovels", "[$page, $opts]")
        return parseNovelList(raw)
    }

    override suspend fun fetchLatest(page: Int): List<RemoteNovel> {
        val raw = runtime.callPlugin(id, getScript(), "popularNovels", "[$page, { \"showLatestNovels\": true }]")
        return parseNovelList(raw)
    }

    override suspend fun fetchSearch(query: String, page: Int): List<RemoteNovel> {
        val q = org.json.JSONObject.quote(query)
        val raw = runtime.callPlugin(id, getScript(), "searchNovels", "[$q, $page]")
        return parseNovelList(raw)
    }

    override suspend fun fetchNovelWithChapters(novel: RemoteNovel): Pair<RemoteNovel, List<RemoteChapter>> {
        val p = JSONObject.quote(novel.url)
        val raw = runtime.callPlugin(id, getScript(), "parseNovel", "[$p]")
        val obj = json.decodeFromString(JsonObject.serializer(), raw)
        val statusText = obj["status"]?.jsonPrimitive?.content.orEmpty()
        val genresRaw = obj["genres"]?.jsonPrimitive?.content.orEmpty()
        val rawSummary = obj["summary"]?.jsonPrimitive?.content ?: novel.description
        val cleanSummary = Parser.unescapeEntities(rawSummary, false).trim()

        val detailed = novel.copy(
            title = obj["name"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: novel.title,
            author = obj["author"]?.jsonPrimitive?.content?.trim() ?: novel.author,
            description = cleanSummary,
            coverUrl = obj["cover"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: novel.coverUrl,
            genres = genresRaw.split(",").map { it.trim() }.filter { it.isNotBlank() },
            status = mapStatus(statusText)
        )

        val chaptersArr = obj["chapters"]?.jsonArray
        val chapters = chaptersArr?.mapIndexedNotNull { idx, elem ->
            val ch = elem.jsonObject
            val path = ch["path"]?.jsonPrimitive?.content ?: return@mapIndexedNotNull null
            val name = ch["name"]?.jsonPrimitive?.content ?: "Chapter ${idx + 1}"
            val num = ch["chapterNumber"]?.jsonPrimitive?.content?.toFloatOrNull() ?: (idx + 1).toFloat()
            RemoteChapter(url = path, title = name, chapterNumber = num)
        }.orEmpty()

        return detailed to chapters
    }

    override suspend fun fetchNovelDetails(novel: RemoteNovel): RemoteNovel {
        return fetchNovelWithChapters(novel).first
    }

    override suspend fun fetchChapters(novelUrl: String): List<RemoteChapter> {
        return fetchNovelWithChapters(RemoteNovel(sourceId = id, url = novelUrl, title = "")).second
    }

    override suspend fun fetchChapterContent(chapterUrl: String): String {
        val p = JSONObject.quote(chapterUrl)
        val raw = runtime.callPlugin(id, getScript(), "parseChapter", "[$p]")
        val html = when {
            raw.startsWith("\"") -> runCatching { json.decodeFromString(String.serializer(), raw) }.getOrDefault(raw)
            else -> raw
        }
        val doc = Jsoup.parse(html)
        doc.select("script, style, ins, .ads, .adsbygoogle").remove()
        doc.select("br").append("\\n")
        val blockElements = doc.select("p, h1, h2, h3, h4, li, blockquote")
        val paragraphs = if (blockElements.isNotEmpty()) {
            blockElements
                .map { Parser.unescapeEntities(it.text().replace("\\n", "\n"), false).trim() }
                .filter { it.isNotBlank() }
        } else {
            Parser.unescapeEntities(doc.body().text().replace("\\n", "\n"), false)
                .split(Regex("\n+"))
                .map { it.trim() }
                .filter { it.isNotBlank() }
        }
        return if (paragraphs.isNotEmpty()) {
            paragraphs.joinToString("\n\n")
        } else {
            error("Chapter returned empty content (site may be blocking requests or require WebView).")
        }
    }

    private fun parseNovelList(rawJson: String): List<RemoteNovel> {
        val arr = json.decodeFromString(JsonArray.serializer(), rawJson)
        return arr.mapNotNull { elem ->
            val obj = elem.jsonObject
            val path = obj["path"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val name = obj["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val cover = obj["cover"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
            RemoteNovel(
                sourceId = id,
                url = path,
                title = name,
                coverUrl = cover,
                status = NovelStatus.UNKNOWN
            )
        }
    }

    private fun mapStatus(text: String): NovelStatus {
        return when {
            text.contains("ongoing", ignoreCase = true) -> NovelStatus.ONGOING
            text.contains("completed", ignoreCase = true) -> NovelStatus.COMPLETED
            text.contains("hiatus", ignoreCase = true) -> NovelStatus.HIATUS
            text.contains("cancel", ignoreCase = true) -> NovelStatus.CANCELLED
            else -> NovelStatus.UNKNOWN
        }
    }

    private fun String.Companion.serializerCompat() = String.serializer()
}
