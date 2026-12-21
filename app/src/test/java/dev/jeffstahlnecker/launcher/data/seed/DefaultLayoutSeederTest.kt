package dev.jeffstahlnecker.launcher.data.seed

import dev.jeffstahlnecker.launcher.domain.model.AppCategory
import dev.jeffstahlnecker.launcher.domain.model.AppKey
import dev.jeffstahlnecker.launcher.domain.model.InstalledApp
import dev.jeffstahlnecker.launcher.domain.model.LauncherPersistedState
import dev.jeffstahlnecker.launcher.domain.model.PinnedItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultLayoutSeederTest {

    private fun app(pkg: String, label: String, work: Boolean = false) = InstalledApp(
        key = AppKey(pkg, "$pkg.Main", if (work) 10L else 0L),
        label = label,
        packageName = pkg,
        activityName = "$pkg.Main",
        userSerialNumber = if (work) 10L else 0L,
        isWorkProfile = work
    )

    @Test
    fun `seeds exact dock, work page, home page, exclusions, and whatsapp business tag`() {
        val installed = listOf(
            // Dock
            app("com.samsung.android.dialer", "Phone"),
            app("com.google.android.apps.messaging", "Messages"),
            app("org.thoughtcrime.securesms", "Signal"),
            // Work + duplicates
            app("com.microsoft.office.outlook", "Outlook", work = true),
            app("com.anthropic.claude", "Claude"),
            app("com.atlassian.android.confluence.core", "Confluence", work = true),
            app("com.android.chrome", "Chrome", work = false),
            app("com.android.chrome", "Chrome", work = true),
            app("com.Slack", "Slack", work = false),
            app("com.Slack", "Slack", work = true),
            app("com.linkedin.android", "LinkedIn"),
            app("com.whatsapp.w4b", "WhatsApp Business", work = false),
            // Home
            app("io.homeassistant.companion.android", "Home Assistant"),
            app("app.alextran.immich", "Immich"),
            app("com.brave.browser", "Brave"),
            app("com.whatsapp", "WhatsApp", work = false),
            app("ch.threema.app", "Threema"),
            app("eu.faircode.email", "FairEmail"),
            app("com.audible.application", "Audible"),
            app("com.apple.android.music", "Apple Music"),
            app("com.x8bit.bitwarden", "Bitwarden"),
            // Distraction & excluded Google apps
            app("com.instagram.android", "Instagram"),
            app("com.google.android.calendar", "Google Calendar"),
            app("com.google.android.gm", "Gmail")
        )

        val seeded = DefaultLayoutSeeder.seedIfNeeded(LauncherPersistedState(), installed)
        assertTrue(seeded.seeded)

        val byKey = installed.associateBy { it.key.serialized() }
        fun labels(items: List<PinnedItem>) = items.map {
            when (it) {
                is PinnedItem.AppSlot -> byKey[it.appKey]?.label ?: "?"
                is PinnedItem.ShortcutSlot -> it.label
            }
        }

        assertEquals(listOf("Phone", "Messages", "Signal"), labels(seeded.dockItems))
        assertEquals(
            listOf("Outlook", "Claude", "Confluence", "Chrome", "Slack", "LinkedIn", "WhatsApp Business"),
            labels(seeded.workPageItems)
        )
        assertEquals(
            listOf(
                "Home Assistant", "Immich", "Brave", "Signal", "WhatsApp",
                "Threema", "FairEmail", "Antigravity", "Audible", "Apple Music", "Bitwarden"
            ),
            labels(seeded.homePageItems)
        )

        // Work Chrome and Work Slack specifically picked from work profile
        val workChromeSlot = seeded.workPageItems[3] as PinnedItem.AppSlot
        assertTrue(byKey[workChromeSlot.appKey]!!.isWorkProfile)
        val workSlackSlot = seeded.workPageItems[4] as PinnedItem.AppSlot
        assertTrue(byKey[workSlackSlot.appKey]!!.isWorkProfile)

        // WhatsApp Business tagged WORK manually despite being personal profile
        val waBusKey = installed.first { it.packageName == "com.whatsapp.w4b" }.key.serialized()
        assertEquals(AppCategory.WORK, seeded.manualCategoryOverrides[waBusKey])

        // Instagram excluded and absent from all pages
        assertTrue(seeded.excludedFromSuggestions.contains("com.instagram.android"))
        val allPinnedPackages = (seeded.dockItems + seeded.workPageItems + seeded.homePageItems)
            .filterIsInstance<PinnedItem.AppSlot>()
            .mapNotNull { byKey[it.appKey]?.packageName }
        assertFalse(allPinnedPackages.contains("com.instagram.android"))
        assertFalse(allPinnedPackages.contains("com.google.android.calendar"))
        assertFalse(allPinnedPackages.contains("com.google.android.gm"))
    }
}
