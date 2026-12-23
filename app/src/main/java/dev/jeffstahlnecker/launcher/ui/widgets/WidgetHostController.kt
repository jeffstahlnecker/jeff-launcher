package dev.jeffstahlnecker.launcher.ui.widgets

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.util.LruCache
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.ViewGroup
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Custom AppWidgetHostView supporting Launcher3-style long-press detection without stealing
 * normal taps or widget scrolling.
 */
class LauncherAppWidgetHostView(context: Context) : AppWidgetHostView(context) {

    var onLongPress: (() -> Unit)? = null

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val longPressTimeoutMs = ViewConfiguration.getLongPressTimeout().toLong()
    private var downX = 0f
    private var downY = 0f
    private var longPressTriggered = false
    private var pendingLongPress: Runnable? = null

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (onLongPress == null) {
            return super.onInterceptTouchEvent(ev)
        }
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                longPressTriggered = false
                downX = ev.x
                downY = ev.y
                scheduleLongPress()
            }

            MotionEvent.ACTION_MOVE -> {
                if (abs(ev.x - downX) > touchSlop || abs(ev.y - downY) > touchSlop) {
                    clearPendingLongPress()
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                clearPendingLongPress()
                if (longPressTriggered) {
                    longPressTriggered = false
                    return true
                }
            }
        }
        return super.onInterceptTouchEvent(ev)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
            clearPendingLongPress()
        }
        return super.onTouchEvent(event)
    }

    override fun cancelLongPress() {
        super.cancelLongPress()
        clearPendingLongPress()
    }

    override fun onDetachedFromWindow() {
        clearPendingLongPress()
        super.onDetachedFromWindow()
    }

    private fun scheduleLongPress() {
        clearPendingLongPress()
        val task = Runnable {
            if (isAttachedToWindow && onLongPress != null) {
                longPressTriggered = true
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                onLongPress?.invoke()
            }
        }
        pendingLongPress = task
        postDelayed(task, longPressTimeoutMs)
    }

    private fun clearPendingLongPress() {
        pendingLongPress?.let { removeCallbacks(it) }
        pendingLongPress = null
    }
}

private class LauncherAppWidgetHost(context: Context, hostId: Int) : AppWidgetHost(context, hostId) {
    override fun onCreateView(
        context: Context,
        appWidgetId: Int,
        appWidget: AppWidgetProviderInfo?
    ): AppWidgetHostView {
        return LauncherAppWidgetHostView(context)
    }
}

class WidgetHostController(context: Context) {

    val appContext: Context = context.applicationContext
    val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(appContext)
    val appWidgetHost: AppWidgetHost = LauncherAppWidgetHost(appContext, HOST_ID)

    private val densityDpi: Int = appContext.resources.displayMetrics.densityDpi
    private val viewCache = mutableMapOf<Int, AppWidgetHostView>()
    private val previewCache = LruCache<String, ImageBitmap>(64)
    private val appMetaCache = LruCache<String, Pair<String, ImageBitmap?>>(128)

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

    fun getOrCreateHostView(
        widgetId: Int,
        widthDp: Int,
        heightDp: Int,
        onLongPress: (() -> Unit)? = null
    ): AppWidgetHostView? {
        if (widgetId < 0) return null
        val info = getProviderInfo(widgetId) ?: return null
        val view = viewCache.getOrPut(widgetId) {
            appWidgetHost.createView(appContext, widgetId, info).apply {
                setAppWidget(widgetId, info)
            }
        }
        // Detach safely from any prior parent before re-attaching inside AndroidView.
        (view.parent as? ViewGroup)?.removeView(view)
        (view as? LauncherAppWidgetHostView)?.onLongPress = onLongPress
        val options = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, widthDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, widthDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, heightDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, heightDp)
        }
        runCatching { view.updateAppWidgetOptions(options) }
        return view
    }

    fun loadWidgetPreview(info: AppWidgetProviderInfo): ImageBitmap? {
        val key = info.provider.flattenToString()
        previewCache.get(key)?.let { return it }
        val drawable = runCatching { info.loadPreviewImage(appContext, densityDpi) }.getOrNull()
            ?: runCatching { info.loadIcon(appContext, densityDpi) }.getOrNull()
            ?: return null
        val bitmap = drawableToScaledBitmap(drawable, maxSidePx = 360)?.asImageBitmap() ?: return null
        previewCache.put(key, bitmap)
        return bitmap
    }

    fun loadAppLabelAndIcon(packageName: String): Pair<String, ImageBitmap?> {
        appMetaCache.get(packageName)?.let { return it }
        val pm = appContext.packageManager
        val label = runCatching {
            val appInfo = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(appInfo).toString()
        }.getOrDefault(packageName)
        val icon = runCatching {
            val d = pm.getApplicationIcon(packageName)
            drawableToScaledBitmap(d, maxSidePx = 128)?.asImageBitmap()
        }.getOrNull()
        val pair = label to icon
        appMetaCache.put(packageName, pair)
        return pair
    }

    fun widgetGridSpanLabel(info: AppWidgetProviderInfo): String {
        val density = appContext.resources.displayMetrics.density.coerceAtLeast(1f)
        val minWidthDp = (info.minWidth / density).roundToInt().coerceAtLeast(40)
        val minHeightDp = (info.minHeight / density).roundToInt().coerceAtLeast(40)
        return computeGridSpanLabel(minWidthDp, minHeightDp)
    }

    private fun drawableToScaledBitmap(drawable: Drawable, maxSidePx: Int): Bitmap? {
        val intrinsicW = drawable.intrinsicWidth
        val intrinsicH = drawable.intrinsicHeight
        val targetW: Int
        val targetH: Int
        if (intrinsicW > 0 && intrinsicH > 0) {
            val scale = (maxSidePx.toFloat() / max(intrinsicW, intrinsicH).toFloat()).coerceAtMost(1f)
            targetW = (intrinsicW * scale).roundToInt().coerceAtLeast(1)
            targetH = (intrinsicH * scale).roundToInt().coerceAtLeast(1)
        } else {
            targetW = maxSidePx.coerceAtMost(144)
            targetH = targetW
        }
        return runCatching {
            val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bmp
        }.getOrNull()
    }

    companion object {
        const val HOST_ID = 1024

        fun computeGridSpanLabel(minWidthDp: Int, minHeightDp: Int): String {
            // Standard Android launcher cell formula: 70*n - 30 dp
            val cols = ceil(((minWidthDp + 30) / 70.0)).toInt().coerceIn(1, 5)
            val rows = ceil(((minHeightDp + 30) / 70.0)).toInt().coerceIn(1, 5)
            return "${cols}×${rows}"
        }
    }
}
