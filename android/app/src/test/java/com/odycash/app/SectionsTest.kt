package com.odycash.app

import com.odycash.app.core.Sections
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** أقسام السوبر ماركت: ١٨ قسم + أخرى، وخريطة الترقية v3 زي ويندوز. */
class SectionsTest {

    private fun schemaGroups(type: String): List<String> {
        val text = File("src/main/assets/biz-schema.json").readText()
        val typeAt = text.indexOf("\"$type\"")
        val g = text.indexOf("\"groups\"", typeAt)
        val a = text.indexOf('[', g)
        val b = text.indexOf(']', a)
        return Regex("\"([^\"]*)\"").findAll(text.substring(a + 1, b)).map { it.groupValues[1] }.toList()
    }

    @Test
    fun supermarketHasEighteenSectionsPlusOther() {
        val g = schemaGroups("super")
        assertEquals(19, g.size)
        assertEquals(18, Sections.realCount(g))
        assertTrue(g.contains(Sections.OTHER))
        assertTrue(g.contains("سجاير وكروت وخدمات"))
    }

    @Test
    fun legacyNamesMapToNewOnes() {
        assertEquals("بقالة جافة", Sections.normalize("بقالة"))
        assertEquals("ألبان وأجبان", Sections.normalize("ألبان وجبن"))
        assertEquals("سناكس وبسكويت", Sections.normalize("حلويات وسناكس"))
        assertEquals("مجمدات", Sections.normalize("مجمدات"))
        assertEquals(Sections.OTHER, Sections.normalize("  "))
    }

    @Test
    fun renameDoesNotDuplicate() {
        assertEquals(listOf("بقالة جافة"), Sections.normalizeAll(listOf("بقالة", "بقالة جافة")))
    }

    @Test
    fun knownUsesNormalizedName() {
        val g = schemaGroups("super")
        assertTrue(Sections.known(g, "مجمدات"))
        assertTrue(Sections.known(g, "بقالة"))
        assertFalse(Sections.known(g, "قسم مخترع"))
    }
}
