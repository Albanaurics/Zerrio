package com.zerrio.app.source.builtins

import android.util.Log
import com.zerrio.app.data.model.NovelStatus
import com.zerrio.app.source.FilterOption
import com.zerrio.app.source.NovelSource
import com.zerrio.app.source.PluginFilterDef
import com.zerrio.app.source.PluginFilterType
import com.zerrio.app.source.RemoteChapter
import com.zerrio.app.source.RemoteNovel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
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

    private val cookieStore = mutableMapOf<String, MutableList<Cookie>>()

    protected val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .cookieJar(object : CookieJar {
            override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
                val list = cookieStore.getOrPut(url.host) { mutableListOf() }
                for (c in cookies) {
                    list.removeAll { it.name == c.name }
                    list.add(c)
                }
            }

            override fun loadForRequest(url: HttpUrl): List<Cookie> {
                return cookieStore[url.host].orEmpty()
            }
        })
        .build()

    protected suspend fun fetchRaw(
        url: String,
        referer: String = baseUrl,
        ajax: Boolean = false
    ): String = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url(url)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
            )
            .header("Referer", referer)
        if (ajax) {
            builder.header("X-Requested-With", "XMLHttpRequest")
            builder.header("Accept", "application/json, text/html, */*; q=0.01")
        }
        client.newCall(builder.build()).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            Log.d("ZerrioFWN", "GET $url -> HTTP ${resp.code} len=${body.length} head=${body.take(120).replace('\n', ' ')}")
            if (!resp.isSuccessful) error("HTTP ${resp.code} loading $name")
            if (body.contains("cf-browser-verification") || body.contains("challenges.cloudflare.com")) {
                error("$name returned a Cloudflare challenge.")
            }
            body
        }
    }

    protected suspend fun fetchDoc(
        url: String,
        referer: String = baseUrl,
        ajax: Boolean = false
    ): Document = Jsoup.parse(fetchRaw(url, referer, ajax), baseUrl)

    protected suspend fun postRaw(
        url: String,
        form: Map<String, String>,
        referer: String = baseUrl,
        extraHeaders: Map<String, String> = emptyMap()
    ): String = withContext(Dispatchers.IO) {
        val formBody = FormBody.Builder().apply {
            form.forEach { (k, v) -> add(k, v) }
        }.build()
        val builder = Request.Builder()
            .url(url)
            .post(formBody)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
            )
            .header("Referer", referer)
            .header("Origin", baseUrl.trimEnd('/'))
            .header("X-Requested-With", "XMLHttpRequest")
            .header("Accept", "application/json, text/html, */*; q=0.01")
        extraHeaders.forEach { (k, v) -> builder.header(k, v) }
        client.newCall(builder.build()).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            Log.d("ZerrioFWN", "POST $url -> HTTP ${resp.code} len=${body.length} head=${body.take(160).replace('\n', ' ')}")
            if (!resp.isSuccessful) error("HTTP ${resp.code} loading $name")
            if (body.contains("cf-browser-verification") || body.contains("challenges.cloudflare.com")) {
                error("$name returned a Cloudflare challenge.")
            }
            body
        }
    }

    private fun parseAjaxChapterBody(raw: String): List<RemoteChapter> {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return emptyList()
        val htmlFragment = if (trimmed.startsWith("{")) {
            runCatching {
                org.json.JSONObject(trimmed).optString("html", "")
            }.getOrDefault("")
                .ifBlank {
                    trimmed
                        .replace("\\/", "/")
                        .replace("\\\"", "\"")
                        .replace("\\n", "\n")
                        .replace("\\t", "\t")
                }
        } else {
            trimmed
        }
        if (htmlFragment.isBlank()) return emptyList()
        val doc = Jsoup.parse(htmlFragment, baseUrl)
        val parsed = parseChapterLinks(doc, isAjaxFragment = true)
        if (parsed.isNotEmpty()) return parsed
        val matches = Regex("""href=["']([^"']*chapter[^"']*)["'][^>]*>([^<]+)</a>""", RegexOption.IGNORE_CASE)
            .findAll(htmlFragment)
        return matches.mapIndexed { idx, m ->
            RemoteChapter(
                url = absUrl(m.groupValues[1]),
                title = Parser.unescapeEntities(m.groupValues[2].trim(), false),
                chapterNumber = (idx + 1).toFloat()
            )
        }.toList().distinctBy { it.url }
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
        val rawHtml = fetchRaw(absUrl(novel.url))
        val doc = Jsoup.parse(rawHtml, baseUrl)
        val csrfToken = doc.selectFirst("meta[name='csrf-token']")?.attr("content")?.takeIf { it.isNotBlank() }
            ?: Regex("""csrfToken\s*[:=]\s*["']([^"']+)["']""").find(rawHtml)?.groupValues?.getOrNull(1)
        val csrfIdx = rawHtml.indexOf("csrfToken")
        if (csrfIdx >= 0) {
            Log.d("ZerrioFWN", "csrfCtx: ${rawHtml.substring((csrfIdx - 40).coerceAtLeast(0), (csrfIdx + 180).coerceAtMost(rawHtml.length)).replace('\n', ' ')}")
        }
        val chapterAttr = doc.selectFirst("[data-chapterid]")?.outerHtml()?.take(200)
        if (!chapterAttr.isNullOrBlank()) {
            Log.d("ZerrioFWN", "chapterAttr: $chapterAttr")
        }
        val slug = absUrl(novel.url).substringAfter("/novel/", "").substringBefore("?").trim('/')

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

        val statusText = buildString {
            doc.selectFirst("meta[property='og:novel:status']")?.attr("content")?.let { append(it).append(' ') }
            doc.select(".info a[href*='completed'], .info a[href*='ongoing'], .item .s1, .m-imgtxt .item, .info-meta li")
                .forEach { el ->
                    val t = el.text().trim()
                    if (t.contains("ongoing", true) ||
                        t.contains("completed", true) ||
                        t.contains("hiatus", true) ||
                        t.contains("cancel", true) ||
                        t.contains("status", true)
                    ) {
                        append(t).append(' ')
                    }
                }
            if (isBlank()) {
                doc.selectFirst("a[href*='completed-novel'], a[href*='completed-novels'], a[href*='ongoing']")
                    ?.let { append(it.attr("href")).append(' ').append(it.text()) }
            }
        }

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

        // Extract novelId/aid for AJAX chapter list (used by ReadNovelFull, AllNovelFull, FreeWebNovel)
        val novelId = doc.selectFirst("#rating[data-novel-id]")?.attr("data-novel-id")
            ?.takeIf { it.isNotBlank() }
            ?: doc.selectFirst("[data-aid], [data-novel-id], #novel-id, input#article_id, meta[property='og:novel:book_id']")
                ?.let {
                    it.attr("data-aid")
                        .ifBlank { it.attr("data-novel-id") }
                        .ifBlank { it.attr("content") }
                        .ifBlank { it.attr("value") }
                }
                ?.takeIf { it.isNotBlank() }
            ?: Regex("""(?:novelId|aid|book_id)\s*[:=]\s*["']?(\d+)["']?""", RegexOption.IGNORE_CASE)
                .find(doc.html())?.groupValues?.getOrNull(1)
            ?: Regex("""/files/article/image/\d+/(\d+)/""").find(coverUrl.orEmpty())?.groupValues?.getOrNull(1)

        val pageChapters = parseChapterLinks(doc, isAjaxFragment = false)
        var chapters = emptyList<RemoteChapter>()

        if (!novelId.isNullOrBlank()) {
            val ajaxBase = "${baseUrl.trimEnd('/')}/${chapterAjaxPath.trim('/')}"
            val ajaxUrl = "$ajaxBase?$chapterIdParam=$novelId"

            if (chapterIdParam == "aid") {
                // Exact LNReader v2.4.0 FreeWebNovel chapter list POST contract:
                // requires `aid`, `acode` (slug), and `cid` (random index within chapter count)
                val maxChapterHint = pageChapters.mapNotNull { ch ->
                    Regex("""chapter-(\d+)""", RegexOption.IGNORE_CASE)
                        .find(ch.url)?.groupValues?.getOrNull(1)?.toIntOrNull()
                        ?: Regex("""chapter\s*(\d+)""", RegexOption.IGNORE_CASE)
                            .find(ch.title)?.groupValues?.getOrNull(1)?.toIntOrNull()
                }.maxOrNull() ?: 50
                val cid = ((0 until maxChapterHint.coerceAtLeast(1)).random()).toString()
                val form = buildMap {
                    put("aid", novelId)
                    if (slug.isNotBlank()) put("acode", slug)
                    put("cid", cid)
                }
                val headers = if (!csrfToken.isNullOrBlank()) {
                    mapOf("X-CSRF-Token" to csrfToken)
                } else {
                    emptyMap()
                }
                chapters = runCatching {
                    val raw = postRaw(ajaxBase, form, referer = absUrl(novel.url), extraHeaders = headers)
                    parseAjaxChapterBody(raw)
                }.onFailure {
                    Log.w("ZerrioFWN", "AJAX POST failed for $ajaxBase: ${it.message}")
                }.getOrDefault(emptyList())
            } else {
                // ReadNovelFull / AllNovelFull use AJAX GET
                chapters = runCatching {
                    val raw = fetchRaw(ajaxUrl, referer = absUrl(novel.url), ajax = true)
                    parseAjaxChapterBody(raw)
                }.onFailure {
                    Log.w("ZerrioFWN", "AJAX GET failed for $ajaxUrl: ${it.message}")
                }.getOrDefault(emptyList())
            }
        }

        if (chapters.size <= pageChapters.size && !novelId.isNullOrBlank()) {
            // Fallback endpoints for ReadNovelFull-family clones that changed chapter API paths
            val fallbackCandidates = listOf(
                "${baseUrl.trimEnd('/')}/ajax/chapter-archive?novelId=$novelId",
                "${baseUrl.trimEnd('/')}/ajax-chapter-option?novelId=$novelId"
            )
            for (cand in fallbackCandidates) {
                val res = runCatching {
                    val raw = fetchRaw(cand, referer = absUrl(novel.url), ajax = true)
                    parseAjaxChapterBody(raw)
                }.getOrDefault(emptyList())
                if (res.size > chapters.size) {
                    chapters = res
                    break
                }
            }
        }

        if (chapters.size <= pageChapters.size) {
            // Fallback: check chapter pagination links on the novel page itself
            val paginated = fetchPaginatedChapters(doc, absUrl(novel.url))
            if (paginated.size > chapters.size) {
                chapters = paginated
            }
        }

        if (chapters.size < pageChapters.size) {
            chapters = pageChapters
        }

        Log.d(
            "ZerrioFWN",
            "[$name] url=${novel.url} novelId=$novelId pageCh=${pageChapters.size} finalCh=${chapters.size} status=${detailed.status}"
        )

        return detailed to chapters
    }

    private suspend fun fetchPaginatedChapters(firstDoc: Document, novelUrl: String): List<RemoteChapter> {
        val baseNovelUrl = novelUrl.substringBefore('?').trimEnd('/')
        val pageLinks = firstDoc.select(".page a[href], .pagination a[href], .index-container a[href], a[href*='?page=']")
            .mapNotNull { el ->
                val href = el.attr("href").trim()
                if (href.isBlank() || href.startsWith("javascript:")) return@mapNotNull null
                absUrl(href)
            }
            .distinct()

        // Find highest page number in pagination links
        val maxPage = pageLinks.mapNotNull { url ->
            Regex("""[?&]page=(\d+)""").find(url)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: Regex("""/(\d+)/?$""").find(url)?.groupValues?.getOrNull(1)?.toIntOrNull()
        }.maxOrNull() ?: return emptyList()

        if (maxPage <= 1) return emptyList()
        val cappedMax = maxPage.coerceAtMost(80)
        val collected = parseChapterLinks(firstDoc, isAjaxFragment = false).toMutableList()
        val seen = collected.map { it.url }.toMutableSet()

        val usesPathPage = !firstDoc.select(".page a[href*='?page='], .pagination a[href*='?page=']").isNotEmpty()
        for (p in 2..cappedMax) {
            val nextUrl = if (usesPathPage) "$baseNovelUrl/$p" else "$baseNovelUrl?page=$p"
            val nextDoc = runCatching { fetchDoc(nextUrl, referer = novelUrl) }.getOrNull() ?: break
            val pageCh = parseChapterLinks(nextDoc, isAjaxFragment = false)
            if (pageCh.isEmpty()) break
            var added = 0
            for (ch in pageCh) {
                if (seen.add(ch.url)) {
                    collected.add(ch)
                    added++
                }
            }
            if (added == 0) break
        }
        return collected.mapIndexed { idx, ch -> ch.copy(chapterNumber = (idx + 1).toFloat()) }
    }

    private fun parseChapterLinks(doc: Document, isAjaxFragment: Boolean): List<RemoteChapter> {
        val primarySelector = "ul.list-chapter li a, #idData li a, .ul-list5 li a, select.chapter_jump option, .chapter-list a"
        var els = doc.select(primarySelector)
        if (els.isEmpty() && isAjaxFragment) {
            // AJAX endpoints like api/chapterlist.php often return bare <option> or <a> fragments
            els = doc.select("option[value], a[href]")
        }
        return els.mapIndexedNotNull { idx, el ->
            val href = if (el.tagName() == "option") el.attr("value") else el.attr("href")
            val title = el.attr("title").ifBlank { el.text() }.trim()
            if (href.isBlank() || title.isBlank() || href.startsWith("javascript:")) return@mapIndexedNotNull null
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
