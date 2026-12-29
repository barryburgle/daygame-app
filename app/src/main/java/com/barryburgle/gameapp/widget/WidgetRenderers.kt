package com.barryburgle.gameapp.widget

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider

/** Shared horizontal/vertical rhythm used by every widget surface. */
private val WidgetHorizontalPadding = 12.dp
private val WidgetVerticalPadding = 8.dp

@Composable
fun WidgetContent(
    context: Context,
    widgetType: WidgetType,
    data: WidgetRenderData
) {
    when (val payload = data.payload) {
        is WidgetPayload.Summary -> SummaryWidgetContent(context, payload.data, data.style)
        is WidgetPayload.Challenge -> ChallengeWidgetContent(context, payload.data, data.style)
        is WidgetPayload.Heatmap -> HeatmapWidgetContent(context, payload.data, data.style)
        is WidgetPayload.Leads -> LeadsWidgetContent(context, payload.data, data.style)
        WidgetPayload.Error -> WidgetErrorContent(context, data.style)
        WidgetPayload.Empty -> WidgetEmptyContent(context, widgetType, data.style)
    }
}

@SuppressLint("RestrictedApi")
@Composable
fun WidgetSurface(
    context: Context,
    style: WidgetStyle,
    modifier: GlanceModifier = GlanceModifier,
    open: String? = null,
    content: @Composable () -> Unit
) {
    var surfaceModifier = modifier
        .fillMaxSize()
        .clickable(WidgetIntents.openAppAction(context, open))
    surfaceModifier = when (style.mode) {
        WidgetBackgroundMode.APP_CARD -> surfaceModifier
            .background(
                ColorProvider(style.gradientStart.copy(alpha = style.backgroundAlpha))
            )
            .widgetCorners()

        WidgetBackgroundMode.WHITE, WidgetBackgroundMode.BLACK -> surfaceModifier
            .background(
                ColorProvider(style.gradientStart.copy(alpha = style.backgroundAlpha))
            )
            .widgetCorners()

        WidgetBackgroundMode.TRANSPARENT -> surfaceModifier
    }
    Box(modifier = surfaceModifier, contentAlignment = Alignment.TopStart) {
        content()
    }
}

/**
 * Glance's [cornerRadius] only takes effect on Android 12+. On those versions use the platform
 * widget radius so the background follows the launcher mask; older versions stay square/clipped
 * by the host rather than hard-coding a radius that is ignored on those APIs.
 */
private fun GlanceModifier.widgetCorners(): GlanceModifier =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        this.cornerRadius(android.R.dimen.system_app_widget_background_radius)
    } else {
        this
    }

/**
 * Glance 1.2.0 exposes only maxLines (no overflow/ellipsize parameter), so every text node
 * defaults to a single line and dynamic strings stay truncated instead of wrapping unpredictably.
 */
@SuppressLint("RestrictedApi")
@Composable
private fun WidgetText(
    text: String,
    color: Color,
    fontSize: Int,
    fontWeight: FontWeight = FontWeight.Normal,
    modifier: GlanceModifier = GlanceModifier,
    maxLines: Int = 1,
    textAlign: TextAlign? = null
) {
    Text(
        text = text,
        modifier = modifier,
        style = TextStyle(
            color = ColorProvider(color),
            fontSize = fontSize.sp,
            fontWeight = fontWeight,
            textAlign = textAlign
        ),
        maxLines = maxLines
    )
}

private data class WidgetViewport(
    val widthDp: Float,
    val heightDp: Float
) {
    val isCompactWidth: Boolean get() = widthDp < 220f

    companion object {
        fun from(size: DpSize, fallbackWidth: Float, fallbackHeight: Float): WidgetViewport {
            val width = size.width.value.takeIf { it.isFinite() && it > 0f } ?: fallbackWidth
            val height = size.height.value.takeIf { it.isFinite() && it > 0f } ?: fallbackHeight
            return WidgetViewport(width, height)
        }
    }
}

@Composable
private fun StatColumn(
    value: String,
    label: String,
    style: WidgetStyle,
    modifier: GlanceModifier = GlanceModifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        WidgetText(value, style.textColor, 20, FontWeight.Bold, maxLines = 1)
        WidgetText(label, style.secondaryTextColor, 11, maxLines = 1)
    }
}

/** Single-line value + label pair used by the compact 4x1 summary layout. */
@Composable
private fun InlineStat(
    value: String,
    label: String,
    style: WidgetStyle,
    modifier: GlanceModifier = GlanceModifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        WidgetText(value, style.textColor, 20, FontWeight.Bold, maxLines = 1)
        WidgetText(
            " $label",
            style.secondaryTextColor,
            11,
            modifier = GlanceModifier.padding(start = 1.dp),
            maxLines = 1
        )
    }
}

@Composable
private fun SummaryWidgetContent(
    context: Context,
    data: SummaryWidgetData,
    style: WidgetStyle
) {
    val viewport = WidgetViewport.from(LocalSize.current, 280f, 64f)
    WidgetSurface(context, style, open = WidgetIntents.OPEN_HOME) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(horizontal = WidgetHorizontalPadding, vertical = WidgetVerticalPadding)
        ) {
            if (data.empty) {
                Row(
                    modifier = GlanceModifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WidgetText(data.title, style.textColor, 14, FontWeight.Bold, maxLines = 1)
                    WidgetText(
                        " · No events yet",
                        style.secondaryTextColor,
                        12,
                        modifier = GlanceModifier.padding(start = 2.dp),
                        maxLines = 1
                    )
                }
            } else {
                Row(
                    modifier = GlanceModifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        WidgetText(data.title, style.textColor, 14, FontWeight.Bold, maxLines = 1)
                        Row(
                            modifier = GlanceModifier.fillMaxWidth().padding(top = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (viewport.isCompactWidth) {
                                InlineStat(
                                    "${data.sets}",
                                    "Sets",
                                    style,
                                    GlanceModifier.defaultWeight()
                                )
                                InlineStat(
                                    "${data.dates}",
                                    "Dates",
                                    style,
                                    GlanceModifier.defaultWeight()
                                )
                            } else {
                                InlineStat(
                                    "${data.sets}",
                                    "Sets",
                                    style,
                                    GlanceModifier.defaultWeight()
                                )
                                InlineStat(
                                    "${data.contacts}",
                                    "Contacts",
                                    style,
                                    GlanceModifier.defaultWeight()
                                )
                                InlineStat(
                                    "${data.dates}",
                                    "Dates",
                                    style,
                                    GlanceModifier.defaultWeight()
                                )
                            }
                        }
                    }
                    if (viewport.widthDp >= 280f && viewport.heightDp >= 56f) {
                        val chartHeight = (viewport.heightDp - 16f).coerceIn(40f, 84f)
                        val chartWidth = (chartHeight * 1.5f).coerceIn(60f, 132f)
                        val miniChart = WidgetGraphics.renderMiniChartBitmap(
                            context,
                            data.chartPoints,
                            style.textColor,
                            chartWidth,
                            chartHeight
                        )
                        if (miniChart != null) {
                            Image(
                                provider = ImageProvider(miniChart),
                                contentDescription = "Recent sets chart",
                                modifier = GlanceModifier
                                    .padding(start = 8.dp)
                                    .width(chartWidth.dp)
                                    .height(chartHeight.dp),
                                contentScale = ContentScale.Fit
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChallengeWidgetContent(
    context: Context,
    data: ChallengeWidgetData,
    style: WidgetStyle
) {
    val viewport = WidgetViewport.from(LocalSize.current, 280f, 64f)
    WidgetSurface(context, style, open = WidgetIntents.OPEN_HOME) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(horizontal = WidgetHorizontalPadding, vertical = WidgetVerticalPadding)
        ) {
            if (!data.valid) {
                Row(
                    modifier = GlanceModifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WidgetText("Ongoing challenge", style.textColor, 14, FontWeight.Bold, maxLines = 1)
                    WidgetText(
                        " · No active challenge",
                        style.secondaryTextColor,
                        12,
                        modifier = GlanceModifier.padding(start = 2.dp),
                        maxLines = 1
                    )
                }
            } else {
                val title = data.name.takeIf { it.isNotBlank() }
                    ?.let { "Challenge · $it" }
                    ?: "Ongoing challenge"
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WidgetText(
                        title,
                        style.textColor,
                        13,
                        FontWeight.Bold,
                        modifier = GlanceModifier.defaultWeight(),
                        maxLines = 1
                    )
                    WidgetText(
                        "${(data.completionPerc * 100).toInt()}%",
                        style.textColor,
                        13,
                        FontWeight.Bold,
                        modifier = GlanceModifier.padding(start = 8.dp),
                        maxLines = 1
                    )
                }
                LinearProgressIndicator(
                    progress = data.completionPerc,
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .height(6.dp)
                        .cornerRadius(3.dp),
                    color = ColorProvider(style.accentColor),
                    backgroundColor = ColorProvider(style.accentColor.copy(alpha = 0.22f))
                )
                val achievedText = if (data.isInteger) {
                    "${data.achieved.toInt()}"
                } else {
                    String.format("%.1f", data.achieved)
                }
                if (viewport.heightDp >= 120f) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth().padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatColumn(
                            "${data.goal}",
                            data.typeDescription,
                            style,
                            GlanceModifier.defaultWeight()
                        )
                        StatColumn(
                            achievedText,
                            "Achieved",
                            style,
                            GlanceModifier.defaultWeight()
                        )
                        if (!viewport.isCompactWidth) {
                            StatColumn(
                                data.medalDescription.ifBlank { "—" },
                                "Medal",
                                style,
                                GlanceModifier.defaultWeight()
                            )
                        }
                    }
                    WidgetText(
                        "${data.startDate} ⮕ ${data.endDate}",
                        style.secondaryTextColor,
                        11,
                        modifier = GlanceModifier.padding(top = 6.dp),
                        maxLines = 1
                    )
                } else if (viewport.heightDp >= 54f) {
                    WidgetText(
                        "$achievedText / ${data.goal} ${data.typeDescription}",
                        style.secondaryTextColor,
                        11,
                        modifier = GlanceModifier.padding(top = 4.dp),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun HeatmapWidgetContent(
    context: Context,
    data: HeatmapWidgetData,
    style: WidgetStyle
) {
    val viewport = WidgetViewport.from(LocalSize.current, 280f, 180f)
    val hasEntries = data.entries.isNotEmpty()
    val showCalendar = hasEntries && viewport.heightDp >= 90f
    // Header text keeps fixed size; only the calendar consumes the leftover height and spans the
    // full widget width edge to edge.
    val headerBlockDp = 27f
    val gridTopPaddingDp = 2f
    val gridBottomPaddingDp = 4f
    val gridHeightDp = (
        viewport.heightDp - headerBlockDp - gridTopPaddingDp - gridBottomPaddingDp
    ).coerceAtLeast(40f)
    val heatmapBitmap = if (showCalendar) {
        WidgetGraphics.renderHeatmapBitmap(
            context = context,
            entries = data.entries,
            style = style,
            maxWidthDp = viewport.widthDp,
            maxHeightDp = gridHeightDp
        )
    } else {
        null
    }
    WidgetSurface(context, style, open = WidgetIntents.OPEN_STATS) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WidgetText("History", style.textColor, 15, FontWeight.Bold, maxLines = 1)
                WidgetText(
                    " · ${data.entity.getField()}",
                    style.secondaryTextColor,
                    12,
                    modifier = GlanceModifier.padding(start = 2.dp),
                    maxLines = 1
                )
            }
            when {
                !hasEntries -> Column(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WidgetText("No history yet", style.textColor, 13, FontWeight.Bold, maxLines = 1)
                    WidgetText(
                        "Events will appear here",
                        style.secondaryTextColor,
                        12,
                        modifier = GlanceModifier.padding(top = 2.dp),
                        maxLines = 1
                    )
                }

                heatmapBitmap == null -> Column(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WidgetText(
                        "Resize for history",
                        style.textColor,
                        13,
                        FontWeight.Bold,
                        maxLines = 1
                    )
                    WidgetText(
                        "More height shows the calendar",
                        style.secondaryTextColor,
                        12,
                        modifier = GlanceModifier.padding(top = 2.dp),
                        maxLines = 1
                    )
                }

                else -> {
                    Image(
                        provider = ImageProvider(heatmapBitmap),
                        contentDescription = "History heatmap for ${data.entity.getField()}",
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .defaultWeight()
                            .padding(top = 2.dp, bottom = 4.dp),
                        contentScale = ContentScale.FillBounds
                    )
                }
            }
        }
    }
}

@Composable
private fun LeadsWidgetContent(
    context: Context,
    data: LeadsWidgetData,
    style: WidgetStyle
) {
    val viewport = WidgetViewport.from(LocalSize.current, 280f, 180f)
    val showContactAction = viewport.widthDp >= 240f
    WidgetSurface(context, style, open = WidgetIntents.OPEN_HOME) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(horizontal = WidgetHorizontalPadding, vertical = WidgetVerticalPadding)
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WidgetText("Recent leads", style.textColor, 15, FontWeight.Bold, maxLines = 1)
                WidgetText(
                    " · ${data.leads.size}",
                    style.secondaryTextColor,
                    12,
                    modifier = GlanceModifier.padding(start = 2.dp),
                    maxLines = 1
                )
            }
            if (data.leads.isEmpty()) {
                Column(
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WidgetText("No leads yet", style.textColor, 13, FontWeight.Bold, maxLines = 1)
                    WidgetText(
                        "New leads will appear here",
                        style.secondaryTextColor,
                        12,
                        modifier = GlanceModifier.padding(top = 2.dp),
                        maxLines = 1
                    )
                }
            } else {
                LazyColumn(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .padding(top = 4.dp)
                ) {
                    items(data.leads, itemId = { it.id }) { lead ->
                        LeadRow(context, lead, style, showContactAction)
                    }
                }
            }
        }
    }
}

@Composable
private fun LeadRow(
    context: Context,
    lead: com.barryburgle.gameapp.model.lead.Lead,
    style: WidgetStyle,
    showContactAction: Boolean
) {
    val contactAction = WidgetIntents.contactAction(lead)
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(
                WidgetIntents.openAppAction(
                    context,
                    WidgetIntents.OPEN_LEAD_HISTORY,
                    lead.id
                )
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = GlanceModifier.defaultWeight()) {
            WidgetText(lead.getLeadTitle(), style.textColor, 14, FontWeight.Bold, maxLines = 1)
            WidgetText(
                lead.contact.replaceFirstChar { it.uppercase() },
                style.secondaryTextColor,
                11,
                modifier = GlanceModifier.padding(top = 1.dp),
                maxLines = 1
            )
        }
        if (showContactAction && contactAction != null) {
            Box(
                modifier = GlanceModifier
                    .height(48.dp)
                    .width(68.dp)
                    .clickable(contactAction),
                contentAlignment = Alignment.Center
            ) {
                WidgetText("Contact", style.accentColor, 12, FontWeight.Bold, maxLines = 1)
            }
        }
        Box(
            modifier = GlanceModifier
                .height(48.dp)
                .width(48.dp)
                .clickable(
                    WidgetIntents.openAppAction(
                        context,
                        WidgetIntents.OPEN_LEAD_EDIT,
                        lead.id
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            WidgetText("Edit", style.accentColor, 12, FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun WidgetErrorContent(context: Context, style: WidgetStyle) {
    WidgetSurface(context, style) {
        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(horizontal = WidgetHorizontalPadding, vertical = WidgetVerticalPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WidgetText("Daygame", style.textColor, 14, FontWeight.Bold, maxLines = 1)
            WidgetText(
                " · Couldn't load. Tap to open.",
                style.secondaryTextColor,
                12,
                modifier = GlanceModifier.padding(start = 4.dp),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun WidgetEmptyContent(
    context: Context,
    widgetType: WidgetType,
    style: WidgetStyle
) {
    WidgetSurface(context, style) {
        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(horizontal = WidgetHorizontalPadding, vertical = WidgetVerticalPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WidgetText(widgetType.displayName, style.textColor, 14, FontWeight.Bold, maxLines = 1)
            WidgetText(
                " · No data yet",
                style.secondaryTextColor,
                12,
                modifier = GlanceModifier.padding(start = 2.dp),
                maxLines = 1
            )
        }
    }
}
