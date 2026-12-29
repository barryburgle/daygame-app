package com.barryburgle.gameapp.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.barryburgle.gameapp.ui.output.ContributionEntry
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Bitmap rendering for parts of the widgets that Glance cannot lay out natively: the heatmap
 * grid and the summary mini chart. Colors and calculations mirror the in-app Compose
 * implementations.
 */
object WidgetGraphics {

    private const val MAX_HEATMAP_WEEKS = 52

    /**
     * Heatmap proportions relative to a 10dp cell, used to scale the whole calendar (cells,
     * gaps, month labels) to the height actually available in the widget.
     */
    private const val HEATMAP_BASE_CELL_DP = 10f
    private const val HEATMAP_BASE_GAP_DP = 2f
    private const val HEATMAP_BASE_LABEL_DP = 14f
    private const val HEATMAP_BASE_HEIGHT_DP =
        HEATMAP_BASE_LABEL_DP + 7 * HEATMAP_BASE_CELL_DP + 6 * HEATMAP_BASE_GAP_DP
    private const val HEATMAP_MIN_CELL_DP = 5f
    private const val HEATMAP_MAX_CELL_DP = 16f
    private const val HEATMAP_MONTH_TEXT_SP = 9f
    private const val HEATMAP_MONTH_TEXT_MIN_SP = 7f
    private const val HEATMAP_MONTH_TEXT_MAX_SP = 13f

    fun gradientBitmap(start: Color, end: Color): Bitmap {
        val size = 64
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f, 0f, size.toFloat(), size.toFloat(),
            start.toArgb(), end.toArgb(), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        return bitmap
    }

    fun heatmapHeightDp(): Float = HEATMAP_BASE_HEIGHT_DP

    fun renderHeatmapBitmap(
        context: Context,
        entries: List<ContributionEntry>,
        style: WidgetStyle,
        maxWidthDp: Float = Float.MAX_VALUE,
        maxHeightDp: Float = HEATMAP_BASE_HEIGHT_DP
    ): Bitmap {
        val density = context.resources.displayMetrics.density
        val targetHeightDp = if (maxHeightDp.isFinite() && maxHeightDp > 0f) {
            maxHeightDp
        } else {
            HEATMAP_BASE_HEIGHT_DP
        }
        val idealCellDp = targetHeightDp / (HEATMAP_BASE_HEIGHT_DP / HEATMAP_BASE_CELL_DP)
        val cellDp = idealCellDp.coerceIn(HEATMAP_MIN_CELL_DP, HEATMAP_MAX_CELL_DP)
        val labelDp = cellDp * (HEATMAP_BASE_LABEL_DP / HEATMAP_BASE_CELL_DP)
        val minGapDp = cellDp * (HEATMAP_BASE_GAP_DP / HEATMAP_BASE_CELL_DP)
        // When cells hit the max size, spread the remaining height across row gaps so the grid
        // still reaches the widget edges.
        val verticalGapDp = if (cellDp >= HEATMAP_MAX_CELL_DP) {
            max(minGapDp, (targetHeightDp - labelDp - 7 * cellDp) / 6f)
        } else {
            minGapDp
        }
        val heightDp = if (cellDp <= HEATMAP_MIN_CELL_DP) {
            labelDp + 7 * cellDp + 6 * verticalGapDp
        } else {
            targetHeightDp
        }
        val monthTextSp = (HEATMAP_MONTH_TEXT_SP * cellDp / HEATMAP_BASE_CELL_DP)
            .coerceIn(HEATMAP_MONTH_TEXT_MIN_SP, HEATMAP_MONTH_TEXT_MAX_SP)

        val endDate = LocalDate.now()
        val startDate = entries.minByOrNull { it.date }?.date?.with(DayOfWeek.MONDAY)
            ?: endDate.minusMonths(1)
        val allWeeks = run {
            val daysCount = ChronoUnit.DAYS.between(startDate, endDate).toInt()
            (0..daysCount)
                .map { startDate.plusDays(it.toLong()) }
                .chunked(7)
        }
        // RemoteViews cannot scroll horizontally (HorizontalScrollView is unsupported), so fit as
        // many recent weeks as the widget width allows instead of rendering an off-screen strip.
        val maxWeeksThatFit = if (maxWidthDp == Float.MAX_VALUE) {
            MAX_HEATMAP_WEEKS
        } else {
            max(1, ((maxWidthDp + minGapDp) / (cellDp + minGapDp)).toInt())
        }
        val weeks = allWeeks.takeLast(minOf(MAX_HEATMAP_WEEKS, maxWeeksThatFit))
        val entryMap = entries.associateBy { it.date }
        val avgCount = if (entries.isEmpty()) 0f else entries.map { it.count }.average().toFloat()

        val gridWidthDp = weeks.size * cellDp + max(0, weeks.size - 1) * minGapDp
        val widthDp = if (maxWidthDp.isFinite() && maxWidthDp > 0f) {
            max(maxWidthDp, gridWidthDp)
        } else {
            gridWidthDp
        }
        // Stretch horizontal gaps slightly so the calendar spans the full widget width.
        val horizontalGapDp = if (weeks.size > 1 && widthDp > weeks.size * cellDp) {
            ((widthDp - weeks.size * cellDp) / (weeks.size - 1)).coerceAtLeast(minGapDp)
        } else {
            verticalGapDp
        }
        val widthPx = max(1, (widthDp * density).roundToInt())
        val heightPx = max(1, (heightDp * density).roundToInt())
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.heatmapTextColor.toArgb()
            textSize = monthTextSp * density
            isFakeBoldText = true
        }
        val cellPx = cellDp * density
        val hGapPx = horizontalGapDp * density
        val vGapPx = verticalGapDp * density
        val labelPx = labelDp * density
        val cellColor = style.heatmapCellColor.toArgb()
        val emptyColor = style.heatmapEmptyColor.toArgb()
        val corner = (2.5f * cellDp / HEATMAP_BASE_CELL_DP).coerceIn(1f, 4f) * density
        var lastLabelEndPx = Float.NEGATIVE_INFINITY

        weeks.forEachIndexed { weekIndex, week ->
            val x = weekIndex * (cellPx + hGapPx)
            val monthStartingInWeek = week.find { it.dayOfMonth == 1 }
            if (weekIndex == 0 || monthStartingInWeek != null) {
                val displayMonth = (monthStartingInWeek ?: week.first()).month
                val label = displayMonth.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                val minLabelSpacingPx = 2f * density
                if (x >= lastLabelEndPx + minLabelSpacingPx) {
                    canvas.drawText(label, x, labelPx * 0.78f, textPaint)
                    lastLabelEndPx = x + textPaint.measureText(label)
                }
            }
            week.forEachIndexed { dayIndex, date ->
                val y = labelPx + dayIndex * (cellPx + vGapPx)
                val entry = entryMap[date]
                val count = entry?.count ?: 0f
                val color = if (count == 0.0f) {
                    emptyColor
                } else {
                    var ratio = if (avgCount > 0f) count / (2 * avgCount) else 0f
                    if (ratio > 1f) ratio = 1f
                    val intensity = ratio.coerceIn(0f, 1f)
                    val base = style.heatmapCellColor
                    Color(base.red, base.green, base.blue, intensity).toArgb()
                }
                cellPaint.color = color
                canvas.drawRoundRect(
                    RectF(x, y, x + cellPx, y + cellPx),
                    corner, corner, cellPaint
                )
            }
        }
        return bitmap
    }

    fun renderMiniChartBitmap(
        context: Context,
        points: List<ChartPoint>,
        color: Color,
        widthDp: Float,
        heightDp: Float
    ): Bitmap? {
        if (points.isEmpty()) return null
        val density = context.resources.displayMetrics.density
        val widthPx = (widthDp * density).roundToInt().coerceAtLeast(1)
        val heightPx = (heightDp * density).roundToInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(
            widthPx,
            heightPx,
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(bitmap)
        val values = points.map { it.y }
        val maxY = max(values.maxOrNull() ?: 0f, 1f)
        val minY = minOf(values.minOrNull() ?: 0f, 0f)
        val range = max(maxY - minY, 0.0001f)
        val left = 4f * density
        val right = (widthDp - 4f) * density
        val top = 4f * density
        val bottom = (heightDp - 4f) * density

        fun xFor(index: Int): Float =
            if (values.size == 1) (left + right) / 2f
            else left + (right - left) * index / (values.size - 1).toFloat()

        fun yFor(value: Float): Float =
            bottom - ((value - minY) / range) * (bottom - top)

        val path = Path()
        values.forEachIndexed { index, value ->
            val x = xFor(index)
            val y = yFor(value)
            if (index == 0) {
                path.moveTo(x, y)
            } else {
                // Match the app's horizontal bezier line chart: control points sit at the
                // horizontal midpoint with each endpoint's height, giving a smooth S-curve.
                val prevX = xFor(index - 1)
                val prevY = yFor(values[index - 1])
                val midX = (prevX + x) / 2f
                path.cubicTo(midX, prevY, midX, y, x, y)
            }
        }
        val fillPath = Path(path)
        fillPath.lineTo(xFor(values.size - 1), bottom)
        fillPath.lineTo(xFor(0), bottom)
        fillPath.close()
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, top, 0f, bottom,
                intArrayOf(
                    color.copy(alpha = 0.35f).toArgb(),
                    color.copy(alpha = 0f).toArgb()
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(fillPath, fillPaint)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color.toArgb()
            strokeWidth = 1.5f * density
            style = Paint.Style.STROKE
        }
        canvas.drawPath(path, linePaint)
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color.toArgb()
        }
        values.forEachIndexed { index, value ->
            canvas.drawCircle(xFor(index), yFor(value), 2f * density, dotPaint)
        }
        return bitmap
    }
}
