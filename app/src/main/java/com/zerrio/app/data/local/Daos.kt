package com.zerrio.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.zerrio.app.data.model.CategoryEntity
import com.zerrio.app.data.model.ChapterEntity
import com.zerrio.app.data.model.DownloadedChapterItem
import com.zerrio.app.data.model.ExtensionRepoEntity
import com.zerrio.app.data.model.HistoryItem
import com.zerrio.app.data.model.InstalledPluginEntity
import com.zerrio.app.data.model.NovelEntity
import com.zerrio.app.data.model.NovelWithProgress
import com.zerrio.app.data.model.UpdateItem
import kotlinx.coroutines.flow.Flow

@Dao
interface NovelDao {
    @Query("SELECT * FROM novels WHERE inLibrary = 1 ORDER BY lastReadAt DESC, title ASC")
    fun observeLibrary(): Flow<List<NovelEntity>>

    @Query(
        """
        SELECT n.*,
               COUNT(c.id) AS totalChapters,
               SUM(CASE WHEN c.id IS NOT NULL AND c.isRead = 0 THEN 1 ELSE 0 END) AS unreadChapters
        FROM novels n
        LEFT JOIN chapters c ON c.novelId = n.id
        WHERE n.inLibrary = 1
        GROUP BY n.id
        ORDER BY n.lastReadAt DESC, n.title ASC
        """
    )
    fun observeLibraryWithProgress(): Flow<List<NovelWithProgress>>

    @Query("SELECT * FROM novels WHERE inLibrary = 1 AND categoryId = :categoryId ORDER BY lastReadAt DESC, title ASC")
    fun observeLibraryByCategory(categoryId: Long): Flow<List<NovelEntity>>

    @Query("SELECT * FROM novels WHERE id = :id")
    fun observeNovelById(id: Long): Flow<NovelEntity?>

    @Query("SELECT * FROM novels WHERE id = :id")
    suspend fun getNovelById(id: Long): NovelEntity?

    @Query("SELECT * FROM novels WHERE sourceId = :sourceId AND url = :url LIMIT 1")
    suspend fun getBySourceAndUrl(sourceId: String, url: String): NovelEntity?

    @Query("SELECT * FROM novels WHERE inLibrary = 1")
    suspend fun getAllLibraryNovels(): List<NovelEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(novel: NovelEntity): Long

    @Update
    suspend fun update(novel: NovelEntity)

    @Query("UPDATE novels SET inLibrary = :inLibrary, addedAt = :addedAt WHERE id = :novelId")
    suspend fun setInLibrary(novelId: Long, inLibrary: Boolean, addedAt: Long)

    @Query("UPDATE novels SET categoryId = :categoryId WHERE id = :novelId")
    suspend fun setCategory(novelId: Long, categoryId: Long)

    @Query("UPDATE novels SET lastReadAt = :timestamp WHERE id = :novelId")
    suspend fun updateLastRead(novelId: Long, timestamp: Long)

    @Query("DELETE FROM novels WHERE id = :novelId")
    suspend fun deleteById(novelId: Long)
}

@Dao
interface ChapterDao {
    @Query("SELECT * FROM chapters WHERE novelId = :novelId ORDER BY chapterNumber ASC, id ASC")
    fun observeChapters(novelId: Long): Flow<List<ChapterEntity>>

    @Query("SELECT * FROM chapters WHERE novelId = :novelId ORDER BY chapterNumber ASC, id ASC")
    suspend fun getChaptersForNovel(novelId: Long): List<ChapterEntity>

    @Query("SELECT * FROM chapters WHERE id = :chapterId LIMIT 1")
    suspend fun getChapterById(chapterId: Long): ChapterEntity?

    @Query("SELECT * FROM chapters WHERE id = :chapterId LIMIT 1")
    fun observeChapterById(chapterId: Long): Flow<ChapterEntity?>

    @Query("SELECT COUNT(*) FROM chapters WHERE novelId = :novelId AND isRead = 0")
    suspend fun getUnreadCount(novelId: Long): Int

    @Query("SELECT COUNT(*) FROM chapters WHERE novelId = :novelId")
    suspend fun getTotalCount(novelId: Long): Int

    @Query(
        """
        SELECT c.id AS chapterId, n.id AS novelId, n.title AS novelTitle, n.coverUrl AS novelCoverUrl,
               c.title AS chapterTitle, c.chapterNumber AS chapterNumber, c.readAt AS readAt
        FROM chapters c
        INNER JOIN novels n ON n.id = c.novelId
        WHERE c.readAt > 0
        ORDER BY c.readAt DESC
        LIMIT 100
        """
    )
    fun observeHistory(): Flow<List<HistoryItem>>

    @Query(
        """
        SELECT c.id AS chapterId, n.id AS novelId, n.title AS novelTitle, n.coverUrl AS novelCoverUrl,
               c.title AS chapterTitle, c.isRead AS isRead, c.isDownloaded AS isDownloaded, c.fetchedAt AS fetchedAt
        FROM chapters c
        INNER JOIN novels n ON n.id = c.novelId
        WHERE n.inLibrary = 1
        ORDER BY c.fetchedAt DESC
        LIMIT 100
        """
    )
    fun observeUpdates(): Flow<List<UpdateItem>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(chapters: List<ChapterEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(chapter: ChapterEntity): Long

    @Update
    suspend fun update(chapter: ChapterEntity)

    @Query("UPDATE chapters SET isRead = :isRead, readAt = :readAt WHERE id = :chapterId")
    suspend fun setRead(chapterId: Long, isRead: Boolean, readAt: Long)

    @Query("UPDATE chapters SET isRead = :isRead, readAt = :readAt WHERE id IN (:chapterIds)")
    suspend fun setReadBatch(chapterIds: List<Long>, isRead: Boolean, readAt: Long)

    @Query("UPDATE chapters SET isBookmarked = :bookmarked WHERE id = :chapterId")
    suspend fun setBookmarked(chapterId: Long, bookmarked: Boolean)

    @Query("UPDATE chapters SET isBookmarked = :bookmarked WHERE id IN (:chapterIds)")
    suspend fun setBookmarkedBatch(chapterIds: List<Long>, bookmarked: Boolean)

    @Query("UPDATE chapters SET lastScrollOffset = :offset, readAt = :readAt WHERE id = :chapterId")
    suspend fun saveProgress(chapterId: Long, offset: Int, readAt: Long)

    @Query("UPDATE chapters SET content = :content, isDownloaded = :downloaded, fetchedAt = :fetchedAt WHERE id = :chapterId")
    suspend fun saveContent(chapterId: Long, content: String, downloaded: Boolean, fetchedAt: Long)

    @Query("UPDATE chapters SET isDownloaded = 1 WHERE id = :chapterId AND content IS NOT NULL")
    suspend fun markContentDownloaded(chapterId: Long)

    @Query("UPDATE chapters SET isRead = 1, readAt = :readAt WHERE novelId = :novelId")
    suspend fun markAllRead(novelId: Long, readAt: Long)

    @Query("UPDATE chapters SET content = NULL, isDownloaded = 0 WHERE id = :chapterId")
    suspend fun deleteDownload(chapterId: Long)

    @Query("UPDATE chapters SET content = NULL, isDownloaded = 0 WHERE id IN (:chapterIds)")
    suspend fun deleteDownloadsBatch(chapterIds: List<Long>)

    @Query("UPDATE chapters SET content = NULL, isDownloaded = 0 WHERE isDownloaded = 1")
    suspend fun deleteAllDownloads()

    @Query(
        """
        SELECT c.id AS chapterId, n.id AS novelId, n.title AS novelTitle, n.coverUrl AS novelCoverUrl,
               c.title AS chapterTitle, COALESCE(LENGTH(c.content), 0) AS sizeBytes, c.fetchedAt AS fetchedAt
        FROM chapters c
        INNER JOIN novels n ON n.id = c.novelId
        WHERE c.isDownloaded = 1
        ORDER BY c.fetchedAt DESC
        """
    )
    fun observeDownloadedChapters(): Flow<List<DownloadedChapterItem>>

    @Query("DELETE FROM chapters WHERE novelId = :novelId")
    suspend fun deleteForNovel(novelId: Long)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, id ASC")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, id ASC")
    suspend fun getAll(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(category: CategoryEntity): Long

    @Query("UPDATE categories SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("UPDATE categories SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateSortOrder(id: Long, sortOrder: Int)

    @Query("DELETE FROM categories WHERE id = :id AND id != 1")
    suspend fun delete(id: Long)
}

@Dao
interface ExtensionRepoDao {
    @Query("SELECT * FROM extension_repos ORDER BY addedAt ASC")
    fun observeRepos(): Flow<List<ExtensionRepoEntity>>

    @Query("SELECT * FROM extension_repos WHERE indexUrl = :indexUrl LIMIT 1")
    suspend fun getByUrl(indexUrl: String): ExtensionRepoEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(repo: ExtensionRepoEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(repo: ExtensionRepoEntity): Long

    @Query("DELETE FROM extension_repos WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface InstalledPluginDao {
    @Query("SELECT * FROM installed_plugins ORDER BY name ASC")
    fun observeAll(): Flow<List<InstalledPluginEntity>>

    @Query("SELECT * FROM installed_plugins ORDER BY name ASC")
    suspend fun getAll(): List<InstalledPluginEntity>

    @Query("SELECT * FROM installed_plugins WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): InstalledPluginEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(plugin: InstalledPluginEntity)

    @Query("DELETE FROM installed_plugins WHERE id = :id")
    suspend fun delete(id: String)
}
