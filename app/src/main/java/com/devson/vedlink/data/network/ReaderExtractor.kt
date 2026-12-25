package com.devson.vedlink.data.network

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

data class ReaderArticle(
    val title: String,
    val byline: String?,
    val readingTimeMinutes: Int,
    val paragraphs: List<String>
)

/**
 * Strictly on-demand Reader Mode extractor. Never invoked during link saving or scrolling.
 */
@Singleton
class ReaderExtractor @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val urlSanitizer: UrlSanitizer
) {
    suspend fun extract(rawUrl: String): ReaderArticle? = withContext(Dispatchers.IO) {
        val url = urlSanitizer.sanitize(rawUrl) ?: return@withContext null
        try {
            val request = Request.Builder()
                .url(url)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                )
                .build()

            val html = okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                response.body?.string()
            } ?: return@withContext null

            val doc = Jsoup.parse(html, url)
            doc.select("script, style, nav, footer, aside, iframe, noscript, [class*=ad], [id*=ad]").remove()

            val title = doc.selectFirst("meta[property=og:title]")?.attr("content")?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: doc.selectFirst("h1")?.text()?.trim()?.takeIf { it.isNotBlank() }
                ?: doc.title().trim().ifBlank { urlSanitizer.extractDomain(url) ?: "Article" }

            val byline = doc.selectFirst("meta[name=author]")?.attr("content")?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: doc.selectFirst("[rel=author], .author, .byline")?.text()?.trim()
                    ?.takeIf { it.isNotBlank() }

            val container = doc.selectFirst("article")
                ?: doc.selectFirst("main")
                ?: doc.body()

            val paragraphs = container?.select("p, h2, h3, blockquote, li")
                ?.mapNotNull { el ->
                    val text = el.text().trim()
                    if (text.length >= 25) text else null
                }
                ?.distinct()
                .orEmpty()

            if (paragraphs.isEmpty()) return@withContext null

            val totalWords = paragraphs.sumOf { it.split(Regex("\\s+")).size }
            val readingTimeMinutes = max(1, totalWords / 200)

            ReaderArticle(
                title = title,
                byline = byline,
                readingTimeMinutes = readingTimeMinutes,
                paragraphs = paragraphs
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
}
