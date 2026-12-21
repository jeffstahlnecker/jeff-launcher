package dev.jeffstahlnecker.launcher.data.agent

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import dev.jeffstahlnecker.launcher.domain.agent.AgentIslandEngine
import dev.jeffstahlnecker.launcher.domain.model.AgentPromptKind
import dev.jeffstahlnecker.launcher.domain.model.AgentProvider
import dev.jeffstahlnecker.launcher.domain.model.AgentSession
import dev.jeffstahlnecker.launcher.domain.model.AgentSessionStatus
import dev.jeffstahlnecker.launcher.domain.model.AppCategory

/**
 * Strictly read-only NotificationListenerService mirroring Antigravity Mobile and Claude Android
 * notifications into the unified Agent Island. Never cancels, snoozes, or mutes notifications.
 */
class AgentNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        AgentNotificationMirror.setConnected(true)
        runCatching {
            activeNotifications?.forEach { sbn -> processPosted(sbn) }
        }
    }

    override fun onListenerDisconnected() {
        AgentNotificationMirror.setConnected(false)
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn != null) processPosted(sbn)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn != null && SUPPORTED_PACKAGES.containsKey(sbn.packageName)) {
            AgentNotificationMirror.remove(sbn.key)
        }
    }

    private fun processPosted(sbn: StatusBarNotification) {
        val provider = SUPPORTED_PACKAGES[sbn.packageName] ?: return
        val notification = sbn.notification ?: return

        // Ignore grouped summary headers so only real session updates appear.
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notification.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
        val body = bigText?.takeIf { it.isNotEmpty() }
            ?: extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val subText = extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()

        if (title.isBlank() && body.isBlank()) return

        val actions = notification.actions.orEmpty()
        val approveAction = actions.firstOrNull { act ->
            val lbl = act.title?.toString()?.lowercase().orEmpty()
            lbl.contains("approve") || lbl.contains("allow") || lbl == "yes"
        }
        val denyAction = actions.firstOrNull { act ->
            val lbl = act.title?.toString()?.lowercase().orEmpty()
            lbl.contains("deny") || lbl.contains("reject") || lbl.contains("decline") || lbl == "no"
        }
        val replyAction = actions.firstOrNull { !it.remoteInputs.isNullOrEmpty() }

        val combinedLower = "$title $body".lowercase()
        val (status, kind, shortLabel) = when {
            approveAction != null ||
                combinedLower.contains("needs approval") ||
                combinedLower.contains("approval needed") ||
                combinedLower.contains("permission") ->
                Triple(AgentSessionStatus.NEEDS_YOU, AgentPromptKind.APPROVAL, "Approve")

            replyAction != null ||
                combinedLower.contains("needs your input") ||
                combinedLower.contains("waiting for you") ||
                combinedLower.contains("question") ->
                Triple(AgentSessionStatus.NEEDS_YOU, AgentPromptKind.QUESTION, "Reply")

            combinedLower.contains("failed") || combinedLower.contains("error") ->
                Triple(AgentSessionStatus.ERROR, AgentPromptKind.ERROR, "Failed")

            else ->
                Triple(AgentSessionStatus.DONE, AgentPromptKind.NEXT_STEPS, "Update")
        }

        val repoLabel = subText.ifBlank {
            title.removePrefix("Claude Code — ")
                .removePrefix("Claude — ")
                .removePrefix("Antigravity — ")
                .takeIf { it.isNotBlank() }
                ?: provider.displayName
        }.take(28)

        val nextSteps = if (status == AgentSessionStatus.DONE) {
            AgentIslandEngine.extractNextStepsFromText(body)
        } else {
            emptyList()
        }

        val session = AgentSession(
            id = "notif:${sbn.key}",
            provider = provider,
            repo = repoLabel,
            tag = AppCategory.HOME,
            source = "${provider.shortLabel} Mobile",
            model = "",
            updatedAtEpochMillis = sbn.postTime,
            status = status,
            kind = kind,
            shortLabel = if (nextSteps.isNotEmpty() && status == AgentSessionStatus.DONE) {
                "${nextSteps.size} steps"
            } else {
                shortLabel
            },
            prompt = title,
            summary = body.ifBlank { title },
            command = if (kind == AgentPromptKind.APPROVAL) body.lineSequence().firstOrNull()?.take(90) else null,
            question = if (kind == AgentPromptKind.QUESTION) body.lineSequence().firstOrNull()?.take(120) else null,
            errorText = if (status == AgentSessionStatus.ERROR) body.take(180) else null,
            nextSteps = nextSteps,
            fromNotification = true,
            notificationKey = sbn.key
        )

        AgentNotificationMirror.upsert(
            notificationKey = sbn.key,
            session = session,
            actions = NotificationActions(
                contentIntent = notification.contentIntent,
                approveAction = approveAction,
                denyAction = denyAction,
                replyAction = replyAction
            )
        )
    }

    companion object {
        private val SUPPORTED_PACKAGES = mapOf(
            AgentProvider.ANTIGRAVITY.defaultPackageName to AgentProvider.ANTIGRAVITY,
            AgentProvider.CLAUDE.defaultPackageName to AgentProvider.CLAUDE
        )
    }
}
