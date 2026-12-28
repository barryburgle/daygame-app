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
    val cardColor: Color,
    val cardTextColor: Color,
    val heatmapCellColor: Color,
    val heatmapEmptyColor: Color,
    val heatmapTextColor: Color,
    val accentColor: Color,
    val gradientStart: Color,
    val gradientEnd: Color,
    val buttonColor: Color,
    val buttonTextColor: Color
)

object WidgetTheme {
    private val WhiteText = Color(0xFF111111)
    private val WhiteSecondary = Color(0xFF555555)
    private val WhiteCard = Color(0xFFF3F3F3)
    private val BlackText = Color(0xFFFFFFFF)
    private val BlackSecondary = Color(0xFFCCCCCC)
    private val BlackCard = Color(0xFF1A1A1A)

    suspend fun resolveStyle(context: Context, appWidgetId: Int): WidgetStyle {
        val db = DaygameAppDatabase.getInstance(context)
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
            ThemeEnum.getTheme(theme)
        }
        return buildStyle(
            mode = WidgetPreferences.getBackground(context, appWidgetId),
            scheme = scheme,
            transparencyPercent = WidgetPreferences.getBackgroundTransparency(context, appWidgetId)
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
                cardColor = WhiteCard,
                cardTextColor = WhiteText,
                heatmapCellColor = Color(0xFF333333),
                heatmapEmptyColor = Color(0x1A000000),
                heatmapTextColor = WhiteText,
                accentColor = WhiteText,
                gradientStart = Color.White,
                gradientEnd = Color.White,
                buttonColor = WhiteText,
                buttonTextColor = Color.White
            )

            WidgetBackgroundMode.BLACK -> WidgetStyle(
                mode = mode,
                scheme = scheme,
                backgroundAlpha = backgroundAlpha,
                textColor = BlackText,
                secondaryTextColor = BlackSecondary,
                cardColor = BlackCard,
                cardTextColor = BlackText,
                heatmapCellColor = Color.White,
                heatmapEmptyColor = Color(0x26FFFFFF),
                heatmapTextColor = BlackText,
                accentColor = Color.White,
                gradientStart = Color.Black,
                gradientEnd = Color.Black,
                buttonColor = Color.White,
                buttonTextColor = Color.Black
            )

            WidgetBackgroundMode.APP_CARD -> WidgetStyle(
                mode = mode,
                scheme = scheme,
                backgroundAlpha = backgroundAlpha,
                textColor = scheme.onPrimary,
                secondaryTextColor = scheme.onPrimary.copy(alpha = 0.82f),
                cardColor = scheme.surface,
                cardTextColor = scheme.onPrimary,
                heatmapCellColor = scheme.onSurfaceVariant,
                heatmapEmptyColor = scheme.surface.copy(alpha = 0.1f),
                heatmapTextColor = scheme.onPrimary,
                accentColor = scheme.onPrimary,
                gradientStart = scheme.primaryContainer,
                gradientEnd = scheme.secondaryContainer,
                buttonColor = scheme.onPrimary,
                buttonTextColor = scheme.primaryContainer
            )

            WidgetBackgroundMode.TRANSPARENT -> WidgetStyle(
                mode = mode,
                scheme = scheme,
                backgroundAlpha = backgroundAlpha,
                textColor = scheme.onPrimary,
                secondaryTextColor = scheme.onPrimary.copy(alpha = 0.78f),
                cardColor = scheme.surface,
                cardTextColor = scheme.onPrimary,
                heatmapCellColor = scheme.onSurfaceVariant,
                heatmapEmptyColor = scheme.surface.copy(alpha = 0.1f),
                heatmapTextColor = scheme.onPrimary,
                accentColor = scheme.onPrimary,
                gradientStart = scheme.primaryContainer,
                gradientEnd = scheme.secondaryContainer,
                buttonColor = scheme.primary,
                buttonTextColor = scheme.onPrimary
            )
        }
    }
}
