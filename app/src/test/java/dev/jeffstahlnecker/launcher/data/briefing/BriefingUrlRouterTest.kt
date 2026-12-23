package dev.jeffstahlnecker.launcher.data.briefing

import dev.jeffstahlnecker.launcher.domain.model.BriefingBrowserTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BriefingUrlRouterTest {

    @Test
    fun normalizeUrlPrependsHttpsWhenMissingScheme() {
        assertEquals("https://claude.ai/artifacts/123", BriefingUrlRouter.normalizeUrl("claude.ai/artifacts/123"))
        assertEquals("http://100.64.0.10:8080/briefing.html", BriefingUrlRouter.normalizeUrl("http://100.64.0.10:8080/briefing.html"))
        assertEquals("", BriefingUrlRouter.normalizeUrl("   "))
    }

    @Test
    fun shouldUseLiveWebForClaudeDomainsOnly() {
        assertTrue(BriefingUrlRouter.shouldUseLiveWebForUrl("https://claude.ai/artifacts/my-briefing"))
        assertTrue(BriefingUrlRouter.shouldUseLiveWebForUrl("https://sub.claude.site/share/abc"))
        assertTrue(BriefingUrlRouter.shouldUseLiveWebForUrl("https://12345.claudeusercontent.com/index.html"))
        assertFalse(BriefingUrlRouter.shouldUseLiveWebForUrl("http://100.64.0.10:8080/briefing.html"))
        assertFalse(BriefingUrlRouter.shouldUseLiveWebForUrl("https://miniflux.example.com/briefing.md"))
        assertFalse(BriefingUrlRouter.shouldUseLiveWebForUrl("https://notclaude.ai/fake"))
    }

    @Test
    fun shouldKeepInWebViewRetainsClaudeAndAuthHostsAndRoutesNewsExternally() {
        val base = "https://claude.ai/artifacts/daily-brief"
        assertTrue(BriefingUrlRouter.shouldKeepInWebView("https://claude.ai/login", base))
        assertTrue(BriefingUrlRouter.shouldKeepInWebView("https://accounts.google.com/o/oauth2/auth", base))
        assertTrue(BriefingUrlRouter.shouldKeepInWebView("https://challenges.cloudflare.com/turnstile", base))
        assertTrue(BriefingUrlRouter.shouldKeepInWebView("https://console.anthropic.com/oauth", base))
        assertTrue(BriefingUrlRouter.shouldKeepInWebView("https://abc.claudeusercontent.com/frame", base))
        assertFalse(BriefingUrlRouter.shouldKeepInWebView("https://www.tagesschau.de/ausland/article", base))
        assertFalse(BriefingUrlRouter.shouldKeepInWebView("https://news.ycombinator.com/item?id=1", base))
    }

    @Test
    fun shouldKeepInWebViewRetainsEnterpriseSsoHostsAndRoutesHeiseExternally() {
        val base = "https://claude.ai/artifacts/daily-brief"
        assertTrue(BriefingUrlRouter.shouldKeepInWebView("https://company.okta.com/oauth2/v1/authorize", base))
        assertTrue(BriefingUrlRouter.shouldKeepInWebView("https://login.microsoftonline.com/common/oauth2", base))
        assertTrue(BriefingUrlRouter.shouldKeepInWebView("https://tenant.auth0.com/authorize", base))
        assertTrue(BriefingUrlRouter.shouldKeepInWebView("https://api-123.duosecurity.com/frame", base))
        assertTrue(BriefingUrlRouter.shouldKeepInWebView("https://team.cloudflareaccess.com/cdn-cgi/access/login", base))
        assertFalse(BriefingUrlRouter.shouldKeepInWebView("https://www.heise.de/news/example-123.html", base))
    }

    @Test
    fun browserTargetLabelMatchesExpectedNames() {
        assertEquals("Work Chrome", BriefingUrlRouter.browserTargetLabel(BriefingBrowserTarget.WORK_CHROME))
        assertEquals("Chrome", BriefingUrlRouter.browserTargetLabel(BriefingBrowserTarget.CHROME))
        assertEquals("Brave", BriefingUrlRouter.browserTargetLabel(BriefingBrowserTarget.BRAVE))
        assertEquals("Browser", BriefingUrlRouter.browserTargetLabel(BriefingBrowserTarget.SYSTEM_CHOOSER))
    }

    @Test
    fun sanitizeUserAgentRemovesWebViewMarkers() {
        val raw = "Mozilla/5.0 (Linux; Android 16; SM-S948B; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/134.0.0.0 Mobile Safari/537.36"
        val cleaned = BriefingUrlRouter.sanitizeUserAgent(raw)
        assertFalse(cleaned.contains("; wv"))
        assertFalse(cleaned.contains("Version/4.0"))
        assertTrue(cleaned.contains("Chrome/134.0.0.0"))
    }
}
