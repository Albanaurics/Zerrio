package com.zerrio.app.source.builtins

import com.zerrio.app.data.model.NovelStatus
import com.zerrio.app.source.FilterOption
import com.zerrio.app.source.NovelSource
import com.zerrio.app.source.PluginFilterDef
import com.zerrio.app.source.PluginFilterType
import com.zerrio.app.source.RemoteChapter
import com.zerrio.app.source.RemoteNovel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Native Kotlin source for NovelBuddy using its direct JSON API + Next.js `__NEXT_DATA__` fallback.
 */
class NovelBuddySource : NovelSource {
    override val id: String = "novelbuddy"
    override val name: String = "NovelBuddy"
    override val lang: String = "English"
    override val baseUrl: String = "https://novelbuddy.me"
    private val apiUrl: String = "https://api.novelbuddy.me"

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private suspend fun httpGet(url: String): String = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url(url)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
            )
            .header("Referer", "$baseUrl/")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code} loading NovelBuddy")
            resp.body?.string().orEmpty()
        }
    }

    override suspend fun fetchFilters(): List<PluginFilterDef> = listOf(
        PluginFilterDef(
            key = "sort",
            label = "Order by",
            type = PluginFilterType.PICKER,
            defaultValue = "views",
            options = listOf(
                FilterOption("Most Viewed", "views"),
                FilterOption("Latest Updated", "latest"),
                FilterOption("Most Popular", "popular"),
                FilterOption("A-Z", "name")
            )
        ),
        PluginFilterDef(
            key = "status",
            label = "Status",
            type = PluginFilterType.PICKER,
            defaultValue = "all",
            options = listOf(
                FilterOption("All", "all"),
                FilterOption("Ongoing", "ongoing"),
                FilterOption("Completed", "completed")
            )
        )
    )

    override suspend fun fetchPopular(page: Int): List<RemoteNovel> {
        return searchApi(sort = "views", status = "all", query = null, page = page)
    }

    override suspend fun fetchPopular(page: Int, filters: Map<String, Any>): List<RemoteNovel> {
        val sort = filters["sort"]?.toString()?.ifBlank { "views" } ?: "views"
        val status = filters["status"]?.toString()?.ifBlank { "all" } ?: "all"
        return searchApi(sort = sort, status = status, query = null, page = page)
    }

    override suspend fun fetchLatest(page: Int): List<RemoteNovel> {
        return searchApi(sort = "latest", status = "all", query = null, page = page)
    }

    override suspend fun fetchSearch(query: String, page: Int): List<RemoteNovel> {
        return searchApi(sort = "views", status = "all", query = query.trim(), page = page)
    }

    private suspend fun searchApi(sort: String, status: String, query: String?, page: Int): List<RemoteNovel> {
        val params = buildList {
            add("sort=$sort")
            if (status != "all") add("status=$status")
            add("page=$page")
            add("limit=24")
            if (!query.isNullOrBlank()) {
                val q = withContext(Dispatchers.IO) { URLEncoder.encode(query, "UTF-8") }
                add("q=$q")
            }
        }.joinToString("&")

        val body = httpGet("$apiUrl/titles/search?$params")
        val root = json.decodeFromString(JsonObject.serializer(), body)
        val items = root["data"]?.jsonObject?.get("items")?.jsonArray ?: return emptyList()
        return items.mapNotNull { elem ->
            val obj = elem.jsonObject
            val title = obj["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val urlPath = obj["url"]?.jsonPrimitive?.content?.trimStart('/') ?: return@mapNotNull null
            val cover = obj["cover"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
            RemoteNovel(
                sourceId = id,
                url = urlPath,
                title = title,
                coverUrl = cover,
                status = NovelStatus.UNKNOWN
            )
        }
    }

    override suspend fun fetchNovelWithChapters(novel: RemoteNovel): Pair<RemoteNovel, List<RemoteChapter>> {
        val cleanPath = novel.url.removePrefix(baseUrl).trimStart('/').substringBefore('?')
        val html = httpGet("$baseUrl/$cleanPath")
        val nextDataJson = Regex("""<script id="__NEXT_DATA__" type="application/json">(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
            .find(html)?.groupValues?.getOrNull(1)
            ?: error("Could not parse NovelBuddy novel page.")

        val nextRoot = json.decodeFromString(JsonObject.serializer(), nextDataJson)
        val manga = nextRoot["props"]?.jsonObject
            ?.get("pageProps")?.jsonObject
            ?.get("initialManga")?.jsonObject
            ?: error("NovelBuddy novel data missing.")

        val novelTitle = manga["name"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: novel.title
        val cover = manga["cover"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: novel.coverUrl
        val authors = runCatching {
            manga["authors"]?.jsonArray?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.content }?.joinToString(", ")
        }.getOrNull().orEmpty()
        val genres = runCatching {
            manga["genres"]?.jsonArray?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.content }.orEmpty()
        }.getOrDefault(emptyList())
        val statusStr = manga["status"]?.jsonPrimitive?.content.orEmpty()
        val rawSummary = manga["summary"]?.jsonPrimitive?.content.orEmpty()
        val cleanSummary = if (rawSummary.isNotBlank()) {
            val doc = Jsoup.parse("<div>$rawSummary</div>")
            doc.select("br").append("\\n")
            val ps = doc.select("p")
            if (ps.isNotEmpty()) {
                ps.map { Parser.unescapeEntities(it.text().replace("\\n", "\n"), false).trim() }
                    .filter { it.isNotBlank() }
                    .joinToString("\n\n")
            } else {
                Parser.unescapeEntities(doc.body().text().replace("\\n", "\n"), false).trim()
            }
        } else novel.description

        val detailed = novel.copy(
            url = cleanPath,
            title = novelTitle,
            author = authors.ifBlank { novel.author },
            description = cleanSummary,
            genres = if (genres.isNotEmpty()) genres else novel.genres,
            coverUrl = cover,
            status = when {
                statusStr.contains("ongoing", true) -> NovelStatus.ONGOING
                statusStr.contains("completed", true) -> NovelStatus.COMPLETED
                statusStr.contains("hiatus", true) -> NovelStatus.HIATUS
                statusStr.contains("dropped", true) || statusStr.contains("cancel", true) -> NovelStatus.CANCELLED
                else -> NovelStatus.UNKNOWN
            }
        )

        val mangaId = manga["id"]?.jsonPrimitive?.content
        val cv = manga["content_version"]?.jsonPrimitive?.content
            ?: manga["cv"]?.jsonPrimitive?.content

        var chapters = emptyList<RemoteChapter>()
        if (!mangaId.isNullOrBlank()) {
            val chUrl = "$apiUrl/titles/$mangaId/chapters" + if (!cv.isNullOrBlank()) "?cv=$cv" else ""
            runCatching {
                val chRoot = json.decodeFromString(JsonObject.serializer(), httpGet(chUrl))
                val ok = chRoot["success"]?.jsonPrimitive?.booleanOrNull == true
                val chArr = if (ok) chRoot["data"]?.jsonObject?.get("chapters")?.jsonArray else null
                if (chArr != null) {
                    chapters = chArr.reversed().mapIndexedNotNull { idx, elem ->
                        val c = elem.jsonObject
                        val cName = c["name"]?.jsonPrimitive?.content ?: "Chapter ${idx + 1}"
                        val cUrl = c["url"]?.jsonPrimitive?.content?.trimStart('/') ?: return@mapIndexedNotNull null
                        val cId = c["id"]?.jsonPrimitive?.content.orEmpty()
                        RemoteChapter(
                            url = "$cUrl?id=$mangaId&chapterId=$cId",
                            title = cName,
                            chapterNumber = (idx + 1).toFloat()
                        )
                    }
                }
            }
        }

        if (chapters.isEmpty()) {
            val fallbackArr = manga["chapters"]?.jsonArray
            if (fallbackArr != null) {
                chapters = fallbackArr.reversed().mapIndexedNotNull { idx, elem ->
                    val c = elem.jsonObject
                    val cName = c["name"]?.jsonPrimitive?.content ?: "Chapter ${idx + 1}"
                    val cUrl = c["url"]?.jsonPrimitive?.content?.trimStart('/') ?: return@mapIndexedNotNull null
                    RemoteChapter(
                        url = cUrl,
                        title = cName,
                        chapterNumber = (idx + 1).toFloat()
                    )
                }
            }
        }

        return detailed to chapters
    }

    override suspend fun fetchNovelDetails(novel: RemoteNovel): RemoteNovel =
        fetchNovelWithChapters(novel).first

    override suspend fun fetchChapters(novelUrl: String): List<RemoteChapter> =
        fetchNovelWithChapters(RemoteNovel(sourceId = id, url = novelUrl, title = "")).second

    override suspend fun fetchChapterContent(chapterUrl: String): String {
        val idMatch = Regex("""[?&]id=([^&]+)""").find(chapterUrl)?.groupValues?.getOrNull(1)
        val chIdMatch = Regex("""[?&]chapterId=([^&]+)""").find(chapterUrl)?.groupValues?.getOrNull(1)

        var rawHtml = ""
        if (!idMatch.isNullOrBlank() && !chIdMatch.isNullOrBlank()) {
            runCatching {
                val root = json.decodeFromString(
                    JsonObject.serializer(),
                    httpGet("$apiUrl/titles/$idMatch/chapters/$chIdMatch")
                )
                rawHtml = root["data"]?.jsonObject
                    ?.get("chapter")?.jsonObject
                    ?.get("content")?.jsonPrimitive?.content.orEmpty()
            }
        }

        if (rawHtml.isBlank()) {
            val clean = chapterUrl.removePrefix(baseUrl).trimStart('/')
            val pageHtml = httpGet("$baseUrl/$clean")
            val nextData = Regex("""<script id="__NEXT_DATA__" type="application/json">(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
                .find(pageHtml)?.groupValues?.getOrNull(1)
            if (nextData != null) {
                val root = json.decodeFromString(JsonObject.serializer(), nextData)
                rawHtml = root["props"]?.jsonObject
                    ?.get("pageProps")?.jsonObject
                    ?.get("initialChapter")?.jsonObject
                    ?.get("content")?.jsonPrimitive?.content.orEmpty()
            }
        }

        if (rawHtml.isBlank()) error("Could not load chapter content from NovelBuddy.")

        val doc = Jsoup.parse(rawHtml)
        doc.select("script, style, ins, .ads").remove()
        doc.select("br").append("\\n")
        val blocks = doc.select("p, h1, h2, h3, h4, li, blockquote")
        val paragraphs = if (blocks.isNotEmpty()) {
            blocks.map { Parser.unescapeEntities(it.text().replace("\\n", "\n"), false).trim() }
                .filter { it.isNotBlank() && !it.contains("Find authorized novels in Webnovel", true) }
        } else {
            Parser.unescapeEntities(doc.body().text().replace("\\n", "\n"), false)
                .split(Regex("\n+"))
                .map { it.trim() }
                .filter { it.isNotBlank() }
        }
        return if (paragraphs.isNotEmpty()) paragraphs.joinToString("\n\n")
        else error("Chapter returned empty content from NovelBuddy.")
    }
}
