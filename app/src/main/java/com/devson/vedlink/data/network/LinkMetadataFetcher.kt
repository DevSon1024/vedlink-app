package com.devson.vedlink.data.network

import android.util.Log
import android.util.LruCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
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

private data class FetchedHead(
    val html: String,
    val finalUrl: String,
    val statusCode: Int
)

/**
 * Multi-tier link metadata fetcher with 25-item LruCache, oEmbed fast-path,
 * 512 KB / </head> charStream streaming, and crawler User-Agent fallback.
 */
@Singleton
class LinkMetadataFetcher @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val urlSanitizer: UrlSanitizer,
    private val smartProviderResolver: SmartProviderResolver
) {
    companion object {
        private const val TAG = "VedLinkMeta"
        private const val CACHE_SIZE = 25
        private const val MAX_HEAD_CHARS = 512 * 1024
        private const val CHUNK_SIZE = 4096
        private const val MOBILE_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
        private const val CRAWLER_USER_AGENT =
            "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)"
    }

    private val cache = LruCache<String, LinkMetadata>(CACHE_SIZE)

    suspend fun fetch(rawUrl: String, forceRefresh: Boolean = false): LinkMetadata =
        withContext(Dispatchers.IO) {
            val normalizedUrl = urlSanitizer.sanitize(rawUrl) ?: rawUrl.trim()
            val domain = urlSanitizer.extractDomain(normalizedUrl)

            if (!forceRefresh) {
                cache.get(normalizedUrl)?.let {
                    Log.d(TAG, "Cache hit for $normalizedUrl")
                    return@withContext it
                }
            }

            // Tier 1: Lightweight oEmbed & YouTube/Instagram fast-path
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

            // Tier 2: Stream HTML <head> with Chrome Mobile User-Agent
            ensureActive()
            var fetched = fetchHeadHtml(normalizedUrl, MOBILE_USER_AGENT)
            var doc = fetched?.html?.takeIf { it.isNotBlank() }?.let {
                Jsoup.parse(it, fetched?.finalUrl ?: normalizedUrl)
            }

            val hasOgTitle = doc != null && !metaContent(doc, "meta[property=og:title]").isNullOrBlank()
            val hasOgImage = doc != null && !metaContent(doc, "meta[property=og:image]").isNullOrBlank()

            // Tier 2b: Retry ONCE with crawler User-Agent if blocked (403/429) or missing OG tags
            val shouldRetryCrawler = fetched == null ||
                fetched.statusCode == 403 ||
                fetched.statusCode == 429 ||
                (!hasOgTitle && !hasOgImage)

            if (shouldRetryCrawler) {
                ensureActive()
                Log.d(TAG, "Retrying with crawler UA for $normalizedUrl (status=${fetched?.statusCode})")
                val crawlerFetched = fetchHeadHtml(normalizedUrl, CRAWLER_USER_AGENT)
                if (crawlerFetched != null && crawlerFetched.html.isNotBlank()) {
                    val crawlerDoc = Jsoup.parse(crawlerFetched.html, crawlerFetched.finalUrl)
                    val crawlerHasOg = !metaContent(crawlerDoc, "meta[property=og:title]").isNullOrBlank() ||
                        !metaContent(crawlerDoc, "meta[property=og:image]").isNullOrBlank()
                    if (doc == null || crawlerHasOg) {
                        fetched = crawlerFetched
                        doc = crawlerDoc
                    }
                }
            }

            if (doc == null) {
                Log.w(TAG, "HTML fetch yielded no document for $normalizedUrl")
                val fallback = LinkMetadata(
                    normalizedUrl = normalizedUrl,
                    title = oEmbed?.title ?: domain ?: normalizedUrl,
                    description = oEmbed?.description,
                    domain = domain,
                    previewImageUrl = oEmbed?.previewImageUrl,
                    faviconUrl = oEmbed?.faviconUrl
                        ?: smartProviderResolver.getFaviconOverride(domain)
                        ?: defaultFavicon(domain),
                    isSuccess = oEmbed?.title != null || oEmbed?.previewImageUrl != null
                )
                if (fallback.isSuccess) cache.put(normalizedUrl, fallback)
                return@withContext fallback
            }

            val baseUrl = fetched?.finalUrl ?: normalizedUrl
            val finalDomain = urlSanitizer.extractDomain(baseUrl) ?: domain

            val title = oEmbed?.title
                ?: metaContent(doc, "meta[property=og:title]")
                ?: metaContent(doc, "meta[name=twitter:title]")
                ?: doc.title().trim().takeIf { it.isNotBlank() }
                ?: doc.selectFirst("h1")?.text()?.trim()?.takeIf { it.isNotBlank() }
                ?: finalDomain

            val description = oEmbed?.description
                ?: metaContent(doc, "meta[property=og:description]")
                ?: metaContent(doc, "meta[name=twitter:description]")
                ?: metaContent(doc, "meta[name=description]")

            val rawImage = oEmbed?.previewImageUrl
                ?: metaAbsUrl(doc, "meta[property=og:image:secure_url]", "content")
                ?: metaAbsUrl(doc, "meta[property=og:image]", "content")
                ?: metaAbsUrl(doc, "meta[name=twitter:image]", "content")
                ?: metaAbsUrl(doc, "meta[name=twitter:image:src]", "content")
                ?: metaAbsUrl(doc, "link[rel=image_src]", "href")

            val previewImageUrl = validatePreviewImage(baseUrl, rawImage)

            val faviconUrl = smartProviderResolver.getFaviconOverride(finalDomain)
                ?: oEmbed?.faviconUrl
                ?: resolveFaviconFromDoc(doc, baseUrl)
                ?: defaultFavicon(finalDomain)

            val metadata = LinkMetadata(
                normalizedUrl = normalizedUrl,
                title = title,
                description = description,
                domain = finalDomain,
                previewImageUrl = previewImageUrl,
                faviconUrl = faviconUrl,
                isSuccess = !title.isNullOrBlank()
            )
            Log.d(
                TAG,
                "Parsed $finalDomain: title=${!title.isNullOrBlank()}, img=${!previewImageUrl.isNullOrBlank()}, fav=${!faviconUrl.isNullOrBlank()}"
            )
            cache.put(normalizedUrl, metadata)
            metadata
        }

    private fun fetchHeadHtml(url: String, userAgent: String): FetchedHead? {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                val finalUrl = response.request.url.toString()
                if (!response.isSuccessful) {
                    Log.w(TAG, "HTTP ${response.code} for $url (UA=${userAgent.take(18)})")
                    return FetchedHead("", finalUrl, response.code)
                }

                val contentType = response.header("Content-Type").orEmpty()
                if (contentType.isNotBlank() &&
                    !contentType.contains("html", ignoreCase = true) &&
                    !contentType.contains("xml", ignoreCase = true)
                ) {
                    Log.w(TAG, "Skipping non-HTML Content-Type ($contentType) for $url")
                    return null
                }

                val reader = response.body?.charStream() ?: return null
                val buffer = CharArray(CHUNK_SIZE)
                val sb = StringBuilder(16_384)

                reader.use { input ->
                    while (sb.length < MAX_HEAD_CHARS) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        val allowed = minOf(read, MAX_HEAD_CHARS - sb.length)
                        sb.append(buffer, 0, allowed)

                        val headEndIdx = sb.indexOf("</head>", ignoreCase = true)
                        if (headEndIdx != -1) {
                            return FetchedHead(
                                html = sb.substring(0, headEndIdx + "</head>".length),
                                finalUrl = finalUrl,
                                statusCode = response.code
                            )
                        }
                    }
                }
                FetchedHead(
                    html = sb.toString(),
                    finalUrl = finalUrl,
                    statusCode = response.code
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Network error for $url: ${e.message}")
            null
        }
    }

    private fun metaContent(doc: Document, cssQuery: String): String? =
        doc.selectFirst(cssQuery)?.attr("content")?.trim()?.takeIf { it.isNotBlank() }

    private fun metaAbsUrl(doc: Document, cssQuery: String, attr: String): String? {
        val el = doc.selectFirst(cssQuery) ?: return null
        val abs = el.absUrl(attr).trim()
        return abs.ifBlank { el.attr(attr).trim() }.takeIf { it.isNotBlank() }
    }

    private fun validatePreviewImage(baseUrl: String, rawImage: String?): String? {
        val resolved = urlSanitizer.resolveAssetUrl(baseUrl, rawImage) ?: return null
        val lower = resolved.lowercase()
        if (lower.endsWith(".svg") || lower.contains("1x1") || lower.contains("pixel")) {
            return null
        }
        return resolved
    }

    private fun resolveFaviconFromDoc(doc: Document, baseUrl: String): String? {
        val appleTouch = metaAbsUrl(doc, "link[rel=apple-touch-icon], link[rel=apple-touch-icon-precomposed]", "href")
        urlSanitizer.resolveAssetUrl(baseUrl, appleTouch)?.let { return it }

        val standardIcon = metaAbsUrl(doc, "link[rel~=icon]", "href")
        return urlSanitizer.resolveAssetUrl(baseUrl, standardIcon)
    }

    private fun defaultFavicon(domain: String?): String? =
        domain?.takeIf { it.isNotBlank() }?.let {
            "https://www.google.com/s2/favicons?domain=$it&sz=128"
        }
}
