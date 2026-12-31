package com.zerrio.app.data

import android.content.Context
import android.net.Uri
import com.zerrio.app.data.epub.EpubParser
import com.zerrio.app.data.local.ZerrioDatabase
import com.zerrio.app.data.model.CategoryEntity
import com.zerrio.app.data.model.ChapterEntity
import com.zerrio.app.data.model.DownloadedChapterItem
import com.zerrio.app.data.model.ExtensionRepoEntity
import com.zerrio.app.data.model.HistoryItem
import com.zerrio.app.data.model.InstalledPluginEntity
import com.zerrio.app.data.model.NovelEntity
import com.zerrio.app.data.model.NovelWithProgress
import com.zerrio.app.data.model.UpdateItem
import com.zerrio.app.source.ExtensionManifest
import com.zerrio.app.source.ExtensionRepoIndex
import com.zerrio.app.source.ExtensionRepoManager
import com.zerrio.app.source.LnReaderJsRuntime
import com.zerrio.app.source.LnReaderPluginSource
import com.zerrio.app.source.NovelSource
import com.zerrio.app.source.RemoteNovel
import com.zerrio.app.source.SourceRegistry
import com.zerrio.app.source.ZerrioJsonPluginSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

@Serializable
data class BackupPayload(
    val version: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
    val categories: List<CategoryEntity> = emptyList(),
    val novels: List<NovelEntity> = emptyList(),
    val chapters: List<ChapterEntity> = emptyList()
)

class ZerrioRepository(
    private val context: Context,
    private val database: ZerrioDatabase,
    val sourceRegistry: SourceRegistry = SourceRegistry(),
    private val repoManager: ExtensionRepoManager = ExtensionRepoManager(),
    private val jsRuntime: LnReaderJsRuntime = LnReaderJsRuntime(context)
) {
    private val novelDao = database.novelDao()
    private val chapterDao = database.chapterDao()
    private val categoryDao = database.categoryDao()
    private val extensionRepoDao = database.extensionRepoDao()
    private val installedPluginDao = database.installedPluginDao()

    private val pluginClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    fun observeLibraryWithProgress(): Flow<List<NovelWithProgress>> =
        novelDao.observeLibraryWithProgress()

    fun observeCategories(): Flow<List<CategoryEntity>> = categoryDao.observeCategories()

    fun observeNovel(novelId: Long): Flow<NovelEntity?> = novelDao.observeNovelById(novelId)

    fun observeChapters(novelId: Long): Flow<List<ChapterEntity>> = chapterDao.observeChapters(novelId)

    fun observeChapter(chapterId: Long): Flow<ChapterEntity?> = chapterDao.observeChapterById(chapterId)

    fun observeHistory(): Flow<List<HistoryItem>> = chapterDao.observeHistory()

    fun observeUpdates(): Flow<List<UpdateItem>> = chapterDao.observeUpdates()

    fun observeDownloadedChapters(): Flow<List<DownloadedChapterItem>> = chapterDao.observeDownloadedChapters()

    fun observeExtensionRepos(): Flow<List<ExtensionRepoEntity>> = extensionRepoDao.observeRepos()

    fun observeInstalledPlugins(): Flow<List<InstalledPluginEntity>> = installedPluginDao.observeAll()

    private fun createSourceForPlugin(entity: InstalledPluginEntity): NovelSource {
        return if (entity.localScriptPath.endsWith(".json", ignoreCase = true) ||
            entity.scriptUrl.trim().endsWith(".json", ignoreCase = true)
        ) {
            ZerrioJsonPluginSource(entity, pluginClient)
        } else {
            LnReaderPluginSource(entity, jsRuntime)
        }
    }

    suspend fun loadInstalledPluginsIntoRegistry() = withContext(Dispatchers.IO) {
        val installed = installedPluginDao.getAll()
        installed.forEach { entity ->
            if (File(entity.localScriptPath).exists()) {
                sourceRegistry.register(createSourceForPlugin(entity))
            }
        }
    }

    suspend fun installPlugin(manifest: ExtensionManifest): Result<InstalledPluginEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val url = repoManager.normalizeRepoUrl(manifest.scriptUrl)
            if (url.isBlank()) error("Plugin has no script URL")

            val scriptBody = if (url.startsWith("asset://")) {
                val assetPath = url.removePrefix("asset://")
                context.assets.open(assetPath).bufferedReader().use { it.readText() }
            } else {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Zerrio/0.1.0 (Android)")
                    .build()
                pluginClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code} downloading plugin")
                    resp.body?.string() ?: error("Empty plugin script")
                }
            }

            val pluginsDir = File(context.filesDir, "plugins").apply { mkdirs() }
            val safeId = manifest.id.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val isJsonPlugin = url.endsWith(".json", ignoreCase = true) || scriptBody.trimStart().startsWith("{")
            val ext = if (isJsonPlugin) "json" else "js"
            val scriptFile = File(pluginsDir, "$safeId.$ext")
            scriptFile.writeText(scriptBody)

            val entity = InstalledPluginEntity(
                id = manifest.id,
                name = manifest.name,
                lang = manifest.lang,
                version = manifest.version,
                baseUrl = manifest.baseUrl,
                scriptUrl = url,
                iconUrl = manifest.iconUrl,
                localScriptPath = scriptFile.absolutePath
            )
            installedPluginDao.upsert(entity)
            jsRuntime.unloadPlugin(entity.id)
            sourceRegistry.register(createSourceForPlugin(entity))
            entity
        }
    }

    suspend fun uninstallPlugin(pluginId: String) = withContext(Dispatchers.IO) {
        val existing = installedPluginDao.getById(pluginId)
        if (existing != null) {
            runCatching { File(existing.localScriptPath).delete() }
        }
        installedPluginDao.delete(pluginId)
        jsRuntime.unloadPlugin(pluginId)
        sourceRegistry.unregister(pluginId)
    }

    suspend fun getOrInsertRemoteNovel(remote: RemoteNovel): Long {
        val existing = novelDao.getBySourceAndUrl(remote.sourceId, remote.url)
        if (existing != null) return existing.id
        val now = System.currentTimeMillis()
        val id = novelDao.insert(
            NovelEntity(
                sourceId = remote.sourceId,
                url = remote.url,
                title = remote.title,
                author = remote.author,
                description = remote.description,
                genres = remote.genres.joinToString(", "),
                coverUrl = remote.coverUrl,
                status = remote.status,
                inLibrary = false,
                addedAt = now,
                lastUpdatedAt = now
            )
        )
        return if (id == -1L) {
            novelDao.getBySourceAndUrl(remote.sourceId, remote.url)?.id ?: -1L
        } else id
    }

    suspend fun refreshNovelAndChapters(novelId: Long): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val novel = novelDao.getNovelById(novelId) ?: error("Novel not found")
            val source = sourceRegistry.get(novel.sourceId) ?: return@runCatching 0
            // Single parseNovel call fetches BOTH metadata and chapters (2x faster!)
            val (detailed, remoteChapters) = source.fetchNovelWithChapters(
                RemoteNovel(
                    sourceId = novel.sourceId,
                    url = novel.url,
                    title = novel.title,
                    author = novel.author,
                    description = novel.description,
                    genres = novel.genres.split(",").map { it.trim() }.filter { it.isNotBlank() },
                    coverUrl = novel.coverUrl,
                    status = novel.status
                )
            )
            val now = System.currentTimeMillis()
            val entities = remoteChapters.map { ch ->
                ChapterEntity(
                    novelId = novelId,
                    url = ch.url,
                    title = ch.title,
                    chapterNumber = ch.chapterNumber,
                    fetchedAt = now
                )
            }
            val inserted = if (entities.isNotEmpty()) chapterDao.insertAll(entities) else emptyList()
            novelDao.update(
                novel.copy(
                    title = detailed.title.ifBlank { novel.title },
                    author = detailed.author.ifBlank { novel.author },
                    description = detailed.description.ifBlank { novel.description },
                    genres = if (detailed.genres.isNotEmpty()) detailed.genres.joinToString(", ") else novel.genres,
                    coverUrl = detailed.coverUrl ?: novel.coverUrl,
                    status = detailed.status,
                    lastUpdatedAt = now
                )
            )
            inserted.count { it != -1L }
        }
    }

    suspend fun toggleInLibrary(novelId: Long, inLibrary: Boolean) {
        novelDao.setInLibrary(novelId, inLibrary, System.currentTimeMillis())
    }

    suspend fun setNovelCategory(novelId: Long, categoryId: Long) {
        novelDao.setCategory(novelId, categoryId)
    }

    suspend fun addCategory(name: String) {
        if (name.isBlank()) return
        val existing = categoryDao.getAll()
        categoryDao.insert(CategoryEntity(name = name.trim(), sortOrder = existing.size))
    }

    suspend fun renameCategory(id: Long, newName: String) {
        if (newName.isBlank()) return
        categoryDao.rename(id, newName.trim())
    }

    suspend fun moveCategory(id: Long, direction: Int) {
        val all = categoryDao.getAll().toMutableList()
        val index = all.indexOfFirst { it.id == id }
        val target = index + direction
        if (index == -1 || target !in all.indices) return
        val moved = all.removeAt(index)
        all.add(target, moved)
        all.forEachIndexed { idx, cat ->
            categoryDao.updateSortOrder(cat.id, idx)
        }
    }

    suspend fun deleteCategory(id: Long) {
        if (id == 1L) return
        val novelsInCat = novelDao.getAllLibraryNovels().filter { it.categoryId == id }
        novelsInCat.forEach { novelDao.setCategory(it.id, 1L) }
        categoryDao.delete(id)
    }

    suspend fun deleteAllDownloads() {
        chapterDao.deleteAllDownloads()
    }

    /**
     * Loads chapter content for reading. Caches silently (`downloaded = false`)
     * so it doesn't clutter the Downloads list unless the user explicitly downloads it.
     */
    suspend fun loadChapterContent(chapterId: Long): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val chapter = chapterDao.getChapterById(chapterId) ?: error("Chapter not found")
            if (!chapter.content.isNullOrBlank()) {
                return@runCatching chapter.content
            }
            val novel = novelDao.getNovelById(chapter.novelId) ?: error("Novel not found")
            val source = sourceRegistry.get(novel.sourceId) ?: error("Source not available: ${novel.sourceId}")
            val content = source.fetchChapterContent(chapter.url)
            chapterDao.saveContent(chapterId, content, downloaded = false, fetchedAt = System.currentTimeMillis())
            content
        }
    }

    /**
     * Explicitly downloads a chapter (`downloaded = true`) so it appears under Downloads.
     */
    suspend fun downloadChapter(chapterId: Long): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val chapter = chapterDao.getChapterById(chapterId) ?: error("Chapter not found")
            if (!chapter.content.isNullOrBlank()) {
                chapterDao.markContentDownloaded(chapterId)
                return@runCatching
            }
            val novel = novelDao.getNovelById(chapter.novelId) ?: error("Novel not found")
            val source = sourceRegistry.get(novel.sourceId) ?: error("Source not available: ${novel.sourceId}")
            val content = source.fetchChapterContent(chapter.url)
            chapterDao.saveContent(chapterId, content, downloaded = true, fetchedAt = System.currentTimeMillis())
        }
    }

    suspend fun deleteChapterDownload(chapterId: Long) {
        chapterDao.deleteDownload(chapterId)
    }

    suspend fun deleteChapterDownloadsBatch(chapterIds: List<Long>) {
        if (chapterIds.isEmpty()) return
        chapterDao.deleteDownloadsBatch(chapterIds)
    }

    suspend fun setChapterRead(chapterId: Long, isRead: Boolean) {
        chapterDao.setRead(chapterId, isRead, if (isRead) System.currentTimeMillis() else 0L)
    }

    suspend fun setChaptersReadBatch(chapterIds: List<Long>, isRead: Boolean) {
        if (chapterIds.isEmpty()) return
        chapterDao.setReadBatch(chapterIds, isRead, if (isRead) System.currentTimeMillis() else 0L)
    }

    suspend fun setChapterBookmarked(chapterId: Long, bookmarked: Boolean) {
        chapterDao.setBookmarked(chapterId, bookmarked)
    }

    suspend fun setChaptersBookmarkedBatch(chapterIds: List<Long>, bookmarked: Boolean) {
        if (chapterIds.isEmpty()) return
        chapterDao.setBookmarkedBatch(chapterIds, bookmarked)
    }

    suspend fun markAllChaptersRead(novelId: Long) {
        chapterDao.markAllRead(novelId, System.currentTimeMillis())
    }

    suspend fun saveReadingProgress(novelId: Long, chapterId: Long, scrollOffset: Int) {
        val now = System.currentTimeMillis()
        chapterDao.saveProgress(chapterId, scrollOffset, now)
        novelDao.updateLastRead(novelId, now)
    }

    suspend fun getChapterById(chapterId: Long): ChapterEntity? = chapterDao.getChapterById(chapterId)

    suspend fun getChaptersForNovel(novelId: Long): List<ChapterEntity> = chapterDao.getChaptersForNovel(novelId)

    suspend fun importEpub(context: Context, uri: Uri): Result<Long> {
        return EpubParser.importFromUri(context, uri).mapCatching { parsed ->
            val novelId = novelDao.insert(parsed.novel)
            if (novelId == -1L) {
                error("This EPUB appears to already be in your library.")
            }
            val chaptersWithNovelId = parsed.chapters.map { it.copy(novelId = novelId) }
            chapterDao.insertAll(chaptersWithNovelId)
            novelId
        }
    }

    suspend fun getCachedRepoPlugins(indexUrl: String): ExtensionRepoIndex? = withContext(Dispatchers.IO) {
        val cacheDir = File(context.filesDir, "repo_cache")
        val cacheFile = File(cacheDir, "${indexUrl.trim().hashCode()}.json")
        if (!cacheFile.exists()) return@withContext null
        runCatching {
            repoManager.parseRepoJson(indexUrl.trim(), cacheFile.readText())
        }.getOrNull()
    }

    suspend fun fetchRepoPlugins(indexUrl: String, forceRefresh: Boolean = false): Result<ExtensionRepoIndex> =
        withContext(Dispatchers.IO) {
            val trimmed = repoManager.normalizeRepoUrl(indexUrl)
            if (trimmed.startsWith("asset://")) {
                return@withContext runCatching {
                    val assetPath = trimmed.removePrefix("asset://")
                    val raw = context.assets.open(assetPath).bufferedReader().use { it.readText() }
                    repoManager.parseRepoJson(trimmed, raw)
                }
            }
            val cacheDir = File(context.filesDir, "repo_cache").apply { mkdirs() }
            val cacheFile = File(cacheDir, "${trimmed.hashCode()}.json")
            if (!forceRefresh && cacheFile.exists()) {
                val cached = runCatching { repoManager.parseRepoJson(trimmed, cacheFile.readText()) }.getOrNull()
                if (cached != null && cached.plugins.isNotEmpty()) {
                    return@withContext Result.success(cached)
                }
            }
            repoManager.fetchRepoRawAndParse(trimmed).map { (raw, index) ->
                runCatching { cacheFile.writeText(raw) }
                index
            }.recoverCatching { err ->
                // Fall back to stale cache if offline
                if (cacheFile.exists()) {
                    repoManager.parseRepoJson(trimmed, cacheFile.readText())
                } else {
                    throw err
                }
            }
        }

    suspend fun addExtensionRepo(indexUrl: String): Result<ExtensionRepoIndex> {
        val normalized = repoManager.normalizeRepoUrl(indexUrl)
        val result = fetchRepoPlugins(normalized, forceRefresh = true)
        result.onSuccess { index ->
            extensionRepoDao.upsert(
                ExtensionRepoEntity(
                    name = index.name.ifBlank { normalized },
                    indexUrl = normalized
                )
            )
        }
        return result
    }

    suspend fun deleteExtensionRepo(id: Long) {
        extensionRepoDao.delete(id)
    }

    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) {
        val novels = novelDao.getAllLibraryNovels()
        val chapters = novels.flatMap { chapterDao.getChaptersForNovel(it.id) }
        val categories = categoryDao.getAll()
        json.encodeToString(
            BackupPayload.serializer(),
            BackupPayload(
                categories = categories,
                novels = novels,
                chapters = chapters
            )
        )
    }

    suspend fun restoreBackupJson(rawJson: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = json.decodeFromString(BackupPayload.serializer(), rawJson)
            payload.categories.forEach { categoryDao.insert(it) }
            var restored = 0
            payload.novels.forEach { novel ->
                val existing = novelDao.getBySourceAndUrl(novel.sourceId, novel.url)
                val targetNovelId = if (existing == null) {
                    novelDao.insert(novel.copy(id = 0))
                } else {
                    novelDao.update(existing.copy(inLibrary = true, categoryId = novel.categoryId))
                    existing.id
                }
                if (targetNovelId > 0) {
                    val novelChapters = payload.chapters
                        .filter { it.novelId == novel.id }
                        .map { it.copy(id = 0, novelId = targetNovelId) }
                    if (novelChapters.isNotEmpty()) {
                        chapterDao.insertAll(novelChapters)
                    }
                    restored++
                }
            }
            restored
        }
    }
}
