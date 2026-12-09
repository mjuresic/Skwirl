package com.mobile.skwirl

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class LocalizationCoverageTest {
    @Test
    fun everyDefaultStringAndPluralHasACroatianEntry() {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").isFile }
        val defaults =
            root
                .walkTopDown()
                .onEnter { directory -> !directory.name.startsWith('.') && directory.name != "build" }
                .filter { it.invariantSeparatorsPath.endsWith("/src/main/res/values/strings.xml") }
                .toList()
        assertTrue("No default string files found under ${root.name}", defaults.isNotEmpty())
        for (english in defaults) {
            val module = english.relativeTo(root).invariantSeparatorsPath.substringBefore("/src/main/")
            val croatian = File(root, "$module/src/main/res/values-hr/${english.name}")
            assertTrue("$module is missing values-hr/${english.name}", croatian.isFile)

            val defaultResources = resources(english)
            val croatianResources = resources(croatian)
            assertEquals(module, defaultResources.keys, croatianResources.keys)
            croatianResources.forEach { (key, translation) ->
                val expectedArguments = arguments(defaultResources.getValue(key).textContent).toSet()
                if (translation.tagName == "plurals") {
                    assertPluralForms("$module $key", translation, expectedArguments)
                } else {
                    assertEquals("$module $key", expectedArguments, arguments(translation.textContent).toSet())
                }
            }
        }
    }

    private fun assertPluralForms(
        label: String,
        translation: Element,
        expectedArguments: Set<String>,
    ) {
        val items = translation.getElementsByTagName("item")
        val forms = (0 until items.length).map { items.item(it) as Element }
        assertEquals(label, listOf("few", "one", "other"), forms.map { it.getAttribute("quantity") }.sorted())
        for (form in forms) assertEquals(label, expectedArguments, arguments(form.textContent).toSet())
    }

    private fun resources(file: File): Map<String, Element> {
        val children =
            DocumentBuilderFactory
                .newInstance()
                .newDocumentBuilder()
                .parse(file)
                .documentElement.childNodes
        return (0 until children.length)
            .mapNotNull { children.item(it) as? Element }
            .filter { it.tagName == "string" || it.tagName == "plurals" }
            .filter { it.getAttribute("translatable") != "false" }
            .associateBy { "${it.tagName}/${it.getAttribute("name")}" }
    }

    private fun arguments(text: String): List<String> = FormatArgument.findAll(text).map { it.value }.toList()

    private companion object {
        val FormatArgument = Regex("%(?:[1-9][0-9]*\\$)?[ds]")
    }
}
