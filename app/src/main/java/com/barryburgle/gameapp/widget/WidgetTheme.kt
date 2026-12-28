package com.barryburgle.gameapp.widget

import android.content.Context
import android.content.res.Configuration
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.barryburgle.gameapp.dao.setting.SettingDao
import com.barryburgle.gameapp.database.DaygameAppDatabase
import com.barryburgle.gameapp.model.enums.ThemeEnum
import com.barryburgle.gameapp.ui.theme.palette.DarkColorPalette
import com.barryburgle.gameapp.ui.theme.palette.LightColorPalette
import kotlinx.coroutines.flow.first

/**
 * Resolved colors for a widget instance. Every widget reads the active in-app palette so the
 * widget matches the app theme while still allowing the fixed white/black/transparent variants.
 */
data class WidgetStyle(
    val mode: WidgetBackgroundMode,
    val scheme: ColorScheme,
    val backgroundAlpha: Float,
    val textColor: Color,
    val secondaryTextColor: Color,
    val heatmapCellColor: Color,
    val heatmapEmptyColor: Color,
    val heatmapTextColor: Color,
    val accentColor: Color,
    val gradientStart: Color,
    val gradientEnd: Color
)

object WidgetTheme {
    private val WhiteText = Color(0xFF111111)
    private val WhiteSecondary = Color(0xFF555555)
    private val BlackText = Color(0xFFFFFFFF)
    private val BlackSecondary = Color(0xFFCCCCCC)

    suspend fun resolveStyle(context: Context, appWidgetId: Int): WidgetStyle {
        val db = runCatching { DaygameAppDatabase.getInstance(context) }.getOrNull()
        val theme = runCatching {
            db?.settingDao?.getTheme()?.first()
        }.getOrNull() ?: SettingDao.THEME_VALUE
        val followSystem = runCatching {
            db?.settingDao?.getThemeSysFollow()?.first()?.toBoolean()
        }.getOrNull() ?: true
        val isNight = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        val scheme = if (followSystem) {
            if (isNight) DarkColorPalette else LightColorPalette
        } else {
            runCatching { ThemeEnum.getTheme(theme) }.getOrDefault(LightColorPalette)
        }
        return buildStyle(
            mode = WidgetPreferences.getBackground(context, appWidgetId),
            scheme = scheme,
            transparencyPercent = WidgetPreferences.getBackgroundTransparency(context, appWidgetId)
        )
    }

    /** Last-resort style used when loading widget data fails. Never throws. */
    fun fallbackStyle(context: Context, appWidgetId: Int): WidgetStyle {
        val isNight = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        val scheme = if (isNight) DarkColorPalette else LightColorPalette
        return buildStyle(
            mode = runCatching {
                WidgetPreferences.getBackground(context, appWidgetId)
            }.getOrDefault(WidgetBackgroundMode.APP_CARD),
            scheme = scheme,
            transparencyPercent = runCatching {
                WidgetPreferences.getBackgroundTransparency(context, appWidgetId)
            }.getOrDefault(0)
        )
    }

    fun buildStyle(
        mode: WidgetBackgroundMode,
        scheme: ColorScheme,
        transparencyPercent: Int = 0
    ): WidgetStyle {
        val backgroundAlpha = 1f - transparencyPercent.coerceIn(0, 100) / 100f
        return when (mode) {
            WidgetBackgroundMode.WHITE -> WidgetStyle(
                mode = mode,
                scheme = scheme,
                backgroundAlpha = backgroundAlpha,
                textColor = WhiteText,
                secondaryTextColor = WhiteSecondary,
                heatmapCellColor = Color(0xFF333333),
                heatmapEmptyColor = Color(0x1A000000),
                heatmapTextColor = WhiteText,
                accentColor = WhiteText,
                gradientStart = Color.White,
                gradientEnd = Color.White
            )

            WidgetBackgroundMode.BLACK -> WidgetStyle(
                mode = mode,
                scheme = scheme,
                backgroundAlpha = backgroundAlpha,
                textColor = BlackText,
                secondaryTextColor = BlackSecondary,
                heatmapCellColor = Color.White,
                heatmapEmptyColor = Color(0x26FFFFFF),
                heatmapTextColor = BlackText,
                accentColor = Color.White,
                gradientStart = Color.Black,
                gradientEnd = Color.Black
            )

            WidgetBackgroundMode.APP_CARD -> WidgetStyle(
                mode = mode,
                scheme = scheme,
                backgroundAlpha = backgroundAlpha,
                textColor = scheme.onPrimary,
                secondaryTextColor = scheme.onPrimary.copy(alpha = 0.82f),
                heatmapCellColor = scheme.onSurfaceVariant,
                heatmapEmptyColor = scheme.surface.copy(alpha = 0.1f),
                heatmapTextColor = scheme.onPrimary,
                accentColor = scheme.onPrimary,
                gradientStart = scheme.primaryContainer,
                gradientEnd = scheme.secondaryContainer
            )

            WidgetBackgroundMode.TRANSPARENT -> WidgetStyle(
                mode = mode,
                scheme = scheme,
                backgroundAlpha = backgroundAlpha,
                textColor = scheme.onPrimary,
                secondaryTextColor = scheme.onPrimary.copy(alpha = 0.78f),
                heatmapCellColor = scheme.onSurfaceVariant,
                heatmapEmptyColor = scheme.surface.copy(alpha = 0.1f),
                heatmapTextColor = scheme.onPrimary,
                accentColor = scheme.onPrimary,
                gradientStart = scheme.primaryContainer,
                gradientEnd = scheme.secondaryContainer
            )
        }
    }
}
