package com.devson.vedlink.data.network

import android.util.LruCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import javax.inject.Inject
import javax.inject.Singleton

data class LinkMetadata(
    val normalizedUrl: String,
    val title: String? = null,
    val description: String? = null,
    val domain: String? = null,
    val previewImageUrl: String? = null,
    val faviconUrl: String? = null,
    val isSuccess: Boolean = true
)

/**
 * Fast, memory-safe link metadata fetcher with 25-item LruCache, oEmbed fast-path,
 * and 150 KB / </head> early-exit streaming HTML parser.
 */
@Singleton
class LinkMetadataFetcher @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val urlSanitizer: UrlSanitizer,
    private val smartProviderResolver: SmartProviderResolver
) {
    companion object {
        private const val CACHE_SIZE = 25
        private const val MAX_HEAD_BYTES = 150 * 1024
        private const val CHUNK_SIZE = 4096
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    }

    private val cache = LruCache<String, LinkMetadata>(CACHE_SIZE)

    suspend fun fetch(rawUrl: String, forceRefresh: Boolean = false): LinkMetadata =
        withContext(Dispatchers.IO) {
            val normalizedUrl = urlSanitizer.sanitize(rawUrl) ?: rawUrl.trim()
            val domain = urlSanitizer.extractDomain(normalizedUrl)

            if (!forceRefresh) {
                cache.get(normalizedUrl)?.let { return@withContext it }
            }

            // 1. Try lightweight oEmbed fast-path & domain favicon override
            val oEmbed = smartProviderResolver.resolveOEmbed(normalizedUrl, domain)
            if (oEmbed != null && !oEmbed.title.isNullOrBlank() && !oEmbed.previewImageUrl.isNullOrBlank()) {
                val fastResult = LinkMetadata(
                    normalizedUrl = normalizedUrl,
                    title = oEmbed.title,
                    description = oEmbed.description,
                    domain = domain,
                    previewImageUrl = oEmbed.previewImageUrl,
                    faviconUrl = oEmbed.faviconUrl ?: defaultFavicon(domain),
                    isSuccess = true
                )
                cache.put(normalizedUrl, fastResult)
                return@withContext fastResult
            }

            // 2. Stream HTML head up to </head> or 150 KB cap
            val headHtml = try {
                ensureActive()
                fetchHeadHtml(normalizedUrl)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }

            if (headHtml.isNullOrBlank()) {
                val fallback = LinkMetadata(
                    normalizedUrl = normalizedUrl,
                    title = oEmbed?.title ?: domain ?: normalizedUrl,
                    description = oEmbed?.description,
                    domain = domain,
                    previewImageUrl = oEmbed?.previewImageUrl,
                    faviconUrl = oEmbed?.faviconUrl ?: smartProviderResolver.getFaviconOverride(domain)
                        ?: defaultFavicon(domain),
                    isSuccess = oEmbed?.title != null
                )
                if (fallback.isSuccess) cache.put(normalizedUrl, fallback)
                return@withContext fallback
            }

            // 3. Single Jsoup pass on head HTML
            val doc = Jsoup.parse(headHtml, normalizedUrl)
            val title = oEmbed?.title
                ?: metaContent(doc, "meta[property=og:title]")
                ?: metaContent(doc, "meta[name=twitter:title]")
                ?: doc.title().trim().takeIf { it.isNotBlank() }
                ?: domain

            val description = oEmbed?.description
                ?: metaContent(doc, "meta[property=og:description]")
                ?: metaContent(doc, "meta[name=twitter:description]")
                ?: metaContent(doc, "meta[name=description]")

            val rawImage = oEmbed?.previewImageUrl
                ?: metaContent(doc, "meta[property=og:image]")
                ?: metaContent(doc, "meta[property=og:image:secure_url]")
                ?: metaContent(doc, "meta[name=twitter:image]")
                ?: metaContent(doc, "meta[name=twitter:image:src]")
                ?: doc.selectFirst("link[rel=image_src]")?.attr("href")?.trim()

            val previewImageUrl = validatePreviewImage(normalizedUrl, rawImage)

            val faviconUrl = smartProviderResolver.getFaviconOverride(domain)
                ?: oEmbed?.faviconUrl
                ?: resolveFaviconFromDoc(doc, normalizedUrl)
                ?: defaultFavicon(domain)

            val metadata = LinkMetadata(
                normalizedUrl = normalizedUrl,
                title = title,
                description = description,
                domain = domain,
                previewImageUrl = previewImageUrl,
                faviconUrl = faviconUrl,
                isSuccess = true
            )
            cache.put(normalizedUrl, metadata)
            metadata
        }

    private fun fetchHeadHtml(url: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val contentType = response.header("Content-Type").orEmpty()
            if (contentType.isNotBlank() &&
                !contentType.contains("html", ignoreCase = true) &&
                !contentType.contains("xml", ignoreCase = true)
            ) {
                return null
            }

            val stream = response.body?.byteStream() ?: return null
            val buffer = ByteArray(CHUNK_SIZE)
            val output = ByteArrayOutputStream()
            var totalBytes = 0

            stream.use { input ->
                while (totalBytes < MAX_HEAD_BYTES) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    val allowed = minOf(read, MAX_HEAD_BYTES - totalBytes)
                    output.write(buffer, 0, allowed)
                    totalBytes += allowed

                    val currentText = output.toString(StandardCharsets.UTF_8.name())
                    val headEndIdx = currentText.indexOf("</head>", ignoreCase = true)
                    if (headEndIdx != -1) {
                        return currentText.substring(0, headEndIdx + "</head>".length)
                    }
                }
            }
            return output.toString(StandardCharsets.UTF_8.name())
        }
    }

    private fun metaContent(doc: Document, cssQuery: String): String? =
        doc.selectFirst(cssQuery)?.attr("content")?.trim()?.takeIf { it.isNotBlank() }

    private fun validatePreviewImage(baseUrl: String, rawImage: String?): String? {
        val resolved = urlSanitizer.resolveAssetUrl(baseUrl, rawImage) ?: return null
        val lower = resolved.lowercase()
        if (lower.endsWith(".svg") || lower.contains("pixel") || lower.contains("1x1")) {
            return null
        }
        return resolved
    }

    private fun resolveFaviconFromDoc(doc: Document, baseUrl: String): String? {
        val appleTouch = doc.selectFirst("link[rel=apple-touch-icon], link[rel=apple-touch-icon-precomposed]")
            ?.attr("href")
        urlSanitizer.resolveAssetUrl(baseUrl, appleTouch)?.let { return it }

        val standardIcon = doc.selectFirst("link[rel*=icon]")?.attr("href")
        return urlSanitizer.resolveAssetUrl(baseUrl, standardIcon)
    }

    private fun defaultFavicon(domain: String?): String? =
        domain?.takeIf { it.isNotBlank() }?.let {
            "https://www.google.com/s2/favicons?domain=$it&sz=128"
        }
}
