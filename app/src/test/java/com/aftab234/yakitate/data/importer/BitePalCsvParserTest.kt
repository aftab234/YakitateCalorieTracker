package com.aftab234.yakitate.data.importer

import com.aftab234.yakitate.data.db.MealSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.StringReader
import java.time.ZoneId

class BitePalCsvParserTest {

    @Test
    fun parsesLabelImageAndMultilinePromptRows() {
        val csv = """
            dish_id,created_date,log_type,food_type,title,prompts,calories,carbs_pct,proteins_pct,fats_pct,carbs_g,proteins_g,fats_g,fiber_g,score,macro_balance_grade,ingredients
            9eabf799-4a9c-440a-8192-240eb3c2c1b9,2026-04-28 09:03:58.457797,LABEL,snack,Croissant,[],200,54.0,7.0,39.0,25,3,8,1,54.0,not_balanced,[]
            e98cfeb0-dcd3-4749-a5b5-2021d4f76dbb,2026-04-28 10:45:00,IMAGE,main,Zucchini frittata & fries,[],926,44.0,13.0,43.0,102,31,44,12,52.0,almost_balanced,"[{""name"": ""bread"", ""brand"": null, ""weight_g"": 50, ""servings"": null, ""is_liquid"": false, ""calories"": 133.0, ""carbs_g"": 24.71, ""proteins_g"": 4.425, ""fats_g"": 1.665, ""fiber_g"": null}, {""name"": ""zucchini frittata"", ""brand"": null, ""weight_g"": 200, ""servings"": null, ""is_liquid"": false, ""calories"": 300.0, ""carbs_g"": 10.0, ""proteins_g"": 20.0, ""fats_g"": 20.0, ""fiber_g"": null}]"
            abc12345-0000-1111-2222-333344445555,2026-05-10 20:15:10,PROMPT,main,Chitou Pitha & Ghugni,"User logged:
            - 2 chitou pitha
            - 1 bowl ghugni",460,64.0,12.0,24.0,74,14,12,9,78.0,balanced,"[{""name"": ""chitou pitha"", ""brand"": ""Odia"", ""weight_g"": 180, ""calories"": 320.0, ""carbs_g"": 62.0, ""proteins_g"": 6.0, ""fats_g"": 5.0}, {""name"": ""ghugni"", ""brand"": null, ""weight_g"": 120, ""calories"": 140.0, ""carbs_g"": 12.0, ""proteins_g"": 8.0, ""fats_g"": 7.0}]"
            def67890-aaaa-bbbb-cccc-ddddeeeeffff,2026-05-11 13:05:00,LABEL,main,Nutrition Label,[],310,30.0,25.0,45.0,23,19,15,2,70.0,almost_balanced,"[{""name"": ""barrette proteiche al cacao"", ""brand"": ""Conad"", ""weight_g"": 60, ""calories"": 310.0, ""carbs_g"": 23.0, ""proteins_g"": 19.0, ""fats_g"": 15.0}]"
        """.trimIndent()

        val result = BitePalCsvParser.parse(BufferedReader(StringReader(csv)), ZoneId.of("Europe/Rome"))
        assertEquals(0, result.skippedMalformedRows)
        assertEquals(4, result.entries.size)

        val croissant = result.entries[0]
        assertEquals("2026-04-28", croissant.dateIso)
        assertEquals(MealSlot.SNACK, croissant.mealSlot)
        assertEquals("Croissant", croissant.title)
        assertEquals(100.0, croissant.totalGrams, 0.01)
        assertEquals("EXTERNAL_CSV:9eabf799-4a9c-440a-8192-240eb3c2c1b9", BitePalCsvParser.originKey(croissant.dishId))

        val frittata = result.entries[1]
        assertEquals(MealSlot.BREAKFAST, frittata.mealSlot)
        assertEquals(250.0, frittata.totalGrams, 0.01)
        assertEquals(2, frittata.ingredients.size)
        assertEquals(12.0, frittata.fiberG, 0.01)

        val pitha = result.entries[2]
        assertEquals("2026-05-10", pitha.dateIso)
        assertEquals(MealSlot.DINNER, pitha.mealSlot)
        assertEquals("Chitou Pitha & Ghugni", pitha.title)
        assertEquals("Odia", pitha.brand)
        assertEquals(300.0, pitha.totalGrams, 0.01)

        val bar = result.entries[3]
        assertEquals(MealSlot.LUNCH, bar.mealSlot)
        assertEquals("Barrette proteiche al cacao", bar.title)
        assertEquals("Conad", bar.brand)
        assertEquals(60.0, bar.totalGrams, 0.01)
        assertTrue(bar.loggedAtEpochMs > 0L)
    }

    @Test
    fun stripsBomAndSkipsMalformedRows() {
        val csv = "\uFEFFdish_id,created_date,log_type,food_type,title,prompts,calories,carbs_g,proteins_g,fats_g,fiber_g,ingredients\n" +
            ",2026-05-01 12:00:00,LABEL,snack,Missing ID,[],100,10,5,3,1,[]\n" +
            "id-1,2026-05-01 12:30,LABEL,main,Besan Chilla,[],188,22.4,9.2,6.8,4.4,[]\n"

        val result = BitePalCsvParser.parse(BufferedReader(StringReader(csv)), ZoneId.of("UTC"))
        assertEquals(1, result.skippedMalformedRows)
        assertEquals(1, result.entries.size)
        assertEquals("Besan Chilla", result.entries.first().title)
        assertEquals(MealSlot.LUNCH, result.entries.first().mealSlot)
    }
}
