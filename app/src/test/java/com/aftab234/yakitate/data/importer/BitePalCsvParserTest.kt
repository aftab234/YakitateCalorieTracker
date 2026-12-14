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

    @Test
    fun autoDetectsAll4ExportSchemasAndParsesWeightsProfileWorkoutsAndGenericLabels() {
        val weightsCsv = """
            created_date,weight,unit
            2026-11-18,89.3,kg
            2026-11-20,196.0,lb
        """.trimIndent()
        val wRows = BitePalCsvParser.parseRfc4180Rows(BufferedReader(StringReader(weightsCsv)))
        assertEquals(ExternalCsvKind.WEIGHTS, BitePalCsvParser.detectCsvKind(wRows))
        val weights = BitePalCsvParser.parseWeights(wRows)
        assertEquals(2, weights.size)
        assertEquals("2026-11-18", weights[0].dateIso)
        assertEquals(89.3, weights[0].weightKg, 0.05)
        assertEquals(88.9, weights[1].weightKg, 0.1)

        val profileCsv = """
            registered_at,gender,age_years,height_cm,current_weight,target_weight,weight_unit,main_goal,additional_goals,diet,activity_level,weight_change_speed,daily_meals_count,daily_meals_start_time,daily_meals_end_time,excluded_ingredients,timezone,language,pet_name,current_streak_days,available_streak_savers
            2026-04-28 08:47:50.850980,MALE,30,173,89.3,68.0,kg,LOSE_WEIGHT,"[""IMPROVE_OVERALL_WELLBEING""]",BALANCED,NOT_ACTIVE,0.8,3,12:00:00,20:00:00,"[""pork"",""peanuts""]",Europe/Rome,ENGLISH,Mochi,231,2
        """.trimIndent()
        val pRows = BitePalCsvParser.parseRfc4180Rows(BufferedReader(StringReader(profileCsv)))
        assertEquals(ExternalCsvKind.PROFILE, BitePalCsvParser.detectCsvKind(pRows))
        val profile = BitePalCsvParser.parseProfile(pRows)!!
        assertEquals("MALE", profile.gender)
        assertEquals(30, profile.ageYears)
        assertEquals(173.0, profile.heightCm!!, 0.01)
        assertEquals(68.0, profile.targetWeightKg!!, 0.01)
        assertEquals(16, profile.fastingHours)
        assertEquals(listOf("pork", "peanuts"), profile.excludedIngredients)
        assertEquals("Mochi", profile.mascotName)

        val workoutsCsv = """
            start_at,workout_type,duration_minutes,calories,heart_rate,distance_km,steps,pace,speed_kmh
            2026-12-10 18:10:00,Running,32,310,148,5.1,5400,6.2,9.5
        """.trimIndent()
        val woRows = BitePalCsvParser.parseRfc4180Rows(BufferedReader(StringReader(workoutsCsv)))
        assertEquals(ExternalCsvKind.WORKOUTS, BitePalCsvParser.detectCsvKind(woRows))
        val workouts = BitePalCsvParser.parseWorkouts(woRows)
        assertEquals(1, workouts.size)
        assertEquals("Running", workouts[0].workoutType)
        assertEquals(310.0, workouts[0].calories, 0.01)
        assertEquals(5400, workouts[0].steps)

        val lidlLabelCsv = """
            dish_id,created_date,log_type,food_type,title,prompts,calories,carbs_pct,proteins_pct,fats_pct,carbs_g,proteins_g,fats_g,fiber_g,score,macro_balance_grade,ingredients
            a1,2026-12-01 12:30:00,LABEL,main,Lidl nutrition information,[],250,40,30,30,25,18,8,4,80,balanced,"[{""name"": ""skyr bianco ad alto contenuto proteico"", ""brand"": ""Milbona"", ""weight_g"": 150, ""calories"": 250}]"
        """.trimIndent()
        val dRows = BitePalCsvParser.parseRfc4180Rows(BufferedReader(StringReader(lidlLabelCsv)))
        assertEquals(ExternalCsvKind.DISHES, BitePalCsvParser.detectCsvKind(dRows))
        val dRes = BitePalCsvParser.parseDishes(dRows)
        assertEquals("Skyr bianco ad alto contenuto proteico", dRes.entries.first().title)
    }

    @Test
    fun routesBeverageAndDrinkRowsToBeveragesSlot() {
        val csv = """
            dish_id,created_date,log_type,food_type,title,prompts,calories,carbs_g,proteins_g,fats_g,fiber_g,ingredients
            bev-1,2026-12-14 09:30:00,LABEL,beverage,Cappuccino,[],75,6,3.5,3.5,0,"[{""name"":""cappuccino"",""weight_g"":130,""calories"":75,""caffeine_mg"":65}]"
            bev-2,2026-12-14 15:00:00,LABEL,drink,Matcha Latte,[],140,15,5,6,1,[]
        """.trimIndent()
        val res = BitePalCsvParser.parse(BufferedReader(StringReader(csv)), ZoneId.of("Europe/Rome"))
        assertEquals(2, res.entries.size)
        assertEquals(MealSlot.BEVERAGES, res.entries[0].mealSlot)
        assertEquals(MealSlot.BEVERAGES, res.entries[1].mealSlot)
        assertEquals(65.0, res.entries[0].extraNutrients["caffeine_mg"] ?: 0.0, 0.01)
    }
}
