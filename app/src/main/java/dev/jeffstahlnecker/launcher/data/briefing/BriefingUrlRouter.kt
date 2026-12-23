package dev.jeffstahlnecker.launcher.data.briefing

import dev.jeffstahlnecker.launcher.domain.model.BriefingBrowserTarget
import java.net.URI

/**
 * Pure URL routing helpers for Live Web briefings (e.g., Claude.ai / Claude Artifacts),
 * keeping Claude & auth hosts inside the persistent WebView while opening article links in Brave.
 */
object BriefingUrlRouter {

    private val CLAUDE_WEB_DOMAINS = listOf(
        "claude.ai",
        "claude.site",
        "claudeusercontent.com"
    )

    private val AUTH_AND_CLAUDE_DOMAINS = CLAUDE_WEB_DOMAINS + listOf(
        "anthropic.com",
        "challenges.cloudflare.com",
        "cloudflareaccess.com",
        "accounts.google.com",
        "myaccount.google.com",
        "login.microsoftonline.com",
        "microsoftonline.com",
        "login.live.com",
        "msftauth.net",
        "msauth.net",
        "okta.com",
        "oktapreview.com",
        "auth0.com",
        "duosecurity.com",
        "onelogin.com",
        "pingidentity.com",
        "pingone.com",
        "appleid.apple.com"
    )

    fun browserTargetLabel(target: BriefingBrowserTarget): String = when (target) {
        BriefingBrowserTarget.WORK_CHROME -> "Work Chrome"
        BriefingBrowserTarget.CHROME -> "Chrome"
        BriefingBrowserTarget.BRAVE -> "Brave"
        BriefingBrowserTarget.SYSTEM_CHOOSER -> "Browser"
    }

    fun normalizeUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    fun extractHost(url: String): String {
        val normalized = normalizeUrl(url)
        if (normalized.isEmpty()) return ""
        val uriHost = runCatching { URI(normalized).host }.getOrNull()
        if (!uriHost.isNullOrBlank()) {
            return uriHost.lowercase().trimEnd('.')
        }
        return normalized
            .substringAfter("://", normalized)
            .substringBefore("/")
            .substringBefore("?")
            .substringBefore("#")
            .substringBefore(":")
            .lowercase()
            .trimEnd('.')
    }

    fun shouldUseLiveWebForUrl(rawUrl: String): Boolean {
        val host = extractHost(rawUrl)
        if (host.isEmpty()) return false
        return CLAUDE_WEB_DOMAINS.any { matchesDomain(host, it) }
    }

    fun shouldKeepInWebView(targetUrl: String, configuredUrl: String): Boolean {
        val targetHost = extractHost(targetUrl)
        if (targetHost.isEmpty()) return false
        val configuredHost = extractHost(configuredUrl)
        if (configuredHost.isNotEmpty() && matchesDomain(targetHost, configuredHost)) {
            return true
        }
        return AUTH_AND_CLAUDE_DOMAINS.any { matchesDomain(targetHost, it) }
    }

    fun sanitizeUserAgent(rawUa: String): String {
        return rawUa
            .replace("; wv", "")
            .replace("Version/4.0 ", "")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
    }

    private fun matchesDomain(host: String, domain: String): Boolean {
        val h = host.lowercase()
        val d = domain.lowercase()
        return h == d || h.endsWith(".$d")
    }
}
