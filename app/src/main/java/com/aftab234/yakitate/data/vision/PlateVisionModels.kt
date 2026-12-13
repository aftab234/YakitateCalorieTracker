package com.aftab234.yakitate.data.vision

enum class VisionProviderType(
    val displayName: String,
    val defaultModel: String,
    val requiresAccountId: Boolean,
    val helperHint: String
) {
    OPENROUTER(
        displayName = "OpenRouter (:free)",
        defaultModel = "openrouter/free",
        requiresAccountId = false,
        helperHint = "20 req/min, 50/day free (1,000/day after 10-credit purchase). Can 429 at peak."
    ),
    CLOUDFLARE_WORKERS_AI(
        displayName = "Cloudflare Workers AI",
        defaultModel = "@cf/meta/llama-4-scout-17b-16e-instruct",
        requiresAccountId = true,
        helperHint = "10,000 Neurons/day free (no card). Needs Account ID + API Token."
    ),
    GROQ(
        displayName = "Groq",
        defaultModel = "meta-llama/llama-4-scout-17b-16e-instruct",
        requiresAccountId = false,
        helperHint = "Standing free tier (no card). Fast LPU; check live model catalog if rotated."
    ),
    GEMINI(
        displayName = "Google Gemini API",
        defaultModel = "gemini-2.5-flash-lite",
        requiresAccountId = false,
        helperHint = "OpenAI-compatible endpoint. Note: EEA/Italy apps require paid tier on Gemini."
    );

    fun resolveEndpoint(accountId: String = ""): String = when (this) {
        OPENROUTER -> "https://openrouter.ai/api/v1/chat/completions"
        CLOUDFLARE_WORKERS_AI -> "https://api.cloudflare.com/client/v4/accounts/${accountId.trim()}/ai/v1/chat/completions"
        GROQ -> "https://api.groq.com/openai/v1/chat/completions"
        GEMINI -> "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions"
    }
}

data class ProviderConfig(
    val type: VisionProviderType,
    val enabled: Boolean = false,
    val apiKey: String = "",
    val model: String = type.defaultModel,
    val accountId: String = "",
    val priority: Int = 0
) {
    fun isReady(): Boolean {
        if (!enabled || apiKey.isBlank()) return false
        if (type.requiresAccountId && accountId.isBlank()) return false
        return true
    }
}

data class PlateEstimateItem(
    val name: String,
    val estimatedGrams: Double,
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double
) {
    val totalKcal: Double get() = kcalPer100g * estimatedGrams / 100.0
    val totalProtein: Double get() = proteinPer100g * estimatedGrams / 100.0
    val totalCarbs: Double get() = carbsPer100g * estimatedGrams / 100.0
    val totalFat: Double get() = fatPer100g * estimatedGrams / 100.0
}

data class PlateVisionResult(
    val providerUsed: VisionProviderType,
    val modelUsed: String,
    val items: List<PlateEstimateItem>,
    val fallbackNotes: List<String> = emptyList()
)

interface PlateVisionAnalyzer {
    suspend fun analyzePlateJpeg(
        jpegBytes: ByteArray,
        configs: List<ProviderConfig>
    ): Result<PlateVisionResult>
}
