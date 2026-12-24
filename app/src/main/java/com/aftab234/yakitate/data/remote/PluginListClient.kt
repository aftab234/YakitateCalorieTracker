package com.aftab234.yakitate.data.remote

import com.aftab234.yakitate.BuildConfig
import com.aftab234.yakitate.domain.wellness.PluginCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Downloads the whole plugin list, only when the user taps "Check for new plugins". It is one file for
 * everyone, so the request can't show which plugin (and so which food goal) someone is interested in.
 */
class PluginListClient(
    private val url: String = DEFAULT_URL,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()
) {
    /** The published file's text, or null when nothing has been published yet. */
    suspend fun fetch(): Result<String?> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder().url(url)
                .header("User-Agent", "YakitateCalorieTracker/${BuildConfig.VERSION_NAME}")
                .header("Accept", "application/json")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (response.code == 404) return@runCatching null
                check(response.isSuccessful) { "HTTP ${response.code}" }
                val body = checkNotNull(response.body) { "Empty reply" }
                check(body.contentLength() <= MAX_BYTES) { "Reply too large" }
                val raw = body.source().let { source ->
                    source.request(MAX_BYTES + 1)
                    check(source.buffer.size <= MAX_BYTES) { "Reply too large" }
                    source.readUtf8()
                }
                PluginCatalog.parsePublished(raw)
                raw
            }
        }
    }

    companion object {
        const val DEFAULT_URL = "https://anunfatediteration.me/yakitate_plugins.json"
        private const val MAX_BYTES = 1_000_000L
    }
}
