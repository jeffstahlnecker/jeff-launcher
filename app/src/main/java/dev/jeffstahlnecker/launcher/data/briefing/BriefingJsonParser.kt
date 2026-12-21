package dev.jeffstahlnecker.launcher.data.briefing

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

data class BriefingJsonItem(
    val title: String,
    val summary: String = "",
    val url: String? = null,
    val source: String? = null
)

data class BriefingJsonGroup(
    val heading: String? = null,
    val items: List<BriefingJsonItem>
)

data class ParsedJsonBriefing(
    val title: String? = null,
    val generatedAt: String? = null,
    val groups: List<BriefingJsonGroup>
)

object BriefingJsonParser {

    fun parse(raw: String): ParsedJsonBriefing? {
        val root = runCatching { Json.parseToJsonElement(raw) }.getOrNull() ?: return null
        return when (root) {
            is JsonArray -> {
                val items = parseItems(root)
                if (items.isEmpty()) null else ParsedJsonBriefing(groups = listOf(BriefingJsonGroup(items = items)))
            }

            is JsonObject -> {
                val docTitle = root.stringOf("title")
                val generatedAt = root.stringOf("generated_at", "generatedAt", "updated_at", "date")

                val sectionsArr = root["sections"] as? JsonArray
                if (sectionsArr != null) {
                    val groups = parseSectionsOrFlat(sectionsArr)
                    if (groups.isEmpty()) null else ParsedJsonBriefing(docTitle, generatedAt, groups)
                } else {
                    val itemsArr = (root["items"] as? JsonArray) ?: (root["entries"] as? JsonArray) ?: return null
                    val items = parseItems(itemsArr)
                    if (items.isEmpty()) null else ParsedJsonBriefing(docTitle, generatedAt, listOf(BriefingJsonGroup(items = items)))
                }
            }

            else -> null
        }
    }

    private fun parseSectionsOrFlat(array: JsonArray): List<BriefingJsonGroup> {
        val nestedGroups = mutableListOf<BriefingJsonGroup>()
        val flatItems = mutableListOf<BriefingJsonItem>()

        for (element in array) {
            val obj = element as? JsonObject ?: continue
            val nestedArr = (obj["items"] as? JsonArray) ?: (obj["entries"] as? JsonArray)
            if (nestedArr != null) {
                val heading = obj.stringOf("heading", "title", "name")
                val items = parseItems(nestedArr)
                if (items.isNotEmpty()) {
                    nestedGroups += BriefingJsonGroup(heading = heading, items = items)
                }
            } else {
                parseItem(obj)?.let { flatItems += it }
            }
        }

        if (flatItems.isNotEmpty()) {
            nestedGroups += BriefingJsonGroup(heading = null, items = flatItems)
        }
        return nestedGroups
    }

    private fun parseItems(array: JsonArray): List<BriefingJsonItem> =
        array.mapNotNull { elem -> (elem as? JsonObject)?.let(::parseItem) }

    private fun parseItem(obj: JsonObject): BriefingJsonItem? {
        val title = obj.stringOf("title", "heading", "name")?.takeIf { it.isNotBlank() } ?: return null
        val summary = obj.stringOf("summary", "body", "description", "snippet").orEmpty()
        val url = obj.stringOf("url", "link")?.takeIf { it.isNotBlank() }
        val source = obj.stringOf("source", "feed", "publisher")?.takeIf { it.isNotBlank() }
        return BriefingJsonItem(title = title, summary = summary, url = url, source = source)
    }

    private fun JsonObject.stringOf(vararg keys: String): String? {
        for (key in keys) {
            val elem: JsonElement = this[key] ?: continue
            if (elem is JsonPrimitive && elem.isString) {
                return elem.content
            }
        }
        return null
    }
}
