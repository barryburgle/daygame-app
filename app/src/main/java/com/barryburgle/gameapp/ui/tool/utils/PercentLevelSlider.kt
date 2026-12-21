package com.barryburgle.gameapp.ui.tool.utils

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Continuous 0-100% control. Uses the same theme slider palette as the settings sliders with a
 * fully rounded track and thumb, and gives haptic feedback each time a 25% step is crossed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PercentLevelSlider(
    percent: Int,
    onPercentChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val clamped = percent.coerceIn(0, 100)
    val haptic = LocalHapticFeedback.current
    val activeColor = MaterialTheme.colorScheme.onPrimaryContainer
    val inactiveColor = activeColor.copy(alpha = 0.24f)
    val tickColor = activeColor.copy(alpha = 0.38f)
    var lastReportedPercent by remember(clamped) { mutableIntStateOf(clamped) }

    val handleValueChange: (Float) -> Unit = { rawValue ->
        val next = rawValue.roundToInt().coerceIn(0, 100)
        if (next != lastReportedPercent) {
            val previous = lastReportedPercent
            val hitStep = if (next > previous) {
                (previous + 1..next).any { it % 25 == 0 }
            } else {
                (next until previous).any { it % 25 == 0 }
            }
            if (hitStep) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            lastReportedPercent = next
            onPercentChange(next)
        }
    }

    val trackHeight = if (compact) 4.dp else 8.dp
    val thumbHeight = if (compact) 13.dp else 18.dp

    @Composable
    fun SliderCore(sliderModifier: Modifier) {
        Slider(
            value = clamped.toFloat(),
            onValueChange = handleValueChange,
            valueRange = 0f..100f,
            steps = 0,
            colors = SliderDefaults.colors(
                thumbColor = Color.Transparent,
                activeTrackColor = Color.Transparent,
                inactiveTrackColor = Color.Transparent
            ),
            thumb = {
                Box(
                    modifier = Modifier
                        .size(thumbHeight)
                        .background(activeColor, CircleShape)
                )
            },
            track = { sliderState ->
                val fraction = (sliderState.value / 100f).coerceIn(0f, 1f)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (compact) 14.dp else 20.dp)
                ) {
                    val height = trackHeight.toPx()
                    val y = size.height / 2f
                    val corner = CornerRadius(height / 2f, height / 2f)
                    drawRoundRect(
                        color = inactiveColor,
                        topLeft = Offset(0f, y - height / 2f),
                        size = Size(size.width, height),
                        cornerRadius = corner
                    )
                    if (fraction > 0f) {
                        drawRoundRect(
                            color = activeColor,
                            topLeft = Offset(0f, y - height / 2f),
                            size = Size(size.width * fraction, height),
                            cornerRadius = corner
                        )
                    }
                    if (!compact) {
                        for (index in 0..4) {
                            val x = size.width * index / 4f
                            val tickHeight =
                                if (index == 0 || index == 4) 12.dp.toPx() else 7.dp.toPx()
                            drawLine(
                                color = tickColor,
                                start = Offset(x, y - tickHeight / 2f),
                                end = Offset(x, y + tickHeight / 2f),
                                strokeWidth = 1.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
            },
            modifier = sliderModifier
        )
    }

    if (compact) {
        Row(
            modifier = modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SliderCore(
                Modifier
                    .weight(1f)
                    .height(26.dp)
            )
            Text(
                text = "$clamped%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                textAlign = TextAlign.End,
                modifier = Modifier.width(34.dp)
            )
        }
    } else {
        Column(modifier = modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "0%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.5f)
                )
                Text(
                    text = "$clamped%",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = "100%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.5f)
                )
            }
            SliderCore(
                Modifier
                    .fillMaxWidth()
                    .height(40.dp)
            )
        }
    }
}
