package dev.jeffstahlnecker.launcher

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import dev.jeffstahlnecker.launcher.domain.model.LauncherMode
import dev.jeffstahlnecker.launcher.ui.LauncherViewModel
import dev.jeffstahlnecker.launcher.ui.home.LauncherRoot
import dev.jeffstahlnecker.launcher.ui.search.SearchOverlay
import dev.jeffstahlnecker.launcher.ui.settings.SettingsScreen
import dev.jeffstahlnecker.launcher.ui.theme.JeffLauncherTheme
import dev.jeffstahlnecker.launcher.ui.widgets.WidgetPickerDialog
import dev.jeffstahlnecker.launcher.ui.widgets.WidgetSlotTarget

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()
    private val widgetHostController by lazy { (application as JeffLauncherApp).widgetHostController }

    private var showSearch by mutableStateOf(false)
    private var showSettings by mutableStateOf(false)
    private var homeResetSignal by mutableIntStateOf(0)
    private var widgetPickerTarget by mutableStateOf<WidgetSlotTarget?>(null)
    private var pendingWidgetId: Int = -1
    private var pendingWidgetTarget: WidgetSlotTarget? = null
    private var isReconfiguringExistingWidget: Boolean = false
    private var pendingWallpaperMode: LauncherMode = LauncherMode.HOME

    private val wallpaperPickerLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.setWallpaper(pendingWallpaperMode, uri)
        }
    }

    private val briefingFilePickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            viewModel.setBriefingLocalFile(uri)
        }
    }

    private val calendarPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onCalendarPermissionResult(granted)
    }

    private val widgetBindLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val widgetId = pendingWidgetId
        val target = pendingWidgetTarget
        if (result.resultCode == Activity.RESULT_OK && widgetId >= 0 && target != null) {
            val info = widgetHostController.getProviderInfo(widgetId)
            maybeConfigureOrCommitWidget(widgetId, info, target)
        } else {
            if (widgetId >= 0) widgetHostController.deleteWidgetId(widgetId)
            clearPendingWidget()
        }
    }

    private val widgetConfigureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val widgetId = pendingWidgetId
        val target = pendingWidgetTarget
        val wasReconfigure = isReconfiguringExistingWidget
        if (result.resultCode == Activity.RESULT_OK && widgetId >= 0 && target != null) {
            commitWidget(widgetId, target)
        } else if (!wasReconfigure && widgetId >= 0) {
            widgetHostController.deleteWidgetId(widgetId)
        }
        clearPendingWidget()
    }

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            viewModel.onTimeOrProfileTick()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        setContent {
            JeffLauncherTheme {
                val uiState by viewModel.uiState.collectAsState()

                LaunchedEffect(Unit) {
                    viewModel.messages.collect { msg ->
                        Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                    }
                }

                BackHandler(enabled = showSearch || showSettings || widgetPickerTarget != null) {
                    when {
                        widgetPickerTarget != null -> widgetPickerTarget = null
                        showSearch -> showSearch = false
                        showSettings -> showSettings = false
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    LauncherRoot(
                        uiState = uiState,
                        viewModel = viewModel,
                        widgetHostController = widgetHostController,
                        homeResetSignal = homeResetSignal,
                        onOpenSearch = { showSearch = true },
                        onOpenSettings = { showSettings = true },
                        onExpandNotifications = { expandNotificationShade() },
                        onPickWidget = { target -> widgetPickerTarget = target },
                        onReconfigureWidget = { widgetId, target -> reconfigureWidget(widgetId, target) },
                        onRemoveWidget = { target -> removeWidget(target) }
                    )

                    if (showSettings) {
                        SettingsScreen(
                            uiState = uiState,
                            viewModel = viewModel,
                            isDefaultLauncher = isDefaultHomeLauncher(),
                            onOpenHomeSettings = {
                                startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
                            },
                            onPickWallpaper = { mode ->
                                pendingWallpaperMode = mode
                                wallpaperPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onPickWidget = { target -> widgetPickerTarget = target },
                            onRemoveWidget = { target -> removeWidget(target) },
                            onPickBriefingFile = {
                                briefingFilePickerLauncher.launch(
                                    arrayOf("text/html", "text/markdown", "text/plain", "application/json", "*/*")
                                )
                            },
                            onRequestCalendarPermission = {
                                calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                            },
                            onOpenNotificationSettings = {
                                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                            },
                            onClose = { showSettings = false }
                        )
                    }

                    if (showSearch) {
                        SearchOverlay(
                            uiState = uiState,
                            viewModel = viewModel,
                            onDismiss = { showSearch = false }
                        )
                    }

                    widgetPickerTarget?.let { target ->
                        WidgetPickerDialog(
                            target = target,
                            providers = widgetHostController.listInstalledWidgets(),
                            widgetHostController = widgetHostController,
                            onPick = { info ->
                                widgetPickerTarget = null
                                startBindWidget(info, target)
                            },
                            onDismiss = { widgetPickerTarget = null }
                        )
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        widgetHostController.startListening()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
            addAction(Intent.ACTION_PROFILE_AVAILABLE)
            addAction(Intent.ACTION_PROFILE_UNAVAILABLE)
        }
        ContextCompat.registerReceiver(
            this,
            systemReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onResume() {
        super.onResume()
        viewModel.onResumeRefresh()
        viewModel.startAgentPolling()
    }

    override fun onPause() {
        viewModel.stopAgentPolling()
        super.onPause()
    }

    override fun onStop() {
        runCatching { unregisterReceiver(systemReceiver) }
        widgetHostController.stopListening()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            showSearch = false
            showSettings = false
            widgetPickerTarget = null
            homeResetSignal += 1
        }
    }

    @SuppressLint("WrongConstant")
    private fun expandNotificationShade() {
        runCatching {
            val statusBarService = getSystemService("statusbar") ?: return@runCatching
            val cls = Class.forName("android.app.StatusBarManager")
            val method = cls.getMethod("expandNotificationsPanel")
            method.invoke(statusBarService)
        }
    }

    private fun removeWidget(target: WidgetSlotTarget) {
        when (target) {
            WidgetSlotTarget.CALENDAR -> viewModel.clearCalendarWidget { id ->
                widgetHostController.deleteWidgetId(id)
            }

            WidgetSlotTarget.WEATHER -> viewModel.clearWeatherWidget { id ->
                widgetHostController.deleteWidgetId(id)
            }
        }
    }

    private fun startBindWidget(info: AppWidgetProviderInfo, target: WidgetSlotTarget) {
        val newId = widgetHostController.allocateWidgetId()
        pendingWidgetId = newId
        pendingWidgetTarget = target
        isReconfiguringExistingWidget = false
        val bound = widgetHostController.tryBindWidget(newId, info)
        if (bound) {
            maybeConfigureOrCommitWidget(newId, info, target)
        } else {
            widgetBindLauncher.launch(widgetHostController.buildBindIntent(newId, info))
        }
    }

    private fun reconfigureWidget(widgetId: Int, target: WidgetSlotTarget) {
        val configureComponent = widgetHostController.getProviderInfo(widgetId)?.configure ?: return
        pendingWidgetId = widgetId
        pendingWidgetTarget = target
        isReconfiguringExistingWidget = true
        val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
            component = configureComponent
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        }
        if (runCatching { widgetConfigureLauncher.launch(intent) }.isFailure) {
            clearPendingWidget()
            Toast.makeText(this, "Could not open widget settings", Toast.LENGTH_SHORT).show()
        }
    }

    private fun maybeConfigureOrCommitWidget(
        widgetId: Int,
        info: AppWidgetProviderInfo?,
        target: WidgetSlotTarget
    ) {
        val configureComponent = info?.configure
        if (configureComponent != null) {
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                component = configureComponent
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            }
            val started = runCatching { widgetConfigureLauncher.launch(intent) }.isSuccess
            if (!started) {
                commitWidget(widgetId, target)
                clearPendingWidget()
            }
        } else {
            commitWidget(widgetId, target)
            clearPendingWidget()
        }
    }

    private fun commitWidget(widgetId: Int, target: WidgetSlotTarget) {
        val prevId = when (target) {
            WidgetSlotTarget.CALENDAR -> viewModel.uiState.value.prefs.widgetSlots.calendarWidgetId
            WidgetSlotTarget.WEATHER -> viewModel.uiState.value.prefs.widgetSlots.weatherWidgetId
        }
        if (prevId >= 0 && prevId != widgetId) {
            widgetHostController.deleteWidgetId(prevId)
        }
        when (target) {
            WidgetSlotTarget.CALENDAR -> viewModel.setCalendarWidget(widgetId)
            WidgetSlotTarget.WEATHER -> viewModel.setWeatherWidget(widgetId)
        }
    }

    private fun clearPendingWidget() {
        pendingWidgetId = -1
        pendingWidgetTarget = null
        isReconfiguringExistingWidget = false
    }

    private fun isDefaultHomeLauncher(): Boolean {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolveInfo = packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        return resolveInfo?.activityInfo?.packageName == packageName
    }
}
