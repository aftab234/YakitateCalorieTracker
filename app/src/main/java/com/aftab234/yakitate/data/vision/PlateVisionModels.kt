package com.aftab234.yakitate.data.vision

import com.aftab234.yakitate.domain.nutrition.NutrientCatalog
import com.aftab234.yakitate.domain.nutrition.NutrientKnowledge
import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.domain.nutrition.ExtrapolationProposal
import com.aftab234.yakitate.domain.nutrition.MajorNutrientKey
import com.aftab234.yakitate.domain.nutrition.MajorNutrientsPer100g
import com.aftab234.yakitate.domain.ocr.ParsedNutritionLabel
import com.aftab234.yakitate.domain.wellness.DishGuess
import com.aftab234.yakitate.domain.wellness.MensaTrayGuess

data class VisionModelPreset(
    val id: String,
    val label: String
)

enum class VisionProviderType(
    val displayName: String,
    val defaultModel: String,
    val requiresAccountId: Boolean,
    val helperHint: String,
    val presetModels: List<VisionModelPreset>
) {
    OPENROUTER(
        displayName = "OpenRouter (:free)",
        defaultModel = "google/gemma-4-31b-it:free",
        requiresAccountId = false,
        helperHint = "20 req/min, 50/day free (1,000/day after 10-credit purchase). Can 429 at peak.",
        presetModels = listOf(
            VisionModelPreset("google/gemma-4-31b-it:free", "Gemma 4 31B (:free • Vision)"),
            VisionModelPreset("google/gemma-4-26b-a4b-it:free", "Gemma 4 26B MoE (:free • Fast Vision)"),
            VisionModelPreset("nvidia/nemotron-3.5-super-vl:free", "Nemotron 3.5 Super VL (:free • Less 429)"),
            VisionModelPreset("meta/muse-ember-1.1:free", "Muse Ember 1.1 (:free • Multimodal)"),
            VisionModelPreset("nvidia/nemotron-3-nano-omni-30b-a3b-reasoning:free", "Nemotron 3 Nano Omni (:free)"),
            VisionModelPreset("openrouter/free", "Auto Free Router (may route non-vision)"),
            VisionModelPreset("qwen/qwen3-vl-8b-instruct", "Qwen 3 VL 8B (Paid • Low-cost)"),
            VisionModelPreset("qwen/qwen3-vl-30b-a3b-instruct", "Qwen 3 VL 30B MoE (Paid)"),
            VisionModelPreset("qwen/qwen3.8-flash", "Qwen 3.8 Flash (Paid • Multimodal)")
        )
    ),
    CLOUDFLARE_WORKERS_AI(
        displayName = "Cloudflare Workers AI",
        defaultModel = "@cf/meta/llama-4-scout-17b-16e-instruct",
        requiresAccountId = true,
        helperHint = "10,000 Neurons/day free (no card). Needs Account ID + API Token.",
        presetModels = listOf(
            VisionModelPreset("@cf/meta/llama-4-scout-17b-16e-instruct", "Llama 4 Scout 17B (Recommended Vision)"),
            VisionModelPreset("@cf/meta/llama-3.2-11b-vision-instruct", "Llama 3.2 11B Vision"),
            VisionModelPreset("@cf/google/gemma-3-12b-it", "Gemma 3 12B (Multimodal)"),
            VisionModelPreset("@cf/llava-hf/llava-1.5-7b-hf", "LLaVA 1.5 7B (Lightweight)")
        )
    ),
    GROQ(
        displayName = "Groq",
        defaultModel = "meta-llama/llama-4-scout-17b-16e-instruct",
        requiresAccountId = false,
        helperHint = "Standing free tier (no card). Fast LPU; check live model catalog if rotated.",
        presetModels = listOf(
            VisionModelPreset("meta-llama/llama-4-scout-17b-16e-instruct", "Llama 4 Scout 17B (Recommended Vision)"),
            VisionModelPreset("meta-llama/llama-4-maverick-17b-128e-instruct", "Llama 4 Maverick 17B (Higher Accuracy)")
        )
    ),
    GEMINI(
        displayName = "Google Gemini API",
        defaultModel = "gemini-2.5-flash-lite",
        requiresAccountId = false,
        helperHint = "OpenAI-compatible endpoint. Note: EEA/Italy apps require paid tier on Gemini.",
        presetModels = listOf(
            VisionModelPreset("gemini-2.5-flash-lite", "Gemini 2.5 Flash-Lite (Fastest)"),
            VisionModelPreset("gemini-2.5-flash", "Gemini 2.5 Flash (Balanced Vision)"),
            VisionModelPreset("gemini-2.5-pro", "Gemini 2.5 Pro (Highest Accuracy)"),
            VisionModelPreset("gemini-2.0-flash", "Gemini 2.0 Flash (Legacy)")
        )
    );

    fun localizedHint(isItalian: Boolean): String = if (!isItalian) helperHint else when (this) {
        OPENROUTER -> "20 req/min, 50/giorno gratis (1.000/giorno con 10 crediti). Può dare 429 nelle ore di punta."
        CLOUDFLARE_WORKERS_AI -> "10.000 Neurons/giorno gratis (senza carta). Richiede Account ID e API Token."
        GROQ -> "Piano gratuito permanente (senza carta). LPU veloce; verifica il catalogo se il modello cambia."
        GEMINI -> "Endpoint compatibile OpenAI. Nota: nello SEE/Italia richiede piano a pagamento."
    }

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
    val fatPer100g: Double,
    val fiberPer100g: Double = 0.0,
    val sodiumMgPer100g: Double = 0.0,
    val sugarsPer100g: Double = 0.0,
    val saturatedFatPer100g: Double = 0.0,
    val caffeineMgPer100g: Double = 0.0,
    val unit: String = "g",
    /** Sugars / saturated fat / sodium the AI explicitly gave as 0, rather than leaving out. */
    val knownZeroKeys: Set<String> = emptySet(),
    val sugarsKnown: Boolean = false,
    val saturatedFatKnown: Boolean = false,
    val sodiumKnown: Boolean = false
) {
    val knownZerosJson: String
        get() {
            val base = NutrientKnowledge.withKnownZeros(emptyMap(), knownZeroKeys)
            return if (totalCaffeineMg > 0.0) {
                NutrientCatalog.encodeNutrientMap(base + ("caffeine_mg" to totalCaffeineMg))
            } else {
                NutrientCatalog.encodeNutrientMap(base)
            }
        }

    val totalKcal: Double get() = kcalPer100g * estimatedGrams / 100.0
    val totalProtein: Double get() = proteinPer100g * estimatedGrams / 100.0
    val totalCarbs: Double get() = carbsPer100g * estimatedGrams / 100.0
    val totalFat: Double get() = fatPer100g * estimatedGrams / 100.0
    val totalFiber: Double get() = fiberPer100g * estimatedGrams / 100.0
    val totalSodiumMg: Double get() = sodiumMgPer100g * estimatedGrams / 100.0
    val totalSugars: Double get() = sugarsPer100g * estimatedGrams / 100.0
    val totalSaturatedFat: Double get() = saturatedFatPer100g * estimatedGrams / 100.0
    val totalCaffeineMg: Double get() = caffeineMgPer100g * estimatedGrams / 100.0
}

data class PlateVisionResult(
    val providerUsed: VisionProviderType,
    val modelUsed: String,
    val items: List<PlateEstimateItem>,
    val fallbackNotes: List<String> = emptyList(),
    val userNote: String = "",
    val crossCheckResult: PlateVisionResult? = null
)

data class SkillAssistantReply(
    val content: String,
    val providerUsed: VisionProviderType,
    val modelUsed: String
)

/** A nutrition label read by a vision AI. */
data class AiLabelReading(
    val label: ParsedNutritionLabel,
    val providerUsed: VisionProviderType,
    val modelUsed: String
)

interface PlateVisionAnalyzer {
    suspend fun analyzePlateJpeg(
        jpegBytes: ByteArray,
        configs: List<ProviderConfig>,
        userNote: String = "",
        dualCrossCheck: Boolean = false
    ): Result<PlateVisionResult>

    suspend fun analyzeMealDescription(
        description: String,
        configs: List<ProviderConfig>
    ): Result<PlateVisionResult>

    /**
     * Half-way accuracy check: [jpegBytes] shows the meal about half eaten, so its inside is visible.
     * Re-estimates the whole original portion of [firstEstimate]. With [singleDish] it answers with
     * one item; otherwise the same items plus any hidden ingredients the first estimate missed.
     */
    suspend fun analyzeHalfwayJpeg(
        jpegBytes: ByteArray,
        firstEstimate: List<PlateEstimateItem>,
        singleDish: Boolean,
        userNote: String,
        configs: List<ProviderConfig>
    ): Result<PlateVisionResult> = Result.failure(UnsupportedOperationException("Half-way check is not available"))

    /** Reads the nutrition table in [jpegBytes] with a vision AI, per 100 g. */
    suspend fun readNutritionLabelJpeg(
        jpegBytes: ByteArray,
        configs: List<ProviderConfig>
    ): Result<AiLabelReading> = Result.failure(UnsupportedOperationException("AI label reading is not available"))

    suspend fun extrapolateMissingWithAi(
        foodName: String,
        current: MajorNutrientsPer100g,
        missingKeys: Set<MajorNutrientKey>,
        configs: List<ProviderConfig>
    ): Result<ExtrapolationProposal>

    suspend fun guessMensaTrayFromJpeg(
        jpegBytes: ByteArray,
        mensaFoods: List<FoodItemEntity>,
        configs: List<ProviderConfig>
    ): Result<MensaTrayGuess>

    suspend fun guessMensaTrayFromDescription(
        description: String,
        mensaFoods: List<FoodItemEntity>,
        configs: List<ProviderConfig>
    ): Result<MensaTrayGuess>

    suspend fun runSkillAssistant(
        systemInstructions: String,
        userPrompt: String,
        jpegBytes: ByteArray?,
        configs: List<ProviderConfig>
    ): Result<SkillAssistantReply>

    suspend fun inferDishFromIngredients(
        ingredientsText: String,
        configs: List<ProviderConfig>
    ): Result<List<DishGuess>>
}
