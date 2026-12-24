package com.barryburgle.gameapp.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.AppWidgetId

/**
 * Shared Glance widget implementation. Each concrete widget type has its own subclass so that
 * Glance's receiver-to-provider bookkeeping (and therefore updateAll per type) stays separate.
 */
abstract class BaseGlanceWidget(
    val widgetType: WidgetType
) : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = (id as? AppWidgetId)?.appWidgetId ?: -1
        val data = WidgetRepository(context).load(widgetType, appWidgetId)
        provideContent {
            WidgetContent(context, widgetType, data)
        }
    }
}

class SummaryWeekGlanceWidget : BaseGlanceWidget(WidgetType.SUMMARY_WEEK)
class SummaryMonthGlanceWidget : BaseGlanceWidget(WidgetType.SUMMARY_MONTH)
class SummaryChallengeGlanceWidget : BaseGlanceWidget(WidgetType.SUMMARY_CHALLENGE)
class HeatmapGlanceWidget : BaseGlanceWidget(WidgetType.HEATMAP)
class SessionsGlanceWidget : BaseGlanceWidget(WidgetType.SESSIONS)
class WeeksGlanceWidget : BaseGlanceWidget(WidgetType.WEEKS)
class MonthsGlanceWidget : BaseGlanceWidget(WidgetType.MONTHS)
class LeadsGlanceWidget : BaseGlanceWidget(WidgetType.LEADS)
class LiveSessionGlanceWidget : BaseGlanceWidget(WidgetType.LIVE_SESSION)

abstract class BaseWidgetReceiver(
    private val widget: BaseGlanceWidget
) : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget
        get() = widget
}

class SummaryWeekWidgetReceiver : BaseWidgetReceiver(SummaryWeekGlanceWidget())
class SummaryMonthWidgetReceiver : BaseWidgetReceiver(SummaryMonthGlanceWidget())
class SummaryChallengeWidgetReceiver : BaseWidgetReceiver(SummaryChallengeGlanceWidget())
class HeatmapWidgetReceiver : BaseWidgetReceiver(HeatmapGlanceWidget())
class SessionsWidgetReceiver : BaseWidgetReceiver(SessionsGlanceWidget())
class WeeksWidgetReceiver : BaseWidgetReceiver(WeeksGlanceWidget())
class MonthsWidgetReceiver : BaseWidgetReceiver(MonthsGlanceWidget())
class LeadsWidgetReceiver : BaseWidgetReceiver(LeadsGlanceWidget())
class LiveSessionWidgetReceiver : BaseWidgetReceiver(LiveSessionGlanceWidget())

/** Maps widget types to their Glance provider instances and receiver classes. */
object WidgetRegistry {
    fun providerFor(type: WidgetType): BaseGlanceWidget = when (type) {
        WidgetType.SUMMARY_WEEK -> SummaryWeekGlanceWidget()
        WidgetType.SUMMARY_MONTH -> SummaryMonthGlanceWidget()
        WidgetType.SUMMARY_CHALLENGE -> SummaryChallengeGlanceWidget()
        WidgetType.HEATMAP -> HeatmapGlanceWidget()
        WidgetType.SESSIONS -> SessionsGlanceWidget()
        WidgetType.WEEKS -> WeeksGlanceWidget()
        WidgetType.MONTHS -> MonthsGlanceWidget()
        WidgetType.LEADS -> LeadsGlanceWidget()
        WidgetType.LIVE_SESSION -> LiveSessionGlanceWidget()
    }

    fun receiverFor(type: WidgetType): Class<out GlanceAppWidgetReceiver> = when (type) {
        WidgetType.SUMMARY_WEEK -> SummaryWeekWidgetReceiver::class.java
        WidgetType.SUMMARY_MONTH -> SummaryMonthWidgetReceiver::class.java
        WidgetType.SUMMARY_CHALLENGE -> SummaryChallengeWidgetReceiver::class.java
        WidgetType.HEATMAP -> HeatmapWidgetReceiver::class.java
        WidgetType.SESSIONS -> SessionsWidgetReceiver::class.java
        WidgetType.WEEKS -> WeeksWidgetReceiver::class.java
        WidgetType.MONTHS -> MonthsWidgetReceiver::class.java
        WidgetType.LEADS -> LeadsWidgetReceiver::class.java
        WidgetType.LIVE_SESSION -> LiveSessionWidgetReceiver::class.java
    }
}
