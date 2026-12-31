package com.zerrio.app.source

import com.zerrio.app.data.model.InstalledPluginEntity
import com.zerrio.app.data.model.NovelStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

@Serializable
data class ZerrioJsonPluginSpec(
    val id: String,
    val name: String,
    val lang: String = "English",
    val version: String = "1.0.0",
    val baseUrl: String,
    val engine: String = "html",
    val popularUrl: String,
    val latestUrl: String? = null,
    val searchUrl: String,
    val list: ListSelectors,
    val detail: DetailSelectors,
    val chapters: ChapterListSelectors,
    val chapterContent: ChapterContentSelectors
)

@Serializable
data class ListSelectors(
    val item: String,
    val title: String,
    val url: String,
    val cover: String? = null,
    val coverAttr: String = "src"
)

@Serializable
data class DetailSelectors(
    val title: String? = null,
    val author: String? = null,
    val description: String? = null,
    val genres: String? = null,
    val status: String? = null,
    val cover: String? = null
)

@Serializable
data class ChapterListSelectors(
    val item: String,
    val title: String = "self",
    val url: String = "self",
    val reverse: Boolean = false
)

@Serializable
data class ChapterContentSelectors(
    val container: String,
    val remove: String = "script, style, ins, .ads"
)

/**
 * Native Kotlin (OkHttp + Jsoup) runner for declarative Zerrio `.json` plugins.
 * Runs 100% natively without any WebView or JavaScript runtime overhead.
 */
class ZerrioJsonPluginSource(
    private val entity: InstalledPluginEntity,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) : NovelSource {

    override val id: String = entity.id
    override val name: String = entity.name
    override val lang: String = entity.lang
    override val baseUrl: String = entity.baseUrl

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private var cachedSpec: ZerrioJsonPluginSpec? = null

    private suspend fun getSpec(): ZerrioJsonPluginSpec = withContext(Dispatchers.IO) {
        cachedSpec ?: json.decodeFromString(
            ZerrioJsonPluginSpec.serializer(),
            File(entity.localScriptPath).readText()
        ).also { cachedSpec = it }
    }

    private suspend fun fetchHtml(url: String): String = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url(url)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
            )
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code} fetching $url")
            resp.body?.string().orEmpty()
        }
    }

    private fun resolveUrl(base: String, path: String): String {
        val p = path.trim()
        return when {
            p.startsWith("http://") || p.startsWith("https://") -> p
            p.startsWith("//") -> "https:$p"
            p.startsWith("/") -> base.trimEnd('/') + p
            else -> base.trimEnd('/') + "/" + p
        }
    }

    override suspend fun fetchPopular(page: Int): List<RemoteNovel> {
        val spec = getSpec()
        val url = resolveUrl(spec.baseUrl, spec.popularUrl.replace("{page}", page.toString()))
        return parseList(spec, fetchHtml(url))
    }

    override suspend fun fetchLatest(page: Int): List<RemoteNovel> {
        val spec = getSpec()
        val template = spec.latestUrl ?: spec.popularUrl
        val url = resolveUrl(spec.baseUrl, template.replace("{page}", page.toString()))
        return parseList(spec, fetchHtml(url))
    }

    override suspend fun fetchSearch(query: String, page: Int): List<RemoteNovel> {
        val spec = getSpec()
        val encoded = withContext(Dispatchers.IO) { URLEncoder.encode(query.trim(), "UTF-8") }
        val url = resolveUrl(
            spec.baseUrl,
            spec.searchUrl
                .replace("{query}", encoded)
                .replace("{page}", page.toString())
        )
        return parseList(spec, fetchHtml(url))
    }

    private fun parseList(spec: ZerrioJsonPluginSpec, html: String): List<RemoteNovel> {
        val doc = Jsoup.parse(html, spec.baseUrl)
        return doc.select(spec.list.item).mapNotNull { el ->
            val titleEl = el.selectFirst(spec.list.title) ?: return@mapNotNull null
            val urlEl = el.selectFirst(spec.list.url) ?: titleEl
            val title = titleEl.text().trim()
            val href = urlEl.attr("href").trim()
            if (title.isBlank() || href.isBlank()) return@mapNotNull null
            val cover = spec.list.cover?.let { sel ->
                val img = el.selectFirst(sel)
                img?.attr(spec.list.coverAttr)?.ifBlank { img.attr("data-src") }
            }?.takeIf { it.isNotBlank() }?.let { resolveUrl(spec.baseUrl, it) }

            RemoteNovel(
                sourceId = id,
                url = resolveUrl(spec.baseUrl, href),
                title = title,
                coverUrl = cover,
                status = NovelStatus.UNKNOWN
            )
        }
    }

    override suspend fun fetchNovelWithChapters(novel: RemoteNovel): Pair<RemoteNovel, List<RemoteChapter>> {
        val spec = getSpec()
        val url = resolveUrl(spec.baseUrl, novel.url)
        val doc = Jsoup.parse(fetchHtml(url), spec.baseUrl)

        val title = spec.detail.title?.let { doc.selectFirst(it)?.text()?.trim() }
            ?.takeIf { it.isNotBlank() } ?: novel.title
        val author = spec.detail.author?.let { doc.selectFirst(it)?.text()?.trim() }
            ?: novel.author
        val desc = spec.detail.description?.let { sel ->
            doc.select(sel).joinToString("\n\n") {
                Parser.unescapeEntities(it.text(), false).trim()
            }.trim()
        } ?: novel.description
        val genres = spec.detail.genres?.let { sel ->
            doc.select(sel).map { it.text().trim() }.filter { it.isNotBlank() }
        } ?: novel.genres
        val statusText = spec.detail.status?.let { doc.selectFirst(it)?.text().orEmpty() }.orEmpty()
        val cover = spec.detail.cover?.let { sel ->
            val img = doc.selectFirst(sel)
            img?.attr("src")?.ifBlank { img.attr("data-src") }
        }?.takeIf { it.isNotBlank() }?.let { resolveUrl(spec.baseUrl, it) } ?: novel.coverUrl

        val detailed = novel.copy(
            title = title,
            author = author,
            description = desc,
            genres = genres,
            coverUrl = cover,
            status = when {
                statusText.contains("ongoing", true) -> NovelStatus.ONGOING
                statusText.contains("completed", true) -> NovelStatus.COMPLETED
                statusText.contains("hiatus", true) -> NovelStatus.HIATUS
                statusText.contains("cancel", true) -> NovelStatus.CANCELLED
                else -> NovelStatus.UNKNOWN
            }
        )

        var chapters = doc.select(spec.chapters.item).mapIndexedNotNull { idx, el ->
            val titleEl = if (spec.chapters.title == "self") el else el.selectFirst(spec.chapters.title) ?: el
            val urlEl = if (spec.chapters.url == "self") el else el.selectFirst(spec.chapters.url) ?: el
            val chTitle = titleEl.text().trim().ifBlank { "Chapter ${idx + 1}" }
            val chHref = urlEl.attr("href").trim()
            if (chHref.isBlank()) return@mapIndexedNotNull null
            RemoteChapter(
                url = resolveUrl(spec.baseUrl, chHref),
                title = chTitle,
                chapterNumber = (idx + 1).toFloat()
            )
        }
        if (spec.chapters.reverse) {
            chapters = chapters.reversed().mapIndexed { idx, ch -> ch.copy(chapterNumber = (idx + 1).toFloat()) }
        }

        return detailed to chapters
    }

    override suspend fun fetchNovelDetails(novel: RemoteNovel): RemoteNovel =
        fetchNovelWithChapters(novel).first

    override suspend fun fetchChapters(novelUrl: String): List<RemoteChapter> =
        fetchNovelWithChapters(RemoteNovel(sourceId = id, url = novelUrl, title = "")).second

    override suspend fun fetchChapterContent(chapterUrl: String): String {
        val spec = getSpec()
        val url = resolveUrl(spec.baseUrl, chapterUrl)
        val doc = Jsoup.parse(fetchHtml(url), spec.baseUrl)
        val container = doc.selectFirst(spec.chapterContent.container)
            ?: error("Could not find chapter content container (${spec.chapterContent.container})")
        if (spec.chapterContent.remove.isNotBlank()) {
            container.select(spec.chapterContent.remove).remove()
        }
        val blocks = container.select("p, h1, h2, h3, h4, li, blockquote")
        val paragraphs = if (blocks.isNotEmpty()) {
            blocks.map { Parser.unescapeEntities(it.text(), false).trim() }.filter { it.isNotBlank() }
        } else {
            Parser.unescapeEntities(container.text(), false)
                .split(Regex("\n+"))
                .map { it.trim() }
                .filter { it.isNotBlank() }
        }
        return if (paragraphs.isNotEmpty()) paragraphs.joinToString("\n\n")
        else error("Chapter content was empty")
    }
}
