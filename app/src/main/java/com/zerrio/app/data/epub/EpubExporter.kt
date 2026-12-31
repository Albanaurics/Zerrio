package com.zerrio.app.data.epub

import android.content.Context
import android.net.Uri
import com.zerrio.app.data.model.ChapterEntity
import com.zerrio.app.data.model.NovelEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Exports a novel and its cached/downloaded chapters into a spec-compliant EPUB 3 file.
 */
object EpubExporter {

    suspend fun exportToUri(
        context: Context,
        uri: Uri,
        novel: NovelEntity,
        chapters: List<ChapterEntity>
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val exportable = chapters.filter { !it.content.isNullOrBlank() }
            if (exportable.isEmpty()) {
                error("No downloaded or cached chapters to export. Download chapters first.")
            }

            val bookId = "urn:uuid:${UUID.randomUUID()}"
            val safeTitle = escapeXml(novel.title)
            val safeAuthor = escapeXml(novel.author.ifBlank { "Unknown" })
            val safeDesc = escapeXml(novel.description)

            context.contentResolver.openOutputStream(uri)?.use { out ->
                ZipOutputStream(out).use { zip ->
                    // 1. mimetype MUST be first entry and uncompressed (STORED)
                    val mimeBytes = "application/epub+zip".toByteArray(Charsets.UTF_8)
                    val mimeEntry = ZipEntry("mimetype").apply {
                        method = ZipEntry.STORED
                        size = mimeBytes.size.toLong()
                        compressedSize = mimeBytes.size.toLong()
                        crc = CRC32().apply { update(mimeBytes) }.value
                    }
                    zip.putNextEntry(mimeEntry)
                    zip.write(mimeBytes)
                    zip.closeEntry()

                    // 2. META-INF/container.xml
                    writeTextEntry(
                        zip,
                        "META-INF/container.xml",
                        """
                        <?xml version="1.0" encoding="UTF-8"?>
                        <container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
                          <rootfiles>
                            <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
                          </rootfiles>
                        </container>
                        """.trimIndent()
                    )

                    // 3. Chapter XHTML files
                    val manifestItems = StringBuilder()
                    val spineItems = StringBuilder()
                    val navItems = StringBuilder()
                    val ncxItems = StringBuilder()

                    exportable.forEachIndexed { idx, ch ->
                        val num = idx + 1
                        val fileName = "ch_%04d.xhtml".format(num)
                        val chId = "ch_$num"
                        val chTitle = escapeXml(ch.title)

                        manifestItems.appendLine(
                            """    <item id="$chId" href="$fileName" media-type="application/xhtml+xml"/>"""
                        )
                        spineItems.appendLine("""    <itemref idref="$chId"/>""")
                        navItems.appendLine("""      <li><a href="$fileName">$chTitle</a></li>""")
                        ncxItems.appendLine(
                            """
                            <navPoint id="np_$num" playOrder="$num">
                              <navLabel><text>$chTitle</text></navLabel>
                              <content src="$fileName"/>
                            </navPoint>
                            """.trimIndent()
                        )

                        val bodyHtml = ch.content.orEmpty()
                            .split(Regex("\n+"))
                            .map { it.trim() }
                            .filter { it.isNotBlank() }
                            .joinToString("\n") { p -> "    <p>${escapeXml(p)}</p>" }

                        writeTextEntry(
                            zip,
                            "OEBPS/$fileName",
                            """
                            <?xml version="1.0" encoding="UTF-8"?>
                            <!DOCTYPE html>
                            <html xmlns="http://www.w3.org/1999/xhtml">
                            <head>
                              <meta charset="utf-8"/>
                              <title>$chTitle</title>
                            </head>
                            <body>
                              <h1>$chTitle</h1>
                            $bodyHtml
                            </body>
                            </html>
                            """.trimIndent()
                        )
                    }

                    // 4. OEBPS/nav.xhtml
                    writeTextEntry(
                        zip,
                        "OEBPS/nav.xhtml",
                        """
                        <?xml version="1.0" encoding="UTF-8"?>
                        <!DOCTYPE html>
                        <html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops">
                        <head><meta charset="utf-8"/><title>Table of Contents</title></head>
                        <body>
                          <nav epub:type="toc" id="toc">
                            <h1>Table of Contents</h1>
                            <ol>
                        $navItems
                            </ol>
                          </nav>
                        </body>
                        </html>
                        """.trimIndent()
                    )

                    // 5. OEBPS/toc.ncx (for older readers)
                    writeTextEntry(
                        zip,
                        "OEBPS/toc.ncx",
                        """
                        <?xml version="1.0" encoding="UTF-8"?>
                        <ncx xmlns="http://www.daisy.org/z3986/2005/ncx/" version="2005-1">
                          <head><meta name="dtb:uid" content="$bookId"/></head>
                          <docTitle><text>$safeTitle</text></docTitle>
                          <navMap>
                        $ncxItems
                          </navMap>
                        </ncx>
                        """.trimIndent()
                    )

                    // 6. OEBPS/content.opf
                    writeTextEntry(
                        zip,
                        "OEBPS/content.opf",
                        """
                        <?xml version="1.0" encoding="UTF-8"?>
                        <package xmlns="http://www.idpf.org/2007/opf" unique-identifier="BookId" version="3.0">
                          <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
                            <dc:identifier id="BookId">$bookId</dc:identifier>
                            <dc:title>$safeTitle</dc:title>
                            <dc:creator>$safeAuthor</dc:creator>
                            <dc:description>$safeDesc</dc:description>
                            <dc:language>en</dc:language>
                          </metadata>
                          <manifest>
                            <item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>
                            <item id="ncx" href="toc.ncx" media-type="application/x-dtbncx+xml"/>
                        $manifestItems
                          </manifest>
                          <spine toc="ncx">
                        $spineItems
                          </spine>
                        </package>
                        """.trimIndent()
                    )
                }
            } ?: error("Unable to open output stream")

            exportable.size
        }
    }

    private fun writeTextEntry(zip: ZipOutputStream, path: String, content: String) {
        zip.putNextEntry(ZipEntry(path))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun escapeXml(input: String): String {
        return input
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }
}
