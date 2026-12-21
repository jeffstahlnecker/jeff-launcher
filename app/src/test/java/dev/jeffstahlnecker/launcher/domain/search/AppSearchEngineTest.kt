package dev.jeffstahlnecker.launcher.domain.search

import dev.jeffstahlnecker.launcher.domain.model.AppKey
import dev.jeffstahlnecker.launcher.domain.model.InstalledApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSearchEngineTest {

    private fun app(pkg: String, label: String, work: Boolean = false) = InstalledApp(
        key = AppKey(pkg, "$pkg.MainActivity", if (work) 10L else 0L),
        label = label,
        packageName = pkg,
        activityName = "$pkg.MainActivity",
        userSerialNumber = if (work) 10L else 0L,
        isWorkProfile = work
    )

    private val instagram = app("com.instagram.android", "Instagram")
    private val outlook = app("com.microsoft.office.outlook", "Outlook", work = true)
    private val signal = app("org.thoughtcrime.securesms", "Signal")
    private val brave = app("com.brave.browser", "Brave")
    private val slack = app("com.Slack", "Slack", work = true)
    private val allApps = listOf(instagram, outlook, signal, brave, slack)

    @Test
    fun `instagram is excluded from usage suggestions even with highest launch count`() {
        val excluded = setOf("com.instagram.android")
        val counts = mapOf(
            instagram.key.serialized() to 500,
            outlook.key.serialized() to 20,
            signal.key.serialized() to 15
        )
        val recents = mapOf(
            instagram.key.serialized() to 9999L,
            outlook.key.serialized() to 500L,
            signal.key.serialized() to 400L
        )
        val suggestions = AppSearchEngine.suggestedApps(allApps, counts, recents, excluded)
        assertFalse(suggestions.contains(instagram))
        assertEquals(listOf(outlook, signal), suggestions)
    }

    @Test
    fun `empty search hides excluded apps and lists rest alphabetically`() {
        val excluded = setOf("com.instagram.android")
        val results = AppSearchEngine.searchApps("", allApps, emptyMap(), excluded)
        assertFalse(results.contains(instagram))
        assertEquals(listOf(brave, outlook, signal, slack), results)
    }

    @Test
    fun `typing finds excluded apps immediately with zero friction`() {
        val excluded = setOf("com.instagram.android")
        val byPrefix = AppSearchEngine.searchApps("in", allApps, emptyMap(), excluded)
        assertTrue(byPrefix.contains(instagram))
        assertEquals(instagram, byPrefix.first())

        val byFull = AppSearchEngine.searchApps("instagram", allApps, emptyMap(), excluded)
        assertEquals(listOf(instagram), byFull)
    }

    @Test
    fun `ranking prefers exact and prefix matches over substring`() {
        val results = AppSearchEngine.searchApps("s", allApps, emptyMap(), emptySet())
        assertEquals(listOf(signal, slack), results.take(2))
    }

    @Test
    fun `custom appKey exclusion also suppresses suggestions`() {
        val excluded = setOf(slack.key.serialized())
        val counts = mapOf(slack.key.serialized() to 100, brave.key.serialized() to 10)
        val suggestions = AppSearchEngine.suggestedApps(allApps, counts, emptyMap(), excluded)
        assertEquals(listOf(brave), suggestions)
    }
}
