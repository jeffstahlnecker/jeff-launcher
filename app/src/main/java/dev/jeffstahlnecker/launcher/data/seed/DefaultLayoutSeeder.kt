package dev.jeffstahlnecker.launcher.data.seed

import dev.jeffstahlnecker.launcher.domain.model.AppCategory
import dev.jeffstahlnecker.launcher.domain.model.InstalledApp
import dev.jeffstahlnecker.launcher.domain.model.LauncherPersistedState
import dev.jeffstahlnecker.launcher.domain.model.PinnedItem

object DefaultLayoutSeeder {

    const val INSTAGRAM_PACKAGE = "com.instagram.android"
    const val WHATSAPP_BUSINESS_PACKAGE = "com.whatsapp.w4b"

    fun seedIfNeeded(
        current: LauncherPersistedState,
        installedApps: List<InstalledApp>
    ): LauncherPersistedState {
        if (current.seeded) return current

        val dock = listOfNotNull(
            findBest(installedApps, listOf("com.samsung.android.dialer", "com.google.android.dialer", "com.android.dialer"), preferWork = false),
            findBest(installedApps, listOf("com.google.android.apps.messaging", "com.samsung.android.messaging"), preferWork = false),
            findBest(installedApps, listOf("org.thoughtcrime.securesms"), preferWork = false)
        ).map { PinnedItem.AppSlot(it.key.serialized()) }

        val workOutlook = findBest(installedApps, listOf("com.microsoft.office.outlook"), preferWork = true)
        val workClaude = findBest(installedApps, listOf("com.anthropic.claude"), preferWork = true)
        val workConfluence = findBest(installedApps, listOf("com.atlassian.android.confluence.core"), preferWork = true)
        // Prefer work-profile Chrome so personal Chrome is not pulled onto the Work page when both exist.
        val workChrome = findBest(installedApps, listOf("com.android.chrome"), preferWork = true, requireWorkIfMultiple = true)
        val workSlack = findBest(installedApps, listOf("com.Slack", "com.slack"), preferWork = true)
        val workLinkedIn = findBest(installedApps, listOf("com.linkedin.android"), preferWork = true)
        val workWaBusiness = findBest(installedApps, listOf(WHATSAPP_BUSINESS_PACKAGE), preferWork = false)

        val workPageItems = listOfNotNull(
            workOutlook,
            workClaude,
            workConfluence,
            workChrome,
            workSlack,
            workLinkedIn,
            workWaBusiness
        ).map { PinnedItem.AppSlot(it.key.serialized()) }

        val manualOverrides = current.manualCategoryOverrides.toMutableMap()
        if (workWaBusiness != null) {
            manualOverrides[workWaBusiness.key.serialized()] = AppCategory.WORK
        }

        val antigravityShortcut = PinnedItem.ShortcutSlot(
            id = "antigravity",
            label = "Antigravity",
            url = "",
            preferredBrowserPackage = "com.brave.browser",
            accentColorHex = 0xFF5B8DEF
        )

        val homePageItems = mutableListOf<PinnedItem>()
        findBest(installedApps, listOf("io.homeassistant.companion.android"), preferWork = false, strictProfile = true)
            ?.let { homePageItems += PinnedItem.AppSlot(it.key.serialized()) }
        findBest(installedApps, listOf("app.alextran.immich"), preferWork = false, strictProfile = true)
            ?.let { homePageItems += PinnedItem.AppSlot(it.key.serialized()) }
        findBest(installedApps, listOf("com.brave.browser"), preferWork = false, strictProfile = true)
            ?.let { homePageItems += PinnedItem.AppSlot(it.key.serialized()) }
        findBest(installedApps, listOf("org.thoughtcrime.securesms"), preferWork = false, strictProfile = true)
            ?.let { homePageItems += PinnedItem.AppSlot(it.key.serialized()) }
        // Specifically personal WhatsApp (com.whatsapp), never WhatsApp Business (com.whatsapp.w4b).
        findBest(installedApps, listOf("com.whatsapp"), preferWork = false, strictProfile = true)
            ?.let { homePageItems += PinnedItem.AppSlot(it.key.serialized()) }
        findBest(installedApps, listOf("ch.threema.app"), preferWork = false, strictProfile = true)
            ?.let { homePageItems += PinnedItem.AppSlot(it.key.serialized()) }
        findBest(installedApps, listOf("eu.faircode.email"), preferWork = false, strictProfile = true)
            ?.let { homePageItems += PinnedItem.AppSlot(it.key.serialized()) }

        // Always include the Antigravity home coding shortcut ready for URL configuration.
        homePageItems += antigravityShortcut

        findBest(installedApps, listOf("com.audible.application"), preferWork = false, strictProfile = true)
            ?.let { homePageItems += PinnedItem.AppSlot(it.key.serialized()) }
        findBest(installedApps, listOf("com.apple.android.music"), preferWork = false, strictProfile = true)
            ?.let { homePageItems += PinnedItem.AppSlot(it.key.serialized()) }
        findBest(installedApps, listOf("com.x8bit.bitwarden"), preferWork = false, strictProfile = true)
            ?.let { homePageItems += PinnedItem.AppSlot(it.key.serialized()) }

        val excluded = current.excludedFromSuggestions + INSTAGRAM_PACKAGE

        return current.copy(
            seeded = true,
            dockItems = dock,
            workPageItems = workPageItems,
            homePageItems = homePageItems,
            manualCategoryOverrides = manualOverrides,
            excludedFromSuggestions = excluded
        )
    }

    private fun findBest(
        apps: List<InstalledApp>,
        candidates: List<String>,
        preferWork: Boolean,
        strictProfile: Boolean = false,
        requireWorkIfMultiple: Boolean = false
    ): InstalledApp? {
        for (pkg in candidates) {
            val matches = apps.filter { it.packageName.equals(pkg, ignoreCase = true) }
            if (matches.isEmpty()) continue
            if (strictProfile) {
                val exact = matches.firstOrNull { it.isWorkProfile == preferWork }
                if (exact != null) return exact
                continue
            }
            if (requireWorkIfMultiple && matches.size > 1) {
                matches.firstOrNull { it.isWorkProfile }?.let { return it }
            }
            val preferred = matches.firstOrNull { it.isWorkProfile == preferWork }
            return preferred ?: matches.first()
        }
        return null
    }
}
