package com.zerrio.app.data.model

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
enum class NovelStatus {
    UNKNOWN,
    ONGOING,
    COMPLETED,
    HIATUS,
    CANCELLED
}

@Serializable
@Entity(
    tableName = "novels",
    indices = [Index(value = ["sourceId", "url"], unique = true)]
)
data class NovelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceId: String,
    val url: String,
    val title: String,
    val author: String = "",
    val description: String = "",
    val genres: String = "", // comma-separated
    val coverUrl: String? = null,
    val status: NovelStatus = NovelStatus.UNKNOWN,
    val inLibrary: Boolean = false,
    val categoryId: Long = 1L,
    val addedAt: Long = 0L,
    val lastUpdatedAt: Long = 0L,
    val lastReadAt: Long = 0L
)

@Serializable
@Entity(
    tableName = "chapters",
    indices = [Index(value = ["novelId", "url"], unique = true), Index(value = ["novelId"])]
)
data class ChapterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val novelId: Long,
    val url: String,
    val title: String,
    val chapterNumber: Float = 0f,
    val isRead: Boolean = false,
    val isBookmarked: Boolean = false,
    val isDownloaded: Boolean = false,
    val lastScrollOffset: Int = 0,
    val content: String? = null, // cached text/HTML body for offline reading
    val fetchedAt: Long = 0L,
    val readAt: Long = 0L
)

@Serializable
@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sortOrder: Int = 0
)

@Serializable
@Entity(
    tableName = "extension_repos",
    indices = [Index(value = ["indexUrl"], unique = true)]
)
data class ExtensionRepoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val indexUrl: String,
    val enabled: Boolean = true,
    val addedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "installed_plugins")
data class InstalledPluginEntity(
    @PrimaryKey val id: String,
    val name: String,
    val lang: String = "English",
    val version: String = "1.0.0",
    val baseUrl: String = "",
    val scriptUrl: String = "",
    val iconUrl: String? = null,
    val localScriptPath: String,
    val installedAt: Long = System.currentTimeMillis()
)

@Serializable
data class NovelWithProgress(
    @Embedded val novel: NovelEntity,
    val totalChapters: Int,
    val unreadChapters: Int
)

data class HistoryItem(
    val chapterId: Long,
    val novelId: Long,
    val novelTitle: String,
    val novelCoverUrl: String?,
    val chapterTitle: String,
    val chapterNumber: Float,
    val readAt: Long
)

data class UpdateItem(
    val chapterId: Long,
    val novelId: Long,
    val novelTitle: String,
    val novelCoverUrl: String?,
    val chapterTitle: String,
    val isRead: Boolean,
    val isDownloaded: Boolean,
    val fetchedAt: Long
)

data class DownloadedChapterItem(
    val chapterId: Long,
    val novelId: Long,
    val novelTitle: String,
    val novelCoverUrl: String?,
    val chapterTitle: String,
    val sizeBytes: Int,
    val fetchedAt: Long
)
