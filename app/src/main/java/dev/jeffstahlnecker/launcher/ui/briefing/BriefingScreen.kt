package dev.jeffstahlnecker.launcher.ui.briefing

import android.annotation.SuppressLint
import android.os.Build
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.jeffstahlnecker.launcher.data.briefing.BriefingBlock
import dev.jeffstahlnecker.launcher.data.briefing.BriefingFormat
import dev.jeffstahlnecker.launcher.data.briefing.BriefingJsonParser
import dev.jeffstahlnecker.launcher.data.briefing.BriefingSpan
import dev.jeffstahlnecker.launcher.data.briefing.BriefingUrlRouter
import dev.jeffstahlnecker.launcher.data.briefing.CachedBriefing
import dev.jeffstahlnecker.launcher.data.briefing.MarkdownParser
import dev.jeffstahlnecker.launcher.domain.model.BriefingBrowserTarget
import dev.jeffstahlnecker.launcher.ui.theme.LauncherColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BriefingScreen(
    briefing: CachedBriefing?,
    isLoading: Boolean,
    error: String?,
    allowHtmlJavaScript: Boolean = true,
    configuredUrl: String = "",
    browserTarget: BriefingBrowserTarget = BriefingBrowserTarget.WORK_CHROME,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    onOpenBriefingInBrowser: (String) -> Unit = onOpenExternalUrl,
    modifier: Modifier = Modifier
) {
    var liveWebReloadToken by remember { mutableIntStateOf(0) }
    var liveWebCanGoBack by remember { mutableStateOf(false) }
    var liveWebLoading by remember { mutableStateOf(false) }
    var liveWebViewRef by remember { mutableStateOf<WebView?>(null) }

    val isLiveWeb = briefing?.format == BriefingFormat.LIVE_URL
    val browserLabel = BriefingUrlRouter.browserTargetLabel(browserTarget)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LauncherColors.BriefingScrim)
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
                    if (it.format == BriefingFormat.LIVE_URL) {
                        "${it.sourceLabel} · Live session"
                    } else {
                        val time = Instant.ofEpochMilli(it.updatedAtEpochMillis)
                            .atZone(ZoneId.systemDefault())
                            .format(DateTimeFormatter.ofPattern("HH:mm"))
                        "${it.sourceLabel} · $time"
                    }
                } ?: "Claude + Miniflux artifact"
                Text(
                    text = subtitle,
                    color = LauncherColors.TextSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isLiveWeb && liveWebCanGoBack) {
                    IconButton(onClick = { liveWebViewRef?.goBack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                            tint = LauncherColors.TextPrimary
                        )
                    }
                }
                if (!isLiveWeb && configuredUrl.isNotBlank()) {
                    IconButton(onClick = { onOpenBriefingInBrowser(configuredUrl) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = "Open in $browserLabel",
                            tint = LauncherColors.TextPrimary
                        )
                    }
                }
                if (isLoading || (isLiveWeb && liveWebLoading)) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .size(18.dp),
                        strokeWidth = 2.dp,
                        color = LauncherColors.WorkAccent
                    )
                } else {
                    IconButton(onClick = {
                        if (isLiveWeb) liveWebReloadToken += 1
                        onRefresh()
                    }) {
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

        if (isLiveWeb) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(LauncherColors.GlassDark)
                    .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Live session · or open in $browserLabel",
                    color = LauncherColors.TextSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.weight(1f),
                    maxLines = 1
                )
                Spacer(modifier = Modifier.width(8.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(LauncherColors.WorkAccent.copy(alpha = 0.16f))
                        .border(1.dp, LauncherColors.WorkAccent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                        .clickable { onOpenBriefingInBrowser(liveWebViewRef?.url ?: briefing.content) }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = browserLabel,
                        color = LauncherColors.TextPrimary,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = "Open in $browserLabel",
                        tint = LauncherColors.TextPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        if (!error.isNullOrBlank()) {
            val isStaleWarning = briefing != null
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isStaleWarning) LauncherColors.WarningContainer else LauncherColors.ErrorContainer)
                    .border(
                        1.dp,
                        if (isStaleWarning) LauncherColors.WarningBorder else LauncherColors.ErrorBorder,
                        RoundedCornerShape(12.dp)
                    )
                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isStaleWarning) "Showing cached briefing · $error" else error,
                    color = if (isStaleWarning) LauncherColors.WarningText else LauncherColors.ErrorText,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onRefresh) {
                    Text(
                        text = "Retry",
                        color = if (isStaleWarning) LauncherColors.WarningText else LauncherColors.ErrorText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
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
                BriefingFormat.LIVE_URL -> LiveWebBriefingView(
                    url = briefing.content,
                    reloadToken = liveWebReloadToken,
                    onWebViewReady = { liveWebViewRef = it },
                    onLoadingChanged = { liveWebLoading = it },
                    onCanGoBackChanged = { liveWebCanGoBack = it },
                    onExternalUrl = onOpenExternalUrl,
                    modifier = Modifier.weight(1f)
                )

                BriefingFormat.HTML -> HtmlBriefingView(
                    html = briefing.content,
                    allowJavaScript = allowHtmlJavaScript,
                    onExternalUrl = onOpenExternalUrl,
                    modifier = Modifier.weight(1f)
                )

                BriefingFormat.MARKDOWN -> PullToRefreshBox(
                    isRefreshing = isLoading,
                    onRefresh = onRefresh,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    MarkdownBriefingView(
                        markdown = briefing.content,
                        onExternalUrl = onOpenExternalUrl,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                BriefingFormat.JSON -> PullToRefreshBox(
                    isRefreshing = isLoading,
                    onRefresh = onRefresh,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    JsonBriefingView(
                        rawJson = briefing.content,
                        onExternalUrl = onOpenExternalUrl,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun LiveWebBriefingView(
    url: String,
    reloadToken: Int,
    onWebViewReady: (WebView) -> Unit,
    onLoadingChanged: (Boolean) -> Unit,
    onCanGoBackChanged: (Boolean) -> Unit,
    onExternalUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var lastLoadedUrl by remember { mutableStateOf("") }
    var lastReloadToken by remember { mutableIntStateOf(reloadToken) }
    val latestUrl by rememberUpdatedState(url)
    val latestOnLoadingChanged by rememberUpdatedState(onLoadingChanged)
    val latestOnCanGoBackChanged by rememberUpdatedState(onCanGoBackChanged)
    val latestOnExternalUrl by rememberUpdatedState(onExternalUrl)

    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp)),
        factory = { context ->
            WebView(context).apply {
                val webView = this
                CookieManager.getInstance().apply {
                    setAcceptCookie(true)
                    setAcceptThirdPartyCookies(webView, true)
                }
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                @Suppress("DEPRECATION")
                settings.databaseEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                settings.userAgentString = BriefingUrlRouter.sanitizeUserAgent(settings.userAgentString)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    settings.isAlgorithmicDarkeningAllowed = true
                }
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun onPageStarted(
                        view: WebView?,
                        pageUrl: String?,
                        favicon: android.graphics.Bitmap?
                    ) {
                        latestOnLoadingChanged(true)
                        latestOnCanGoBackChanged(view?.canGoBack() == true)
                    }

                    override fun onPageFinished(view: WebView?, pageUrl: String?) {
                        latestOnLoadingChanged(false)
                        latestOnCanGoBackChanged(view?.canGoBack() == true)
                        CookieManager.getInstance().flush()
                    }

                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val target = request?.url?.toString() ?: return false
                        if (target.startsWith("http://") || target.startsWith("https://")) {
                            return if (BriefingUrlRouter.shouldKeepInWebView(target, latestUrl)) {
                                false
                            } else {
                                latestOnExternalUrl(target)
                                true
                            }
                        }
                        return false
                    }
                }
                onWebViewReady(this)
            }
        },
        update = { webView ->
            onWebViewReady(webView)
            if (url.isNotBlank() && url != lastLoadedUrl) {
                lastLoadedUrl = url
                lastReloadToken = reloadToken
                webView.loadUrl(url)
            } else if (reloadToken != lastReloadToken) {
                lastReloadToken = reloadToken
                webView.reload()
            }
        }
    )
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun HtmlBriefingView(
    html: String,
    allowJavaScript: Boolean,
    onExternalUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var lastLoadedHtml by remember { mutableStateOf("") }
    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp)),
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = allowJavaScript
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.domStorageEnabled = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    settings.isAlgorithmicDarkeningAllowed = true
                }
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
            if (webView.settings.javaScriptEnabled != allowJavaScript) {
                webView.settings.javaScriptEnabled = allowJavaScript
            }
            if (html != lastLoadedHtml) {
                lastLoadedHtml = html
                webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
            }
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
                            addStyle(
                                SpanStyle(fontWeight = FontWeight.SemiBold, color = LauncherColors.TextPrimary),
                                start,
                                length
                            )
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
    val parsed = remember(rawJson) { BriefingJsonParser.parse(rawJson) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (parsed == null) {
            Text(
                text = rawJson,
                color = LauncherColors.TextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        } else {
            if (!parsed.title.isNullOrBlank() || !parsed.generatedAt.isNullOrBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    parsed.title?.takeIf { it.isNotBlank() }?.let { title ->
                        Text(
                            text = title,
                            color = LauncherColors.TextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    parsed.generatedAt?.takeIf { it.isNotBlank() }?.let { ts ->
                        Text(
                            text = ts,
                            color = LauncherColors.TextSecondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            parsed.groups.forEach { group ->
                if (!group.heading.isNullOrBlank()) {
                    Text(
                        text = group.heading,
                        color = LauncherColors.WorkAccent,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                group.items.forEach { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(LauncherColors.SurfaceCard)
                            .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(14.dp))
                            .let { mod ->
                                if (!item.url.isNullOrBlank()) mod.clickable { onExternalUrl(item.url) } else mod
                            }
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.title,
                                color = LauncherColors.TextPrimary,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            item.source?.let { src ->
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = src,
                                    color = LauncherColors.HomeAccent,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                        if (item.summary.isNotBlank()) {
                            Text(
                                text = item.summary,
                                color = LauncherColors.TextSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}
