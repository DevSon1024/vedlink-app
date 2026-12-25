package com.devson.vedlink.data.network

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pure URL normalization, tracking-parameter stripping, domain extraction,
 * relative asset resolution, and text-block URL extraction.
 */
@Singleton
class UrlSanitizer @Inject constructor() {

    private val trackingParams = setOf(
        "fbclid", "gclid", "igshid", "si", "ref", "mc_cid", "mc_eid"
    )

    private val urlRegex = Regex(
        """(https?://[^\s<>"'\)\]]+|(?:[a-zA-Z0-9-]+\.)+[a-zA-Z]{2,}(?:/[^\s<>"'\)\]]*)?)""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Extracts the first valid HTTP/HTTPS URL from an arbitrary text block.
     */
    fun extractFirstUrl(text: String?): String? {
        if (text.isNullOrBlank()) return null
        val match = urlRegex.find(text.trim())?.value ?: return null
        val cleaned = match.trimEnd('.', ',', ';', ')', ']', '"', '\'')
        return sanitize(cleaned)
    }

    /**
     * Normalizes scheme (defaults to https://), trims whitespace, strips tracking
     * parameters, and validates the host. Returns null if invalid.
     */
    fun sanitize(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val withScheme = when {
            trimmed.startsWith("http://", ignoreCase = true) -> trimmed
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.contains("://") -> return null
            else -> "https://$trimmed"
        }

        return try {
            val uri = URI(withScheme)
            val host = uri.host?.lowercase()?.takeIf { it.isNotBlank() && it.contains('.') } ?: return null
            val scheme = uri.scheme?.lowercase() ?: "https"
            val portPart = if (uri.port != -1 && uri.port != 80 && uri.port != 443) ":${uri.port}" else ""
            val path = uri.rawPath.orEmpty().let { p ->
                if (p.length > 1 && p.endsWith("/")) p.dropLast(1) else p
            }
            val cleanedQuery = stripTrackingQuery(uri.rawQuery)
            val queryPart = if (cleanedQuery.isNullOrBlank()) "" else "?$cleanedQuery"
            "$scheme://$host$portPart$path$queryPart"
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Normalizes a URL for deduplication, falling back to trimmed input if parsing fails.
     */
    fun normalize(rawUrl: String): String = sanitize(rawUrl) ?: rawUrl.trim()

    /**
     * Extracts a clean display domain (stripping leading "www.").
     */
    fun extractDomain(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return try {
            val uri = URI(sanitize(url) ?: url.trim())
            uri.host?.lowercase()?.removePrefix("www.")?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Resolves relative asset URLs ("//...", "/path", "asset.png") against [baseUrl].
     * Rejects data: URIs and blank strings.
     */
    fun resolveAssetUrl(baseUrl: String, rawAssetUrl: String?): String? {
        val candidate = rawAssetUrl?.trim()?.takeIf { it.isNotBlank() } ?: return null
        if (candidate.startsWith("data:", ignoreCase = true)) return null
        if (candidate.startsWith("javascript:", ignoreCase = true)) return null

        return try {
            val base = URI(sanitize(baseUrl) ?: baseUrl)
            val resolved = when {
                candidate.startsWith("//") -> "${base.scheme ?: "https"}:$candidate"
                candidate.startsWith("http://", ignoreCase = true) ||
                    candidate.startsWith("https://", ignoreCase = true) -> candidate
                else -> base.resolve(candidate).toString()
            }
            if (resolved.startsWith("http://", ignoreCase = true) ||
                resolved.startsWith("https://", ignoreCase = true)
            ) {
                resolved
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun stripTrackingQuery(rawQuery: String?): String? {
        if (rawQuery.isNullOrBlank()) return null
        val kept = rawQuery.split("&")
            .filter { it.isNotBlank() }
            .mapNotNull { pair ->
                val idx = pair.indexOf('=')
                val rawKey = if (idx >= 0) pair.substring(0, idx) else pair
                val key = URLDecoder.decode(rawKey, StandardCharsets.UTF_8.name()).lowercase()
                if (key.startsWith("utm_") || key in trackingParams) {
                    null
                } else {
                    if (idx >= 0) {
                        val rawVal = pair.substring(idx + 1)
                        "${URLEncoder.encode(key, StandardCharsets.UTF_8.name())}=$rawVal"
                    } else {
                        rawKey
                    }
                }
            }
        return if (kept.isEmpty()) null else kept.joinToString("&")
    }
}
