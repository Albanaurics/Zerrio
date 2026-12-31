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
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.parser.Parser
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Shared native Kotlin (OkHttp + Jsoup) source implementation for ReadNovelFull-family sites:
 * Free Web Novel, AllNovelFull (novgo.net), and ReadNovelFull.
 */
open class ReadNovelFullFamilySource(
    override val id: String,
    override val name: String,
    override val baseUrl: String,
    private val popularPath: String,
    private val latestPath: String,
    private val searchPath: String,
    private val searchParam: String = "keyword",
    private val chapterAjaxPath: String = "ajax/chapter-archive",
    private val chapterIdParam: String = "novelId",
    private val pageAsPath: Boolean = false,
    private val stripSelectors: String = "script, style, ins, .ads, .adsbygoogle, .reader-ad-skip, .fnw-content-state, .pubadx-slot",
    private val filterTypeOptions: List<FilterOption> = emptyList(),
    private val filterGenreOptions: List<FilterOption> = emptyList()
) : NovelSource {

    override val lang: String = "English"

    protected val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    protected suspend fun fetchDoc(url: String): Document = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url(url)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
            )
            .header("Referer", baseUrl)
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code} loading $name")
            val body = resp.body?.string().orEmpty()
            if (body.contains("cf-browser-verification") || body.contains("challenges.cloudflare.com")) {
                error("$name returned a Cloudflare challenge.")
            }
            Jsoup.parse(body, baseUrl)
        }
    }

    protected fun absUrl(path: String): String {
        val p = path.trim()
        val base = baseUrl.trimEnd('/')
        return when {
            p.startsWith("http://") || p.startsWith("https://") -> p
            p.startsWith("//") -> "https:$p"
            p.startsWith("/") -> "$base$p"
            else -> "$base/$p"
        }
    }

    private fun buildListUrl(path: String, page: Int): String {
        val clean = path.trim().trim('/')
        return if (pageAsPath) {
            if (page > 1) "${baseUrl.trimEnd('/')}/$clean/$page" else "${baseUrl.trimEnd('/')}/$clean"
        } else {
            val sep = if (clean.contains("?")) "&" else "?"
            "${baseUrl.trimEnd('/')}/$clean${sep}page=$page"
        }
    }

    override suspend fun fetchFilters(): List<PluginFilterDef> {
        val list = mutableListOf<PluginFilterDef>()
        if (filterTypeOptions.isNotEmpty()) {
            list.add(
                PluginFilterDef(
                    key = "type",
                    label = "Novel Listing",
                    type = PluginFilterType.PICKER,
                    defaultValue = popularPath,
                    options = filterTypeOptions
                )
            )
        }
        if (filterGenreOptions.isNotEmpty()) {
            list.add(
                PluginFilterDef(
                    key = "genres",
                    label = "Genre",
                    type = PluginFilterType.PICKER,
                    defaultValue = "",
                    options = listOf(FilterOption("All", "")) + filterGenreOptions
                )
            )
        }
        return list
    }

    override suspend fun fetchPopular(page: Int): List<RemoteNovel> {
        return parseNovelGrid(fetchDoc(buildListUrl(popularPath, page)))
    }

    override suspend fun fetchPopular(page: Int, filters: Map<String, Any>): List<RemoteNovel> {
        val genre = filters["genres"]?.toString().orEmpty()
        val type = filters["type"]?.toString().orEmpty().ifBlank { popularPath }
        val chosen = if (genre.isNotBlank()) genre else type
        return parseNovelGrid(fetchDoc(buildListUrl(chosen, page)))
    }

    override suspend fun fetchLatest(page: Int): List<RemoteNovel> {
        return parseNovelGrid(fetchDoc(buildListUrl(latestPath, page)))
    }

    override suspend fun fetchSearch(query: String, page: Int): List<RemoteNovel> {
        val encoded = withContext(Dispatchers.IO) { URLEncoder.encode(query.trim(), "UTF-8") }
        val base = baseUrl.trimEnd('/')
        val cleanSearch = searchPath.trim().trim('/')
        val url = "$base/$cleanSearch?$searchParam=$encoded&page=$page"
        return parseNovelGrid(fetchDoc(url))
    }

    private fun parseNovelGrid(doc: Document): List<RemoteNovel> {
        val rows = doc.select(
            ".list-novel .row, .ul-list1 .li-row, .li-row, .archive .list-novel > div, .col-truyen-main .list .row"
        )
        return rows.mapNotNull { el ->
            val link = el.selectFirst("h3.tit a, h3.novel-title a, .novel-title a, .tit a, h3 a")
                ?: return@mapNotNull null
            val title = link.text().trim()
            val href = link.attr("href").trim()
            if (title.isBlank() || href.isBlank()) return@mapNotNull null
            val img = el.selectFirst("img")
            val rawCover = img?.attr("data-src")?.ifBlank { img.attr("src") }
                ?.takeIf { it.isNotBlank() && !it.startsWith("data:") }
            RemoteNovel(
                sourceId = id,
                url = absUrl(href),
                title = Parser.unescapeEntities(title, false),
                coverUrl = rawCover?.let { absUrl(it) },
                status = NovelStatus.UNKNOWN
            )
        }.distinctBy { it.url }
    }

    override suspend fun fetchNovelWithChapters(novel: RemoteNovel): Pair<RemoteNovel, List<RemoteChapter>> {
        val doc = fetchDoc(absUrl(novel.url))

        val title = doc.selectFirst("h1.tit, h3.title, .books h1, .book h1")?.text()?.trim()
            ?.takeIf { it.isNotBlank() } ?: novel.title

        val author = doc.select(
            ".info a[href*='author'], .item a[href*='author'], ul.info-meta li:contains(Author) a"
        ).joinToString(", ") { it.text().trim() }
            .ifBlank {
                doc.selectFirst("li:contains(Author), .item:contains(Author)")?.text()
                    ?.substringAfter(":")?.trim().orEmpty()
            }

        val genres = doc.select(
            ".info a[href*='genre'], .item a[href*='genre'], ul.info-meta li:contains(Genre) a"
        ).map { it.text().trim() }.filter { it.isNotBlank() }.distinct()

        val statusText = doc.selectFirst(
            ".info a[href*='completed'], .info a[href*='ongoing'], .item .s1, .info-meta li:contains(Status), .item:contains(Status)"
        )?.text().orEmpty()

        val desc = doc.selectFirst(".desc-text, .inner, .m-desc .txt")
            ?.let { container ->
                val ps = container.select("p")
                if (ps.isNotEmpty()) {
                    ps.map { Parser.unescapeEntities(it.text(), false).trim() }
                        .filter { it.isNotBlank() }
                        .joinToString("\n\n")
                } else {
                    Parser.unescapeEntities(container.text(), false).trim()
                }
            }.orEmpty()

        val coverImg = doc.selectFirst(".book img, .pic img, .books img")
        val coverUrl = coverImg?.attr("data-src")?.ifBlank { coverImg.attr("src") }
            ?.takeIf { it.isNotBlank() && !it.startsWith("data:") }
            ?.let { absUrl(it) } ?: novel.coverUrl

        val detailed = novel.copy(
            title = Parser.unescapeEntities(title, false),
            author = author.ifBlank { novel.author },
            description = desc.ifBlank { novel.description },
            genres = if (genres.isNotEmpty()) genres else novel.genres,
            coverUrl = coverUrl,
            status = when {
                statusText.contains("ongoing", true) -> NovelStatus.ONGOING
                statusText.contains("completed", true) -> NovelStatus.COMPLETED
                statusText.contains("hiatus", true) -> NovelStatus.HIATUS
                statusText.contains("cancel", true) -> NovelStatus.CANCELLED
                else -> novel.status
            }
        )

        // Extract novelId for AJAX chapter list (used by ReadNovelFull, AllNovelFull, FreeWebNovel)
        val novelId = doc.selectFirst("#rating[data-novel-id]")?.attr("data-novel-id")
            ?.takeIf { it.isNotBlank() }
            ?: doc.selectFirst("meta[property='og:novel:book_id'], input#novel-id, [data-novel-id]")
                ?.let { it.attr("content").ifBlank { it.attr("value") }.ifBlank { it.attr("data-novel-id") } }
                ?.takeIf { it.isNotBlank() }
            ?: Regex("""(?:novelId|aid)\s*[:=]\s*["']?(\d+)["']?""").find(doc.html())?.groupValues?.getOrNull(1)

        var chapters = emptyList<RemoteChapter>()
        if (!novelId.isNullOrBlank()) {
            val ajaxUrl = "${baseUrl.trimEnd('/')}/${chapterAjaxPath.trim('/')}?$chapterIdParam=$novelId"
            chapters = runCatching {
                val ajaxDoc = fetchDoc(ajaxUrl)
                parseChapterLinks(ajaxDoc)
            }.getOrDefault(emptyList())
        }
        if (chapters.isEmpty()) {
            chapters = parseChapterLinks(doc)
        }

        return detailed to chapters
    }

    private fun parseChapterLinks(doc: Document): List<RemoteChapter> {
        val els = doc.select(
            "ul.list-chapter li a, #idData li a, .ul-list5 li a, select.chapter_jump option, .chapter-list a"
        )
        return els.mapIndexedNotNull { idx, el ->
            val href = if (el.tagName() == "option") el.attr("value") else el.attr("href")
            val title = el.attr("title").ifBlank { el.text() }.trim()
            if (href.isBlank() || title.isBlank()) return@mapIndexedNotNull null
            RemoteChapter(
                url = absUrl(href),
                title = Parser.unescapeEntities(title, false),
                chapterNumber = (idx + 1).toFloat()
            )
        }.distinctBy { it.url }
    }

    override suspend fun fetchNovelDetails(novel: RemoteNovel): RemoteNovel =
        fetchNovelWithChapters(novel).first

    override suspend fun fetchChapters(novelUrl: String): List<RemoteChapter> =
        fetchNovelWithChapters(RemoteNovel(sourceId = id, url = novelUrl, title = "")).second

    override suspend fun fetchChapterContent(chapterUrl: String): String {
        val doc = fetchDoc(absUrl(chapterUrl))
        val container = doc.selectFirst("#article, #chr-content, #chapter-content, .txt, .chapter-c")
            ?: error("Could not find chapter text on $name")

        // Handle FreeWebNovel's CSS `order:N` paragraph scrambling natively!
        val orderAttr = container.attr("data-reader-order")
        if (orderAttr == "pending") {
            val children = container.children().toList()
            val keyed = children.mapIndexedNotNull { idx, child ->
                if (child.hasAttr("data-reader-order-anchor")) return@mapIndexedNotNull null
                val raw = child.attr("data-reader-order-index").ifBlank {
                    Regex("""(?:^|;)\s*order\s*:\s*(\d+)""", RegexOption.IGNORE_CASE)
                        .find(child.attr("style"))?.groupValues?.getOrNull(1).orEmpty()
                }
                val num = raw.toIntOrNull()
                if (num != null) idx to Pair(num, child) else null
            }
            if (keyed.isNotEmpty()) {
                val ordered = keyed.sortedBy { it.second.first }.map { it.second.second }
                ordered.forEach { container.appendChild(it) }
            }
        }

        container.select(stripSelectors).remove()
        container.select("br").append("\\n")

        val blocks = container.select("p, h1, h2, h3, h4, li, blockquote")
        val paragraphs = if (blocks.isNotEmpty()) {
            blocks.map { Parser.unescapeEntities(it.text().replace("\\n", "\n"), false).trim() }
                .filter { it.isNotBlank() && !it.contains("freewebnovel", true) }
        } else {
            Parser.unescapeEntities(container.text().replace("\\n", "\n"), false)
                .split(Regex("\n+"))
                .map { it.trim() }
                .filter { it.isNotBlank() }
        }

        return if (paragraphs.isNotEmpty()) {
            paragraphs.joinToString("\n\n")
        } else {
            error("Chapter returned empty content from $name.")
        }
    }
}

private val CommonGenres = listOf(
    FilterOption("Action", "genre/Action"),
    FilterOption("Adventure", "genre/Adventure"),
    FilterOption("Comedy", "genre/Comedy"),
    FilterOption("Drama", "genre/Drama"),
    FilterOption("Fantasy", "genre/Fantasy"),
    FilterOption("Harem", "genre/Harem"),
    FilterOption("Historical", "genre/Historical"),
    FilterOption("Horror", "genre/Horror"),
    FilterOption("Martial Arts", "genre/Martial+Arts"),
    FilterOption("Mystery", "genre/Mystery"),
    FilterOption("Psychological", "genre/Psychological"),
    FilterOption("Reincarnation", "genre/Reincarnation"),
    FilterOption("Romance", "genre/Romance"),
    FilterOption("Sci-fi", "genre/Sci-fi"),
    FilterOption("Slice of Life", "genre/Slice+of+Life"),
    FilterOption("Supernatural", "genre/Supernatural"),
    FilterOption("Wuxia", "genre/Wuxia"),
    FilterOption("Xianxia", "genre/Xianxia"),
    FilterOption("Xuanhuan", "genre/Xuanhuan")
)

class FreeWebNovelSource : ReadNovelFullFamilySource(
    id = "FWN.com",
    name = "Free Web Novel",
    baseUrl = "https://freewebnovel.com",
    popularPath = "sort/most-popular",
    latestPath = "sort/latest-release",
    searchPath = "search",
    searchParam = "searchkey",
    chapterAjaxPath = "api/chapterlist.php",
    chapterIdParam = "aid",
    pageAsPath = true,
    filterTypeOptions = listOf(
        FilterOption("Most Popular", "sort/most-popular"),
        FilterOption("Latest Release", "sort/latest-release"),
        FilterOption("Completed", "sort/completed-novels")
    ),
    filterGenreOptions = CommonGenres
)

class AllNovelFullSource : ReadNovelFullFamilySource(
    id = "anf.net",
    name = "AllNovelFull",
    baseUrl = "https://novgo.net",
    popularPath = "most-popular",
    latestPath = "latest-release-novel",
    searchPath = "search",
    searchParam = "keyword",
    chapterAjaxPath = "ajax-chapter-option",
    chapterIdParam = "novelId",
    pageAsPath = false,
    filterTypeOptions = listOf(
        FilterOption("Most Popular", "most-popular"),
        FilterOption("Hot Novel", "hot-novel"),
        FilterOption("Completed Novel", "completed-novel")
    ),
    filterGenreOptions = CommonGenres
)

class ReadNovelFullSource : ReadNovelFullFamilySource(
    id = "readnovelfull",
    name = "ReadNovelFull",
    baseUrl = "https://readnovelfull.com",
    popularPath = "novel-list/most-popular-novel",
    latestPath = "novel-list/latest-release-novel",
    searchPath = "novel-list/search",
    searchParam = "keyword",
    chapterAjaxPath = "ajax/chapter-archive",
    chapterIdParam = "novelId",
    pageAsPath = false,
    filterTypeOptions = listOf(
        FilterOption("Most Popular", "novel-list/most-popular-novel"),
        FilterOption("Hot Novel", "novel-list/hot-novel"),
        FilterOption("Completed Novel", "novel-list/completed-novel")
    ),
    filterGenreOptions = CommonGenres.map { it.copy(value = "genres/" + it.label.lowercase().replace(" ", "-")) }
)
