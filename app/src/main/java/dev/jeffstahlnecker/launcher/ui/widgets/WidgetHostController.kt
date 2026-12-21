package dev.jeffstahlnecker.launcher.ui.widgets

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup

class WidgetHostController(context: Context) {

    val appContext: Context = context.applicationContext
    val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(appContext)
    val appWidgetHost: AppWidgetHost = AppWidgetHost(appContext, HOST_ID)

    private val viewCache = mutableMapOf<Int, AppWidgetHostView>()

    fun startListening() {
        runCatching { appWidgetHost.startListening() }
    }

    fun stopListening() {
        runCatching { appWidgetHost.stopListening() }
    }

    fun allocateWidgetId(): Int = appWidgetHost.allocateAppWidgetId()

    fun deleteWidgetId(widgetId: Int) {
        if (widgetId < 0) return
        viewCache.remove(widgetId)
        runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
    }

    fun listInstalledWidgets(): List<AppWidgetProviderInfo> {
        return runCatching { appWidgetManager.installedProviders.orEmpty() }
            .getOrDefault(emptyList())
    }

    fun tryBindWidget(widgetId: Int, info: AppWidgetProviderInfo): Boolean {
        return runCatching {
            appWidgetManager.bindAppWidgetIdIfAllowed(widgetId, info.profile, info.provider, null)
        }.getOrDefault(false)
    }

    fun buildBindIntent(widgetId: Int, info: AppWidgetProviderInfo): Intent {
        return Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
        }
    }

    fun getProviderInfo(widgetId: Int): AppWidgetProviderInfo? {
        if (widgetId < 0) return null
        return runCatching { appWidgetManager.getAppWidgetInfo(widgetId) }.getOrNull()
    }

    fun getOrCreateHostView(widgetId: Int, widthDp: Int, heightDp: Int): AppWidgetHostView? {
        if (widgetId < 0) return null
        val info = getProviderInfo(widgetId) ?: return null
        val view = viewCache.getOrPut(widgetId) {
            appWidgetHost.createView(appContext, widgetId, info).apply {
                setAppWidget(widgetId, info)
            }
        }
        // Detach safely from any prior parent before re-attaching inside AndroidView.
        (view.parent as? ViewGroup)?.removeView(view)
        val options = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, widthDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, widthDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, heightDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, heightDp)
        }
        runCatching { view.updateAppWidgetOptions(options) }
        return view
    }

    companion object {
        const val HOST_ID = 1024
    }
}
