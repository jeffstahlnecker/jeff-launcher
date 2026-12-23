package dev.jeffstahlnecker.launcher.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class LauncherMode {
    WORK,
    HOME
}

@Serializable
enum class AppCategory {
    WORK,
    HOME
}

@Serializable
data class AppKey(
    val packageName: String,
    val activityName: String,
    val userSerialNumber: Long
) {
    fun serialized(): String = "$userSerialNumber|$packageName|$activityName"

    companion object {
        fun fromString(raw: String): AppKey? {
            val parts = raw.split("|", limit = 3)
            if (parts.size != 3) return null
            val serial = parts[0].toLongOrNull() ?: return null
            if (parts[1].isBlank() || parts[2].isBlank()) return null
            return AppKey(
                packageName = parts[1],
                activityName = parts[2],
                userSerialNumber = serial
            )
        }
    }
}

data class InstalledApp(
    val key: AppKey,
    val label: String,
    val packageName: String,
    val activityName: String,
    val userSerialNumber: Long,
    val isWorkProfile: Boolean
)

@Serializable
sealed interface PinnedItem {
    @Serializable
    @SerialName("app")
    data class AppSlot(val appKey: String) : PinnedItem

    @Serializable
    @SerialName("shortcut")
    data class ShortcutSlot(
        val id: String,
        val label: String,
        val url: String,
        val preferredBrowserPackage: String? = "com.brave.browser",
        val accentColorHex: Long = 0xFF5B8DEF
    ) : PinnedItem
}

@Serializable
data class ScheduleConfig(
    /** ISO day-of-week numbers: 1 = Monday .. 7 = Sunday. */
    val workDays: Set<Int> = setOf(1, 2, 3, 4, 5),
    val workStartMinute: Int = 7 * 60 + 30,
    val workEndMinute: Int = 16 * 60 + 30
)

@Serializable
data class ManualOverride(
    val mode: LauncherMode,
    val expiresAtEpochMillis: Long
)

@Serializable
data class VacationConfig(
    val enabled: Boolean = false,
    val selectedCalendarIds: Set<Long> = emptySet(),
    val icsUrl: String = "",
    val keywords: List<String> = listOf(
        "Vacation",
        "Urlaub",
        "PTO",
        "OOO",
        "Out of Office",
        "Day off",
        "Frei"
    )
)

@Serializable
enum class BriefingAuthType {
    NONE,
    BEARER,
    BASIC
}

@Serializable
enum class BriefingSourceType {
    SAMPLE,
    LIVE_WEB,
    URL,
    LOCAL_FILE
}

@Serializable
enum class BriefingBrowserTarget {
    WORK_CHROME,
    CHROME,
    BRAVE,
    SYSTEM_CHOOSER
}

/**
 * Briefing settings stored in DataStore. Secret credentials (Bearer token or Basic password)
 * are stored exclusively in Android Keystore-backed SecretStore, never here.
 */
@Serializable
data class BriefingConfig(
    val sourceType: BriefingSourceType = BriefingSourceType.SAMPLE,
    val url: String = "",
    val localFileUri: String = "",
    val authType: BriefingAuthType = BriefingAuthType.NONE,
    val basicUsername: String = "",
    val allowHtmlJavaScript: Boolean = true,
    val browserTarget: BriefingBrowserTarget = BriefingBrowserTarget.WORK_CHROME
)

@Serializable
data class WidgetSlotsConfig(
    val calendarWidgetId: Int = -1,
    val weatherWidgetId: Int = -1,
    val calendarHeightDp: Int = 156,
    val weatherHeightDp: Int = 88
)

@Serializable
data class LauncherPersistedState(
    val seeded: Boolean = false,
    val schedule: ScheduleConfig = ScheduleConfig(),
    val manualOverride: ManualOverride? = null,
    val dockItems: List<PinnedItem> = emptyList(),
    val workPageItems: List<PinnedItem> = emptyList(),
    val homePageItems: List<PinnedItem> = emptyList(),
    val manualCategoryOverrides: Map<String, AppCategory> = emptyMap(),
    /** Holds either package names (e.g. "com.instagram.android") or serialized AppKeys. */
    val excludedFromSuggestions: Set<String> = setOf("com.instagram.android"),
    val appLaunchCounts: Map<String, Int> = emptyMap(),
    val appLastLaunchMs: Map<String, Long> = emptyMap(),
    val briefingConfig: BriefingConfig = BriefingConfig(),
    val vacationConfig: VacationConfig = VacationConfig(),
    val widgetSlots: WidgetSlotsConfig = WidgetSlotsConfig(),
    val edgeSafeZoneDp: Int = 32,
    val syncSystemWallpaper: Boolean = false,
    val dismissedPausePromptDate: String? = null,
    val workWallpaperPath: String? = null,
    val homeWallpaperPath: String? = null,
    val agentIslandConfig: AgentIslandConfig = AgentIslandConfig()
)
