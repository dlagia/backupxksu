package me.weishu.kernelsu.ui.component.markdown

import org.jsoup.nodes.Element
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeDocumentTest {

    private fun single(content: String, isMarkdown: Boolean): Element =
        NativeDocument.parse(content, isMarkdown).blocks.single().single() as Element

    @Test
    fun rendersMarkdown() {
        val paragraph = single("a **b**", isMarkdown = true)
        assertEquals("p", paragraph.normalName())
        assertEquals("b", paragraph.selectFirst("strong")?.text())
    }

    @Test
    fun showsSourceWhenInlineMarksNestTooDeep() {
        val depth = 50_000
        val block = single("**a ".repeat(depth) + "a** ".repeat(depth), isMarkdown = true)
        assertEquals("pre", block.normalName())
    }

    @Test
    fun limitsHtmlDepth() {
        val root = single("<div>".repeat(5_000) + "x", isMarkdown = false)
        assertTrue(root.select("*").maxOf { it.parents().size } < 200)
    }
}
