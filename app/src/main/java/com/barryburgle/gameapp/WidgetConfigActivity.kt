package com.barryburgle.gameapp

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.barryburgle.gameapp.database.DaygameAppDatabase
import com.barryburgle.gameapp.ui.theme.GameAppOriginalTheme
import com.barryburgle.gameapp.ui.widget.WidgetConfigScreen
import com.barryburgle.gameapp.widget.WidgetPreferences
import com.barryburgle.gameapp.widget.WidgetType
import com.barryburgle.gameapp.widget.WidgetUpdateManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class WidgetConfigActivity : ComponentActivity() {
    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    private var configTheme by mutableStateOf("light")
    private var configFollowSystem by mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)
        appWidgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        val widgetType = resolveWidgetType()
        val initialBackground = WidgetPreferences.getBackground(this, appWidgetId)
        val initialTransparency = WidgetPreferences.getBackgroundTransparency(this, appWidgetId)
        val initialEntity = WidgetPreferences.getHeatmapEntity(this, appWidgetId)
        val initialLeadsCount = WidgetPreferences.getLeadsCount(this, appWidgetId)

        lifecycleScope.launch {
            val db = DaygameAppDatabase.getInstance(applicationContext)
            val storedTheme = runCatching { db?.settingDao?.getTheme()?.first() }.getOrNull()
            val storedFollow = runCatching { db?.settingDao?.getThemeSysFollow()?.first() }.getOrNull()
            configTheme = storedTheme ?: "light"
            configFollowSystem = storedFollow?.toBoolean() ?: true
        }

        setContent {
            GameAppOriginalTheme(configTheme, configFollowSystem) {
                WidgetConfigScreen(
                    widgetType = widgetType,
                    initialBackground = initialBackground,
                    initialTransparency = initialTransparency,
                    initialEntity = initialEntity,
                    initialLeadsCount = initialLeadsCount,
                    onCancel = { finish() },
                    onSave = { background, transparency, entity, leadsCount ->
                        WidgetPreferences.setBackground(this, appWidgetId, background)
                        WidgetPreferences.setBackgroundTransparency(this, appWidgetId, transparency)
                        if (widgetType == WidgetType.HEATMAP) {
                            WidgetPreferences.setHeatmapEntity(this, appWidgetId, entity)
                        }
                        if (widgetType == WidgetType.LEADS) {
                            WidgetPreferences.setLeadsCount(this, appWidgetId, leadsCount)
                        }
                        lifecycleScope.launch {
                            WidgetUpdateManager.updateWidget(this@WidgetConfigActivity, widgetType, appWidgetId)
                            val result = Intent().apply {
                                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                            }
                            setResult(Activity.RESULT_OK, result)
                            finish()
                        }
                    }
                )
            }
        }
    }

    private fun resolveWidgetType(): WidgetType {
        val manager = AppWidgetManager.getInstance(this)
        val info = manager.getAppWidgetInfo(appWidgetId)
        val providerClass = info?.provider?.className
        return WidgetType.fromReceiver(providerClass) ?: WidgetType.SUMMARY_WEEK
    }
}
