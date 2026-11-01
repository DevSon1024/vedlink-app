package com.devson.vedlink.data.network.health

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class LinkHealthResult(
    val status: String, // "OK", "REDIRECTED", "BROKEN"
    val statusCode: Int?,
    val redirectUrl: String?,
    val checkedAt: Long = System.currentTimeMillis(),
    val errorMessage: String? = null
)

@Singleton
class LinkHealthChecker @Inject constructor() {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .followRedirects(false) // detect redirects manually
        .build()

    suspend fun checkHealth(url: String): LinkHealthResult = withContext(Dispatchers.IO) {
        val checkedAt = System.currentTimeMillis()
        try {
            // Attempt 1: HEAD request
            val headRequest = Request.Builder()
                .url(url)
                .head()
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36 VedLink/2.0"
                )
                .build()

            val headResponse = try {
                httpClient.newCall(headRequest).execute()
            } catch (e: Exception) {
                null
            }

            if (headResponse != null) {
                val code = headResponse.code
                val redirectLocation = headResponse.header("Location")
                headResponse.close()

                if (code in 200..299) {
                    return@withContext LinkHealthResult(
                        status = "OK",
                        statusCode = code,
                        redirectUrl = null,
                        checkedAt = checkedAt
                    )
                } else if (code in 300..399) {
                    return@withContext LinkHealthResult(
                        status = "REDIRECTED",
                        statusCode = code,
                        redirectUrl = redirectLocation,
                        checkedAt = checkedAt
                    )
                } else if (code != 405 && code != 403) {
                    // Definite failure
                    return@withContext LinkHealthResult(
                        status = "BROKEN",
                        statusCode = code,
                        redirectUrl = null,
                        checkedAt = checkedAt,
                        errorMessage = "HTTP $code"
                    )
                }
            }

            // Fallback: GET request with Range header (minimal download)
            val getRequest = Request.Builder()
                .url(url)
                .get()
                .header("Range", "bytes=0-1024")
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36 VedLink/2.0"
                )
                .build()

            val getResponse = httpClient.newCall(getRequest).execute()
            val getCode = getResponse.code
            val redirectLoc = getResponse.header("Location")
            getResponse.close()

            when (getCode) {
                in 200..299, 206 -> LinkHealthResult(
                    status = "OK",
                    statusCode = getCode,
                    redirectUrl = null,
                    checkedAt = checkedAt
                )
                in 300..399 -> LinkHealthResult(
                    status = "REDIRECTED",
                    statusCode = getCode,
                    redirectUrl = redirectLoc,
                    checkedAt = checkedAt
                )
                else -> LinkHealthResult(
                    status = "BROKEN",
                    statusCode = getCode,
                    redirectUrl = null,
                    checkedAt = checkedAt,
                    errorMessage = "HTTP $getCode"
                )
            }
        } catch (e: Exception) {
            LinkHealthResult(
                status = "BROKEN",
                statusCode = null,
                redirectUrl = null,
                checkedAt = checkedAt,
                errorMessage = e.message ?: "Connection failed"
            )
        }
    }
}
