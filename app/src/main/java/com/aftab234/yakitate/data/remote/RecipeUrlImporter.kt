package com.aftab234.yakitate.data.remote

import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.domain.wellness.NaturalMealParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class MatchedRecipeIngredient(
    val sourceLine: String,
    val ingredientName: String,
    val grams: Double,
    val matchedFood: FoodItemEntity?
)

data class ImportedRecipeDraft(
    val title: String,
    val servings: Double,
    val notes: String,
    val ingredients: List<MatchedRecipeIngredient>
)

class RecipeUrlImporter(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun fetchAndParseUrl(
        rawUrl: String,
        catalog: List<FoodItemEntity>
    ): Result<ImportedRecipeDraft> = withContext(Dispatchers.IO) {
        runCatching {
            val url = rawUrl.trim()
            require(url.startsWith("https://")) { "Only https:// recipe links are supported." }

            val req = Request.Builder()
                .url(url)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (compatible; YakitateRecipeParser/1.4; +https://github.com/aftab234/YakitateCalorieTracker)"
                )
                .get()
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code} fetching recipe URL")
                val html = resp.body?.string().orEmpty().take(512_000)
                require(html.isNotBlank()) { "Empty webpage response" }
                parseHtmlRecipe(html, sourceUrl = url, catalog = catalog)
            }
        }
    }

    fun parseHtmlRecipe(
        html: String,
        sourceUrl: String = "",
        catalog: List<FoodItemEntity>
    ): ImportedRecipeDraft {
        val ldBlocks = Regex(
            """<script[^>]*type=["']application/ld\+json["'][^>]*>(.*?)</script>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        ).findAll(html)

        for (match in ldBlocks) {
            val rawJson = match.groupValues[1].trim()
            val recipeObj = runCatching {
                val root = json.parseToJsonElement(rawJson)
                findRecipeObject(root)
            }.getOrNull()

            if (recipeObj != null) {
                val title = decodeHtmlEntities(
                    recipeObj["name"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
                ).ifBlank { "Imported Recipe" }

                val yieldRaw = recipeObj["recipeYield"]?.let { el ->
                    when (el) {
                        is JsonArray -> el.firstOrNull()?.jsonPrimitive?.contentOrNull
                        else -> el.jsonPrimitive.contentOrNull
                    }
                }.orEmpty()
                val servings = Regex("""\d+(?:[.,]\d+)?""").find(yieldRaw)
                    ?.value?.replace(',', '.')?.toDoubleOrNull()?.coerceIn(1.0, 20.0) ?: 2.0

                val ingLines = recipeObj["recipeIngredient"]?.let { el ->
                    runCatching {
                        el.jsonArray.mapNotNull { item ->
                            decodeHtmlEntities(item.jsonPrimitive.contentOrNull.orEmpty().trim())
                                .takeIf { it.isNotBlank() }
                        }
                    }.getOrNull()
                }.orEmpty()

                if (ingLines.isNotEmpty()) {
                    return parseIngredientLines(
                        title = title,
                        servings = servings,
                        lines = ingLines,
                        notes = if (sourceUrl.isNotBlank()) "Imported from $sourceUrl" else "",
                        catalog = catalog
                    )
                }
            }
        }

        // Fallback: extract <title>
        val pageTitle = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.get(1)?.trim()
            ?.let { decodeHtmlEntities(it) }
            ?.ifBlank { "Imported Recipe" }
            ?: "Imported Recipe"

        return ImportedRecipeDraft(
            title = pageTitle,
            servings = 2.0,
            notes = if (sourceUrl.isNotBlank()) "Imported from $sourceUrl" else "",
            ingredients = emptyList()
        )
    }

    fun parseIngredientLines(
        title: String,
        servings: Double,
        lines: List<String>,
        notes: String = "",
        catalog: List<FoodItemEntity>
    ): ImportedRecipeDraft {
        val matched = lines
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .map { line ->
                val cleanLine = line.replace(Regex("""^[-•*]\s*"""), "").trim()
                val parsed = NaturalMealParser.parseClause(cleanLine, catalog)
                MatchedRecipeIngredient(
                    sourceLine = cleanLine,
                    ingredientName = parsed.matchedFood?.name ?: parsed.queryText.ifBlank { cleanLine },
                    grams = parsed.estimatedGrams,
                    matchedFood = parsed.matchedFood
                )
            }
        return ImportedRecipeDraft(
            title = title.trim().ifBlank { "Imported Recipe" },
            servings = servings.coerceAtLeast(1.0),
            notes = notes,
            ingredients = matched
        )
    }

    private fun findRecipeObject(el: JsonElement): JsonObject? {
        return when (el) {
            is JsonObject -> {
                val typeEl = el["@type"]
                val isRecipe = when {
                    typeEl is JsonArray -> typeEl.any {
                        it.jsonPrimitive.contentOrNull.equals("Recipe", ignoreCase = true)
                    }
                    typeEl != null -> runCatching {
                        typeEl.jsonPrimitive.contentOrNull.equals("Recipe", ignoreCase = true)
                    }.getOrDefault(false)
                    else -> false
                }
                if (isRecipe) {
                    el
                } else {
                    el["@graph"]?.let { findRecipeObject(it) }
                }
            }
            is JsonArray -> el.firstNotNullOfOrNull { findRecipeObject(it) }
            else -> null
        }
    }

    private fun decodeHtmlEntities(raw: String): String =
        raw.replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
}
