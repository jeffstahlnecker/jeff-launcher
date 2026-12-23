package dev.jeffstahlnecker.launcher.data.apps

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import dev.jeffstahlnecker.launcher.domain.model.AppKey
import dev.jeffstahlnecker.launcher.domain.model.InstalledApp
import dev.jeffstahlnecker.launcher.domain.model.PinnedItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class AppRepository(private val context: Context) {

    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)
    private val myProfile: UserHandle = Process.myUserHandle()
    private val selfPackage: String = context.packageName

    private val iconCache = LruCache<String, ImageBitmap>(256)
    private val handleBySerial = mutableMapOf<Long, UserHandle>()
    private val displayDensityDpi: Int = context.resources.displayMetrics.densityDpi
    private val defaultIconSizePx: Int = (64f * context.resources.displayMetrics.density).toInt().coerceIn(192, 320)

    private val _appsFlow = MutableStateFlow<List<InstalledApp>>(emptyList())
    val appsFlow: StateFlow<List<InstalledApp>> = _appsFlow.asStateFlow()

    private val _hasWorkProfile = MutableStateFlow(false)
    val hasWorkProfile: StateFlow<Boolean> = _hasWorkProfile.asStateFlow()

    private val _isWorkProfilePaused = MutableStateFlow(false)
    val isWorkProfilePaused: StateFlow<Boolean> = _isWorkProfilePaused.asStateFlow()

    private var callbackRegistered = false

    private val launcherCallback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) {
            iconCache.evictAll()
            refreshSync()
        }

        override fun onPackageAdded(packageName: String, user: UserHandle) {
            refreshSync()
        }

        override fun onPackageChanged(packageName: String, user: UserHandle) {
            iconCache.evictAll()
            refreshSync()
        }

        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
            refreshSync()
        }

        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
            refreshSync()
        }
    }

    fun registerCallback() {
        if (!callbackRegistered && launcherApps != null) {
            launcherApps.registerCallback(launcherCallback, Handler(Looper.getMainLooper()))
            callbackRegistered = true
        }
    }

    fun unregisterCallback() {
        if (callbackRegistered && launcherApps != null) {
            runCatching { launcherApps.unregisterCallback(launcherCallback) }
            callbackRegistered = false
        }
    }

    suspend fun refresh() {
        withContext(Dispatchers.IO) {
            refreshSync()
        }
    }

    fun refreshSync() {
        if (launcherApps == null || userManager == null) return
        val profiles = runCatching { userManager.userProfiles }.getOrDefault(listOf(myProfile))
        val serialMap = mutableMapOf<Long, UserHandle>()
        val result = mutableListOf<InstalledApp>()
        var detectedWorkHandle: UserHandle? = null

        for (profile in profiles) {
            val serial = userManager.getSerialNumberForUser(profile)
            serialMap[serial] = profile
            val isWork = profile != myProfile
            if (isWork && detectedWorkHandle == null) {
                detectedWorkHandle = profile
            }
            val activities = runCatching { launcherApps.getActivityList(null, profile) }
                .getOrDefault(emptyList())
            for (info in activities) {
                val pkg = info.applicationInfo.packageName
                if (pkg == selfPackage && !isWork) continue
                val activityName = info.componentName.className
                val key = AppKey(
                    packageName = pkg,
                    activityName = activityName,
                    userSerialNumber = serial
                )
                result += InstalledApp(
                    key = key,
                    label = info.label?.toString().orEmpty().ifBlank { pkg },
                    packageName = pkg,
                    activityName = activityName,
                    userSerialNumber = serial,
                    isWorkProfile = isWork
                )
            }
        }

        synchronized(handleBySerial) {
            handleBySerial.clear()
            handleBySerial.putAll(serialMap)
        }

        _hasWorkProfile.value = detectedWorkHandle != null
        _isWorkProfilePaused.value = detectedWorkHandle?.let { handle ->
            runCatching { userManager.isQuietModeEnabled(handle) }.getOrDefault(false)
        } ?: false

        _appsFlow.value = result.sortedWith(
            compareBy<InstalledApp> { it.label.lowercase() }.thenBy { it.isWorkProfile }
        )
    }

    fun workProfileHandle(): UserHandle? {
        val profiles = runCatching { userManager?.userProfiles }.getOrNull().orEmpty()
        return profiles.firstOrNull { it != myProfile }
    }

    fun isWorkProfilePausedNow(): Boolean {
        val handle = workProfileHandle() ?: return false
        return runCatching { userManager?.isQuietModeEnabled(handle) ?: false }.getOrDefault(false)
    }

    fun requestSetWorkProfilePaused(pause: Boolean): Result<Boolean> {
        val um = userManager ?: return Result.failure(IllegalStateException("UserManager unavailable"))
        val handle = workProfileHandle()
            ?: return Result.failure(IllegalStateException("No Android Work Profile detected"))
        return runCatching {
            um.requestQuietModeEnabled(pause, handle)
        }.onSuccess {
            _isWorkProfilePaused.value = isWorkProfilePausedNow()
        }
    }

    fun loadIcon(appKey: AppKey, sizePx: Int = defaultIconSizePx): ImageBitmap? {
        val cacheKey = appKey.serialized()
        iconCache.get(cacheKey)?.let { return it }

        val userHandle = synchronized(handleBySerial) { handleBySerial[appKey.userSerialNumber] }
            ?: myProfile
        val component = ComponentName(appKey.packageName, appKey.activityName)
        val activityInfo = runCatching {
            launcherApps?.getActivityList(appKey.packageName, userHandle)
                ?.firstOrNull { it.componentName == component }
        }.getOrNull() ?: return null

        val drawable = runCatching { activityInfo.getBadgedIcon(displayDensityDpi) }.getOrNull() ?: return null
        val bitmap = drawableToBitmap(drawable, sizePx).asImageBitmap()
        iconCache.put(cacheKey, bitmap)
        return bitmap
    }

    fun launchApp(appKey: AppKey): Result<Unit> {
        val la = launcherApps ?: return Result.failure(IllegalStateException("LauncherApps unavailable"))
        val userHandle = synchronized(handleBySerial) { handleBySerial[appKey.userSerialNumber] }
            ?: myProfile
        return runCatching {
            la.startMainActivity(
                ComponentName(appKey.packageName, appKey.activityName),
                userHandle,
                null,
                null
            )
        }
    }

    fun launchShortcut(shortcut: PinnedItem.ShortcutSlot): Result<Unit> {
        val url = shortcut.url.trim()
        if (url.isBlank()) {
            return Result.failure(IllegalArgumentException("Shortcut URL not configured yet"))
        }
        val normalizedUrl = if (url.startsWith("http://") || url.startsWith("https://")) {
            url
        } else {
            "https://$url"
        }
        val uri = Uri.parse(normalizedUrl)
        val preferred = shortcut.preferredBrowserPackage?.takeIf { it.isNotBlank() }
        if (preferred != null) {
            val preferredIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage(preferred)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (preferredIntent.resolveActivity(context.packageManager) != null) {
                return runCatching { context.startActivity(preferredIntent) }
            }
        }
        val fallbackIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(fallbackIntent) }
    }

    fun openExternalUrl(url: String, preferredBrowserPackage: String? = "com.brave.browser"): Result<Unit> {
        return launchShortcut(
            PinnedItem.ShortcutSlot(
                id = "external",
                label = "Link",
                url = url,
                preferredBrowserPackage = preferredBrowserPackage
            )
        )
    }

    fun openAppInfo(appKey: AppKey): Result<Unit> {
        val la = launcherApps ?: return Result.failure(IllegalStateException("LauncherApps unavailable"))
        val userHandle = synchronized(handleBySerial) { handleBySerial[appKey.userSerialNumber] }
            ?: myProfile
        return runCatching {
            la.startAppDetailsActivity(
                ComponentName(appKey.packageName, appKey.activityName),
                userHandle,
                null,
                null
            )
        }
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }
}
