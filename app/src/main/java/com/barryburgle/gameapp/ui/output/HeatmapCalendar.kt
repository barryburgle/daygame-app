package com.barryburgle.gameapp.ui.output

import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.barryburgle.gameapp.event.OutputEvent
import com.barryburgle.gameapp.service.FormatService
import com.barryburgle.gameapp.ui.output.dialog.CustomSummaryDialog
import com.barryburgle.gameapp.ui.output.state.OutputState
import com.barryburgle.gameapp.ui.utilities.text.body.LittleBodyText
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

data class ContributionEntry(
    val date: LocalDate,
    val count: Float,
    val desc: String
)

@Composable
fun HeatmapCalendar(
    modifier: Modifier = Modifier,
    entries: List<ContributionEntry>,
    spaceFromLeft: Dp,
    textColor: Color,
    cellColor: Color,
    emptyColor: Color,
    isCustomSummaryMode: Boolean,
    customSummaryRange: CustomSummaryRange,
    onCustomSummaryRangeChange: (CustomSummaryRange) -> Unit,
    outputState: OutputState,
    onOutputEvent: (OutputEvent) -> Unit
) {
    var selectedDate by remember { mutableStateOf<LocalDate?>(null) }
    val customSummaryStartDate = customSummaryRange.start
    val customSummaryEndDate = customSummaryRange.end
    val localContext = LocalContext.current.applicationContext
    val endDate = remember { LocalDate.now() }
    LaunchedEffect(outputState.showCustomSummaryDialog) {
        if (!outputState.showCustomSummaryDialog) {
            onCustomSummaryRangeChange(CustomSummaryRange())
        }
    }
    if (outputState.showCustomSummaryDialog) {
        if (customSummaryStartDate != null && customSummaryEndDate != null) {
            CustomSummaryDialog(
                customSummaryStartDate = customSummaryStartDate,
                customSummaryEndDate = customSummaryEndDate,
                state = outputState,
                onEvent = onOutputEvent
            )
        }
    }

    val startDate = remember {
        entries.minByOrNull { it.date }?.date?.with(java.time.DayOfWeek.MONDAY)
            ?: endDate.minusMonths(1)
    }
    val entryMap = remember(entries) { entries.associateBy { it.date } }
    val avgCount = remember(entries) {
        if (entries.isEmpty()) 0f
        else entries.map { it.count }.average().toFloat()
    }
    val weeks = remember(startDate, endDate) {
        val daysCount = ChronoUnit.DAYS.between(startDate, endDate).toInt()
        (0..daysCount)
            .map { startDate.plusDays(it.toLong()) }
            .chunked(7)
    }
    val listState = rememberLazyListState()

    LaunchedEffect(weeks) {
        if (weeks.isNotEmpty()) {
            listState.scrollToItem(weeks.size - 1)
        }
    }

    val totalWeeks = weeks.size

    Row(modifier = modifier.padding(vertical = 8.dp)) {
        LazyRow(
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            contentPadding = PaddingValues(end = 16.dp)
        ) {
            item {
                Spacer(
                    modifier = Modifier.width(spaceFromLeft - 7.dp)
                )
            }
            itemsIndexed(weeks) { index, week ->
                val weekOffsetFromRight = (totalWeeks - 1 - index)

                Column(horizontalAlignment = Alignment.Start) {
                    Box(
                        modifier = Modifier
                            .height(20.dp)
                            .width(0.dp)
                    ) {
                        val monthStartingInWeek = week.find { it.dayOfMonth == 1 }
                        if (index == 0 || monthStartingInWeek != null) {
                            val displayMonth = (monthStartingInWeek ?: week.first()).month
                            Text(
                                text = displayMonth.getDisplayName(
                                    TextStyle.SHORT,
                                    Locale.getDefault()
                                ),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier
                                    .wrapContentWidth(unbounded = true)
                                    .offset(x = 10.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Column(
                        modifier = Modifier.wrapContentWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        week.forEachIndexed { dayInWeekIndex, date ->
                            val entry = entryMap[date]
                            val count = entry?.count ?: 0.0f
                            val desc = entry?.desc ?: ""

                            // Sequenced right-to-left across weeks and bottom-to-top across days
                            val cellAnimationIndex = weekOffsetFromRight * 7 + (6 - dayInWeekIndex)

                            val isInRange =
                                customSummaryStartDate != null && customSummaryEndDate != null &&
                                        !date.isBefore(customSummaryStartDate) && !date.isAfter(
                                    customSummaryEndDate
                                )

                            ContributionCellWithTooltip(
                                date = date,
                                count = count,
                                desc = desc,
                                avgCount = avgCount,
                                textColor = textColor,
                                cellColor = cellColor,
                                emptyColor = emptyColor.copy(alpha = 0.1f),
                                isSelected = selectedDate == date || isInRange,
                                cellAnimationIndex = cellAnimationIndex,
                                onClick = {
                                    if (isCustomSummaryMode) {
                                        if (customSummaryStartDate == null || customSummaryEndDate != null) {
                                            onCustomSummaryRangeChange(
                                                CustomSummaryRange(start = date, end = null)
                                            )
                                            Toast.makeText(
                                                localContext,
                                                "Select end date",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        } else if (date.isBefore(customSummaryStartDate)) {
                                            onCustomSummaryRangeChange(
                                                CustomSummaryRange(start = date, end = null)
                                            )
                                        } else {
                                            onCustomSummaryRangeChange(
                                                CustomSummaryRange(
                                                    start = customSummaryStartDate,
                                                    end = date
                                                )
                                            )
                                            onOutputEvent(OutputEvent.SwitchShowCustomSummaryDialog)
                                        }
                                    } else {
                                        selectedDate = date
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContributionCellWithTooltip(
    date: LocalDate,
    count: Float,
    desc: String,
    avgCount: Float,
    textColor: Color,
    cellColor: Color,
    emptyColor: Color,
    isSelected: Boolean,
    cellAnimationIndex: Int,
    onClick: () -> Unit
) {
    val tooltipState = rememberTooltipState(isPersistent = true)
    val scope = rememberCoroutineScope()
    var tooltipJob by remember { mutableStateOf<Job?>(null) }
    val scale = remember { Animatable(0f) }
    val clickScale = remember { Animatable(1f) }
    val tooltipScale = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        // Caps delay for smooth off-screen lazy scrolling while staging initial load ripple
        val delayMillis = (cellAnimationIndex * 12L).coerceAtMost(450L)
        delay(delayMillis)
        scale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow
            )
        )
    }

    LaunchedEffect(tooltipState.isVisible) {
        if (tooltipState.isVisible) {
            tooltipScale.snapTo(0f)
            tooltipScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        } else {
            tooltipScale.snapTo(0f)
        }
    }

    val baseColor = when {
        count == 0.0f -> emptyColor
        else -> {
            var ratio = count.toFloat() / (2 * avgCount)
            if (ratio > 1f) {
                ratio = 1f
            }
            val intensity = ratio.coerceIn(0f, 1f)
            cellColor.copy(alpha = intensity)
        }
    }
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = {
            PlainTooltip(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                modifier = Modifier.graphicsLayer {
                    scaleX = tooltipScale.value
                    scaleY = tooltipScale.value
                    transformOrigin = TransformOrigin(0.5f, 1f)
                }
            ) {
                LittleBodyText(
                    date.dayOfWeek.name.lowercase()
                        .replaceFirstChar { it.uppercase() } + " " + FormatService.getDate(
                        date.toString() + "T00:00Z"
                    ) + desc
                )
            }
        },
        state = tooltipState
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .graphicsLayer {
                    val combinedScale = scale.value * clickScale.value
                    scaleX = combinedScale
                    scaleY = combinedScale
                }
                .then(
                    if (isSelected) Modifier.border(1.5.dp, textColor, RoundedCornerShape(2.dp))
                    else Modifier
                )
                .background(baseColor, RoundedCornerShape(2.dp))
                .clickable {
                    onClick()
                    tooltipJob?.cancel()
                    tooltipJob = scope.launch {
                        val showJob = launch { tooltipState.show() }
                        delay(8000L)
                        tooltipState.dismiss()
                        showJob.cancel()
                    }
                    scope.launch {
                        clickScale.snapTo(1.3f)
                        clickScale.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioHighBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                        )
                    }
                }
        )
    }
}