package dev.jeffstahlnecker.launcher.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class AgentProvider {
    ANTIGRAVITY,
    CLAUDE;

    val shortLabel: String
        get() = when (this) {
            ANTIGRAVITY -> "AGY"
            CLAUDE -> "Claude"
        }

    val displayName: String
        get() = when (this) {
            ANTIGRAVITY -> "Antigravity"
            CLAUDE -> "Claude"
        }

    val defaultPackageName: String
        get() = when (this) {
            ANTIGRAVITY -> "com.google.android.apps.antigravity"
            CLAUDE -> "com.anthropic.claude"
        }

    val defaultWebUrl: String
        get() = when (this) {
            ANTIGRAVITY -> "https://antigravity.google"
            CLAUDE -> "https://claude.ai"
        }
}

@Serializable
enum class AgentIslandPlacement {
    BOTTOM_THUMB,
    TOP_CUTOUT,
    TOP_GLANCE
}

@Serializable
enum class AgentSessionStatus {
    NEEDS_YOU,
    ERROR,
    DONE,
    RUNNING
}

@Serializable
enum class AgentPromptKind {
    APPROVAL,
    QUESTION,
    NEXT_STEPS,
    RUNNING,
    ERROR
}

@Serializable
data class AgentNextStep(
    val text: String,
    val done: Boolean = false
)

@Serializable
data class AgentSession(
    val id: String,
    val provider: AgentProvider,
    val repo: String,
    val tag: AppCategory = AppCategory.HOME,
    val source: String = "",
    val model: String = "",
    val updatedAtEpochMillis: Long = 0L,
    val status: AgentSessionStatus = AgentSessionStatus.RUNNING,
    val kind: AgentPromptKind = AgentPromptKind.RUNNING,
    val shortLabel: String = "",
    val prompt: String = "",
    val summary: String = "",
    val command: String? = null,
    val question: String? = null,
    val choices: List<String> = emptyList(),
    val errorText: String? = null,
    val stepCurrent: Int = 0,
    val stepTotal: Int = 0,
    val currentTool: String? = null,
    val steps: List<String> = emptyList(),
    val nextSteps: List<AgentNextStep> = emptyList(),
    val deepLinkUrl: String? = null,
    val fromNotification: Boolean = false,
    val notificationKey: String? = null
)

/**
 * Unified Agent Island settings stored in DataStore.
 * The Hook Relay Bearer token is stored exclusively in Android Keystore-backed SecretStore.
 */
@Serializable
data class AgentIslandConfig(
    val enabled: Boolean = true,
    val placement: AgentIslandPlacement = AgentIslandPlacement.BOTTOM_THUMB,
    val matchActiveMode: Boolean = false,
    val notificationMirrorEnabled: Boolean = true,
    val relayUrl: String = "",
    val useRelayBearerAuth: Boolean = true,
    val antigravityWebUrl: String = ""
)
