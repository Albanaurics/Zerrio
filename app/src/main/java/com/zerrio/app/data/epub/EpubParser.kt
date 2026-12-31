package com.zerrio.app.data.epub

import android.content.Context
import android.net.Uri
import com.zerrio.app.data.model.ChapterEntity
import com.zerrio.app.data.model.NovelEntity
import com.zerrio.app.data.model.NovelStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipFile

data class ParsedEpub(
    val novel: NovelEntity,
    val chapters: List<ChapterEntity>
)

/**
 * Lightweight local EPUB parser supporting container.xml -> OPF spine -> XHTML chapters.
 * Also extracts cover image (if present) into app internal storage.
 */
object EpubParser {
    const val LOCAL_SOURCE_ID = "local_epub"

    suspend fun importFromUri(context: Context, uri: Uri): Result<ParsedEpub> = withContext(Dispatchers.IO) {
        runCatching {
            val epubDir = File(context.filesDir, "epubs").apply { mkdirs() }
            val tempFile = File(epubDir, "import_${System.currentTimeMillis()}.epub")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output -> input.copyTo(output) }
            } ?: error("Unable to open selected file")

            val result = parseFile(context, tempFile, uri.toString())
            // Keep imported copy under stable name based on title hash
            val stableFile = File(epubDir, "${tempFile.name}")
            if (stableFile != tempFile) tempFile.renameTo(stableFile)
            result
        }
    }

    private fun parseFile(context: Context, file: File, sourceUrl: String): ParsedEpub {
        return ZipFile(file).use { zip ->
            val containerEntry = zip.getEntry("META-INF/container.xml")
                ?: error("Invalid EPUB: missing META-INF/container.xml")
            val containerXml = zip.getInputStream(containerEntry).bufferedReader().use { it.readText() }
            val containerDoc = Jsoup.parse(containerXml, "", Parser.xmlParser())
            val opfPath = containerDoc.selectFirst("rootfile")?.attr("full-path")
                ?: error("Invalid EPUB: missing OPF rootfile path")

            val opfBaseDir = opfPath.substringBeforeLast('/', "")
            val opfEntry = zip.getEntry(opfPath)
                ?: error("Invalid EPUB: missing OPF file at $opfPath")
            val opfXml = zip.getInputStream(opfEntry).bufferedReader().use { it.readText() }
            val opfDoc = Jsoup.parse(opfXml, "", Parser.xmlParser())

            val title = opfDoc.selectFirst("metadata > dc\\:title, title")?.text()?.takeIf { it.isNotBlank() }
                ?: file.nameWithoutExtension
            val author = opfDoc.selectFirst("metadata > dc\\:creator, creator")?.text().orEmpty()
            val description = opfDoc.selectFirst("metadata > dc\\:description, description")?.text()
                ?.let { Jsoup.parse(it).text() }.orEmpty()
            val genres = opfDoc.select("metadata > dc\\:subject, subject")
                .map { it.text().trim() }
                .filter { it.isNotBlank() }
                .joinToString(", ")

            val manifest = opfDoc.select("manifest > item").associateBy({ it.attr("id") }) { item ->
                item.attr("href") to item.attr("properties")
            }

            // Try to extract cover image
            var coverPath: String? = null
            val coverId = opfDoc.selectFirst("meta[name=cover]")?.attr("content")
            val coverHref = coverId?.let { manifest[it]?.first }
                ?: manifest.values.firstOrNull { it.second.contains("cover-image") }?.first
            if (!coverHref.isNullOrBlank()) {
                val resolvedCover = resolveRelativePath(opfBaseDir, coverHref)
                zip.getEntry(resolvedCover)?.let { entry ->
                    val coversDir = File(context.filesDir, "covers").apply { mkdirs() }
                    val ext = resolvedCover.substringAfterLast('.', "jpg")
                    val coverFile = File(coversDir, "cover_${title.hashCode()}.$ext")
                    zip.getInputStream(entry).use { input ->
                        FileOutputStream(coverFile).use { output -> input.copyTo(output) }
                    }
                    coverPath = coverFile.absolutePath
                }
            }

            // Parse spine items into chapters
            val spineIds = opfDoc.select("spine > itemref").map { it.attr("idref") }
            val now = System.currentTimeMillis()
            val chapters = mutableListOf<ChapterEntity>()
            spineIds.forEachIndexed { index, idref ->
                val href = manifest[idref]?.first ?: return@forEachIndexed
                val resolvedPath = resolveRelativePath(opfBaseDir, href)
                val entry = zip.getEntry(resolvedPath) ?: return@forEachIndexed
                val rawHtml = zip.getInputStream(entry).bufferedReader().use { it.readText() }
                val htmlDoc = Jsoup.parse(rawHtml)
                htmlDoc.select("script, style").remove()

                val chapterTitle = htmlDoc.selectFirst("h1, h2, h3, title")?.text()?.trim()
                    ?.takeIf { it.isNotBlank() && it.length < 120 }
                    ?: "Chapter ${index + 1}"

                val paragraphs = htmlDoc.select("p, h1, h2, h3, h4, li, blockquote")
                    .map { it.text().trim() }
                    .filter { it.isNotBlank() }

                val bodyText = if (paragraphs.isNotEmpty()) {
                    paragraphs.joinToString("\n\n")
                } else {
                    htmlDoc.body().text().trim()
                }

                if (bodyText.isNotBlank()) {
                    chapters.add(
                        ChapterEntity(
                            novelId = 0L,
                            url = "epub://$resolvedPath",
                            title = chapterTitle,
                            chapterNumber = (chapters.size + 1).toFloat(),
                            isDownloaded = true,
                            content = bodyText,
                            fetchedAt = now
                        )
                    )
                }
            }

            val novel = NovelEntity(
                sourceId = LOCAL_SOURCE_ID,
                url = "local://${file.name}:$sourceUrl",
                title = title,
                author = author,
                description = description,
                genres = genres,
                coverUrl = coverPath,
                status = NovelStatus.COMPLETED,
                inLibrary = true,
                addedAt = now,
                lastUpdatedAt = now
            )

            ParsedEpub(novel = novel, chapters = chapters)
        }
    }

    private fun resolveRelativePath(baseDir: String, href: String): String {
        val cleanHref = href.substringBefore('#')
        return if (baseDir.isBlank()) cleanHref else "$baseDir/$cleanHref"
    }
}
