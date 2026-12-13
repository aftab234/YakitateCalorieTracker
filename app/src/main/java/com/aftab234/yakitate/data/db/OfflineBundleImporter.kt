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
            val cursor = sqlite.rawQuery(
                """
                SELECT barcode, name, brand, kcal_100g, protein, carbs, fat, fiber, sugars, saturated_fat, salt, serving_g, source
                FROM offline_foods
                """.trimIndent(),
                null
            )
            cursor.use { c ->
                val idxBarcode = c.getColumnIndexOrThrow("barcode")
                val idxName = c.getColumnIndexOrThrow("name")
                val idxBrand = c.getColumnIndexOrThrow("brand")
                val idxKcal = c.getColumnIndexOrThrow("kcal_100g")
                val idxProtein = c.getColumnIndexOrThrow("protein")
                val idxCarbs = c.getColumnIndexOrThrow("carbs")
                val idxFat = c.getColumnIndexOrThrow("fat")
                val idxFiber = c.getColumnIndexOrThrow("fiber")
                val idxSugars = c.getColumnIndexOrThrow("sugars")
                val idxSatFat = c.getColumnIndexOrThrow("saturated_fat")
                val idxSalt = c.getColumnIndexOrThrow("salt")
                val idxServing = c.getColumnIndexOrThrow("serving_g")
                val idxSource = c.getColumnIndexOrThrow("source")

                while (c.moveToNext()) {
                    val rawBarcode = c.getString(idxBarcode)?.trim()?.takeIf { it.isNotEmpty() }
                    val name = c.getString(idxName)?.trim().orEmpty()
                    if (name.isEmpty()) continue

                    if (rawBarcode != null) {
                        val existing = dao.findByBarcode(rawBarcode)
                        if (existing != null && existing.isVerifiedPantry) {
                            skippedVerified++
                            continue
                        }
                    }

                    val servingG = c.getDouble(idxServing).takeIf { it > 0.0 } ?: 100.0
                    val source = c.getString(idxSource)?.takeIf { it.isNotBlank() } ?: "OFF_BUNDLE"
                    batch.add(
                        FoodItemEntity(
                            barcode = rawBarcode,
                            name = name,
                            brand = c.getString(idxBrand)?.trim().orEmpty(),
                            kcalPer100g = c.getDouble(idxKcal),
                            proteinPer100g = c.getDouble(idxProtein),
                            carbsPer100g = c.getDouble(idxCarbs),
                            fatPer100g = c.getDouble(idxFat),
                            fiberPer100g = c.getDouble(idxFiber),
                            sugarsPer100g = c.getDouble(idxSugars),
                            saturatedFatPer100g = c.getDouble(idxSatFat),
                            saltPer100g = c.getDouble(idxSalt),
                            servingSizeGrams = servingG,
                            servingLabel = "${servingG.toInt()} g",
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
