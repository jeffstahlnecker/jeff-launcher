package dev.jeffstahlnecker.launcher.data.apps

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import dev.jeffstahlnecker.launcher.data.briefing.BriefingUrlRouter
import dev.jeffstahlnecker.launcher.domain.model.AppKey
import dev.jeffstahlnecker.launcher.domain.model.BriefingBrowserTarget
import dev.jeffstahlnecker.launcher.domain.model.InstalledApp
import dev.jeffstahlnecker.launcher.domain.model.PinnedItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

enum class BrowserLaunchResult {
    OPENED_DIRECT,
    OPENED_CHOOSER,
    OPENED_WORK_CHROME_WITH_COPIED_URL
}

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

    fun openUrlForBriefing(url: String, target: BriefingBrowserTarget): Result<BrowserLaunchResult> {
        val normalized = BriefingUrlRouter.normalizeUrl(url)
        if (normalized.isBlank()) {
            return Result.failure(IllegalArgumentException("No briefing URL configured yet"))
        }
        val uri = Uri.parse(normalized)
        fun baseViewIntent() = Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return when (target) {
            BriefingBrowserTarget.BRAVE -> {
                openExternalUrl(normalized, "com.brave.browser").map { BrowserLaunchResult.OPENED_DIRECT }
            }

            BriefingBrowserTarget.CHROME -> {
                openExternalUrl(normalized, "com.android.chrome").map { BrowserLaunchResult.OPENED_DIRECT }
            }

            BriefingBrowserTarget.SYSTEM_CHOOSER -> {
                runCatching {
                    val chooser = Intent.createChooser(
                        Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE),
                        "Open briefing with"
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(chooser)
                    BrowserLaunchResult.OPENED_CHOOSER
                }
            }

            BriefingBrowserTarget.WORK_CHROME -> {
                if (hasWorkProfile.value && isWorkProfilePausedNow()) {
                    return Result.failure(
                        IllegalStateException("Work profile is paused — resume Work mode to open in Work Chrome")
                    )
                }
                val forwarder = queryBrowsableActivities(baseViewIntent())
                    .firstOrNull { it.isCrossProfileIntentForwarderActivity() }
                if (forwarder?.activityInfo != null) {
                    val directForward = runCatching {
                        val intent = baseViewIntent().apply {
                            component = ComponentName(
                                forwarder.activityInfo.packageName,
                                forwarder.activityInfo.name
                            )
                        }
                        context.startActivity(intent)
                        BrowserLaunchResult.OPENED_DIRECT
                    }
                    if (directForward.isSuccess) return directForward

                    val chooserForward = runCatching {
                        val chooser = Intent.createChooser(
                            Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE),
                            "Open in Work Chrome"
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(chooser)
                        BrowserLaunchResult.OPENED_CHOOSER
                    }
                    if (chooserForward.isSuccess) return chooserForward
                }

                val workChrome = _appsFlow.value.firstOrNull {
                    it.isWorkProfile && it.packageName == "com.android.chrome"
                }
                if (workChrome != null) {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText("Briefing URL", normalized))
                    launchApp(workChrome.key).map { BrowserLaunchResult.OPENED_WORK_CHROME_WITH_COPIED_URL }
                } else {
                    openExternalUrl(normalized, "com.android.chrome").map { BrowserLaunchResult.OPENED_DIRECT }
                }
            }
        }
    }

    private fun queryBrowsableActivities(intent: Intent): List<ResolveInfo> {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.queryIntentActivities(
                    intent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }
        }.getOrDefault(emptyList())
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
