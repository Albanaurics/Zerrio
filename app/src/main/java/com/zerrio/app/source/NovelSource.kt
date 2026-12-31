package com.zerrio.app.source

import com.zerrio.app.data.model.NovelStatus
import kotlinx.serialization.Serializable

data class RemoteNovel(
    val sourceId: String,
    val url: String,
    val title: String,
    val author: String = "",
    val description: String = "",
    val genres: List<String> = emptyList(),
    val coverUrl: String? = null,
    val status: NovelStatus = NovelStatus.UNKNOWN
)

data class RemoteChapter(
    val url: String,
    val title: String,
    val chapterNumber: Float
)

data class FilterOption(
    val label: String,
    val value: String
)

enum class PluginFilterType {
    PICKER,
    TEXT,
    SWITCH,
    CHECKBOX,
    XCHECKBOX
}

data class PluginFilterDef(
    val key: String,
    val label: String,
    val type: PluginFilterType,
    val defaultValue: String = "",
    val options: List<FilterOption> = emptyList()
)

/**
 * Unified interface for all light novel sources (built-in, local, or external plugins).
 * Mirrors the Mihon/Komikku CatalogueSource design adapted for text-based novels.
 */
interface NovelSource {
    val id: String
    val name: String
    val lang: String
    val baseUrl: String
    val isLocal: Boolean get() = false

    suspend fun fetchFilters(): List<PluginFilterDef> = emptyList()
    suspend fun fetchPopular(page: Int = 1): List<RemoteNovel>
    suspend fun fetchPopular(page: Int = 1, filters: Map<String, Any>): List<RemoteNovel> = fetchPopular(page)
    suspend fun fetchLatest(page: Int = 1): List<RemoteNovel> = fetchPopular(page)
    suspend fun fetchSearch(query: String, page: Int = 1): List<RemoteNovel>
    suspend fun fetchNovelDetails(novel: RemoteNovel): RemoteNovel
    suspend fun fetchChapters(novelUrl: String): List<RemoteChapter>
    suspend fun fetchNovelWithChapters(novel: RemoteNovel): Pair<RemoteNovel, List<RemoteChapter>> {
        val details = fetchNovelDetails(novel)
        val chapters = fetchChapters(novel.url)
        return details to chapters
    }
    suspend fun fetchChapterContent(chapterUrl: String): String
}

/**
 * Unified plugin manifest supporting both Zerrio `index.json` and LNReader `plugins.min.json` (v3.0.0).
 */
@Serializable
data class ExtensionManifest(
    val id: String,
    val name: String,
    val lang: String = "English",
    val version: String = "1.0.0",
    val baseUrl: String = "",
    val scriptUrl: String = "",
    val iconUrl: String? = null,
    val description: String = ""
)

/**
 * Raw LNReader v3.0.0 entry in `.dist/plugins.min.json`.
 */
@Serializable
data class LnReaderPluginEntry(
    val id: String,
    val name: String,
    val site: String = "",
    val lang: String = "English",
    val version: String = "1.0.0",
    val url: String = "",
    val iconUrl: String? = null,
    val customJS: String? = null,
    val customCSS: String? = null
)

@Serializable
data class ExtensionRepoIndex(
    val name: String,
    val version: Int = 1,
    val plugins: List<ExtensionManifest> = emptyList()
)

object DefaultRepos {
    const val ZERRIO_NAME = "Zerrio Official Plugins"
    const val ZERRIO_INDEX_URL = "asset://zerrio-plugins/index.json"
    const val LNREADER_NAME = "LNReader Plugins (v3.0.0)"
    const val LNREADER_INDEX_URL =
        "https://raw.githubusercontent.com/LNReader/lnreader-plugins/plugins/v3.0.0/.dist/plugins.min.json"
}
