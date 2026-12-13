package com.aftab234.yakitate.data.remote

import android.content.Context
import com.aftab234.yakitate.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class AppUpdateInfo(
    val version: String,
    val url: String,
    val apkUrl: String,
    val notes: String
)

sealed interface UpdateCheckResult {
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data class UpdateAvailable(val info: AppUpdateInfo) : UpdateCheckResult
    data class Failed(val message: String) : UpdateCheckResult
}

@Serializable
private data class RemoteVersionDto(
    val version: String = "",
    val url: String = "",
    @SerialName("apk_url") val apkUrl: String = "",
    val notes: String = ""
)

class AppUpdateChecker(
    context: Context? = null,
    private val versionUrl: String = DEFAULT_VERSION_URL,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val prefs = context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    suspend fun checkForUpdate(
        localVersion: String = BuildConfig.VERSION_NAME
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(versionUrl)
                .header(
                    "User-Agent",
                    "YakitateCalorieTracker/$localVersion (https://anunfatediteration.me/yakitate_version.json)"
                )
                .header("Accept", "application/json")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext UpdateCheckResult.Failed("HTTP ${response.code}")
                }
                val bodyStr = response.body?.string().orEmpty()
                if (bodyStr.isBlank()) {
                    return@withContext UpdateCheckResult.Failed("Empty response")
                }

                val dto = json.decodeFromString<RemoteVersionDto>(bodyStr)
                val remoteVersion = dto.version.trim().removePrefix("v").removePrefix("V")
                if (remoteVersion.isBlank() || parseVersion(remoteVersion).isEmpty()) {
                    return@withContext UpdateCheckResult.Failed("Invalid remote version")
                }

                if (!isNewerVersion(remoteVersion, localVersion)) {
                    return@withContext UpdateCheckResult.UpToDate(cleanVersionLabel(localVersion))
                }

                val safeReleaseUrl = sanitizeHttpsUrl(dto.url, DEFAULT_FALLBACK_URL)
                val safeApkUrl = sanitizeHttpsUrl(dto.apkUrl, safeReleaseUrl)
                UpdateCheckResult.UpdateAvailable(
                    AppUpdateInfo(
                        version = remoteVersion,
                        url = safeReleaseUrl,
                        apkUrl = safeApkUrl,
                        notes = dto.notes.trim()
                    )
                )
            }
        } catch (err: Exception) {
            UpdateCheckResult.Failed(err.message ?: "Network unavailable")
        }
    }

    fun getSkippedVersion(): String =
        prefs?.getString(KEY_SKIPPED_VERSION, "").orEmpty()

    fun setSkippedVersion(version: String) {
        prefs?.edit()?.putString(KEY_SKIPPED_VERSION, version.trim())?.apply()
    }

    companion object {
        const val DEFAULT_VERSION_URL = "https://anunfatediteration.me/yakitate_version.json"
        const val DEFAULT_FALLBACK_URL = "https://github.com/aftab234/YakitateCalorieTracker/releases/latest"

        private const val PREFS_NAME = "yakitate_update_prefs"
        private const val KEY_SKIPPED_VERSION = "skipped_update_version"

        fun cleanVersionLabel(versionStr: String): String =
            versionStr.trim().removePrefix("v").removePrefix("V").substringBefore("-")

        fun parseVersion(versionStr: String): List<Int> {
            val cleaned = cleanVersionLabel(versionStr)
            if (cleaned.isBlank()) return emptyList()
            val matches = Regex("""\d+""").findAll(cleaned)
                .take(4)
                .mapNotNull { it.value.toIntOrNull() }
                .toList()
            return matches
        }

        fun isNewerVersion(remote: String, local: String): Boolean {
            val r = parseVersion(remote)
            val l = parseVersion(local)
            if (r.isEmpty() || l.isEmpty()) return false
            val maxLen = maxOf(r.size, l.size)
            for (i in 0 until maxLen) {
                val rv = r.getOrElse(i) { 0 }
                val lv = l.getOrElse(i) { 0 }
                if (rv != lv) return rv > lv
            }
            return false
        }

        fun sanitizeHttpsUrl(raw: String?, fallback: String = DEFAULT_FALLBACK_URL): String {
            val candidate = raw?.trim().orEmpty()
            return if (candidate.startsWith("https://")) candidate else fallback
        }
    }
}
