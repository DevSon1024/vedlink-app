package com.devson.vedlink.data.network.reader

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class ExtractedArticle(
    val title: String?,
    val author: String?,
    val contentText: String?,
    val readingTimeMinutes: Int,
    val isSuccessful: Boolean,
    val errorMessage: String? = null
)

@Singleton
class ArticleExtractor @Inject constructor() {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun extractFromUrl(url: String): ExtractedArticle = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(url)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                )
                .build()

            val response = httpClient.newCall(request).execute()
            if (!response.isSuccessful) {
                return@withContext ExtractedArticle(
                    title = null,
                    author = null,
                    contentText = null,
                    readingTimeMinutes = 0,
                    isSuccessful = false,
                    errorMessage = "Failed to load page (HTTP ${response.code})"
                )
            }

            val html = response.body?.string() ?: ""
            if (html.isBlank()) {
                return@withContext ExtractedArticle(
                    title = null,
                    author = null,
                    contentText = null,
                    readingTimeMinutes = 0,
                    isSuccessful = false,
                    errorMessage = "Empty webpage content received"
                )
            }

            extractFromHtml(html, url)
        } catch (e: Exception) {
            ExtractedArticle(
                title = null,
                author = null,
                contentText = null,
                readingTimeMinutes = 0,
                isSuccessful = false,
                errorMessage = e.message ?: "Could not extract article content"
            )
        }
    }

    fun extractFromHtml(html: String, baseUri: String = ""): ExtractedArticle {
        try {
            val doc: Document = Jsoup.parse(html, baseUri)

            // 1. Extract Author
            val author = doc.selectFirst("meta[name=author]")?.attr("content")
                ?: doc.selectFirst("meta[property=article:author]")?.attr("content")
                ?: doc.selectFirst("meta[name=twitter:creator]")?.attr("content")
                ?: doc.selectFirst("[rel=author]")?.text()
                ?: doc.selectFirst(".author, .byline, .author-name")?.text()

            // 2. Extract Title
            val title = doc.selectFirst("meta[property=og:title]")?.attr("content")
                ?: doc.selectFirst("meta[name=twitter:title]")?.attr("content")
                ?: doc.title()
                ?: doc.selectFirst("h1")?.text()

            // 3. Strip non-content and clutter elements
            doc.select(
                "script, style, noscript, nav, header, footer, aside, form, iframe, " +
                "object, embed, svg, button, input, .ad, .ads, .advertisement, " +
                ".sidebar, .share, .social, .cookie, .banner, .popup, .newsletter, " +
                ".promo, .comments, #comments, .disqus"
            ).remove()

            // 4. Identify best candidate content container
            val contentElement = doc.selectFirst("article")
                ?: doc.selectFirst("main")
                ?: doc.selectFirst("[role=main]")
                ?: doc.selectFirst(".post-content, .article-body, .entry-content, .story-body, .content")
                ?: findBestTextContainer(doc)

            if (contentElement == null) {
                return ExtractedArticle(
                    title = title,
                    author = author,
                    contentText = null,
                    readingTimeMinutes = 0,
                    isSuccessful = false,
                    errorMessage = "Could not locate readable article content on this page."
                )
            }

            // 5. Build structured readable text
            val formattedText = buildReadableText(contentElement)
            if (formattedText.length < 80) {
                return ExtractedArticle(
                    title = title,
                    author = author,
                    contentText = null,
                    readingTimeMinutes = 0,
                    isSuccessful = false,
                    errorMessage = "This page does not contain sufficient article text or requires JavaScript."
                )
            }

            val words = formattedText.split(Regex("\\s+")).filter { it.isNotBlank() }
            val readingTime = maxOf(1, words.size / 200)

            return ExtractedArticle(
                title = title,
                author = author?.takeIf { it.isNotBlank() },
                contentText = formattedText,
                readingTimeMinutes = readingTime,
                isSuccessful = true
            )
        } catch (e: Exception) {
            return ExtractedArticle(
                title = null,
                author = null,
                contentText = null,
                readingTimeMinutes = 0,
                isSuccessful = false,
                errorMessage = e.message ?: "Failed parsing article HTML"
            )
        }
    }

    private fun findBestTextContainer(doc: Document): Element? {
        val candidates = doc.select("div, section")
        var bestElement: Element? = null
        var maxScore = 0

        for (el in candidates) {
            val paragraphs = el.select("> p")
            val pTextLength = paragraphs.sumOf { it.text().length }
            if (pTextLength > maxScore) {
                maxScore = pTextLength
                bestElement = el
            }
        }
        return if (maxScore > 150) bestElement else doc.body()
    }

    private fun buildReadableText(root: Element): String {
        val blocks = root.select("h1, h2, h3, h4, p, li, blockquote")
        if (blocks.isEmpty()) {
            return root.text().trim()
        }

        val sb = StringBuilder()
        for (el in blocks) {
            val text = el.text().trim()
            if (text.isBlank()) continue

            when (el.tagName().lowercase()) {
                "h1", "h2" -> {
                    if (sb.isNotEmpty()) sb.append("\n\n")
                    sb.append(text).append("\n")
                }
                "h3", "h4" -> {
                    if (sb.isNotEmpty()) sb.append("\n\n")
                    sb.append(text).append("\n")
                }
                "li" -> {
                    if (sb.isNotEmpty()) sb.append("\n")
                    sb.append("• ").append(text)
                }
                "blockquote" -> {
                    if (sb.isNotEmpty()) sb.append("\n\n")
                    sb.append("> ").append(text)
                }
                else -> {
                    if (sb.isNotEmpty()) sb.append("\n\n")
                    sb.append(text)
                }
            }
        }
        return sb.toString().trim()
    }
}
