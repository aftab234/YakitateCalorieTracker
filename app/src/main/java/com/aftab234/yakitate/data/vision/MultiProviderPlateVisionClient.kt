package com.aftab234.yakitate.data.vision

import android.graphics.Bitmap
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

@Serializable
private data class ChatCompletionsResponse(
    val choices: List<ChatChoice> = emptyList()
)

@Serializable
private data class ChatChoice(
    val message: ChatMessage? = null
)

@Serializable
private data class ChatMessage(
    val content: String? = null
)

@Serializable
private data class PlateJsonPayload(
    val items: List<PlateJsonItem> = emptyList()
)

@Serializable
private data class PlateJsonItem(
    val name: String = "",
    @SerialName("estimated_grams") val estimatedGrams: Double = 100.0,
    @SerialName("kcal_per_100g") val kcalPer100g: Double = 0.0,
    @SerialName("protein_per_100g") val proteinPer100g: Double = 0.0,
    @SerialName("carbs_per_100g") val carbsPer100g: Double = 0.0,
    @SerialName("fat_per_100g") val fatPer100g: Double = 0.0,
    // Optional fallback keys if model outputs total plate macros instead of per-100g
    val kcal: Double? = null,
    val protein: Double? = null,
    val carbs: Double? = null,
    val fat: Double? = null
)

/**
 * OpenAI-compatible multimodal plate vision client with automatic fallback across
 * user-configured BYOK providers (e.g. OpenRouter -> Cloudflare Workers AI -> Groq -> Gemini).
 */
class MultiProviderPlateVisionClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .build(),
    private val endpointOverride: ((ProviderConfig) -> String)? = null,
    private val base64Encoder: (ByteArray) -> String = { bytes ->
        Base64.encodeToString(bytes, Base64.NO_WRAP)
    }
) : PlateVisionAnalyzer {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun analyzePlateJpeg(
        jpegBytes: ByteArray,
        configs: List<ProviderConfig>
    ): Result<PlateVisionResult> = withContext(Dispatchers.IO) {
        val ready = configs.filter { it.isReady() }.sortedBy { it.priority }
        if (ready.isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException("No BYOK Vision API provider is enabled and configured in Settings.")
            )
        }

        val dataUri = "data:image/jpeg;base64,${base64Encoder(jpegBytes)}"
        val fallbackNotes = mutableListOf<String>()

        for (config in ready) {
            val endpoint = endpointOverride?.invoke(config)
                ?: config.type.resolveEndpoint(config.accountId)
            val model = config.model.ifBlank { config.type.defaultModel }

            val attempt = runCatching {
                callProvider(endpoint, config, model, dataUri)
            }

            attempt.onSuccess { items ->
                if (items.isNotEmpty()) {
                    return@withContext Result.success(
                        PlateVisionResult(
                            providerUsed = config.type,
                            modelUsed = model,
                            items = items,
                            fallbackNotes = fallbackNotes
                        )
                    )
                } else {
                    fallbackNotes.add("${config.type.displayName}: returned empty item list")
                }
            }.onFailure { err ->
                fallbackNotes.add("${config.type.displayName}: ${err.message ?: "error"}")
            }
        }

        Result.failure(
            IllegalStateException(
                "All configured vision providers failed:\n" + fallbackNotes.joinToString("\n")
            )
        )
    }

    private fun callProvider(
        endpoint: String,
        config: ProviderConfig,
        model: String,
        dataUri: String
    ): List<PlateEstimateItem> {
        val prompt = """
            Identify all visible foods/ingredients on this plate and estimate gram weights and nutrition per 100g.
            Return ONLY valid JSON matching this exact schema without any prose:
            {"items":[{"name":"string","estimated_grams":150,"kcal_per_100g":165,"protein_per_100g":31,"carbs_per_100g":0,"fat_per_100g":3.6}]}
        """.trimIndent()

        val payload = buildRequestJson(model, prompt, dataUri)
        val reqBuilder = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer ${config.apiKey.trim()}")
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))

        if (config.type == VisionProviderType.OPENROUTER) {
            reqBuilder.header("HTTP-Referer", "https://github.com/aftab234/YakitateCalorieTracker")
            reqBuilder.header("X-Title", "Yakitate Calorie Tracker")
        }

        httpClient.newCall(reqBuilder.build()).execute().use { response ->
            val bodyStr = response.body?.string().orEmpty()
            if (response.code == 429) {
                error("HTTP 429 rate-limited")
            }
            if (!response.isSuccessful) {
                error("HTTP ${response.code}: ${bodyStr.take(180)}")
            }

            val parsed = json.decodeFromString<ChatCompletionsResponse>(bodyStr)
            val content = parsed.choices.firstOrNull()?.message?.content
                ?.takeIf { it.isNotBlank() }
                ?: error("Empty model response")

            return parseItemsJson(content)
        }
    }

    internal fun parseItemsJson(rawContent: String): List<PlateEstimateItem> {
        val cleaned = extractJsonObject(rawContent)
        val payload = json.decodeFromString<PlateJsonPayload>(cleaned)
        return payload.items.mapNotNull { item ->
            val name = item.name.trim()
            if (name.isEmpty()) return@mapNotNull null
            val grams = item.estimatedGrams.coerceAtLeast(1.0)
            val kcal100 = if (item.kcalPer100g > 0.0 || item.kcal == null) {
                item.kcalPer100g
            } else {
                item.kcal * 100.0 / grams
            }
            val protein100 = if (item.proteinPer100g > 0.0 || item.protein == null) {
                item.proteinPer100g
            } else {
                item.protein * 100.0 / grams
            }
            val carbs100 = if (item.carbsPer100g > 0.0 || item.carbs == null) {
                item.carbsPer100g
            } else {
                item.carbs * 100.0 / grams
            }
            val fat100 = if (item.fatPer100g > 0.0 || item.fat == null) {
                item.fatPer100g
            } else {
                item.fat * 100.0 / grams
            }
            PlateEstimateItem(
                name = name,
                estimatedGrams = grams,
                kcalPer100g = kcal100.coerceAtLeast(0.0),
                proteinPer100g = protein100.coerceAtLeast(0.0),
                carbsPer100g = carbs100.coerceAtLeast(0.0),
                fatPer100g = fat100.coerceAtLeast(0.0)
            )
        }
    }

    private fun extractJsonObject(raw: String): String {
        val trimmed = raw.trim()
        val fenceMatch = Regex("""```(?:json)?\s*(\{[\s\S]*?\})\s*```""", RegexOption.IGNORE_CASE)
            .find(trimmed)
        if (fenceMatch != null) return fenceMatch.groupValues[1]

        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start >= 0 && end > start) {
            return trimmed.substring(start, end + 1)
        }
        return trimmed
    }

    private fun buildRequestJson(model: String, prompt: String, dataUri: String): String {
        val escapedModel = jsonString(model)
        val escapedPrompt = jsonString(prompt)
        val escapedUrl = jsonString(dataUri)
        return """
            {
              "model": $escapedModel,
              "temperature": 0.2,
              "max_tokens": 700,
              "messages": [
                {
                  "role": "user",
                  "content": [
                    {"type": "text", "text": $escapedPrompt},
                    {"type": "image_url", "image_url": {"url": $escapedUrl}}
                  ]
                }
              ]
            }
        """.trimIndent()
    }

    private fun jsonString(s: String): String {
        val sb = StringBuilder(s.length + 16)
        sb.append('"')
        for (ch in s) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> sb.append(ch)
            }
        }
        sb.append('"')
        return sb.toString()
    }

    companion object {
        fun compressBitmapForVision(bitmap: Bitmap, maxEdgePx: Int = 1024, quality: Int = 82): ByteArray {
            val width = bitmap.width
            val height = bitmap.height
            val maxDim = maxOf(width, height)
            val scaled = if (maxDim > maxEdgePx) {
                val scale = maxEdgePx.toFloat() / maxDim.toFloat()
                Bitmap.createScaledBitmap(
                    bitmap,
                    (width * scale).toInt().coerceAtLeast(1),
                    (height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                bitmap
            }
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            if (scaled !== bitmap) {
                scaled.recycle()
            }
            return out.toByteArray()
        }
    }
}
