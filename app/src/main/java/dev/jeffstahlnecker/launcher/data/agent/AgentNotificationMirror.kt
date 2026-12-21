package dev.jeffstahlnecker.launcher.data.agent

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import dev.jeffstahlnecker.launcher.domain.model.AgentSession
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
 * Antigravity Mobile and Claude Android. Never cancels, snoozes, or mutes notifications.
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

    fun triggerOpen(notificationKey: String?): Boolean {
        val intent = notificationKey?.let { actionsMap[it]?.contentIntent } ?: return false
        return runCatching {
            intent.send()
            true
        }.getOrDefault(false)
    }

    fun triggerApprove(notificationKey: String?): Boolean {
        val action = notificationKey?.let { actionsMap[it]?.approveAction } ?: return false
        return runCatching {
            action.actionIntent.send()
            true
        }.getOrDefault(false)
    }

    fun triggerDeny(notificationKey: String?): Boolean {
        val action = notificationKey?.let { actionsMap[it]?.denyAction } ?: return false
        return runCatching {
            action.actionIntent.send()
            true
        }.getOrDefault(false)
    }

    fun triggerReply(context: Context, notificationKey: String?, text: String): Boolean {
        val action = notificationKey?.let { actionsMap[it]?.replyAction } ?: return false
        val remoteInput = action.remoteInputs?.firstOrNull() ?: return false
        return runCatching {
            val fillIn = Intent()
            val bundle = Bundle().apply {
                putCharSequence(remoteInput.resultKey, text)
            }
            RemoteInput.addResultsToIntent(arrayOf(remoteInput), fillIn, bundle)
            action.actionIntent.send(context, 0, fillIn)
            true
        }.getOrDefault(false)
    }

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
