package dev.jeffstahlnecker.launcher.data.briefing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownParserTest {

    @Test
    fun `detects html json and markdown formats`() {
        assertEquals(BriefingFormat.HTML, MarkdownParser.detectFormat("<!doctype html><html></html>"))
        assertEquals(BriefingFormat.HTML, MarkdownParser.detectFormat("plain", contentType = "text/html; charset=utf-8"))
        assertEquals(BriefingFormat.JSON, MarkdownParser.detectFormat("{\"sections\": []}"))
        assertEquals(BriefingFormat.MARKDOWN, MarkdownParser.detectFormat("# Briefing\n- Item"))
    }

    @Test
    fun `parses headings bullets links quotes and dividers`() {
        val md = """
            # Morning Briefing
            Read **important** [Story](https://example.com/a) now.

            - First bullet
            > Quick takeaway
            ---
        """.trimIndent()

        val blocks = MarkdownParser.parseMarkdown(md)
        assertEquals(5, blocks.size)
        assertEquals(BriefingBlock.Heading(1, "Morning Briefing"), blocks[0])
        val para = blocks[1] as BriefingBlock.Paragraph
        assertTrue(para.spans.any { it == BriefingSpan.Text("important", bold = true) })
        assertTrue(para.spans.any { it == BriefingSpan.Link("Story", "https://example.com/a") })
        assertTrue(blocks[2] is BriefingBlock.BulletItem)
        assertEquals(BriefingBlock.Quote("Quick takeaway"), blocks[3])
        assertEquals(BriefingBlock.Divider, blocks[4])
    }
}
