package com.devson.vedlink.data.network

import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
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
 * Lightweight oEmbed fast-path resolver and reliable favicon override registry
 * for known anti-bot platforms.
 */
@Singleton
class SmartProviderResolver @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val urlSanitizer: UrlSanitizer
) {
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
            else -> null
        }
    }

    /**
     * Attempts a lightweight (~2 KB) oEmbed JSON request for supported providers.
     * Returns null if the domain is unsupported or the request fails.
     */
    suspend fun resolveOEmbed(normalizedUrl: String, domain: String?): PartialOEmbedMetadata? =
        withContext(Dispatchers.IO) {
            val endpoint = buildOEmbedEndpoint(normalizedUrl, domain) ?: return@withContext null
            val faviconOverride = getFaviconOverride(domain)

            try {
                val request = Request.Builder()
                    .url(endpoint)
                    .header("Accept", "application/json")
                    .build()

                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext faviconOverride?.let { PartialOEmbedMetadata(faviconUrl = it) }
                    }
                    val body = response.body?.string()?.takeIf { it.isNotBlank() }
                        ?: return@withContext faviconOverride?.let { PartialOEmbedMetadata(faviconUrl = it) }

                    val json = JsonParser.parseString(body).asJsonObject
                    val title = json.get("title")?.takeIf { !it.isJsonNull }?.asString?.trim()
                    val author = json.get("author_name")?.takeIf { !it.isJsonNull }?.asString?.trim()
                    val thumb = json.get("thumbnail_url")?.takeIf { !it.isJsonNull }?.asString?.trim()

                    PartialOEmbedMetadata(
                        title = title?.takeIf { it.isNotBlank() },
                        description = author?.takeIf { it.isNotBlank() }?.let { "By $it" },
                        previewImageUrl = thumb?.let { urlSanitizer.resolveAssetUrl(normalizedUrl, it) },
                        faviconUrl = faviconOverride
                    )
                }
            } catch (_: Exception) {
                faviconOverride?.let { PartialOEmbedMetadata(faviconUrl = it) }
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
            d == "twitter.com" || d.endsWith(".twitter.com") || d == "x.com" || d.endsWith(".x.com") ->
                "https://publish.twitter.com/oembed?url=$encoded"
            else -> null
        }
    }
}
