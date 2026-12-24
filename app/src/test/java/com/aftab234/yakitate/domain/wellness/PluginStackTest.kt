package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.domain.nutrition.FoodFlag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PluginStackTest {

    private val bundled: Map<String, AiSkillPlugin> by lazy {
        val dir = listOf(File("src/main/assets/plugins"), File("app/src/main/assets/plugins")).first { it.isDirectory }
        dir.listFiles { f -> f.extension == "md" }!!.sortedBy { it.name }
            .associate { it.name to (PluginCatalog.parse(it.readText()) ?: error("${it.name} has no id")) }
    }

    private fun plugin(id: String, catalogId: String = "", text: String = "Rule of $id") =
        AiSkillPlugin(id = id, name = id, instructions = text, catalogId = catalogId)

    @Test
    fun everyBundledPluginIsCompleteInBothLanguages() {
        assertEquals(18, bundled.size)
        assertEquals("ids must be unique", 18, bundled.values.map { it.catalogId }.toSet().size)
        bundled.forEach { (file, p) ->
            listOf(p.name, p.nameIt, p.description, p.descriptionIt).forEach { assertTrue(file, it.isNotBlank()) }
            assertEquals(file, p.note.isBlank(), p.noteIt.isBlank())
            assertTrue(file, p.reminders.all { it.textIt.isNotBlank() })
            assertTrue(file, p.sources.all { it.startsWith("https://") })
            assertTrue("$file claims numbers without a source", p.limits.isEmpty() || p.sources.isNotEmpty())
        }
    }

    @Test
    fun noLineOfABundledPluginIsLostWhileReading() {
        val dir = listOf(File("src/main/assets/plugins"), File("app/src/main/assets/plugins")).first { it.isDirectory }
        bundled.forEach { (file, p) ->
            val head = File(dir, file).readText().substringAfter("---").substringBefore("\n---")
            fun value(key: String) = Regex("(?m)^$key: (.+)$").find(head)?.groupValues?.get(1).orEmpty()
            assertEquals(file, value("limits").split(';').count { it.isNotBlank() }, p.limits.size)
            assertEquals(file, value("avoid").split(',').count { it.isNotBlank() }, p.avoid.size)
            assertEquals(file, Regex("(?m)^ {2}- \\d\\d:\\d\\d").findAll(head).count(), p.reminders.size)
            assertEquals(file, Regex("(?m)^ {2}- https://").findAll(head).count(), p.sources.size)
        }
    }

    /** Names and descriptions say what a plugin does with food. Naming an illness would make a health claim. */
    @Test
    fun namesAndDescriptionsMakeNoHealthClaim() {
        val claims = Regex("(?i)cholesterol|colesterolo|diabet|pressure|pressione|triglycer|triglicer|anaemi|anemi|coeliac|celiac|treat|cure|cura\\b|prevent|preven|heal|guari")
        bundled.forEach { (file, p) ->
            listOf(p.name, p.nameIt, p.description, p.descriptionIt).forEach { assertFalse("$file: $it", claims.containsMatchIn(it)) }
        }
    }

    @Test
    fun allBundledPluginsTogetherNeverClash() {
        val sources = bundled.values.map { LimitSource(it.name, isPersonal = false, limits = it.limits) }
        val stack = LimitStacker.stack(sources, kcalTarget = 2000, weightKg = 70.0)
        assertTrue(stack.limits.none { it.isConflict })
        assertEquals(200.0, stack["caffeine_mg"]!!.max!!, 0.0)
        assertEquals(80.0, stack["protein_g"]!!.min!!, 0.0)
    }

    @Test
    fun aSinglePluginIsSentAsWrittenAndSeveralGetOrderedRules() {
        assertEquals("", SkillStack.combineInstructions(emptyList()))
        assertEquals("Rule of a", SkillStack.combineInstructions(listOf(plugin("a"))))

        val both = SkillStack.combineInstructions(listOf(plugin("listed", catalogId = "x"), plugin("own")))
        assertTrue(both.contains("follow the stricter one"))
        assertTrue("the user's own file comes first", both.indexOf("Rule of own") < both.indexOf("Rule of listed"))
        assertTrue(both.contains("own (PERSONAL)"))
        assertFalse(both.contains("listed (PERSONAL)"))
    }

    @Test
    fun updatingFromOneActiveSkillKeepsItOn() {
        val skills = listOf(plugin("a"), plugin("b"))
        assertEquals(setOf("b"), SkillStack.activeIds(skills, savedIds = null, legacyActiveId = "b"))
        assertEquals(setOf("a"), SkillStack.activeIds(skills, savedIds = null, legacyActiveId = "gone"))
        assertEquals(emptySet<String>(), SkillStack.activeIds(skills, savedIds = emptySet(), legacyActiveId = "b"))
        assertEquals(setOf("a"), SkillStack.activeIds(skills, savedIds = setOf("a", "deleted"), legacyActiveId = "b"))
        assertEquals(emptySet<String>(), SkillStack.activeIds(emptyList(), savedIds = null, legacyActiveId = null))
    }

    @Test
    fun theWebsiteListAddsNewPluginsAndNewerVersionsOnly() {
        fun md(id: String, version: Int) = "---\\nid: $id\\nversion: $version\\nname: $id v$version\\n---\\nText"
        val published = PluginCatalog.parsePublished("""{"plugins":["${md("a", 2)}","${md("b", 1)}","${md("c", 1)}","no id here"]}""")
        assertEquals(3, published.size)
        val here = listOf(plugin("list-a", "a").copy(version = 1), plugin("list-b", "b").copy(version = 3))
        val merged = PluginCatalog.merge(here, published).associate { it.catalogId to it.version }
        assertEquals(mapOf("a" to 2, "b" to 3, "c" to 1), merged)
    }

    @Test
    fun switchedOffPluginsChangeNothing() {
        val lowerSalt = bundled.values.first { it.catalogId == "lower-salt" }
        val halal = bundled.values.first { it.catalogId == "halal" }
        val water = bundled.values.first { it.catalogId == "drink-more-water" }
        val skills = listOf(lowerSalt, halal, water)
        val off = WellnessState.build(WellnessSettings(), skills, emptySet(), 2000, 70.0)
        assertTrue(off.limits.limits.isEmpty() && off.avoid.isEmpty() && off.reminders.isEmpty())
        assertEquals(400.0, off.caffeineLimitMg, 0.0)

        val muted = water.reminders.first().id
        val on = WellnessState.build(
            WellnessSettings(avoid = setOf("nuts"), mutedPluginReminders = setOf(muted)), skills, skills.map { it.id }.toSet(), 2000, 70.0
        )
        assertEquals(2000.0, on.limits["sodium_mg"]!!.max!!, 0.0)
        assertEquals(setOf(FoodFlag.PORK, FoodFlag.ALCOHOL, FoodFlag.NUTS), on.avoid)
        assertEquals(3, on.reminders.size)
        assertEquals(listOf(muted), on.reminders.filterNot { it.enabled }.map { it.id })
        assertEquals(setOf(FoodFlag.PORK), on.warningsFor("Pasta alla carbonara").keys)
    }
}
