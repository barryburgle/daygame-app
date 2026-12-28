package com.barryburgle.gameapp.widget

import android.annotation.SuppressLint
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.glance.appwidget.AppWidgetId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

/** Coordinates widget refreshes triggered by database changes, config changes and app events. */
object WidgetUpdateManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var debounceJob: Job? = null

    fun updateAllWidgets(context: Context) {
        val appContext = context.applicationContext
        debounceJob?.cancel()
        debounceJob = scope.launch {
            delay(250)
            updateAllWidgetsNow(appContext)
        }
    }

    @SuppressLint("RestrictedApi")
    suspend fun updateAllWidgetsNow(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        WidgetType.entries.forEach { type ->
            val receiver = WidgetRegistry.receiverFor(type)
            val ids = manager.getAppWidgetIds(ComponentName(context, receiver))
            if (ids.isEmpty()) return@forEach
            val provider = WidgetRegistry.providerFor(type)
            ids.forEach { id ->
                runCatching { provider.update(context, AppWidgetId(id)) }
            }
        }
    }

    suspend fun updateWidget(context: Context, type: WidgetType, appWidgetId: Int) {
        val provider = WidgetRegistry.providerFor(type)
        runCatching { provider.update(context, AppWidgetId(appWidgetId)) }
    }
}
