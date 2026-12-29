package com.aftab234.yakitate.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class ImportResult(
    val importedCount: Int,
    val skippedVerifiedCount: Int
)

class OfflineBundleImporter(
    private val context: Context,
    private val dao: YakitateDao
) {
    suspend fun importFromAssetIfPresent(): ImportResult? = withContext(Dispatchers.IO) {
        val assetList = context.assets.list("")?.toSet().orEmpty()
        if (!assetList.contains("offline_food_bundle.db")) return@withContext null

        val tempFile = File(context.cacheDir, "asset_offline_bundle.db")
        context.assets.open("offline_food_bundle.db").use { input ->
            tempFile.outputStream().use { output -> input.copyTo(output) }
        }
        try {
            importFromFile(tempFile)
        } finally {
            tempFile.delete()
        }
    }

    suspend fun importFromUri(uri: Uri): ImportResult = withContext(Dispatchers.IO) {
        val tempFile = File(context.cacheDir, "imported_offline_bundle.db")
        context.contentResolver.openInputStream(uri)?.use { input ->
            tempFile.outputStream().use { output -> input.copyTo(output) }
        } ?: error("Cannot open selected SQLite file")

        try {
            importFromFile(tempFile)
        } finally {
            tempFile.delete()
        }
    }

    private suspend fun importFromFile(dbFile: File): ImportResult {
        val db = SQLiteDatabase.openDatabase(
            dbFile.absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY
        )
        var imported = 0
        var skippedVerified = 0
        val batch = mutableListOf<FoodItemEntity>()
        val now = System.currentTimeMillis()

        db.use { sqlite ->
            val cursor = sqlite.rawQuery("SELECT * FROM offline_foods", null)
            cursor.use { c ->
                val idxBarcode = c.getColumnIndex("barcode")
                val idxName = c.getColumnIndexOrThrow("name")
                val idxBrand = c.getColumnIndex("brand")
                val idxKcal = c.getColumnIndexOrThrow("kcal_100g")
                val idxProtein = c.getColumnIndexOrThrow("protein")
                val idxCarbs = c.getColumnIndexOrThrow("carbs")
                val idxFat = c.getColumnIndexOrThrow("fat")
                val idxFiber = c.getColumnIndex("fiber")
                val idxSugars = c.getColumnIndex("sugars")
                val idxSatFat = c.getColumnIndex("saturated_fat")
                val idxSalt = c.getColumnIndex("salt")
                val idxSodiumMg = c.getColumnIndex("sodium_mg")
                val idxServing = c.getColumnIndex("serving_g")
                val idxServingLabel = c.getColumnIndex("serving_label")
                val idxUnit = c.getColumnIndex("unit")
                val idxExtras = c.getColumnIndex("extra_nutrients_json")
                val idxSource = c.getColumnIndex("source")

                while (c.moveToNext()) {
                    val rawBarcode = if (idxBarcode >= 0) c.getString(idxBarcode)?.trim()?.takeIf { it.isNotEmpty() } else null
                    val name = c.getString(idxName)?.trim().orEmpty()
                    if (name.isEmpty()) continue

                    if (rawBarcode != null) {
                        val existing = dao.findByBarcode(rawBarcode)
                        if (existing != null && existing.isVerifiedPantry) {
                            skippedVerified++
                            continue
                        }
                    }

                    val servingG = if (idxServing >= 0) c.getDouble(idxServing).takeIf { it > 0.0 } ?: 100.0 else 100.0
                    val unit = if (idxUnit >= 0) {
                        c.getString(idxUnit)?.trim()?.takeIf { it.equals("ml", true) }?.let { "ml" } ?: "g"
                    } else {
                        com.aftab234.yakitate.domain.nutrition.MeasurementUnit.inferFromLabelOrName(name = name)
                    }
                    val servingLabel = if (idxServingLabel >= 0) {
                        c.getString(idxServingLabel)?.trim()?.takeIf { it.isNotEmpty() } ?: "${servingG.toInt()} $unit"
                    } else {
                        "${servingG.toInt()} $unit"
                    }
                    val saltVal = if (idxSalt >= 0) c.getDouble(idxSalt) else 0.0
                    val sodiumVal = if (idxSodiumMg >= 0) c.getDouble(idxSodiumMg) else saltVal * 400.0
                    val effectiveSalt = if (saltVal > 0.0) saltVal else sodiumVal / 400.0
                    val extrasJson = if (idxExtras >= 0) c.getString(idxExtras)?.takeIf { it.isNotBlank() } ?: "{}" else "{}"
                    val source = if (idxSource >= 0) c.getString(idxSource)?.takeIf { it.isNotBlank() } ?: "OFF_BUNDLE" else "OFF_BUNDLE"
                    batch.add(
                        FoodItemEntity(
                            barcode = rawBarcode,
                            name = name,
                            brand = if (idxBrand >= 0) c.getString(idxBrand)?.trim().orEmpty() else "",
                            kcalPer100g = c.getDouble(idxKcal),
                            proteinPer100g = c.getDouble(idxProtein),
                            carbsPer100g = c.getDouble(idxCarbs),
                            fatPer100g = c.getDouble(idxFat),
                            fiberPer100g = if (idxFiber >= 0) c.getDouble(idxFiber) else 0.0,
                            sugarsPer100g = if (idxSugars >= 0) c.getDouble(idxSugars) else 0.0,
                            saturatedFatPer100g = if (idxSatFat >= 0) c.getDouble(idxSatFat) else 0.0,
                            saltPer100g = effectiveSalt,
                            sodiumMgPer100g = sodiumVal,
                            extraNutrientsJson = extrasJson,
                            servingSizeGrams = servingG,
                            servingLabel = servingLabel,
                            unit = unit,
                            source = source,
                            isVerifiedPantry = false,
                            updatedAtEpochMs = now
                        )
                    )
                    imported++
                    if (batch.size >= 400) {
                        dao.insertFoodsIgnore(batch.toList())
                        batch.clear()
                    }
                }
            }
        }
        if (batch.isNotEmpty()) {
            dao.insertFoodsIgnore(batch)
        }
        return ImportResult(importedCount = imported, skippedVerifiedCount = skippedVerified)
    }
}
