package dev.jeffstahlnecker.launcher.ui.widgets

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetHostControllerTest {

    @Test
    fun computeGridSpanLabelMatchesAndroidLauncherFormula() {
        assertEquals("1×1", WidgetHostController.computeGridSpanLabel(40, 40))
        assertEquals("4×2", WidgetHostController.computeGridSpanLabel(250, 110))
        assertEquals("4×1", WidgetHostController.computeGridSpanLabel(250, 40))
        assertEquals("5×5", WidgetHostController.computeGridSpanLabel(400, 400))
    }
}
