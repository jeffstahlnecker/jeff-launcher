package dev.jeffstahlnecker.launcher

import android.app.Application
import dev.jeffstahlnecker.launcher.ui.widgets.WidgetHostController

class JeffLauncherApp : Application() {
    lateinit var widgetHostController: WidgetHostController
        private set

    override fun onCreate() {
        super.onCreate()
        widgetHostController = WidgetHostController(this)
    }
}
