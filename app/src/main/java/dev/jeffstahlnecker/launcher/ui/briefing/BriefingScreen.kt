package dev.jeffstahlnecker.launcher.ui.briefing

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.jeffstahlnecker.launcher.data.briefing.BriefingBlock
import dev.jeffstahlnecker.launcher.data.briefing.BriefingFormat
import dev.jeffstahlnecker.launcher.data.briefing.BriefingSpan
import dev.jeffstahlnecker.launcher.data.briefing.CachedBriefing
import dev.jeffstahlnecker.launcher.data.briefing.MarkdownParser
import dev.jeffstahlnecker.launcher.ui.theme.LauncherColors
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun BriefingScreen(
    briefing: CachedBriefing?,
    isLoading: Boolean,
    error: String?,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xE60B1018))
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Personal Briefing",
                    color = LauncherColors.TextPrimary,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                val subtitle = briefing?.let {
                    val time = Instant.ofEpochMilli(it.updatedAtEpochMillis)
                        .atZone(ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("HH:mm"))
                    "${it.sourceLabel} · $time"
                } ?: "Claude + Miniflux artifact"
                Text(
                    text = subtitle,
                    color = LauncherColors.TextSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = LauncherColors.WorkAccent
                    )
                } else {
                    IconButton(onClick = onRefresh) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Refresh briefing",
                            tint = LauncherColors.TextPrimary
                        )
                    }
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Configure briefing",
                        tint = LauncherColors.TextPrimary
                    )
                }
            }
        }

        if (!error.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x33F87171))
                    .border(1.dp, Color(0x66F87171), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = error,
                    color = Color(0xFFFECACA),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (briefing == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No briefing loaded yet.\nConfigure a URL or local file in Settings.",
                    color = LauncherColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            when (briefing.format) {
                BriefingFormat.HTML -> HtmlBriefingView(
                    html = briefing.content,
                    onExternalUrl = onOpenExternalUrl,
                    modifier = Modifier.weight(1f)
                )

                BriefingFormat.MARKDOWN -> MarkdownBriefingView(
                    markdown = briefing.content,
                    onExternalUrl = onOpenExternalUrl,
                    modifier = Modifier.weight(1f)
                )

                BriefingFormat.JSON -> JsonBriefingView(
                    rawJson = briefing.content,
                    onExternalUrl = onOpenExternalUrl,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun HtmlBriefingView(
    html: String,
    onExternalUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp)),
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val url = request?.url?.toString() ?: return false
                        if (url.startsWith("http://") || url.startsWith("https://")) {
                            onExternalUrl(url)
                            return true
                        }
                        return false
                    }
                }
            }
        },
        update = { webView ->
            webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
        }
    )
}

@Composable
private fun MarkdownBriefingView(
    markdown: String,
    onExternalUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val blocks = remember(markdown) { MarkdownParser.parseMarkdown(markdown) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is BriefingBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge
                        2 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.titleSmall
                    }
                    Text(
                        text = block.text,
                        color = if (block.level == 1) LauncherColors.TextPrimary else LauncherColors.WorkAccent,
                        style = style,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = if (block.level <= 2) 6.dp else 2.dp)
                    )
                }

                is BriefingBlock.Paragraph -> {
                    RichSpanText(
                        spans = block.spans,
                        onOpenExternalUrl = onExternalUrl
                    )
                }

                is BriefingBlock.BulletItem -> {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "•",
                            color = LauncherColors.HomeAccent,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        RichSpanText(
                            spans = block.spans,
                            onOpenExternalUrl = onExternalUrl,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is BriefingBlock.Quote -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(LauncherColors.SurfaceCard)
                            .padding(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(36.dp)
                                .background(LauncherColors.HomeAccent)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = block.text,
                            color = LauncherColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                BriefingBlock.Divider -> {
                    HorizontalDivider(color = LauncherColors.GlassBorder)
                }
            }
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun RichSpanText(
    spans: List<BriefingSpan>,
    onOpenExternalUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val annotated = remember(spans) {
        buildAnnotatedString {
            spans.forEach { span ->
                when (span) {
                    is BriefingSpan.Text -> {
                        val start = length
                        append(span.text)
                        if (span.bold) {
                            addStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = LauncherColors.TextPrimary), start, length)
                        }
                    }

                    is BriefingSpan.Link -> {
                        val start = length
                        append(span.label)
                        addStyle(
                            SpanStyle(
                                color = LauncherColors.WorkAccent,
                                textDecoration = TextDecoration.Underline,
                                fontWeight = FontWeight.Medium
                            ),
                            start,
                            length
                        )
                        addStringAnnotation("URL", span.url, start, length)
                    }
                }
            }
        }
    }

    ClickableText(
        text = annotated,
        style = MaterialTheme.typography.bodyMedium.copy(color = LauncherColors.TextSecondary),
        modifier = modifier,
        onClick = { offset ->
            annotated.getStringAnnotations("URL", offset, offset).firstOrNull()?.let { ann ->
                onOpenExternalUrl(ann.item)
            }
        }
    )
}

@Composable
private fun JsonBriefingView(
    rawJson: String,
    onExternalUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sections = remember(rawJson) { parseJsonSections(rawJson) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (sections.isEmpty()) {
            Text(
                text = rawJson,
                color = LauncherColors.TextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        } else {
            sections.forEach { sec ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(LauncherColors.SurfaceCard)
                        .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(14.dp))
                        .let { mod ->
                            if (!sec.url.isNullOrBlank()) mod.clickable { onExternalUrl(sec.url) } else mod
                        }
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(sec.title, color = LauncherColors.TextPrimary, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    if (sec.body.isNotBlank()) {
                        Text(sec.body, color = LauncherColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

private data class SimpleJsonSection(val title: String, val body: String, val url: String?)

private fun parseJsonSections(raw: String): List<SimpleJsonSection> {
    return runCatching {
        val elem = Json.parseToJsonElement(raw)
        val array: JsonArray = when {
            elem is JsonArray -> elem
            elem is JsonObject && elem["items"] is JsonArray -> elem["items"] as JsonArray
            elem is JsonObject && elem["sections"] is JsonArray -> elem["sections"] as JsonArray
            else -> return emptyList()
        }
        array.mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            val title = obj["title"]?.jsonPrimitive?.content ?: obj["heading"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val body = obj["summary"]?.jsonPrimitive?.content ?: obj["body"]?.jsonPrimitive?.content.orEmpty()
            val url = obj["url"]?.jsonPrimitive?.content ?: obj["link"]?.jsonPrimitive?.content
            SimpleJsonSection(title, body, url)
        }
    }.getOrDefault(emptyList())
}
