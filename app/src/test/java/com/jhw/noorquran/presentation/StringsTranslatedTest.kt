package com.jhw.noorquran.presentation

import com.jhw.noorquran.domain.entities.AppLanguage
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/**
 * CLAUDE.md: every string in all eleven languages in the same task. Each translatable string and array of
 * values/ exists in every language with the same placeholders, and no language has one English lacks.
 */
class StringsTranslatedTest {

    private val res = listOf(File("src/main/res"), File("app/src/main/res")).first { it.isDirectory }

    /** Android's own folder name for Indonesian is still the old code. */
    private val folders = (AppLanguage.entries - AppLanguage.ENGLISH).map {
        "values-" + if (it == AppLanguage.INDONESIAN) "in" else it.tag
    }

    private fun elements(folder: String, tag: String): List<Element> {
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File(res, "$folder/strings.xml")).getElementsByTagName(tag)
        return (0 until nodes.length).map { nodes.item(it) as Element }
            .filter { it.getAttribute("translatable") != "false" }
    }

    private fun strings(folder: String) =
        elements(folder, "string").associate { it.getAttribute("name") to it.textContent }

    private fun arrays(folder: String) = elements(folder, "string-array").associate { array ->
        val items = array.getElementsByTagName("item")
        array.getAttribute("name") to (0 until items.length).map { items.item(it).textContent }
    }

    private fun placeholders(text: String) = Regex("%(\\d+\\$)?[sd]").findAll(text).map { it.value }.sorted().toList()

    @Test
    fun `every language has every string with its placeholders`() {
        assertEquals(10, folders.size)
        val english = strings("values")
        assertTrue(english.size > 90)
        folders.forEach { folder ->
            val translated = strings(folder)
            assertEquals("$folder: missing", emptySet<String>(), english.keys - translated.keys)
            assertEquals("$folder: unknown", emptySet<String>(), translated.keys - english.keys)
            english.forEach { (name, text) ->
                val other = translated.getValue(name)
                assertTrue("$folder $name is blank", other.isNotBlank())
                assertEquals("$folder $name placeholders", placeholders(text), placeholders(other))
            }
        }
    }

    /** Each count in each language, with the quantities that language's grammar needs. */
    private fun plurals(folder: String) = elements(folder, "plurals").associate { plural ->
        val items = plural.getElementsByTagName("item")
        plural.getAttribute("name") to (0 until items.length).associate {
            val item = items.item(it) as Element
            item.getAttribute("quantity") to item.textContent
        }
    }

    @Test
    fun `every language has every count, in the forms its grammar has`() {
        val needed = mapOf(
            "values" to setOf("one", "other"), "values-ur" to setOf("one", "other"),
            "values-ar" to setOf("zero", "one", "two", "few", "many", "other"), "values-in" to setOf("other"),
            "values-tr" to setOf("one", "other"), "values-bn" to setOf("one", "other"),
            "values-fr" to setOf("one", "many", "other"), "values-de" to setOf("one", "other"),
            "values-es" to setOf("one", "many", "other"), "values-ms" to setOf("other"),
            "values-bs" to setOf("one", "few", "other"),
        )
        val english = plurals("values")
        assertTrue(english.isNotEmpty())
        (listOf("values") + folders).forEach { folder ->
            val translated = plurals(folder)
            assertEquals("$folder plurals", english.keys, translated.keys)
            translated.forEach { (name, forms) ->
                assertEquals("$folder $name", needed.getValue(folder), forms.keys)
                forms.forEach { (quantity, text) ->
                    assertTrue("$folder $name $quantity", text.isNotBlank())
                    assertEquals("$folder $name $quantity", listOf("%1\$s"), placeholders(text))
                }
            }
        }
    }

    @Test
    fun `every language names the twelve months of both calendars and the eight directions`() {
        (listOf("values") + folders).forEach { folder ->
            val arrays = arrays(folder)
            assertEquals(folder, setOf("hijri_months", "desi_months", "compass_points"), arrays.keys)
            arrays.forEach { (name, items) ->
                val count = if (name == "compass_points") 8 else 12
                assertEquals("$folder $name", count, items.size)
                assertTrue("$folder $name has a blank", items.none { it.isBlank() })
                assertEquals("$folder $name repeats", count, items.toSet().size)
            }
        }
    }

    @Test
    fun `there is a folder for each language and none for dark mode`() {
        val found = res.listFiles()!!.map { it.name }.filter { it.startsWith("values-") && File(res, "$it/strings.xml").exists() }
        assertEquals(folders.toSet(), found.toSet())
        assertTrue(res.listFiles()!!.none { "night" in it.name })
    }
}
