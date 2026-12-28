package com.barryburgle.gameapp.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.appwidget.AppWidgetId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import kotlinx.coroutines.CancellationException

/**
 * Shared Glance widget implementation. Each concrete widget type has its own subclass so that
 * Glance's receiver-to-provider bookkeeping (and therefore updateAll per type) stays separate.
 */
abstract class BaseGlanceWidget(
    val widgetType: WidgetType
) : GlanceAppWidget() {

    /**
     * Compose for the actual cell size reported by the host, so resizing reflows content instead
     * of locking every instance to the minimum provider size.
     */
    override val sizeMode: SizeMode
        get() = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = (id as? AppWidgetId)?.appWidgetId ?: -1
        val data = try {
            WidgetRepository(context).load(widgetType, appWidgetId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            val style = try {
                WidgetTheme.resolveStyle(context, appWidgetId)
            } catch (_: Throwable) {
                WidgetTheme.fallbackStyle(context, appWidgetId)
            }
            WidgetRenderData(WidgetPayload.Error, style)
        }
        provideContent {
            WidgetContent(context, widgetType, data)
        }
    }
}

class SummaryWeekGlanceWidget : BaseGlanceWidget(WidgetType.SUMMARY_WEEK)
class SummaryMonthGlanceWidget : BaseGlanceWidget(WidgetType.SUMMARY_MONTH)
class SummaryChallengeGlanceWidget : BaseGlanceWidget(WidgetType.SUMMARY_CHALLENGE)
class HeatmapGlanceWidget : BaseGlanceWidget(WidgetType.HEATMAP)
class LeadsGlanceWidget : BaseGlanceWidget(WidgetType.LEADS)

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
class LeadsWidgetReceiver : BaseWidgetReceiver(LeadsGlanceWidget())

/** Maps widget types to their Glance provider instances and receiver classes. */
object WidgetRegistry {
    fun providerFor(type: WidgetType): BaseGlanceWidget = when (type) {
        WidgetType.SUMMARY_WEEK -> SummaryWeekGlanceWidget()
        WidgetType.SUMMARY_MONTH -> SummaryMonthGlanceWidget()
        WidgetType.SUMMARY_CHALLENGE -> SummaryChallengeGlanceWidget()
        WidgetType.HEATMAP -> HeatmapGlanceWidget()
        WidgetType.LEADS -> LeadsGlanceWidget()
    }

    fun receiverFor(type: WidgetType): Class<out GlanceAppWidgetReceiver> = when (type) {
        WidgetType.SUMMARY_WEEK -> SummaryWeekWidgetReceiver::class.java
        WidgetType.SUMMARY_MONTH -> SummaryMonthWidgetReceiver::class.java
        WidgetType.SUMMARY_CHALLENGE -> SummaryChallengeWidgetReceiver::class.java
        WidgetType.HEATMAP -> HeatmapWidgetReceiver::class.java
        WidgetType.LEADS -> LeadsWidgetReceiver::class.java
    }
}
