package dev.jeffstahlnecker.launcher.domain.agent

import dev.jeffstahlnecker.launcher.domain.model.AgentNextStep
import dev.jeffstahlnecker.launcher.domain.model.AgentPromptKind
import dev.jeffstahlnecker.launcher.domain.model.AgentProvider
import dev.jeffstahlnecker.launcher.domain.model.AgentSession
import dev.jeffstahlnecker.launcher.domain.model.AgentSessionStatus
import dev.jeffstahlnecker.launcher.domain.model.AppCategory
import dev.jeffstahlnecker.launcher.domain.model.LauncherMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

sealed interface AgentOpenTarget {
    data object NotificationIntent : AgentOpenTarget
    data class WebUrl(val url: String) : AgentOpenTarget
    data class InstalledApp(val packageName: String) : AgentOpenTarget
}

data class NotificationMatch(
    val provider: AgentProvider,
    val sourceLabel: String
)

object AgentIslandEngine {

    private val BROWSER_PACKAGES = setOf(
        "com.brave.browser",
        "com.android.chrome",
        "com.chrome.beta",
        "com.chrome.dev",
        "com.chrome.canary",
        "com.sec.android.app.sbrowser",
        "org.mozilla.firefox",
        "com.microsoft.emmx"
    )

    private val lenientJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val numberedRegex = Regex("""^\s*\d+[.)]\s+(.+)$""")
    private val bulletRegex = Regex("""^\s*[-*•]\s+(.+)$""")

    fun classifyNotification(
        packageName: String,
        title: String,
        subText: String,
        notificationTag: String = "",
        infoText: String = "",
        isWorkProfile: Boolean = false
    ): NotificationMatch? {
        val workSuffix = if (isWorkProfile) " · Work" else ""
        return when {
            packageName == AgentProvider.ANTIGRAVITY.defaultPackageName ->
                NotificationMatch(AgentProvider.ANTIGRAVITY, "AGY Mobile$workSuffix")

            packageName == AgentProvider.CLAUDE.defaultPackageName ->
                NotificationMatch(AgentProvider.CLAUDE, "Claude Mobile$workSuffix")

            packageName in BROWSER_PACKAGES || packageName.startsWith("org.chromium.webapk") -> {
                val originMeta = "$subText $notificationTag $infoText"
                if (originMeta.contains("antigravity", ignoreCase = true) ||
                    title.contains("antigravity", ignoreCase = true)
                ) {
                    NotificationMatch(AgentProvider.ANTIGRAVITY, "AGY Web$workSuffix")
                } else {
                    val hasClaudeOrigin = originMeta.contains("claude.ai", ignoreCase = true) ||
                        originMeta.contains("anthropic.com", ignoreCase = true) ||
                        originMeta.contains("claude", ignoreCase = true)
                    val trimmedTitle = title.trim().lowercase()
                    val hasClaudeTitlePrefix = trimmedTitle == "claude" ||
                        trimmedTitle.startsWith("claude ") ||
                        trimmedTitle.startsWith("claude:") ||
                        trimmedTitle.startsWith("claude—") ||
                        trimmedTitle.startsWith("claude -") ||
                        trimmedTitle.startsWith("claude —")
                    val hasForeignOrigin = subText.isNotBlank() && !hasClaudeOrigin
                    if (hasClaudeOrigin || (hasClaudeTitlePrefix && !hasForeignOrigin)) {
                        NotificationMatch(AgentProvider.CLAUDE, "Claude Web$workSuffix")
                    } else {
                        null
                    }
                }
            }

            else -> null
        }
    }

    fun classifyNotificationState(
        title: String,
        body: String,
        hasApproveAction: Boolean,
        hasReplyAction: Boolean,
        isOngoingOrProgress: Boolean
    ): Triple<AgentSessionStatus, AgentPromptKind, String> {
        val combinedLower = "$title $body".lowercase()
        return when {
            hasApproveAction ||
                combinedLower.contains("needs approval") ||
                combinedLower.contains("approval needed") ||
                combinedLower.contains("waiting for approval") ||
                combinedLower.contains("needs your approval") ||
                combinedLower.contains("permission") ||
                combinedLower.contains("wants to run") ->
                Triple(AgentSessionStatus.NEEDS_YOU, AgentPromptKind.APPROVAL, "Approve")

            hasReplyAction ||
                combinedLower.contains("needs your input") ||
                combinedLower.contains("waiting for you") ||
                combinedLower.contains("waiting for input") ||
                combinedLower.contains("input needed") ||
                combinedLower.contains("question") ||
                combinedLower.contains("reply") ->
                Triple(AgentSessionStatus.NEEDS_YOU, AgentPromptKind.QUESTION, "Reply")

            combinedLower.contains("failed") || combinedLower.contains("error") ->
                Triple(AgentSessionStatus.ERROR, AgentPromptKind.ERROR, "Failed")

            isOngoingOrProgress ||
                combinedLower.contains("running") ||
                combinedLower.contains("in progress") ||
                combinedLower.contains("thinking") ||
                combinedLower.contains("working on") ->
                Triple(AgentSessionStatus.RUNNING, AgentPromptKind.RUNNING, "Running")

            else ->
                Triple(AgentSessionStatus.DONE, AgentPromptKind.NEXT_STEPS, "Update")
        }
    }

    fun resolveOpenTarget(
        session: AgentSession,
        installedPackages: Set<String>,
        antigravityWebUrl: String,
        antigravityShortcutUrl: String?
    ): AgentOpenTarget {
        if (session.fromNotification && !session.notificationKey.isNullOrBlank()) {
            return AgentOpenTarget.NotificationIntent
        }
        val deepLink = session.deepLinkUrl?.trim()
        if (!deepLink.isNullOrEmpty()) {
            return AgentOpenTarget.WebUrl(deepLink)
        }
        return when (session.provider) {
            AgentProvider.ANTIGRAVITY -> when {
                installedPackages.contains(AgentProvider.ANTIGRAVITY.defaultPackageName) ->
                    AgentOpenTarget.InstalledApp(AgentProvider.ANTIGRAVITY.defaultPackageName)

                antigravityWebUrl.isNotBlank() ->
                    AgentOpenTarget.WebUrl(antigravityWebUrl.trim())

                !antigravityShortcutUrl.isNullOrBlank() ->
                    AgentOpenTarget.WebUrl(antigravityShortcutUrl.trim())

                else ->
                    AgentOpenTarget.WebUrl(AgentProvider.ANTIGRAVITY.defaultWebUrl)
            }

            AgentProvider.CLAUDE -> if (installedPackages.contains(AgentProvider.CLAUDE.defaultPackageName)) {
                AgentOpenTarget.InstalledApp(AgentProvider.CLAUDE.defaultPackageName)
            } else {
                AgentOpenTarget.WebUrl(AgentProvider.CLAUDE.defaultWebUrl)
            }
        }
    }

    fun openButtonLabel(session: AgentSession, installedPackages: Set<String>): String = when {
        !session.deepLinkUrl.isNullOrBlank() ->
            if (session.provider == AgentProvider.ANTIGRAVITY) "Open Antigravity Web" else "Open in Claude"

        installedPackages.contains(session.provider.defaultPackageName) ->
            "Open in ${session.provider.displayName}"

        else ->
            "Open ${session.provider.displayName} Web"
    }

    fun priorityRank(status: AgentSessionStatus): Int = when (status) {
        AgentSessionStatus.NEEDS_YOU -> 0
        AgentSessionStatus.ERROR -> 1
        AgentSessionStatus.DONE -> 2
        AgentSessionStatus.RUNNING -> 3
    }

    fun mergeAndSort(
        relaySessions: List<AgentSession>,
        notificationSessions: List<AgentSession>,
        dismissedAtById: Map<String, Long>,
        checkedStepsById: Map<String, Set<Int>>,
        activeMode: LauncherMode,
        matchActiveMode: Boolean
    ): List<AgentSession> {
        val mergedById = LinkedHashMap<String, AgentSession>()

        for (notif in notificationSessions) {
            mergedById[notif.id] = notif
        }

        // Relay sessions take precedence when both pipes report the same ID, preserving notification action handle.
        for (relay in relaySessions) {
            val existingNotif = mergedById[relay.id]
            mergedById[relay.id] = if (existingNotif != null && existingNotif.notificationKey != null) {
                relay.copy(
                    fromNotification = true,
                    notificationKey = relay.notificationKey ?: existingNotif.notificationKey
                )
            } else {
                relay
            }
        }

        val targetCategory = if (activeMode == LauncherMode.WORK) AppCategory.WORK else AppCategory.HOME

        return mergedById.values
            .filter { session ->
                val dismissedAt = dismissedAtById[session.id]
                dismissedAt == null || session.updatedAtEpochMillis > dismissedAt
            }
            .filter { session ->
                !matchActiveMode ||
                    session.status == AgentSessionStatus.NEEDS_YOU ||
                    session.tag == targetCategory
            }
            .map { session ->
                val checked = checkedStepsById[session.id]
                if (checked.isNullOrEmpty() || session.nextSteps.isEmpty()) {
                    session
                } else {
                    session.copy(
                        nextSteps = session.nextSteps.mapIndexed { idx, step ->
                            if (checked.contains(idx)) step.copy(done = true) else step
                        }
                    )
                }
            }
            .sortedWith(
                compareBy<AgentSession> { priorityRank(it.status) }
                    .thenByDescending { it.updatedAtEpochMillis }
                    .thenBy { it.repo.lowercase() }
            )
    }

    fun glanceLine(session: AgentSession): String = when (session.status) {
        AgentSessionStatus.NEEDS_YOU -> when (session.kind) {
            AgentPromptKind.APPROVAL -> session.command?.takeIf { it.isNotBlank() }
                ?: session.shortLabel.ifBlank { "Approval requested" }

            AgentPromptKind.QUESTION -> session.question?.takeIf { it.isNotBlank() }
                ?: session.shortLabel.ifBlank { "Question waiting" }

            else -> session.shortLabel.ifBlank { session.summary.ifBlank { "Needs your input" } }
        }

        AgentSessionStatus.DONE -> {
            val nextOpen = session.nextSteps.firstOrNull { !it.done }?.text
            when {
                !nextOpen.isNullOrBlank() -> nextOpen
                session.nextSteps.isNotEmpty() -> "All next steps checked"
                session.summary.isNotBlank() -> session.summary
                else -> "Completed"
            }
        }

        AgentSessionStatus.RUNNING -> when {
            !session.currentTool.isNullOrBlank() -> session.currentTool
            session.stepTotal > 0 -> "Step ${session.stepCurrent}/${session.stepTotal}"
            session.shortLabel.isNotBlank() -> session.shortLabel
            else -> "Running..."
        }

        AgentSessionStatus.ERROR -> session.errorText?.takeIf { it.isNotBlank() }
            ?: session.shortLabel.ifBlank { "Needs attention" }
    }

    fun ctaLabel(session: AgentSession): String = when (session.status) {
        AgentSessionStatus.NEEDS_YOU -> if (session.kind == AgentPromptKind.APPROVAL) "Review" else "Reply"
        AgentSessionStatus.ERROR -> "Fix"
        AgentSessionStatus.DONE, AgentSessionStatus.RUNNING -> "Open"
    }

    fun statusDisplayLabel(status: AgentSessionStatus): String = when (status) {
        AgentSessionStatus.NEEDS_YOU -> "Needs you"
        AgentSessionStatus.ERROR -> "Attention"
        AgentSessionStatus.DONE -> "Next steps"
        AgentSessionStatus.RUNNING -> "Running"
    }

    fun extractNextStepsFromText(text: String, maxItems: Int = 5): List<AgentNextStep> {
        if (text.isBlank()) return emptyList()
        val lines = text.lines()
        val nextHeaderIndex = lines.indexOfFirst { line ->
            val lower = line.trim().lowercase()
            lower.startsWith("next steps") ||
                lower.startsWith("## next") ||
                lower.startsWith("### next") ||
                lower.startsWith("**next steps")
        }
        val candidateLines = if (nextHeaderIndex >= 0 && nextHeaderIndex + 1 < lines.size) {
            lines.drop(nextHeaderIndex + 1).takeWhile { line ->
                val trimmed = line.trim()
                !(trimmed.startsWith("#") && !trimmed.lowercase().startsWith("## next"))
            }
        } else {
            lines
        }

        val collected = mutableListOf<AgentNextStep>()
        for (raw in candidateLines) {
            val match = numberedRegex.matchEntire(raw) ?: bulletRegex.matchEntire(raw)
            if (match != null) {
                val cleaned = match.groupValues[1]
                    .replace(Regex("""^\[[ xX]\]\s*"""), "")
                    .replace("**", "")
                    .trim()
                if (cleaned.isNotEmpty() && cleaned.length <= 160) {
                    val alreadyDone = raw.trimStart().contains(Regex("""^[-*•]\s*\[[xX]\]"""))
                    collected.add(AgentNextStep(text = cleaned, done = alreadyDone))
                }
            }
            if (collected.size >= maxItems) break
        }
        return collected
    }

    fun parseRelayPayload(rawJson: String): List<AgentSession> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return emptyList()

        val root = runCatching { lenientJson.parseToJsonElement(trimmed) }.getOrNull() ?: return emptyList()
        val array: JsonArray = when (root) {
            is JsonArray -> root
            is JsonObject -> root["sessions"]?.takeIf { it is JsonArray }?.jsonArray ?: return emptyList()
            else -> return emptyList()
        }

        return array.mapNotNull { element ->
            runCatching { parseSessionObject(element.jsonObject) }.getOrNull()
        }
    }

    private fun parseSessionObject(obj: JsonObject): AgentSession? {
        val id = obj.string("id")?.takeIf { it.isNotBlank() } ?: return null
        val provider = parseProvider(obj.string("provider"))
        val repo = obj.string("repo")?.takeIf { it.isNotBlank() }
            ?: obj.string("project")?.takeIf { it.isNotBlank() }
            ?: id
        val tag = when (obj.string("tag")?.lowercase()) {
            "work" -> AppCategory.WORK
            else -> AppCategory.HOME
        }
        val status = parseStatus(obj.string("status"))
        val kind = parseKind(obj.string("kind"), status)
        val updatedAt = obj.long("updatedAtEpochMillis")
            ?: obj.long("updatedAt")
            ?: obj.long("updated_at_ms")
            ?: System.currentTimeMillis()
        val prompt = obj.string("prompt").orEmpty()
        val summary = obj.string("summary").orEmpty()
        val command = obj.string("command")
        val question = obj.string("question")
        val choices = obj.stringList("choices")
        val errorText = obj.string("errorText") ?: obj.string("error")
        val stepCurrent = obj.int("stepCurrent") ?: obj.int("step_current") ?: 0
        val stepTotal = obj.int("stepTotal") ?: obj.int("step_total") ?: 0
        val currentTool = obj.string("currentTool") ?: obj.string("current_tool")
        val steps = obj.stringList("steps")
        val parsedNextSteps = parseNextSteps(obj["nextSteps"] ?: obj["next_steps"])
            .ifEmpty { if (status == AgentSessionStatus.DONE) extractNextStepsFromText(summary) else emptyList() }
        val shortLabel = obj.string("shortLabel") ?: obj.string("short_label") ?: deriveShortLabel(
            status = status,
            kind = kind,
            stepCurrent = stepCurrent,
            stepTotal = stepTotal,
            nextStepsCount = parsedNextSteps.count { !it.done }
        )

        return AgentSession(
            id = id,
            provider = provider,
            repo = repo,
            tag = tag,
            source = obj.string("source") ?: "${provider.shortLabel} Hooks",
            model = obj.string("model").orEmpty(),
            updatedAtEpochMillis = updatedAt,
            status = status,
            kind = kind,
            shortLabel = shortLabel,
            prompt = prompt,
            summary = summary,
            command = command,
            question = question,
            choices = choices,
            errorText = errorText,
            stepCurrent = stepCurrent,
            stepTotal = stepTotal,
            currentTool = currentTool,
            steps = steps,
            nextSteps = parsedNextSteps,
            deepLinkUrl = obj.string("deepLinkUrl") ?: obj.string("deep_link_url"),
            fromNotification = false,
            notificationKey = null
        )
    }

    private fun parseProvider(raw: String?): AgentProvider = when (raw?.lowercase()) {
        "claude", "claude-code", "anthropic" -> AgentProvider.CLAUDE
        else -> AgentProvider.ANTIGRAVITY
    }

    private fun parseStatus(raw: String?): AgentSessionStatus = when (raw?.lowercase()?.replace('-', '_')) {
        "needs_you", "needsyou", "waiting", "approval", "question" -> AgentSessionStatus.NEEDS_YOU
        "error", "failed", "denied", "stalled" -> AgentSessionStatus.ERROR
        "done", "completed", "complete", "ready", "next_steps" -> AgentSessionStatus.DONE
        else -> AgentSessionStatus.RUNNING
    }

    private fun parseKind(raw: String?, status: AgentSessionStatus): AgentPromptKind =
        when (raw?.lowercase()?.replace('-', '_')) {
            "approval", "permission", "permission_request" -> AgentPromptKind.APPROVAL
            "question", "ask_question" -> AgentPromptKind.QUESTION
            "next_steps", "nextsteps", "done" -> AgentPromptKind.NEXT_STEPS
            "error", "failed" -> AgentPromptKind.ERROR
            "running", "progress" -> AgentPromptKind.RUNNING
            else -> when (status) {
                AgentSessionStatus.NEEDS_YOU -> AgentPromptKind.APPROVAL
                AgentSessionStatus.ERROR -> AgentPromptKind.ERROR
                AgentSessionStatus.DONE -> AgentPromptKind.NEXT_STEPS
                AgentSessionStatus.RUNNING -> AgentPromptKind.RUNNING
            }
        }

    private fun parseNextSteps(element: JsonElement?): List<AgentNextStep> {
        val arr = element as? JsonArray ?: return emptyList()
        return arr.mapNotNull { item ->
            when (item) {
                is JsonPrimitive -> item.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }?.let {
                    AgentNextStep(text = it, done = false)
                }

                is JsonObject -> {
                    val txt = item.string("text")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                    val done = item["done"]?.jsonPrimitive?.booleanOrNull ?: false
                    AgentNextStep(text = txt, done = done)
                }

                else -> null
            }
        }
    }

    private fun deriveShortLabel(
        status: AgentSessionStatus,
        kind: AgentPromptKind,
        stepCurrent: Int,
        stepTotal: Int,
        nextStepsCount: Int
    ): String = when (status) {
        AgentSessionStatus.NEEDS_YOU -> if (kind == AgentPromptKind.APPROVAL) "Approve" else "Question"
        AgentSessionStatus.ERROR -> "Failed"
        AgentSessionStatus.DONE -> if (nextStepsCount > 0) "$nextStepsCount steps" else "Done"
        AgentSessionStatus.RUNNING -> if (stepTotal > 0) "Step $stepCurrent/$stepTotal" else "Running"
    }

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf { !it.contentOrNull.isNullOrEmpty() && this[key].toString() != "null" }?.contentOrNull

    private fun JsonObject.int(key: String): Int? =
        (this[key] as? JsonPrimitive)?.intOrNull

    private fun JsonObject.long(key: String): Long? =
        (this[key] as? JsonPrimitive)?.longOrNull

    private fun JsonObject.stringList(key: String): List<String> =
        (this[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank) }
            .orEmpty()
}
