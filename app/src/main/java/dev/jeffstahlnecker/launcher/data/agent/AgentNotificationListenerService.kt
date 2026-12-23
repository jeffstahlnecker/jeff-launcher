package dev.jeffstahlnecker.launcher.data.agent

import android.app.Notification
import android.os.Process
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import dev.jeffstahlnecker.launcher.domain.agent.AgentIslandEngine
import dev.jeffstahlnecker.launcher.domain.model.AgentPromptKind
import dev.jeffstahlnecker.launcher.domain.model.AgentSession
import dev.jeffstahlnecker.launcher.domain.model.AgentSessionStatus
import dev.jeffstahlnecker.launcher.domain.model.AppCategory

/**
 * Strictly read-only NotificationListenerService mirroring Claude Android/Web and Antigravity
 * Web (Brave/Chrome/Samsung Internet/Firefox/Edge/WebAPK) or Mobile notifications across Personal
 * and Work profiles into Agent Island. Never cancels, snoozes, or mutes notifications.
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
        if (sbn != null) {
            AgentNotificationMirror.remove(sbn.key)
        }
    }

    private fun processPosted(sbn: StatusBarNotification) {
        val notification = sbn.notification ?: return

        // Ignore grouped summary headers so only real session updates appear.
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notification.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
        val textLines = extras?.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim()?.takeIf(String::isNotEmpty) }
            ?.joinToString("\n")
        val body = bigText?.takeIf { it.isNotEmpty() }
            ?: textLines?.takeIf { it.isNotEmpty() }
            ?: extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val subText = extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        val infoText = extras?.getCharSequence(Notification.EXTRA_INFO_TEXT)?.toString()?.trim().orEmpty()
        val notifTag = sbn.tag.orEmpty()
        val isWorkProfile = sbn.user != Process.myUserHandle()
        val isOngoingOrProgress = ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) ||
            (extras?.getInt(Notification.EXTRA_PROGRESS_MAX, 0) ?: 0) > 0 ||
            (extras?.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false) == true)

        if (title.isBlank() && body.isBlank()) return

        val match = AgentIslandEngine.classifyNotification(
            packageName = sbn.packageName,
            title = title,
            subText = subText,
            notificationTag = notifTag,
            infoText = infoText,
            isWorkProfile = isWorkProfile
        ) ?: return
        val provider = match.provider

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

        val (status, kind, shortLabel) = AgentIslandEngine.classifyNotificationState(
            title = title,
            body = body,
            hasApproveAction = approveAction != null,
            hasReplyAction = replyAction != null,
            isOngoingOrProgress = isOngoingOrProgress
        )

        val cleanedTitle = title
            .removePrefix("Claude Code — ")
            .removePrefix("Claude — ")
            .removePrefix("Antigravity — ")
            .trim()
        val subTextLooksLikeDomain = subText.contains(".") && !subText.contains(" ")
        val repoLabel = when {
            subTextLooksLikeDomain && cleanedTitle.isNotBlank() -> cleanedTitle
            subText.isNotBlank() && !subTextLooksLikeDomain -> subText
            cleanedTitle.isNotBlank() -> cleanedTitle
            subText.isNotBlank() -> subText
            else -> provider.displayName
        }.take(28)

        val nextSteps = if (status == AgentSessionStatus.DONE || status == AgentSessionStatus.NEEDS_YOU) {
            AgentIslandEngine.extractNextStepsFromText(body)
        } else {
            emptyList()
        }

        val session = AgentSession(
            id = "notif:${sbn.key}",
            provider = provider,
            repo = repoLabel,
            tag = if (isWorkProfile) AppCategory.WORK else AppCategory.HOME,
            source = match.sourceLabel,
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
}
