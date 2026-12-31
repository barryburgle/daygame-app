package com.barryburgle.gameapp.widget

import android.content.Context
import com.barryburgle.gameapp.model.enums.FieldEnum
import com.barryburgle.gameapp.model.enums.HeatmapEntityEnum

enum class WidgetBackgroundMode(val label: String) : FieldEnum {
    TRANSPARENT("Transparent"),
    WHITE("White"),
    BLACK("Black"),
    APP_CARD("App theme");

    override fun getField(): String = label
}

object WidgetPreferences {
    private const val PREFS_NAME = "daygame_widget_prefs"
    private const val KEY_BACKGROUND_PREFIX = "background_"
    private const val KEY_TRANSPARENCY_PREFIX = "background_transparency_"
    private const val KEY_HEATMAP_ENTITY_PREFIX = "heatmap_entity_"
    private const val KEY_LEADS_COUNT_PREFIX = "leads_count_"

    const val DEFAULT_LEADS_COUNT = 30
    const val MIN_LEADS_COUNT = 5
    const val MAX_LEADS_COUNT = 70

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getBackground(context: Context, appWidgetId: Int): WidgetBackgroundMode {
        val stored = prefs(context).getString(KEY_BACKGROUND_PREFIX + appWidgetId, null)
        return WidgetBackgroundMode.entries.firstOrNull { it.name == stored }
            ?: WidgetBackgroundMode.APP_CARD
    }

    fun setBackground(context: Context, appWidgetId: Int, mode: WidgetBackgroundMode) {
        prefs(context).edit()
            .putString(KEY_BACKGROUND_PREFIX + appWidgetId, mode.name)
            .apply()
    }

    /** 0 = solid background, 100 = fully transparent. */
    fun getBackgroundTransparency(context: Context, appWidgetId: Int): Int {
        return prefs(context).getInt(KEY_TRANSPARENCY_PREFIX + appWidgetId, 0).coerceIn(0, 100)
    }

    fun setBackgroundTransparency(context: Context, appWidgetId: Int, transparencyPercent: Int) {
        prefs(context).edit()
            .putInt(KEY_TRANSPARENCY_PREFIX + appWidgetId, transparencyPercent.coerceIn(0, 100))
            .apply()
    }

    fun getHeatmapEntity(context: Context, appWidgetId: Int): HeatmapEntityEnum {
        val stored = prefs(context).getString(KEY_HEATMAP_ENTITY_PREFIX + appWidgetId, null)
        return HeatmapEntityEnum.entries.firstOrNull { it.name == stored }
            ?: HeatmapEntityEnum.SETS
    }

    fun setHeatmapEntity(context: Context, appWidgetId: Int, entity: HeatmapEntityEnum) {
        prefs(context).edit()
            .putString(KEY_HEATMAP_ENTITY_PREFIX + appWidgetId, entity.name)
            .apply()
    }

    fun getLeadsCount(context: Context, appWidgetId: Int): Int {
        return prefs(context)
            .getInt(KEY_LEADS_COUNT_PREFIX + appWidgetId, DEFAULT_LEADS_COUNT)
            .coerceIn(MIN_LEADS_COUNT, MAX_LEADS_COUNT)
    }

    fun setLeadsCount(context: Context, appWidgetId: Int, count: Int) {
        prefs(context).edit()
            .putInt(
                KEY_LEADS_COUNT_PREFIX + appWidgetId,
                count.coerceIn(MIN_LEADS_COUNT, MAX_LEADS_COUNT)
            )
            .apply()
    }

    fun clear(context: Context, appWidgetId: Int) {
        prefs(context).edit()
            .remove(KEY_BACKGROUND_PREFIX + appWidgetId)
            .remove(KEY_TRANSPARENCY_PREFIX + appWidgetId)
            .remove(KEY_HEATMAP_ENTITY_PREFIX + appWidgetId)
            .remove(KEY_LEADS_COUNT_PREFIX + appWidgetId)
            .apply()
    }
}
