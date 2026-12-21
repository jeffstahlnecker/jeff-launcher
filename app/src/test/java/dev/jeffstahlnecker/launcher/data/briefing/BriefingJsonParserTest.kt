package dev.jeffstahlnecker.launcher.data.briefing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BriefingJsonParserTest {

    @Test
    fun `parses nested claude miniflux sections with items`() {
        val raw = """
            {
              "title": "Morning Digest",
              "generated_at": "2026-12-21T07:00:00Z",
              "sections": [
                {
                  "heading": "Product & Tech",
                  "items": [
                    {
                      "title": "On-device AI update",
                      "summary": "Faster local inference on Android.",
                      "url": "https://example.com/ai",
                      "source": "Ars Technica"
                    }
                  ]
                },
                {
                  "heading": "World",
                  "items": [
                    {
                      "title": "Rail integration",
                      "body": "Cross-border tickets launch in 2027.",
                      "link": "https://example.com/rail"
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val parsed = BriefingJsonParser.parse(raw)
        assertNotNull(parsed)
        assertEquals("Morning Digest", parsed!!.title)
        assertEquals("2026-12-21T07:00:00Z", parsed.generatedAt)
        assertEquals(2, parsed.groups.size)
        assertEquals("Product & Tech", parsed.groups[0].heading)
        assertEquals("Ars Technica", parsed.groups[0].items[0].source)
        assertEquals("https://example.com/ai", parsed.groups[0].items[0].url)
        assertEquals("World", parsed.groups[1].heading)
        assertEquals("Cross-border tickets launch in 2027.", parsed.groups[1].items[0].summary)
        assertEquals("https://example.com/rail", parsed.groups[1].items[0].url)
    }

    @Test
    fun `parses flat items object and top level array`() {
        val flatObj = """{"items": [{"title": "Story A", "summary": "Summary A"}]}"""
        val p1 = BriefingJsonParser.parse(flatObj)
        assertNotNull(p1)
        assertEquals(1, p1!!.groups.size)
        assertEquals("Story A", p1.groups[0].items[0].title)

        val arr = """[{"title": "Story B", "url": "https://example.com/b"}]"""
        val p2 = BriefingJsonParser.parse(arr)
        assertNotNull(p2)
        assertEquals("Story B", p2!!.groups[0].items[0].title)
        assertEquals("https://example.com/b", p2.groups[0].items[0].url)
    }

    @Test
    fun `returns null on malformed or empty json`() {
        assertNull(BriefingJsonParser.parse("not json"))
        assertNull(BriefingJsonParser.parse("""{"sections": []}"""))
        assertNull(BriefingJsonParser.parse("[]"))
    }
}
