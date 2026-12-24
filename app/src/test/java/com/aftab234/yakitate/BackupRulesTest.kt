package com.aftab234.yakitate

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/** The README promises the diary stays on the phone, so no storage area may reach a cloud backup. */
class BackupRulesTest {

    private val allDomains = setOf(
        "root", "file", "database", "sharedpref", "external",
        "device_root", "device_file", "device_database", "device_sharedpref"
    )

    private fun parse(path: String): Element =
        DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/main", path)).documentElement

    private fun Element.children(tag: String): List<Element> {
        val nodes = getElementsByTagName(tag)
        return (0 until nodes.length).map { nodes.item(it) as Element }
    }

    private fun assertExcludesEverything(section: Element) {
        assertTrue(section.children("include").isEmpty())
        val excluded = section.children("exclude")
        assertTrue(excluded.all { it.getAttribute("path") == "." })
        assertEquals(allDomains, excluded.map { it.getAttribute("domain") }.toSet())
    }

    @Test
    fun cloudBackupExcludesEveryStorageArea() {
        assertExcludesEverything(parse("res/xml/data_extraction_rules.xml").children("cloud-backup").single())
        assertExcludesEverything(parse("res/xml/backup_rules.xml"))
    }

    @Test
    fun phoneToPhoneTransferStaysAvailable() {
        assertTrue(parse("res/xml/data_extraction_rules.xml").children("device-transfer").isEmpty())
    }

    @Test
    fun manifestPointsAtBothRuleFiles() {
        val app = parse("AndroidManifest.xml").children("application").single()
        assertEquals("@xml/data_extraction_rules", app.getAttribute("android:dataExtractionRules"))
        assertEquals("@xml/backup_rules", app.getAttribute("android:fullBackupContent"))
    }
}
