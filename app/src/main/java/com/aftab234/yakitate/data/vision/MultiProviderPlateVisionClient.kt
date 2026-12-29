package com.aftab234.yakitate.data.vision

import android.graphics.Bitmap
import android.util.Base64
import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.domain.nutrition.ExtrapolatedField
import com.aftab234.yakitate.domain.nutrition.ExtrapolationProposal
import com.aftab234.yakitate.domain.nutrition.MajorNutrientKey
import com.aftab234.yakitate.domain.nutrition.MajorNutrientsPer100g
import com.aftab234.yakitate.domain.nutrition.MeasurementUnit
import com.aftab234.yakitate.domain.nutrition.NutrientCatalog
import com.aftab234.yakitate.domain.nutrition.NutrientKnowledge
import com.aftab234.yakitate.domain.ocr.AiLabelReader
import com.aftab234.yakitate.domain.wellness.AiSkillParser
import com.aftab234.yakitate.domain.wellness.DishGuess
import com.aftab234.yakitate.domain.wellness.DishInferenceEngine
import com.aftab234.yakitate.domain.wellness.MensaTrayGuess
import com.aftab234.yakitate.domain.wellness.MensaTrayMatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

@Serializable
private data class ChatCompletionsResponse(
    val model: String? = null,
    val choices: List<ChatChoice> = emptyList()
)

@Serializable
private data class ChatChoice(
    val message: ChatMessage? = null
)

@Serializable
private data class ChatMessage(
    val content: JsonElement? = null,
    val reasoning: String? = null
)

private data class ProviderCallOutcome(
    val actualModel: String,
    val items: List<PlateEstimateItem>,
    val rawPreview: String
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
    },
    /** Wait before the one retry of a provider's temporary 502/503/504. */
    private val transientRetryDelayMs: Long = 1500L
) : PlateVisionAnalyzer {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun analyzePlateJpeg(
        jpegBytes: ByteArray,
        configs: List<ProviderConfig>,
        userNote: String,
        dualCrossCheck: Boolean
    ): Result<PlateVisionResult> = withContext(Dispatchers.IO) {
        val dataUri = "data:image/jpeg;base64,${base64Encoder(jpegBytes)}"
        val cleanNote = userNote.trim()

        if (cleanNote.isNotEmpty() && !dualCrossCheck) {
            val escapedNote = cleanNote.replace("\"", "'")
            val combinedPrompt = """
                Identify all visible foods/ingredients on this plate and estimate realistic gram/ml amounts and nutrition per 100g (or 100ml for drinks) including fiber, sugars, saturated fat, sodium, and optional caffeine_mg_per_100g for coffee/tea/cola/energy drinks. Use "unit":"ml" for drinks/liquids and "unit":"g" otherwise. Use 0 only when genuinely zero; omit or set null if unknown.
                The user also described this meal in words: "$escapedNote".
                Use the text description for dish identity, hidden oils/ghee/sauces, or ingredients not clearly visible, and use the photo to judge portion sizes.
                Return ONLY valid JSON matching this exact schema without any prose:
                {"items":[{"name":"string","estimated_grams":150,"unit":"g","kcal_per_100g":165,"protein_per_100g":18,"carbs_per_100g":12,"fat_per_100g":5.2,"fiber_per_100g":2.1,"sugars_per_100g":2.5,"saturated_fat_per_100g":1.4,"sodium_mg_per_100g":290,"caffeine_mg_per_100g":null}]}
            """.trimIndent()
            return@withContext runWithFallback(configs) { model ->
                buildRequestJson(model, combinedPrompt, dataUri)
            }.map { it.copy(userNote = cleanNote) }
        }

        val photoOnlyPrompt = """
            Identify all visible foods/ingredients on this plate and estimate gram/ml amounts and nutrition per 100g (or 100ml for drinks) including fiber, sugars, saturated fat, sodium, and optional caffeine_mg_per_100g for coffee/tea/cola/energy drinks. Use "unit":"ml" for drinks/liquids and "unit":"g" otherwise. Use 0 only when genuinely zero; omit or set null if unknown.
            Return ONLY valid JSON matching this exact schema without any prose:
            {"items":[{"name":"string","estimated_grams":150,"unit":"g","kcal_per_100g":165,"protein_per_100g":18,"carbs_per_100g":12,"fat_per_100g":5.2,"fiber_per_100g":2.1,"sugars_per_100g":2.5,"saturated_fat_per_100g":1.4,"sodium_mg_per_100g":290,"caffeine_mg_per_100g":null}]}
        """.trimIndent()
        val photoResult = runWithFallback(configs) { model ->
            buildRequestJson(model, photoOnlyPrompt, dataUri)
        }
        if (cleanNote.isEmpty() || photoResult.isFailure) {
            return@withContext photoResult.map { it.copy(userNote = cleanNote) }
        }

        val textResult = analyzeMealDescription(cleanNote, configs)
        val photo = photoResult.getOrThrow()
        val enriched = textResult.fold(
            onSuccess = { secondary ->
                photo.copy(userNote = cleanNote, crossCheckResult = secondary)
            },
            onFailure = { err ->
                photo.copy(
                    userNote = cleanNote,
                    fallbackNotes = photo.fallbackNotes + "Text cross-check skipped: ${err.message}"
                )
            }
        )
        return@withContext Result.success(enriched)
    }

    override suspend fun analyzeHalfwayJpeg(
        jpegBytes: ByteArray,
        firstEstimate: List<PlateEstimateItem>,
        singleDish: Boolean,
        userNote: String,
        configs: List<ProviderConfig>
    ): Result<PlateVisionResult> = withContext(Dispatchers.IO) {
        if (firstEstimate.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Nothing to check."))
        }
        val dataUri = "data:image/jpeg;base64,${base64Encoder(jpegBytes)}"
        val cleanNote = userNote.trim().replace("\"", "'")
        val prompt = buildString {
            appendLine("This photo shows a meal that is now about HALF EATEN, so its inside is visible: fillings, layers, sauces, oil or butter, and how dense it is.")
            appendLine("Before eating, it was estimated from a photo of the full plate as:")
            firstEstimate.forEachIndexed { i, item ->
                appendLine(
                    "${i + 1}. ${item.name}: ${item.estimatedGrams.roundToInt()} g, ${item.totalKcal.roundToInt()} kcal " +
                        "(${item.kcalPer100g.roundToInt()} kcal per 100 g)"
                )
            }
            appendLine("Re-estimate the WHOLE ORIGINAL portion as it was before eating, not just what is left on the plate. Correct the grams and the nutrition per 100 g using what the inside now shows.")
            if (singleDish) {
                appendLine("Return exactly ONE item: the whole dish, including any filling, sauce or oil inside it.")
            } else {
                appendLine("Return the same items first, in the same order and with the same names. Then add any hidden ingredients the first estimate missed (for example oil, butter, cheese or a filling), each as an extra item.")
            }
            if (cleanNote.isNotEmpty()) {
                appendLine("The user describes what they see inside: \"$cleanNote\".")
            }
            appendLine("Use \"unit\":\"ml\" for drinks/liquids and \"unit\":\"g\" otherwise. Use 0 only when genuinely zero; omit or set null if unknown. Include caffeine_mg_per_100g for coffee/tea/cola/energy drinks.")
            appendLine("Return ONLY valid JSON matching this exact schema without any prose:")
            append("""{"items":[{"name":"string","estimated_grams":150,"unit":"g","kcal_per_100g":165,"protein_per_100g":18,"carbs_per_100g":12,"fat_per_100g":5.2,"fiber_per_100g":2.1,"sugars_per_100g":2.5,"saturated_fat_per_100g":1.4,"sodium_mg_per_100g":290,"caffeine_mg_per_100g":null}]}""")
        }
        runWithFallback(configs) { model -> buildRequestJson(model, prompt, dataUri) }
            .map { it.copy(userNote = userNote.trim()) }
    }

    override suspend fun readNutritionLabelJpeg(
        jpegBytes: ByteArray,
        configs: List<ProviderConfig>
    ): Result<AiLabelReading> = withContext(Dispatchers.IO) {
        val ready = configs.filter { it.isReady() }.sortedBy { it.priority }
        if (ready.isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException("No BYOK Vision API provider is enabled and configured in Settings.")
            )
        }
        val dataUri = "data:image/jpeg;base64,${base64Encoder(jpegBytes)}"
        val prompt = AiLabelReader.prompt()
        val notes = mutableListOf<String>()
        for (config in ready) {
            val endpoint = endpointOverride?.invoke(config) ?: config.type.resolveEndpoint(config.accountId)
            val model = config.model.ifBlank { config.type.defaultModel }
            runCatching { executeRawCall(endpoint, config, model, buildRequestJson(model, prompt, dataUri)) }
                .onSuccess { (actualModel, content) ->
                    val label = AiLabelReader.parse(content)
                    if (label != null) {
                        return@withContext Result.success(AiLabelReading(label, config.type, actualModel))
                    }
                    notes += "${config.type.displayName} ($actualModel): no nutrition values in the reply: \"${content.replace(Regex("\\s+"), " ").trim().take(120)}\""
                }
                .onFailure { notes += "${config.type.displayName} ($model): ${oneLine(it.message)}" }
        }
        Result.failure(IllegalStateException("No AI provider could read the label:\n" + notes.joinToString("\n")))
    }

    override suspend fun inferDishFromIngredients(
        ingredientsText: String,
        configs: List<ProviderConfig>
    ): Result<List<DishGuess>> = withContext(Dispatchers.IO) {
        val cleaned = ingredientsText.trim()
        if (cleaned.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Please enter or scan ingredients first."))
        }
        val escaped = cleaned.replace("\"", "'")
        val prompt = """
            Given this ingredient list: "$escaped"
            Infer the Top 3 most likely prepared dishes (especially considering Indian regional — Odia, Bengali, Bihari, North/South Indian — Italian, and international foods).
            For each candidate dish, provide typical serving grams (or ml for drinks), unit ("g" or "ml"), and estimated nutrition per 100g including sugars, saturated fat, fiber, and sodium. Use 0 only when genuinely zero; omit or set null if unknown.
            Return ONLY valid JSON matching this exact schema without prose:
            {"items":[{"name":"Dish Name (Cuisine)","estimated_grams":220,"unit":"g","kcal_per_100g":150,"protein_per_100g":7,"carbs_per_100g":20,"fat_per_100g":4.5,"fiber_per_100g":3,"sugars_per_100g":2.5,"saturated_fat_per_100g":1.2,"sodium_mg_per_100g":290}]}
        """.trimIndent()
        val matchedKeys = DishInferenceEngine.extractCanonicalIngredients(cleaned).toList()
        return@withContext runWithFallback(configs) { model ->
            buildTextRequestJson(model, prompt)
        }.map { res ->
            res.items.take(3).mapIndexed { idx, item ->
                DishGuess(
                    dishName = item.name,
                    cuisineTag = "${res.providerUsed.displayName}",
                    confidencePct = (82 - idx * 12).coerceAtLeast(40),
                    matchedIngredients = matchedKeys.take(5),
                    matchedFood = null,
                    suggestedGrams = item.estimatedGrams.coerceIn(30.0, 900.0),
                    kcalPer100g = item.kcalPer100g,
                    proteinPer100g = item.proteinPer100g,
                    carbsPer100g = item.carbsPer100g,
                    fatPer100g = item.fatPer100g,
                    fiberPer100g = item.fiberPer100g,
                    sodiumMgPer100g = item.sodiumMgPer100g,
                    sugarsPer100g = item.sugarsPer100g,
                    saturatedFatPer100g = item.saturatedFatPer100g,
                    unit = item.unit,
                    isAiGuess = true
                )
            }
        }
    }

    override suspend fun analyzeMealDescription(
        description: String,
        configs: List<ProviderConfig>
    ): Result<PlateVisionResult> = withContext(Dispatchers.IO) {
        val trimmed = description.trim()
        if (trimmed.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("Please enter a meal description first.")
            )
        }
        val escapedDesc = trimmed.replace("\"", "'")
        val prompt = """
            Break down the following meal description into individual food items and estimate realistic gram/ml amounts and nutrition per 100g (or 100ml for drinks) including fiber, sugars, saturated fat, sodium, and optional caffeine_mg_per_100g for coffee/tea/cola/energy drinks. Use "unit":"ml" for drinks/liquids and "unit":"g" otherwise. Use 0 only when genuinely zero; omit or set null if unknown.
            Meal description: "$escapedDesc"
            Return ONLY valid JSON matching this exact schema without any prose:
            {"items":[{"name":"string","estimated_grams":150,"unit":"g","kcal_per_100g":165,"protein_per_100g":18,"carbs_per_100g":12,"fat_per_100g":5.2,"fiber_per_100g":2.1,"sugars_per_100g":2.5,"saturated_fat_per_100g":1.4,"sodium_mg_per_100g":290,"caffeine_mg_per_100g":null}]}
        """.trimIndent()
        return@withContext runWithFallback(configs) { model ->
            buildTextRequestJson(model, prompt)
        }
    }

    override suspend fun extrapolateMissingWithAi(
        foodName: String,
        current: MajorNutrientsPer100g,
        missingKeys: Set<MajorNutrientKey>,
        configs: List<ProviderConfig>
    ): Result<ExtrapolationProposal> = withContext(Dispatchers.IO) {
        if (missingKeys.isEmpty()) {
            return@withContext Result.success(
                ExtrapolationProposal(
                    fields = emptyList(),
                    sourceLabelEn = "No missing major nutrients",
                    sourceLabelIt = "Nessun nutriente principale mancante"
                )
            )
        }
        val escapedFood = foodName.trim().ifBlank { "Food item" }.replace("\"", "'")
        val prompt = """
            Estimate realistic nutrition per 100g for "$escapedFood" (current values: kcal=${current.kcal}, protein=${current.protein}g, carbs=${current.carbs}g, fat=${current.fat}g, fiber=${current.fiber}g, sugars=${current.sugars}g, saturated_fat=${current.saturatedFat}g, sodium_mg=${current.sodiumMg}).
            Fill any missing values accurately (use 0 only when genuinely zero) and return ONLY valid JSON matching this exact schema without any prose:
            {"items":[{"name":"$escapedFood","estimated_grams":100,"kcal_per_100g":${current.kcal},"protein_per_100g":${current.protein},"carbs_per_100g":${current.carbs},"fat_per_100g":${current.fat},"fiber_per_100g":${current.fiber},"sugars_per_100g":${current.sugars},"saturated_fat_per_100g":${current.saturatedFat},"sodium_mg_per_100g":${current.sodiumMg}}]}
        """.trimIndent()
        val visionRes = runWithFallback(configs) { model ->
            buildTextRequestJson(model, prompt)
        }
        visionRes.map { plate ->
            val aiItem = plate.items.firstOrNull()
            val fields = if (aiItem == null) {
                emptyList()
            } else {
                buildList {
                    if (MajorNutrientKey.KCAL in missingKeys && aiItem.kcalPer100g > 0.0) {
                        add(ExtrapolatedField(MajorNutrientKey.KCAL, current.kcal, aiItem.kcalPer100g, "AI (${plate.modelUsed})", "AI (${plate.modelUsed})"))
                    }
                    if (MajorNutrientKey.PROTEIN in missingKeys && aiItem.proteinPer100g > 0.0) {
                        add(ExtrapolatedField(MajorNutrientKey.PROTEIN, current.protein, aiItem.proteinPer100g, "AI (${plate.modelUsed})", "AI (${plate.modelUsed})"))
                    }
                    if (MajorNutrientKey.CARBS in missingKeys && aiItem.carbsPer100g > 0.0) {
                        add(ExtrapolatedField(MajorNutrientKey.CARBS, current.carbs, aiItem.carbsPer100g, "AI (${plate.modelUsed})", "AI (${plate.modelUsed})"))
                    }
                    if (MajorNutrientKey.FAT in missingKeys && aiItem.fatPer100g > 0.0) {
                        add(ExtrapolatedField(MajorNutrientKey.FAT, current.fat, aiItem.fatPer100g, "AI (${plate.modelUsed})", "AI (${plate.modelUsed})"))
                    }
                    if (MajorNutrientKey.FIBER in missingKeys && aiItem.fiberPer100g > 0.0) {
                        add(ExtrapolatedField(MajorNutrientKey.FIBER, current.fiber, aiItem.fiberPer100g, "AI (${plate.modelUsed})", "AI (${plate.modelUsed})"))
                    }
                    if (MajorNutrientKey.SUGARS in missingKeys && aiItem.sugarsKnown) {
                        add(ExtrapolatedField(MajorNutrientKey.SUGARS, current.sugars, aiItem.sugarsPer100g, "AI (${plate.modelUsed})", "AI (${plate.modelUsed})"))
                    }
                    if (MajorNutrientKey.SATURATED_FAT in missingKeys && aiItem.saturatedFatKnown) {
                        add(ExtrapolatedField(MajorNutrientKey.SATURATED_FAT, current.saturatedFat, aiItem.saturatedFatPer100g, "AI (${plate.modelUsed})", "AI (${plate.modelUsed})"))
                    }
                    if (MajorNutrientKey.SODIUM_MG in missingKeys && aiItem.sodiumKnown) {
                        add(ExtrapolatedField(MajorNutrientKey.SODIUM_MG, current.sodiumMg, aiItem.sodiumMgPer100g, "AI (${plate.modelUsed})", "AI (${plate.modelUsed})"))
                    }
                }
            }
            ExtrapolationProposal(
                fields = fields,
                sourceLabelEn = "${plate.providerUsed.displayName} • ${plate.modelUsed}",
                sourceLabelIt = "${plate.providerUsed.displayName} • ${plate.modelUsed}"
            )
        }
    }

    override suspend fun guessMensaTrayFromJpeg(
        jpegBytes: ByteArray,
        mensaFoods: List<FoodItemEntity>,
        configs: List<ProviderConfig>
    ): Result<MensaTrayGuess> = withContext(Dispatchers.IO) {
        val dataUri = "data:image/jpeg;base64,${base64Encoder(jpegBytes)}"
        val primiList = mensaFoods
            .filter { it.brand.contains("Primi", ignoreCase = true) }
            .joinToString("; ") { it.name.removeSuffix(" (Mensa UniBo)") }
        val secondiList = mensaFoods
            .filter { it.brand.contains("Secondi", ignoreCase = true) }
            .joinToString("; ") { it.name.removeSuffix(" (Mensa UniBo)") }
        val contorniList = mensaFoods
            .filter { it.brand.contains("Contorni", ignoreCase = true) }
            .joinToString("; ") { it.name.removeSuffix(" (Mensa UniBo)") }
        val extrasList = mensaFoods
            .filter { it.brand.contains("Extra", ignoreCase = true) }
            .joinToString("; ") { it.name.removeSuffix(" (Mensa UniBo)") }

        val prompt = """
            You are identifying dishes on an Italian university cafeteria tray (Mensa UniBo / ER.GO).
            Look carefully at every plate, bread roll, and yogurt cup on the tray.
            Match each item as closely as possible to the official Mensa UniBo menu names below (prefer the exact Italian menu name when it matches):
            - PRIMO: $primiList
            - SECONDO: $secondiList
            - CONTORNO: $contorniList
            - BREAD & EXTRAS: $extrasList
            Return ONLY valid JSON matching this schema without any prose:
            {"items":[{"name":"exact Italian Mensa dish or extra name","estimated_grams":200,"kcal_per_100g":150,"protein_per_100g":10,"carbs_per_100g":15,"fat_per_100g":5,"fiber_per_100g":2,"sodium_mg_per_100g":300}]}
        """.trimIndent()

        runWithFallback(configs) { model ->
            buildRequestJson(model, prompt, dataUri)
        }.map { plate ->
            MensaTrayMatcher.matchCandidateNames(
                detectedNames = plate.items.map { it.name },
                mensaFoods = mensaFoods,
                sourceLabel = "${plate.providerUsed.displayName} • ${plate.modelUsed}"
            )
        }
    }

    override suspend fun guessMensaTrayFromDescription(
        description: String,
        mensaFoods: List<FoodItemEntity>,
        configs: List<ProviderConfig>
    ): Result<MensaTrayGuess> = withContext(Dispatchers.IO) {
        val trimmed = description.trim()
        if (trimmed.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("Please enter a Mensa tray description first.")
            )
        }
        val primiList = mensaFoods
            .filter { it.brand.contains("Primi", ignoreCase = true) }
            .joinToString("; ") { it.name.removeSuffix(" (Mensa UniBo)") }
        val secondiList = mensaFoods
            .filter { it.brand.contains("Secondi", ignoreCase = true) }
            .joinToString("; ") { it.name.removeSuffix(" (Mensa UniBo)") }
        val contorniList = mensaFoods
            .filter { it.brand.contains("Contorni", ignoreCase = true) }
            .joinToString("; ") { it.name.removeSuffix(" (Mensa UniBo)") }
        val extrasList = mensaFoods
            .filter { it.brand.contains("Extra", ignoreCase = true) }
            .joinToString("; ") { it.name.removeSuffix(" (Mensa UniBo)") }
        val escapedDesc = trimmed.replace("\"", "'")

        val prompt = """
            Map this Mensa UniBo / ER.GO meal description to the official menu dishes listed below.
            If two half-and-half contorni are described (e.g. half broccoli half carrots), return BOTH contorno names in `items`.
            User description: "$escapedDesc"
            - PRIMO: $primiList
            - SECONDO: $secondiList
            - CONTORNO: $contorniList
            - BREAD & EXTRAS: $extrasList
            Return ONLY valid JSON matching this schema without prose:
            {"items":[{"name":"exact Italian Mensa dish or extra name","estimated_grams":200,"kcal_per_100g":150,"protein_per_100g":10,"carbs_per_100g":15,"fat_per_100g":5,"fiber_per_100g":2,"sodium_mg_per_100g":300}]}
        """.trimIndent()

        runWithFallback(configs) { model ->
            buildTextRequestJson(model, prompt)
        }.map { plate ->
            MensaTrayMatcher.matchCandidateNames(
                detectedNames = plate.items.map { it.name },
                mensaFoods = mensaFoods,
                sourceLabel = "${plate.providerUsed.displayName} • ${plate.modelUsed}"
            )
        }
    }

    override suspend fun runSkillAssistant(
        systemInstructions: String,
        userPrompt: String,
        jpegBytes: ByteArray?,
        configs: List<ProviderConfig>
    ): Result<SkillAssistantReply> = withContext(Dispatchers.IO) {
        val ready = configs.filter { it.isReady() }.sortedBy { it.priority }
        if (ready.isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException("No BYOK Vision API provider is enabled and configured in Settings.")
            )
        }
        val effectiveSystem = buildString {
            if (systemInstructions.isNotBlank()) {
                append(systemInstructions.trim())
                append("\n\n")
            }
            append(AiSkillParser.YAKITATE_SKILL_FORMAT_SNIPPET)
        }
        val cleanPrompt = userPrompt.trim().ifBlank { "Analyze this meal carefully and provide exact nutrition totals." }
        val dataUri = jpegBytes?.let { "data:image/jpeg;base64,${base64Encoder(it)}" }
        val errors = mutableListOf<String>()

        for (config in ready) {
            val endpoint = endpointOverride?.invoke(config)
                ?: config.type.resolveEndpoint(config.accountId)
            val model = config.model.ifBlank { config.type.defaultModel }
            val payload = buildSkillChatRequestJson(model, effectiveSystem, cleanPrompt, dataUri)
            val attempt = runCatching {
                executeRawTextCall(endpoint, config, model, payload)
            }
            attempt.onSuccess { (actualModel, replyText) ->
                return@withContext Result.success(
                    SkillAssistantReply(
                        content = replyText,
                        providerUsed = config.type,
                        modelUsed = actualModel
                    )
                )
            }.onFailure { err ->
                errors.add("${config.type.displayName} ($model): ${oneLine(err.message)}")
            }
        }
        Result.failure(
            IllegalStateException("All configured AI providers failed:\n" + errors.joinToString("\n"))
        )
    }

    private fun executeRawTextCall(
        endpoint: String,
        config: ProviderConfig,
        model: String,
        payload: String
    ): Pair<String, String> {
        val reqBuilder = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer ${config.apiKey.trim()}")
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))

        if (config.type == VisionProviderType.OPENROUTER) {
            reqBuilder.header("HTTP-Referer", "https://github.com/aftab234/YakitateCalorieTracker")
            reqBuilder.header("X-Title", "Yakitate Calorie Tracker")
        }

        executeWithTransientRetry(reqBuilder.build()) { response ->
            val bodyStr = response.body?.string().orEmpty()
            if (response.code == 429) error("HTTP 429 rate-limited")
            if (!response.isSuccessful) error("HTTP ${response.code}: ${bodyStr.take(180)}")

            val parsed = json.decodeFromString<ChatCompletionsResponse>(bodyStr)
            val actualModel = parsed.model?.takeIf { it.isNotBlank() } ?: model
            val msg = parsed.choices.firstOrNull()?.message
            val content = extractMessageText(msg?.content)
                .ifBlank { msg?.reasoning?.trim().orEmpty() }
                .takeIf { it.isNotBlank() }
                ?: error("Empty model response (model=$actualModel)")
            return actualModel to content
        }
    }

    private fun buildSkillChatRequestJson(
        model: String,
        systemInstructions: String,
        userPrompt: String,
        dataUri: String?
    ): String {
        val escapedModel = jsonString(model)
        val escapedSys = jsonString(systemInstructions)
        val userContentJson = if (dataUri != null) {
            val escapedPrompt = jsonString(userPrompt)
            val escapedUrl = jsonString(dataUri)
            """[{"type":"text","text":$escapedPrompt},{"type":"image_url","image_url":{"url":$escapedUrl}}]"""
        } else {
            jsonString(userPrompt)
        }
        return """
            {
              "model": $escapedModel,
              "temperature": 0.25,
              "max_tokens": 2400,
              "messages": [
                {"role": "system", "content": $escapedSys},
                {"role": "user", "content": $userContentJson}
              ]
            }
        """.trimIndent()
    }

    private fun runWithFallback(
        configs: List<ProviderConfig>,
        buildPayload: (model: String) -> String
    ): Result<PlateVisionResult> {
        val ready = configs.filter { it.isReady() }.sortedBy { it.priority }
        if (ready.isEmpty()) {
            return Result.failure(
                IllegalStateException("No BYOK Vision API provider is enabled and configured in Settings.")
            )
        }

        val fallbackNotes = mutableListOf<String>()

        for (config in ready) {
            val endpoint = endpointOverride?.invoke(config)
                ?: config.type.resolveEndpoint(config.accountId)
            val model = config.model.ifBlank { config.type.defaultModel }
            val payload = buildPayload(model)

            val attempt = runCatching {
                executeCompletionCall(endpoint, config, model, payload)
            }

            attempt.onSuccess { outcome ->
                if (outcome.items.isNotEmpty()) {
                    return Result.success(
                        PlateVisionResult(
                            providerUsed = config.type,
                            modelUsed = outcome.actualModel,
                            items = outcome.items,
                            fallbackNotes = fallbackNotes
                        )
                    )
                } else {
                    fallbackNotes.add(
                        "${config.type.displayName} (${outcome.actualModel}): returned 0 food items. Reply: \"${outcome.rawPreview}\""
                    )
                }
            }.onFailure { err ->
                fallbackNotes.add("${config.type.displayName} ($model): ${oneLine(err.message)}")
            }
        }

        return Result.failure(
            IllegalStateException(
                "All configured vision providers failed:\n" + fallbackNotes.joinToString("\n")
            )
        )
    }

    private fun executeCompletionCall(
        endpoint: String,
        config: ProviderConfig,
        model: String,
        payload: String
    ): ProviderCallOutcome {
        val (actualModel, content) = executeRawCall(endpoint, config, model, payload)
        val items = runCatching { parseItemsJson(content) }.getOrElse { parseErr ->
            error("Invalid JSON from $actualModel: ${parseErr.message} | Reply: \"${content.replace(Regex("\\s+"), " ").trim().take(120)}\"")
        }
        val rawPreview = content.replace(Regex("\\s+"), " ").trim().take(160)
        return ProviderCallOutcome(
            actualModel = actualModel,
            items = items,
            rawPreview = rawPreview
        )
    }

    /** One chat-completions call: the model that answered and its reply text. */
    private fun executeRawCall(
        endpoint: String,
        config: ProviderConfig,
        model: String,
        payload: String
    ): Pair<String, String> {
        val reqBuilder = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer ${config.apiKey.trim()}")
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))

        if (config.type == VisionProviderType.OPENROUTER) {
            reqBuilder.header("HTTP-Referer", "https://github.com/aftab234/YakitateCalorieTracker")
            reqBuilder.header("X-Title", "Yakitate Calorie Tracker")
        }

        executeWithTransientRetry(reqBuilder.build()) { response ->
            val bodyStr = response.body?.string().orEmpty()
            if (response.code == 429) {
                error("HTTP 429 rate-limited")
            }
            if (!response.isSuccessful) {
                error("HTTP ${response.code}: ${bodyStr.take(180)}")
            }

            val parsed = json.decodeFromString<ChatCompletionsResponse>(bodyStr)
            val actualModel = parsed.model?.takeIf { it.isNotBlank() } ?: model
            val msg = parsed.choices.firstOrNull()?.message
            val content = extractMessageText(msg?.content)
                .ifBlank { msg?.reasoning?.trim().orEmpty() }
                .takeIf { it.isNotBlank() }
                ?: error("Empty model response (model=$actualModel)")
            return actualModel to content
        }
    }

    /**
     * Runs [request]; a 502/503/504 (a provider's temporary failure, e.g. OpenRouter's "content safety
     * screening is temporarily unavailable") is retried once after a short wait.
     */
    private inline fun <T> executeWithTransientRetry(request: Request, handle: (Response) -> T): T {
        httpClient.newCall(request).execute().use { first ->
            if (first.code !in 502..504) return handle(first)
        }
        if (transientRetryDelayMs > 0) Thread.sleep(transientRetryDelayMs)
        return httpClient.newCall(request).execute().use(handle)
    }

    private fun oneLine(message: String?): String =
        message?.replace(Regex("\\s+"), " ")?.trim()?.ifBlank { null } ?: "error"

    private fun extractMessageText(content: JsonElement?): String {
        return when (content) {
            null -> ""
            is JsonPrimitive -> content.contentOrNull.orEmpty()
            is JsonArray -> content.mapNotNull { elem ->
                when (elem) {
                    is JsonPrimitive -> elem.contentOrNull
                    is JsonObject -> (elem["text"] as? JsonPrimitive)?.contentOrNull
                    else -> null
                }
            }.joinToString("\n")
            is JsonObject -> (content["text"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        }
    }

    internal fun parseItemsJson(rawContent: String): List<PlateEstimateItem> {
        val cleaned = extractJsonPayload(rawContent)
        val rawObjects = try {
            extractObjectList(json.parseToJsonElement(cleaned))
        } catch (strict: Exception) {
            // Models sometimes misplace a bracket or stop mid-reply: repair the brackets, and also
            // collect every complete item on its own; keep whichever recovers more items.
            val repaired = runCatching { extractObjectList(json.parseToJsonElement(LenientJson.repair(cleaned))) }
                .getOrDefault(emptyList())
            val salvaged = LenientJson.objects(rawContent) { extractObjectList(it).isNotEmpty() }
                .flatMap { extractObjectList(it) }
            (if (salvaged.size > repaired.size) salvaged else repaired).ifEmpty { throw strict }
        }

        return rawObjects.mapNotNull { obj ->
            val fields = obj.entries.associate { it.key.lowercase() to it.value }
            val name = fields.firstString("name", "food", "item", "dish", "label")?.trim().orEmpty()
            if (name.isEmpty()) return@mapNotNull null

            val grams = (fields.firstDouble("estimated_grams", "grams", "weight_g", "portion_g", "serving_grams", "weight") ?: 100.0)
                .coerceAtLeast(1.0)

            val kcal100Raw = fields.firstDouble("kcal_per_100g", "calories_per_100g")
            val kcalTotal = fields.firstDouble("kcal", "calories")
            val kcal100 = when {
                kcal100Raw != null && (kcal100Raw > 0.0 || kcalTotal == null) -> kcal100Raw
                kcalTotal != null -> kcalTotal * 100.0 / grams
                else -> 0.0
            }

            val protein100Raw = fields.firstDouble("protein_per_100g")
            val proteinTotal = fields.firstDouble("protein")
            val protein100 = when {
                protein100Raw != null && (protein100Raw > 0.0 || proteinTotal == null) -> protein100Raw
                proteinTotal != null -> proteinTotal * 100.0 / grams
                else -> 0.0
            }

            val carbs100Raw = fields.firstDouble("carbs_per_100g", "carbohydrates_per_100g")
            val carbsTotal = fields.firstDouble("carbs", "carbohydrates")
            val carbs100 = when {
                carbs100Raw != null && (carbs100Raw > 0.0 || carbsTotal == null) -> carbs100Raw
                carbsTotal != null -> carbsTotal * 100.0 / grams
                else -> 0.0
            }

            val fat100Raw = fields.firstDouble("fat_per_100g")
            val fatTotal = fields.firstDouble("fat")
            val fat100 = when {
                fat100Raw != null && (fat100Raw > 0.0 || fatTotal == null) -> fat100Raw
                fatTotal != null -> fatTotal * 100.0 / grams
                else -> 0.0
            }

            val fiber100Raw = fields.firstDouble("fiber_per_100g", "fibre_per_100g")
            val fiberTotal = fields.firstDouble("fiber", "fibre")
            val fiber100 = when {
                fiber100Raw != null && (fiber100Raw > 0.0 || fiberTotal == null) -> fiber100Raw
                fiberTotal != null -> fiberTotal * 100.0 / grams
                else -> 0.0
            }

            val naMg100Raw = fields.firstDouble("sodium_mg_per_100g")
            val naG100Raw = fields.firstDouble("sodium_per_100g")
            val saltG100Raw = fields.firstDouble("salt_per_100g")
            val naMgTotal = fields.firstDouble("sodium_mg")
            val naGTotal = fields.firstDouble("sodium")
            val saltGTotal = fields.firstDouble("salt")
            val sodiumMg100 = when {
                naMg100Raw != null && naMg100Raw > 0.0 -> naMg100Raw
                naG100Raw != null && naG100Raw > 0.0 -> NutrientCatalog.sodiumGramsFieldToMg(naG100Raw)
                saltG100Raw != null && saltG100Raw > 0.0 ->
                    NutrientCatalog.saltGramsToSodiumMg(NutrientCatalog.saltGramsFieldToGrams(saltG100Raw))
                naMgTotal != null && naMgTotal > 0.0 -> naMgTotal * 100.0 / grams
                naGTotal != null && naGTotal > 0.0 -> NutrientCatalog.sodiumGramsFieldToMg(naGTotal) * 100.0 / grams
                saltGTotal != null && saltGTotal > 0.0 ->
                    NutrientCatalog.saltGramsToSodiumMg(NutrientCatalog.saltGramsFieldToGrams(saltGTotal) * 100.0 / grams)
                else -> 0.0
            }

            val sugars100Raw = fields.firstDouble("sugars_per_100g", "sugar_per_100g")
            val sugarsTotal = fields.firstDouble("sugars", "sugar")
            val sugars100 = when {
                sugars100Raw != null && (sugars100Raw > 0.0 || sugarsTotal == null) -> sugars100Raw
                sugarsTotal != null -> sugarsTotal * 100.0 / grams
                else -> 0.0
            }

            val satFat100Raw = fields.firstDouble("saturated_fat_per_100g", "sat_fat_per_100g")
            val satFatTotal = fields.firstDouble("saturated_fat", "sat_fat")
            val satFat100 = when {
                satFat100Raw != null && (satFat100Raw > 0.0 || satFatTotal == null) -> satFat100Raw
                satFatTotal != null -> satFatTotal * 100.0 / grams
                else -> 0.0
            }

            val cafMg100Raw = fields.firstDouble("caffeine_mg_per_100g", "caffeine_mg_per_100ml")
            val cafMgTotal = fields.firstDouble("caffeine_mg", "caffeine")
            val caffeineMg100 = when {
                cafMg100Raw != null && cafMg100Raw > 0.0 -> cafMg100Raw
                cafMgTotal != null && cafMgTotal > 0.0 -> cafMgTotal * 100.0 / grams
                else -> 0.0
            }

            val rawUnit = fields.firstString("unit", "serving_unit")
            val resolvedUnit = if (!rawUnit.isNullOrBlank()) {
                MeasurementUnit.normalize(rawUnit)
            } else {
                MeasurementUnit.inferFromLabelOrName(name = name)
            }

            val sugarsKnown = sugars100Raw != null || sugarsTotal != null
            val satFatKnown = satFat100Raw != null || satFatTotal != null
            val sodiumKnown = listOf(naMg100Raw, naG100Raw, saltG100Raw, naMgTotal, naGTotal, saltGTotal).any { it != null }

            PlateEstimateItem(
                name = name,
                estimatedGrams = grams,
                kcalPer100g = kcal100.coerceAtLeast(0.0),
                proteinPer100g = protein100.coerceAtLeast(0.0),
                carbsPer100g = carbs100.coerceAtLeast(0.0),
                fatPer100g = fat100.coerceAtLeast(0.0),
                fiberPer100g = fiber100.coerceAtLeast(0.0),
                sodiumMgPer100g = sodiumMg100.coerceAtLeast(0.0),
                sugarsPer100g = sugars100.coerceAtLeast(0.0),
                saturatedFatPer100g = satFat100.coerceAtLeast(0.0),
                caffeineMgPer100g = caffeineMg100.coerceAtLeast(0.0),
                unit = resolvedUnit,
                knownZeroKeys = NutrientKnowledge.readAsZero(
                    sugars = sugars100.takeIf { sugarsKnown },
                    saturatedFat = satFat100.takeIf { satFatKnown },
                    sodiumMg = sodiumMg100.takeIf { sodiumKnown }
                ),
                sugarsKnown = sugarsKnown,
                saturatedFatKnown = satFatKnown,
                sodiumKnown = sodiumKnown
            )
        }
    }

    private fun extractObjectList(element: JsonElement): List<JsonObject> {
        val wrapperKeys = listOf("items", "foods", "dishes", "ingredients", "meal", "plate", "results", "food_items")
        val nameKeys = listOf("name", "food", "item", "dish", "label")
        val foodNumberKeys = listOf(
            "estimated_grams", "grams", "weight_g", "portion_g", "kcal_per_100g", "calories_per_100g", "kcal", "calories"
        )
        return when (element) {
            is JsonArray -> element.flatMap { extractObjectList(it) }
            is JsonObject -> {
                val lowerMap = element.entries.associate { it.key.lowercase() to it.value }
                val hasName = nameKeys.any { k -> (lowerMap[k] as? JsonPrimitive)?.contentOrNull?.isNotBlank() == true }
                // A named object with its own grams/kcal is a food item even if it also lists "ingredients".
                val looksLikeFoodItem = hasName && foodNumberKeys.any { k -> lowerMap[k] is JsonPrimitive }
                val wrapped = wrapperKeys.firstNotNullOfOrNull { k -> lowerMap[k] }
                when {
                    looksLikeFoodItem -> listOf(element)
                    wrapped != null && (wrapped is JsonArray || wrapped is JsonObject) ->
                        extractObjectList(wrapped).ifEmpty { if (hasName) listOf(element) else emptyList() }
                    hasName -> listOf(element)
                    else -> emptyList()
                }
            }
            else -> emptyList()
        }
    }

    private fun Map<String, JsonElement>.firstString(vararg keys: String): String? =
        keys.firstNotNullOfOrNull { key -> (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() } }

    private fun Map<String, JsonElement>.firstDouble(vararg keys: String): Double? =
        keys.firstNotNullOfOrNull { key -> (this[key] as? JsonPrimitive)?.toDoubleLenient() }

    private fun JsonPrimitive.toDoubleLenient(): Double? {
        val raw = contentOrNull?.trim() ?: return null
        raw.toDoubleOrNull()?.let { return it }
        val match = Regex("""-?\d+(?:[.,]\d+)?""").find(raw) ?: return null
        return match.value.replace(',', '.').toDoubleOrNull()
    }

    private fun extractJsonPayload(raw: String): String {
        val trimmed = raw.trim()
        val fenceMatch = Regex("""```(?:json)?\s*([\[{][\s\S]*[\]}])\s*```""", RegexOption.IGNORE_CASE)
            .find(trimmed)
        if (fenceMatch != null) return fenceMatch.groupValues[1].trim()

        val objStart = trimmed.indexOf('{')
        val arrStart = trimmed.indexOf('[')
        return when {
            arrStart >= 0 && (objStart < 0 || arrStart < objStart) -> {
                val arrEnd = trimmed.lastIndexOf(']')
                if (arrEnd > arrStart) trimmed.substring(arrStart, arrEnd + 1) else trimmed
            }
            objStart >= 0 -> {
                val objEnd = trimmed.lastIndexOf('}')
                if (objEnd > objStart) trimmed.substring(objStart, objEnd + 1) else trimmed
            }
            else -> trimmed
        }
    }

    private fun buildRequestJson(model: String, prompt: String, dataUri: String): String {
        val escapedModel = jsonString(model)
        val escapedPrompt = jsonString(prompt)
        val escapedUrl = jsonString(dataUri)
        return """
            {
              "model": $escapedModel,
              "temperature": 0.2,
              "max_tokens": 1400,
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

    private fun buildTextRequestJson(model: String, prompt: String): String {
        val escapedModel = jsonString(model)
        val escapedPrompt = jsonString(prompt)
        return """
            {
              "model": $escapedModel,
              "temperature": 0.2,
              "max_tokens": 1400,
              "messages": [
                {
                  "role": "user",
                  "content": $escapedPrompt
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
