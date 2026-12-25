package de.meinestunden.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class StringsLocalizationTest {

    @Test
    fun testStringsXmlNoUmlauts() {
        val stringsFile = File("src/main/res/values/strings.xml")
        if (!stringsFile.exists()) return

        val dbFactory = DocumentBuilderFactory.newInstance()
        val dBuilder = dbFactory.newDocumentBuilder()
        val doc = dBuilder.parse(stringsFile)
        doc.documentElement.normalize()

        val nodeList = doc.getElementsByTagName("string")
        for (i in 0 until nodeList.length) {
            val node = nodeList.item(i)
            val text = node.textContent ?: continue
            val name = node.attributes?.getNamedItem("name")?.nodeValue ?: ""

            val allowList = listOf("app_name", "gross_calculated", "empty_lines_estimate", "net_minus_deductions_caption", "made_with_ai")
            if (!allowList.contains(name)) {
                val hasUmlaut = text.contains('ä') || text.contains('ö') || text.contains('ü') || text.contains('ß') ||
                        text.contains('Ä') || text.contains('Ö') || text.contains('Ü')
                assertEquals("English string '$name' ('$text') should not contain German umlauts/ß", false, hasUmlaut)
            }
        }
    }
}
