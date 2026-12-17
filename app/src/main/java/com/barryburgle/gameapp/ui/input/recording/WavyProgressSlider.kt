package com.barryburgle.gameapp.ui.input.recording

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.barryburgle.gameapp.service.recording.RecordingNoteMarker
import com.barryburgle.gameapp.ui.utilities.text.body.LittleBodyText
import kotlin.math.sin

@Composable
private fun MarkerPin(
    isPositive: Boolean,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pinScale by animateFloatAsState(
        targetValue = if (isActive) 1.15f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "activeMarkerPinScale"
    )
    Box(
        modifier = modifier
            .size(24.dp)
            .graphicsLayer {
                scaleX = pinScale
                scaleY = pinScale
            }
            .shadow(
                elevation = if (isActive) 5.dp else 3.dp,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = 0.25f),
                spotColor = Color.Black.copy(alpha = 0.35f)
            )
            .background(MaterialTheme.colorScheme.tertiary, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (isPositive) "✅" else "❌",
            fontSize = 11.sp,
            lineHeight = 11.sp
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WavyProgressSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onTertiary,
    trackColor: Color = MaterialTheme.colorScheme.primary,
    currentMs: Int,
    totalDurationMs: Int,
    markers: List<RecordingNoteMarker> = emptyList(),
    onMarkerClick: (RecordingNoteMarker) -> Unit = {}
) {
    val infiniteTransition = rememberInfiniteTransition(label = "waveAnimation")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )
    val haptic = LocalHapticFeedback.current
    var isTouchingSlider by remember { mutableStateOf(false) }
    val thumbSize by animateDpAsState(
        targetValue = if (isTouchingSlider) 20.dp else 14.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "sliderThumbSize"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .background(
                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(percent = 50)
                )
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        isTouchingSlider = true
                        waitForUpOrCancellation()
                        isTouchingSlider = false
                    }
                }
                .padding(horizontal = 6.dp)
        ) {
            Slider(
                value = value,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(30.dp)
                    .align(Alignment.Center),
                thumb = {
                    Box(
                        modifier = Modifier
                            .size(thumbSize)
                            .background(color, CircleShape)
                    )
                },
                track = { sliderState ->
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                    ) {
                        val width = size.width
                        val height = size.height
                        val centerY = height / 2f
                        val activeWidth = width * sliderState.value.coerceIn(0f, 1f)

                        drawLine(
                            color = trackColor,
                            start = Offset(activeWidth, centerY),
                            end = Offset(width, centerY),
                            strokeWidth = 4.dp.toPx(),
                            cap = StrokeCap.Round
                        )

                        if (activeWidth > 0f) {
                            val wavePath = Path()
                            val waveLength = 16.dp.toPx()
                            val amplitude = 2.5.dp.toPx()

                            wavePath.moveTo(0f, centerY + sin(phase).toFloat() * amplitude)
                            var x = 1f
                            while (x <= activeWidth) {
                                val y =
                                    centerY + sin((x / waveLength) * 2 * Math.PI + phase).toFloat() * amplitude
                                wavePath.lineTo(x, y)
                                x += 1f
                            }

                            drawPath(
                                path = wavePath,
                                color = color.copy(alpha = 0.75f),
                                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    }
                }
            )
            if (markers.isNotEmpty()) {
                val activeMarker = markers.lastOrNull { it.positionMs <= currentMs }
                val pinWidth = 24.dp
                val maxPinX = (maxWidth - pinWidth).coerceAtLeast(0.dp)
                markers.forEach { marker ->
                    val fraction =
                        (marker.positionMs.toFloat() / totalDurationMs.coerceAtLeast(1))
                            .coerceIn(0f, 1f)
                    val pinX = (maxWidth * fraction - pinWidth / 2).coerceIn(0.dp, maxPinX)
                    MarkerPin(
                        isPositive = marker.isPositive,
                        isActive = marker == activeMarker,
                        onClick = { onMarkerClick(marker) },
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .offset(x = pinX)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primary)
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LittleBodyText(
                text = formatTimeMs(currentMs),
                modifier = Modifier.padding(start = 4.dp)
            )
            LittleBodyText(
                text = formatTimeMs(totalDurationMs),
                modifier = Modifier.padding(end = 4.dp)
            )
        }
    }
}

private fun formatTimeMs(ms: Int): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%02d:%02d".format(minutes, seconds)
}
