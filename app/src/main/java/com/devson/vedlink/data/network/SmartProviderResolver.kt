package com.devson.vedlink.data.network

import android.util.Log
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import javax.inject.Inject
import javax.inject.Singleton

data class PartialOEmbedMetadata(
    val title: String? = null,
    val description: String? = null,
    val previewImageUrl: String? = null,
    val faviconUrl: String? = null
)

/**
 * Tier-1 lightweight oEmbed fast-path resolver, YouTube video ID thumbnail builder,
 * and reliable favicon override registry for anti-bot platforms.
 */
@Singleton
class SmartProviderResolver @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val urlSanitizer: UrlSanitizer
) {
    companion object {
        private const val TAG = "VedLinkMeta"
    }

    /**
     * Returns a reliable direct favicon URL for anti-bot domains without hitting
     * login/redirect walls.
     */
    fun getFaviconOverride(domain: String?): String? {
        val d = domain?.lowercase() ?: return null
        return when {
            d == "instagram.com" || d.endsWith(".instagram.com") || d == "instagr.am" ->
                "https://www.google.com/s2/favicons?domain=instagram.com&sz=128"
            d == "twitter.com" || d.endsWith(".twitter.com") || d == "x.com" || d.endsWith(".x.com") ->
                "https://www.google.com/s2/favicons?domain=x.com&sz=128"
            d == "reddit.com" || d.endsWith(".reddit.com") || d == "redd.it" ->
                "https://www.google.com/s2/favicons?domain=reddit.com&sz=128"
            d == "facebook.com" || d.endsWith(".facebook.com") || d == "fb.com" ->
                "https://www.google.com/s2/favicons?domain=facebook.com&sz=128"
            d == "tiktok.com" || d.endsWith(".tiktok.com") ->
                "https://www.google.com/s2/favicons?domain=tiktok.com&sz=128"
            d == "linkedin.com" || d.endsWith(".linkedin.com") ->
                "https://www.google.com/s2/favicons?domain=linkedin.com&sz=128"
            d == "threads.net" || d.endsWith(".threads.net") ->
                "https://www.google.com/s2/favicons?domain=threads.net&sz=128"
            else -> null
        }
    }

    /**
     * Attempts a lightweight (~2 KB) oEmbed JSON request for supported providers
     * and constructs guaranteed YouTube thumbnails from video IDs.
     */
    suspend fun resolveOEmbed(normalizedUrl: String, domain: String?): PartialOEmbedMetadata? =
        withContext(Dispatchers.IO) {
            val faviconOverride = getFaviconOverride(domain)
            val ytVideoId = extractYouTubeVideoId(normalizedUrl, domain)
            val ytThumb = ytVideoId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }

            val endpoint = buildOEmbedEndpoint(normalizedUrl, domain)
            if (endpoint == null) {
                return@withContext if (faviconOverride != null || ytThumb != null) {
                    PartialOEmbedMetadata(
                        previewImageUrl = ytThumb,
                        faviconUrl = faviconOverride
                    )
                } else {
                    null
                }
            }

            try {
                val request = Request.Builder()
                    .url(endpoint)
                    .header("Accept", "application/json")
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                    )
                    .build()

                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        Log.w(TAG, "oEmbed HTTP ${response.code} for $domain")
                        return@withContext if (faviconOverride != null || ytThumb != null) {
                            PartialOEmbedMetadata(previewImageUrl = ytThumb, faviconUrl = faviconOverride)
                        } else {
                            null
                        }
                    }

                    val body = response.body?.string()?.takeIf { it.isNotBlank() }
                        ?: return@withContext if (faviconOverride != null || ytThumb != null) {
                            PartialOEmbedMetadata(previewImageUrl = ytThumb, faviconUrl = faviconOverride)
                        } else {
                            null
                        }

                    val json = JsonParser.parseString(body).asJsonObject
                    val title = json.get("title")?.takeIf { !it.isJsonNull }?.asString?.trim()
                    val author = json.get("author_name")?.takeIf { !it.isJsonNull }?.asString?.trim()
                    val thumb = json.get("thumbnail_url")?.takeIf { !it.isJsonNull }?.asString?.trim()
                    val resolvedThumb = thumb?.let { urlSanitizer.resolveAssetUrl(normalizedUrl, it) } ?: ytThumb

                    Log.d(TAG, "oEmbed resolved for $domain: title=${title != null}, thumb=${resolvedThumb != null}")
                    PartialOEmbedMetadata(
                        title = title?.takeIf { it.isNotBlank() },
                        description = author?.takeIf { it.isNotBlank() }?.let { "By $it" },
                        previewImageUrl = resolvedThumb,
                        faviconUrl = faviconOverride
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "oEmbed failed for $domain: ${e.message}")
                if (faviconOverride != null || ytThumb != null) {
                    PartialOEmbedMetadata(previewImageUrl = ytThumb, faviconUrl = faviconOverride)
                } else {
                    null
                }
            }
        }

    private fun extractYouTubeVideoId(url: String, domain: String?): String? {
        val d = domain?.lowercase() ?: return null
        if (d != "youtube.com" && !d.endsWith(".youtube.com") && d != "youtu.be") return null

        return try {
            val uri = URI(url)
            val path = uri.path.orEmpty()
            when {
                d == "youtu.be" -> path.trimStart('/').substringBefore('/').takeIf { it.isNotBlank() }
                path.startsWith("/shorts/") -> path.removePrefix("/shorts/").substringBefore('/').takeIf { it.isNotBlank() }
                path.startsWith("/embed/") -> path.removePrefix("/embed/").substringBefore('/').takeIf { it.isNotBlank() }
                else -> uri.rawQuery.orEmpty()
                    .split("&")
                    .firstOrNull { it.startsWith("v=") }
                    ?.substringAfter("v=")
                    ?.takeIf { it.isNotBlank() }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun buildOEmbedEndpoint(url: String, domain: String?): String? {
        val d = domain?.lowercase() ?: return null
        val encoded = URLEncoder.encode(url, StandardCharsets.UTF_8.name())
        return when {
            d == "youtube.com" || d.endsWith(".youtube.com") || d == "youtu.be" ->
                "https://www.youtube.com/oembed?url=$encoded&format=json"
            d == "vimeo.com" || d.endsWith(".vimeo.com") ->
                "https://vimeo.com/api/oembed.json?url=$encoded"
            d == "reddit.com" || d.endsWith(".reddit.com") || d == "redd.it" ->
                "https://www.reddit.com/oembed?url=$encoded"
            d == "open.spotify.com" || d == "spotify.com" ->
                "https://open.spotify.com/oembed?url=$encoded"
            d == "soundcloud.com" || d.endsWith(".soundcloud.com") ->
                "https://soundcloud.com/oembed?format=json&url=$encoded"
            d == "tiktok.com" || d.endsWith(".tiktok.com") ->
                "https://www.tiktok.com/oembed?url=$encoded"
            d == "twitter.com" || d.endsWith(".twitter.com") || d == "x.com" || d.endsWith(".x.com") ->
                "https://publish.twitter.com/oembed?url=$encoded"
            else -> null
        }
    }
}
