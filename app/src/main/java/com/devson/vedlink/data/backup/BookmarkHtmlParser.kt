package com.devson.vedlink.data.backup

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton

data class ParsedBookmark(
    val url: String,
    val title: String,
    val folderPath: List<String>,
    val tags: List<String>,
    val addDate: Long?
)

@Singleton
class BookmarkHtmlParser @Inject constructor() {

    fun parse(inputStream: InputStream): List<ParsedBookmark> {
        val html = inputStream.bufferedReader().use { it.readText() }
        return parseHtml(html)
    }

    fun parseHtml(html: String): List<ParsedBookmark> {
        val bookmarks = mutableListOf<ParsedBookmark>()
        if (html.isBlank()) return bookmarks

        val doc = Jsoup.parse(html)
        val folderStack = mutableListOf<String>()
        var pendingFolderName: String? = null

        fun traverse(node: Node) {
            if (node is Element) {
                val tag = node.tagName().lowercase()
                var pushed = false

                when (tag) {
                    "h3" -> {
                        pendingFolderName = node.text().trim()
                    }
                    "dl" -> {
                        val folderName = pendingFolderName
                        if (!folderName.isNullOrBlank()) {
                            folderStack.add(folderName)
                            pushed = true
                            pendingFolderName = null
                        }
                    }
                    "a" -> {
                        val href = node.attr("href").trim()
                        if (href.startsWith("http://", ignoreCase = true) || href.startsWith("https://", ignoreCase = true)) {
                            val title = node.text().trim().ifBlank { href }
                            val tagsAttr = node.attr("tags")
                            val tags = if (tagsAttr.isNotBlank()) {
                                tagsAttr.split(",").map { it.trim() }.filter { it.isNotBlank() }
                            } else {
                                emptyList()
                            }

                            val addDateStr = node.attr("add_date")
                            val addDate = addDateStr.toLongOrNull()?.let {
                                if (it < 10000000000L) it * 1000L else it // convert seconds to ms if needed
                            }

                            bookmarks.add(
                                ParsedBookmark(
                                    url = href,
                                    title = title,
                                    folderPath = folderStack.toList(),
                                    tags = tags,
                                    addDate = addDate
                                )
                            )
                        }
                    }
                }

                for (child in node.childNodes()) {
                    traverse(child)
                }

                if (pushed && folderStack.isNotEmpty()) {
                    folderStack.removeAt(folderStack.size - 1)
                }
            } else {
                for (child in node.childNodes()) {
                    traverse(child)
                }
            }
        }

        traverse(doc.body())
        return bookmarks
    }
}
