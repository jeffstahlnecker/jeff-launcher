package dev.jeffstahlnecker.launcher.data.agent

import android.app.ActivityOptions
import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import dev.jeffstahlnecker.launcher.domain.model.AgentNextStep
import dev.jeffstahlnecker.launcher.domain.model.AgentPromptKind
import dev.jeffstahlnecker.launcher.domain.model.AgentProvider
import dev.jeffstahlnecker.launcher.domain.model.AgentSession
import dev.jeffstahlnecker.launcher.domain.model.AgentSessionStatus
import dev.jeffstahlnecker.launcher.domain.model.AppCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

data class NotificationActions(
    val contentIntent: PendingIntent? = null,
    val approveAction: Notification.Action? = null,
    val denyAction: Notification.Action? = null,
    val replyAction: Notification.Action? = null
)

/**
 * In-memory read-only mirror populated by AgentNotificationListenerService for both
 * Antigravity Web/Mobile and Claude Web/Mobile (Personal + Work profiles).
 * Never cancels, snoozes, or mutes notifications.
 */
object AgentNotificationMirror {

    private val _sessions = MutableStateFlow<List<AgentSession>>(emptyList())
    val sessions: StateFlow<List<AgentSession>> = _sessions.asStateFlow()

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val sessionMap = ConcurrentHashMap<String, AgentSession>()
    private val actionsMap = ConcurrentHashMap<String, NotificationActions>()

    fun setConnected(connected: Boolean) {
        _isConnected.value = connected
        if (!connected) {
            clear()
        }
    }

    fun upsert(notificationKey: String, session: AgentSession, actions: NotificationActions) {
        sessionMap[notificationKey] = session
        actionsMap[notificationKey] = actions
        emit()
    }

    fun remove(notificationKey: String) {
        sessionMap.remove(notificationKey)
        actionsMap.remove(notificationKey)
        emit()
    }

    fun clear() {
        sessionMap.clear()
        actionsMap.clear()
        emit()
    }

    fun injectPreviewSample() {
        val now = System.currentTimeMillis()
        sessionMap["preview:agy"] = AgentSession(
            id = "preview:agy",
            provider = AgentProvider.ANTIGRAVITY,
            repo = "jeff-launcher",
            tag = AppCategory.HOME,
            source = "Preview · Cloud",
            updatedAtEpochMillis = now,
            status = AgentSessionStatus.DONE,
            kind = AgentPromptKind.NEXT_STEPS,
            shortLabel = "2 steps",
            prompt = "Sample Antigravity Cloud update",
            summary = "Preview card — dismiss anytime from the expanded sheet.",
            nextSteps = listOf(
                AgentNextStep(text = "Enable Notification Access in Settings"),
                AgentNextStep(text = "Allow notifications for antigravity.google & claude.ai")
            ),
            fromNotification = false
        )
        sessionMap["preview:claude"] = AgentSession(
            id = "preview:claude",
            provider = AgentProvider.CLAUDE,
            repo = "work-assistant",
            tag = AppCategory.WORK,
            source = "Preview · Cloud",
            updatedAtEpochMillis = now + 1,
            status = AgentSessionStatus.NEEDS_YOU,
            kind = AgentPromptKind.QUESTION,
            shortLabel = "Reply",
            prompt = "Sample Claude Cloud notification",
            summary = "Tap to jump straight into Claude when a real notification arrives.",
            question = "Ready to review your drafted summary?",
            fromNotification = false
        )
        emit()
    }

    fun triggerOpen(notificationKey: String?): Boolean {
        val intent = notificationKey?.let { actionsMap[it]?.contentIntent } ?: return false
        return sendPendingIntent(intent)
    }

    fun triggerApprove(notificationKey: String?): Boolean {
        val action = notificationKey?.let { actionsMap[it]?.approveAction } ?: return false
        return sendPendingIntent(action.actionIntent)
    }

    fun triggerDeny(notificationKey: String?): Boolean {
        val action = notificationKey?.let { actionsMap[it]?.denyAction } ?: return false
        return sendPendingIntent(action.actionIntent)
    }

    fun triggerReply(context: Context, notificationKey: String?, text: String): Boolean {
        val action = notificationKey?.let { actionsMap[it]?.replyAction } ?: return false
        val remoteInput = action.remoteInputs?.firstOrNull() ?: return false
        val fillIn = Intent()
        val bundle = Bundle().apply {
            putCharSequence(remoteInput.resultKey, text)
        }
        RemoteInput.addResultsToIntent(arrayOf(remoteInput), fillIn, bundle)
        return sendPendingIntent(action.actionIntent, context = context, fillInIntent = fillIn)
    }

    private fun sendPendingIntent(
        pendingIntent: PendingIntent,
        context: Context? = null,
        fillInIntent: Intent? = null
    ): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val options = ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                )
                .toBundle()
            if (context != null && fillInIntent != null) {
                pendingIntent.send(context, 0, fillInIntent, null, null, null, options)
            } else {
                pendingIntent.send(options)
            }
        } else if (context != null && fillInIntent != null) {
            pendingIntent.send(context, 0, fillInIntent)
        } else {
            pendingIntent.send()
        }
        true
    }.getOrDefault(false)

    fun isNotificationAccessEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        return enabled.split(":").any { component ->
            component.startsWith("${context.packageName}/")
        }
    }

    private fun emit() {
        _sessions.value = sessionMap.values.toList()
    }
}
