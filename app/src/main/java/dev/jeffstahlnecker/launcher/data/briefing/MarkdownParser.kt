package dev.jeffstahlnecker.launcher.data.briefing

import kotlinx.serialization.Serializable

@Serializable
enum class BriefingFormat {
    HTML,
    JSON,
    MARKDOWN,
    LIVE_URL
}

sealed interface BriefingSpan {
    data class Text(val text: String, val bold: Boolean = false) : BriefingSpan
    data class Link(val label: String, val url: String) : BriefingSpan
}

sealed interface BriefingBlock {
    data class Heading(val level: Int, val text: String) : BriefingBlock
    data class Paragraph(val spans: List<BriefingSpan>) : BriefingBlock
    data class BulletItem(val spans: List<BriefingSpan>) : BriefingBlock
    data class Quote(val text: String) : BriefingBlock
    data object Divider : BriefingBlock
}

object MarkdownParser {

    fun detectFormat(raw: String, contentType: String? = null, fileName: String? = null): BriefingFormat {
        val ct = contentType?.lowercase().orEmpty()
        val fn = fileName?.lowercase().orEmpty()
        val trimmed = raw.trimStart()

        if (ct.contains("html") || fn.endsWith(".html") || fn.endsWith(".htm")) {
            return BriefingFormat.HTML
        }
        if (ct.contains("json") || fn.endsWith(".json")) {
            return BriefingFormat.JSON
        }
        if (ct.contains("markdown") || fn.endsWith(".md") || fn.endsWith(".markdown")) {
            return BriefingFormat.MARKDOWN
        }

        val lowerPrefix = trimmed.take(120).lowercase()
        if (lowerPrefix.startsWith("<!doctype html") ||
            lowerPrefix.startsWith("<html") ||
            lowerPrefix.startsWith("<head") ||
            lowerPrefix.startsWith("<body") ||
            lowerPrefix.startsWith("<article") ||
            lowerPrefix.startsWith("<div")
        ) {
            return BriefingFormat.HTML
        }

        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            return BriefingFormat.JSON
        }

        return BriefingFormat.MARKDOWN
    }

    fun parseMarkdown(raw: String): List<BriefingBlock> {
        val lines = raw.replace("\r\n", "\n").lines()
        val blocks = mutableListOf<BriefingBlock>()
        val paragraphLines = mutableListOf<String>()

        fun flushParagraph() {
            if (paragraphLines.isNotEmpty()) {
                val joined = paragraphLines.joinToString(" ").trim()
                if (joined.isNotEmpty()) {
                    blocks += BriefingBlock.Paragraph(parseInline(joined))
                }
                paragraphLines.clear()
            }
        }

        for (rawLine in lines) {
            val line = rawLine.trim()
            when {
                line.isEmpty() -> flushParagraph()
                line == "---" || line == "***" || line == "___" -> {
                    flushParagraph()
                    blocks += BriefingBlock.Divider
                }

                line.startsWith("#") -> {
                    val hashes = line.takeWhile { it == '#' }.length
                    val text = line.drop(hashes).trim()
                    if (hashes in 1..6 && text.isNotEmpty()) {
                        flushParagraph()
                        blocks += BriefingBlock.Heading(hashes, text)
                    } else {
                        paragraphLines += line
                    }
                }

                line.startsWith("- ") || line.startsWith("* ") || line.startsWith("• ") -> {
                    flushParagraph()
                    blocks += BriefingBlock.BulletItem(parseInline(line.drop(2).trim()))
                }

                line.startsWith("> ") -> {
                    flushParagraph()
                    blocks += BriefingBlock.Quote(line.drop(2).trim())
                }

                else -> paragraphLines += line
            }
        }
        flushParagraph()
        return blocks
    }

    internal fun parseInline(text: String): List<BriefingSpan> {
        val spans = mutableListOf<BriefingSpan>()
        val tokenRegex = Regex("""\[([^\]]+)\]\((https?://[^)\s]+)\)|\*\*([^*]+)\*\*""")
        var cursor = 0
        for (match in tokenRegex.findAll(text)) {
            if (match.range.first > cursor) {
                spans += BriefingSpan.Text(text.substring(cursor, match.range.first))
            }
            val linkLabel = match.groups[1]?.value
            val linkUrl = match.groups[2]?.value
            val boldText = match.groups[3]?.value
            when {
                linkLabel != null && linkUrl != null -> spans += BriefingSpan.Link(linkLabel, linkUrl)
                boldText != null -> spans += BriefingSpan.Text(boldText, bold = true)
            }
            cursor = match.range.last + 1
        }
        if (cursor < text.length) {
            spans += BriefingSpan.Text(text.substring(cursor))
        }
        return spans.ifEmpty { listOf(BriefingSpan.Text(text)) }
    }
}
