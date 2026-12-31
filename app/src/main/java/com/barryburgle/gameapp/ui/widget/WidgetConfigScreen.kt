package com.barryburgle.gameapp.ui.widget

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.barryburgle.gameapp.model.enums.HeatmapEntityEnum
import com.barryburgle.gameapp.ui.tool.GenericSettingsCard
import com.barryburgle.gameapp.ui.tool.ScrollableSelector
import com.barryburgle.gameapp.ui.tool.dialog.ConfirmButton
import com.barryburgle.gameapp.ui.tool.dialog.DismissButton
import com.barryburgle.gameapp.ui.utilities.setting.CountSetting
import com.barryburgle.gameapp.ui.utilities.setting.PercentSliderSetting
import com.barryburgle.gameapp.ui.utilities.text.body.MediumBodyText
import com.barryburgle.gameapp.ui.utilities.text.title.LargeTitleText
import com.barryburgle.gameapp.ui.output.ContributionEntry
import com.barryburgle.gameapp.widget.ChartPoint
import com.barryburgle.gameapp.widget.WidgetBackgroundMode
import com.barryburgle.gameapp.widget.WidgetGraphics
import com.barryburgle.gameapp.widget.WidgetPreferences
import com.barryburgle.gameapp.widget.WidgetStyle
import com.barryburgle.gameapp.widget.WidgetTheme
import com.barryburgle.gameapp.widget.WidgetType
import java.time.DayOfWeek
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WidgetConfigScreen(
    widgetType: WidgetType,
    initialBackground: WidgetBackgroundMode,
    initialTransparency: Int,
    initialEntity: HeatmapEntityEnum,
    initialLeadsCount: Int,
    onCancel: () -> Unit,
    onSave: (WidgetBackgroundMode, Int, HeatmapEntityEnum, Int) -> Unit
) {
    var background by remember { mutableStateOf(initialBackground) }
    var transparency by remember { mutableIntStateOf(initialTransparency) }
    var entity by remember { mutableStateOf(initialEntity) }
    var leadsCount by remember { mutableIntStateOf(initialLeadsCount) }
    val scheme = MaterialTheme.colorScheme
    val previewStyle = WidgetTheme.buildStyle(background, scheme, transparency)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column {
            LargeTitleText(widgetType.displayName, true)
            Spacer(Modifier.height(4.dp))
            MediumBodyText(widgetType.description)
        }

        GenericSettingsCard(
            title = "Background",
            modifier = Modifier.fillMaxWidth(),
            fullBleedContent = true
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                Spacer(Modifier.width(26.dp))
                ScrollableSelector(
                    values = WidgetBackgroundMode.entries,
                    selected = background
                ) { background = it }
            }
            Spacer(Modifier.height(12.dp))
            Box(modifier = Modifier.padding(horizontal = 21.dp)) {
                PercentSliderSetting(
                    text = "Transparency",
                    description = if (background == WidgetBackgroundMode.TRANSPARENT) {
                        "The transparent background has no color to fade."
                    } else {
                        "0% solid background, 100% fully transparent."
                    },
                    percent = transparency,
                    onPercentChange = { transparency = it }
                )
            }
        }

        if (widgetType == WidgetType.LEADS) {
            GenericSettingsCard(
                title = "Leads",
                modifier = Modifier.fillMaxWidth(),
                fullBleedContent = true
            ) {
                Box(modifier = Modifier.padding(horizontal = 21.dp)) {
                    CountSetting(
                        text = "Show ${leadsCount} leads in the widget",
                        count = leadsCount,
                        countBy = 5,
                        description = "Maximum number of recent leads shown in the widget (min ${WidgetPreferences.MIN_LEADS_COUNT} to max ${WidgetPreferences.MAX_LEADS_COUNT})",
                        countRange = WidgetPreferences.MIN_LEADS_COUNT..WidgetPreferences.MAX_LEADS_COUNT,
                        onCountChange = { leadsCount = it }
                    )
                }
            }
        }

        GenericSettingsCard(
            title = "Preview",
            modifier = Modifier.fillMaxWidth()
        ) {
            WidgetPreview(
                widgetType = widgetType,
                style = previewStyle,
                entity = entity
            )
        }

        if (widgetType == WidgetType.HEATMAP) {
            GenericSettingsCard(
                title = "Event type",
                modifier = Modifier.fillMaxWidth(),
                fullBleedContent = true
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    Spacer(Modifier.width(26.dp))
                    ScrollableSelector(
                        values = HeatmapEntityEnum.entries,
                        selected = entity
                    ) { entity = it }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            DismissButton { onCancel() }
            Spacer(Modifier.width(12.dp))
            ConfirmButton { onSave(background, transparency, entity, leadsCount) }
        }
    }
}

@Composable
private fun WidgetPreview(
    widgetType: WidgetType,
    style: WidgetStyle,
    entity: HeatmapEntityEnum,
    modifier: Modifier = Modifier
) {
    val isSummary = widgetType == WidgetType.SUMMARY_WEEK || widgetType == WidgetType.SUMMARY_MONTH
    val isHeatmap = widgetType == WidgetType.HEATMAP
    val shape = RoundedCornerShape(16.dp)
    // Use the default launcher cell heights so each preview matches real widget scale.
    val previewHeight = when {
        isSummary -> 64.dp
        widgetType == WidgetType.SUMMARY_CHALLENGE -> 96.dp
        isHeatmap -> 126.dp
        else -> 196.dp
    }
    Column(modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(previewHeight)
                .clip(shape)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), shape)
        ) {
            val frameWidthDp = maxWidth.value
            val frameHeightDp = previewHeight.value
            Canvas(modifier = Modifier.matchParentSize()) {
                val cell = 10.dp.toPx()
                val light = Color(0xFFE8E8E8)
                val dark = Color(0xFFD0D0D0)
                var row = 0
                var y = 0f
                while (y < size.height) {
                    var column = 0
                    var x = 0f
                    while (x < size.width) {
                        drawRect(
                            color = if ((row + column) % 2 == 0) light else dark,
                            topLeft = Offset(x, y),
                            size = Size(cell, cell)
                        )
                        x += cell
                        column++
                    }
                    y += cell
                    row++
                }
            }
            val previewBackground = when (style.mode) {
                WidgetBackgroundMode.APP_CARD,
                WidgetBackgroundMode.WHITE,
                WidgetBackgroundMode.BLACK -> Modifier.background(
                    style.gradientStart.copy(alpha = style.backgroundAlpha)
                )
                WidgetBackgroundMode.TRANSPARENT -> Modifier
            }
            // The heatmap handles its own edge-to-edge padding like the real widget; other
            // previews keep the shared inner padding.
            val horizontalPadding = if (isHeatmap) 0.dp else 12.dp
            val verticalPadding = if (isHeatmap) 0.dp else 8.dp
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(previewBackground)
                    .padding(horizontal = horizontalPadding, vertical = verticalPadding),
                contentAlignment = Alignment.TopStart
            ) {
                if (isSummary) {
                    SummaryPreviewContent(widgetType, style, frameWidthDp, frameHeightDp)
                } else {
                    WidgetPreviewContent(
                        widgetType = widgetType,
                        style = style,
                        entity = entity,
                        widthDp = frameWidthDp,
                        heightDp = frameHeightDp
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryPreviewContent(
    widgetType: WidgetType,
    style: WidgetStyle,
    widthDp: Float,
    heightDp: Float
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            PreviewWidgetText(
                text = widgetType.displayName,
                color = style.textColor,
                fontSize = 14,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PreviewInlineStat("12", "Sets", style, Modifier.weight(1f))
                PreviewInlineStat("4", "Contacts", style, Modifier.weight(1f))
                PreviewInlineStat("2", "Dates", style, Modifier.weight(1f))
            }
        }
        if (widthDp >= 280f && heightDp >= 56f) {
            val chartHeight = (heightDp - 16f).coerceIn(40f, 84f)
            val chartWidth = (chartHeight * 1.5f).coerceIn(60f, 132f)
            val chartBitmap = remember(style.textColor, chartWidth, chartHeight) {
                WidgetGraphics.renderMiniChartBitmap(
                    context = context,
                    points = listOf(
                        ChartPoint(12f, "w1"),
                        ChartPoint(8f, "w2"),
                        ChartPoint(10f, "w3")
                    ),
                    color = style.textColor,
                    widthDp = chartWidth,
                    heightDp = chartHeight
                )
            }
            if (chartBitmap != null) {
                Image(
                    bitmap = chartBitmap.asImageBitmap(),
                    contentDescription = "Recent sets chart",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .width(chartWidth.dp)
                        .height(chartHeight.dp)
                )
            }
        }
    }
}

@Composable
private fun WidgetPreviewContent(
    widgetType: WidgetType,
    style: WidgetStyle,
    entity: HeatmapEntityEnum,
    widthDp: Float,
    heightDp: Float
) {
    when (widgetType) {
        WidgetType.SUMMARY_WEEK, WidgetType.SUMMARY_MONTH -> Unit

        WidgetType.SUMMARY_CHALLENGE -> {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Challenge · Example",
                        color = style.textColor,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "42%",
                        color = style.textColor,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(style.accentColor.copy(alpha = 0.22f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.42f)
                            .height(6.dp)
                            .background(style.accentColor)
                    )
                }
                Text(
                    text = "7 / 17 Sets",
                    color = style.secondaryTextColor,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(top = 4.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        WidgetType.HEATMAP -> {
            val context = LocalContext.current
            val sampleEntries = remember { previewHeatmapEntries() }
            val gridHeightDp = (heightDp - 27f - 2f - 4f).coerceAtLeast(40f)
            val bitmap = remember(style, widthDp, heightDp, sampleEntries) {
                WidgetGraphics.renderHeatmapBitmap(
                    context = context,
                    entries = sampleEntries,
                    style = style,
                    maxWidthDp = widthDp,
                    maxHeightDp = gridHeightDp
                )
            }
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "History",
                        color = style.textColor,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                    Text(
                        text = " · ${entity.getField()}",
                        color = style.secondaryTextColor,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1
                    )
                }
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "History heatmap preview",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 4.dp)
                        .weight(1f)
                )
            }
        }

        WidgetType.LEADS -> {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Recent leads",
                        color = style.textColor,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                    Text(
                        text = " · 2",
                        color = style.secondaryTextColor,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1
                    )
                }
                Column(modifier = Modifier.padding(top = 4.dp)) {
                    PreviewLeadRow("Lead one", "Number", style)
                    PreviewLeadRow("Lead two", "Social", style)
                }
            }
        }
    }
}

private fun previewHeatmapEntries(): List<ContributionEntry> {
    val today = LocalDate.now()
    return (0..150).map { offset ->
        val date = today.minusDays(offset.toLong())
        val weekend = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY
        val count = when {
            weekend && offset % 2 == 0 -> 2f
            offset % 5 == 0 -> 2f
            offset % 3 == 0 -> 1f
            else -> 0f
        }
        ContributionEntry(date = date, count = count, desc = "")
    }
}

@Composable
private fun PreviewWidgetText(
    text: String,
    color: Color,
    fontSize: Int,
    fontWeight: FontWeight = FontWeight.Normal,
    modifier: Modifier = Modifier,
    maxLines: Int = 1
) {
    Text(
        text = text,
        modifier = modifier,
        style = TextStyle(
            color = color,
            fontSize = fontSize.sp,
            fontWeight = fontWeight,
            lineHeight = (fontSize * 1.2f).sp
        ),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun PreviewInlineStat(
    value: String,
    label: String,
    style: WidgetStyle,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
    ) {
        PreviewWidgetText(
            text = value,
            color = style.textColor,
            fontSize = 20,
            fontWeight = FontWeight.Bold
        )
        PreviewWidgetText(
            text = " $label",
            color = style.secondaryTextColor,
            fontSize = 11,
            modifier = Modifier.padding(start = 1.dp)
        )
    }
}

@Composable
private fun PreviewLeadRow(title: String, contact: String, style: WidgetStyle) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = style.textColor,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = contact,
                color = style.secondaryTextColor,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = "Contact",
            color = style.accentColor,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            modifier = Modifier.padding(start = 8.dp)
        )
        Text(
            text = "Edit",
            color = style.accentColor,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}
