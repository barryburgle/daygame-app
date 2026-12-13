package com.barryburgle.gameapp.ui.utilities

// TODO: deleteEventConfirmationDialog and liveSessionPulsingColor are generic pieces that happen to
//  live in EventCard.kt / InputScreen.kt - cleaner would be to move them under ui/utilities/ so a
//  utility doesn't import from a screen or a card
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.barryburgle.gameapp.model.recording.RecordingState
import com.barryburgle.gameapp.model.recording.RecordingStateEnum
import com.barryburgle.gameapp.service.FormatService
import com.barryburgle.gameapp.service.recording.RecordingService
import com.barryburgle.gameapp.ui.input.EventRecording
import com.barryburgle.gameapp.ui.input.card.DeleteConfirmationDialog
import com.barryburgle.gameapp.ui.input.dialog.text.WavyPlaceholder
import com.barryburgle.gameapp.ui.utilities.button.IconShadowButton
import com.barryburgle.gameapp.ui.utilities.dropdown.Dropdown
import com.barryburgle.gameapp.ui.utilities.text.body.LittleBodyText
import com.barryburgle.gameapp.ui.utilities.text.title.MediumTitleText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.sin

@Composable
@Preview
fun RecordingsView(
    recordingState: RecordingState = RecordingState(),
    recordings: List<EventRecording> = emptyList(),
    recordingsEnabled: Boolean = false,
    onTapPlaybackPlay: (String) -> Unit = {},
    onTapPlaybackPause: () -> Unit = {},
    onTapRecordingDelete: (String) -> Unit = {},
    onSetPlaybackPosition: (Int) -> Unit = {}
) {
    val NO_RECORDING_AVAILABLE = "No recordings available"
    if (!recordingsEnabled) return
    var pendingDeletion by remember { mutableStateOf<PendingDeletionState?>(null) }
    pendingDeletion?.let { (fileName, recLocalDateTime) ->
        DeleteConfirmationDialog(
            if (recLocalDateTime == null) {
                "recording?"
            } else {
                "recording acquired on " + recLocalDateTime.format(
                    FormatService.DATE_TIME_FORMATTER
                )
            },
            "Do you want to delete the recording file $fileName?",
            onConfirmRequest = {
                onTapRecordingDelete(fileName)
                pendingDeletion = null
            },
            onDismissRequest = { pendingDeletion = null }
        )
    }

    var dropdownExpanded by remember { mutableStateOf(false) }
    var selectedRecording by remember(recordings) {
        mutableStateOf(
            recordings.find { it.filePath == recordingState.activeFilePath }
                ?: recordings.firstOrNull()
        )
    }

    if (selectedRecording !in recordings) {
        selectedRecording = recordings.firstOrNull()
    }

    val currentRecording = selectedRecording
    val isThisPlaying =
        recordingState.state == RecordingStateEnum.PLAYING &&
                currentRecording != null &&
                recordingState.activeFilePath == currentRecording.filePath

    // Local component progress and dragging state
    var localProgress by remember(currentRecording) { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }

    var fileDateWritten by remember(currentRecording) { mutableStateOf<LocalDateTime?>(null) }
    var fileDurationMs by remember(currentRecording) { mutableIntStateOf(0) }
    val fileDateWrittenText = remember(currentRecording, fileDateWritten) {
        if (currentRecording == null) {
            NO_RECORDING_AVAILABLE
        } else {
            fileDateWritten?.format(FormatService.DATE_TIME_FORMATTER) ?: ""
        }
    }

    LaunchedEffect(currentRecording) {
        if (currentRecording != null) {
            fileDurationMs = withContext(Dispatchers.IO) {
                RecordingService.durationOf(currentRecording.filePath)
            }

            fileDateWritten = withContext(Dispatchers.IO) {
                getFileDateWritten(currentRecording.filePath)
            }
        } else {
            fileDurationMs = 0
            fileDateWritten = null
        }
    }

// Auto-advance progress cursor while playing
    LaunchedEffect(isThisPlaying, isDragging, currentRecording) {
        if (isThisPlaying && !isDragging) {
            val totalDuration = if (fileDurationMs > 0) fileDurationMs.toFloat() else 10000f
            val stepIntervalMs = 50L
            if (localProgress >= 1f) {
                localProgress = 0f
            }
            while (isThisPlaying && !isDragging && localProgress < 1f) {
                delay(stepIntervalMs)
                localProgress = (localProgress + (stepIntervalMs / totalDuration)).coerceAtMost(1f)
            }
            if (localProgress >= 1f) {
                onTapPlaybackPause()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(entryBackground())
                    .clickable { dropdownExpanded = true }
                    .padding(10.dp),
                contentAlignment = Alignment.Center) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val filename = currentRecording ?: NO_RECORDING_AVAILABLE
                        val isLegacy = currentRecording?.isLegacy ?: false
                        RecordingMainInfo(fileDateWrittenText, fileDurationMs, isLegacy)
                        if (filename != NO_RECORDING_AVAILABLE) {
                            Spacer(modifier = Modifier.height(5.dp))
                            LittleBodyText(
                                text = "Path: " + currentRecording?.filePath,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.5f)
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            WavyPlaceholder("Tap to select recordings")
                        }
                    }
                }
                Dropdown(
                    expanded = dropdownExpanded,
                    onDismissRequest = { dropdownExpanded = false },
                    items = recordings,
                    onItemClick = { recording ->
                        selectedRecording = recording
                        dropdownExpanded = false
                    }) { recording ->
                    var itemDateWritten by remember(recording) { mutableStateOf<LocalDateTime?>(null) }
                    var itemDuration by remember(recording) { mutableIntStateOf(0) }
                    var itemIsLegacy by remember(recording) { mutableStateOf(recording.isLegacy) }

                    LaunchedEffect(recording) {
                        itemDateWritten = withContext(Dispatchers.IO) {
                            getFileDateWritten(recording.filePath)
                        }
                        itemDuration = withContext(Dispatchers.IO) {
                            RecordingService.durationOf(recording.filePath)
                        }
                        itemIsLegacy = recording.isLegacy
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    ) {
                        val isLegacy = currentRecording?.isLegacy ?: false
                        RecordingMainInfo(
                            fileDateWrittenText = itemDateWritten?.format(FormatService.DATE_TIME_FORMATTER)
                                ?: "",
                            fileDurationMs = itemDuration,
                            isLegacy = itemIsLegacy
                        )
                    }
                }
            }
            if (currentRecording != null) {
                Spacer(modifier = Modifier.width(12.dp))
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    IconShadowButton(
                        onClick = {
                            if (isThisPlaying) {
                                onTapPlaybackPause()
                            } else {
                                if (localProgress >= 1f) localProgress = 0f
                                onTapPlaybackPlay(currentRecording.filePath)
                            }
                        },
                        imageVector = if (isThisPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Play/Pause",
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    IconShadowButton(
                        onClick = {
                            pendingDeletion = PendingDeletionState(
                                currentRecording.filePath,
                                getFileDateWritten(currentRecording.filePath)
                            )
                        },
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete recording",
                        iconColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }
        AnimatedVisibility(
            visible = isThisPlaying,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            val totalDurationMs = if (fileDurationMs > 0) fileDurationMs else 10000
            val currentMs = (localProgress * totalDurationMs).toInt()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        IconShadowButton(
                            onClick = {
                                val targetMs = (currentMs - 5000).coerceAtLeast(0)
                                localProgress = targetMs.toFloat() / totalDurationMs
                                onSetPlaybackPosition(targetMs)
                            },
                            imageVector = Icons.Default.RotateLeft,
                            iconModifier = Modifier.scale(1.75f),
                            contentDescription = "Rewind 5 seconds"
                        )
                        LittleBodyText(
                            text = "5", color = MaterialTheme.colorScheme.inversePrimary
                        )
                    }
                    WavyProgressSlider(
                        value = localProgress,
                        onValueChange = { newProgress ->
                            isDragging = true
                            localProgress = newProgress
                        },
                        onValueChangeFinished = {
                            isDragging = false
                            val targetMs = (localProgress * totalDurationMs).toInt()
                            onSetPlaybackPosition(targetMs)
                        },
                        modifier = Modifier.weight(1f),
                        currentMs = currentMs,
                        totalDurationMs = totalDurationMs
                    )
                    Box(contentAlignment = Alignment.Center) {
                        IconShadowButton(
                            onClick = {
                                val targetMs = (currentMs + 10000).coerceAtMost(totalDurationMs)
                                localProgress = targetMs.toFloat() / totalDurationMs
                                onSetPlaybackPosition(targetMs)
                            },
                            imageVector = Icons.Default.RotateRight,
                            iconModifier = Modifier.scale(1.75f),
                            contentDescription = "Forward 10 seconds"
                        )
                        LittleBodyText(
                            text = "10", color = MaterialTheme.colorScheme.inversePrimary
                        )
                    }
                }
            }
        }
    }
}

private fun getFileDateWritten(
    currentRecording: String
): LocalDateTime? {
    val fetchedDateWrittenMs = RecordingService.dateWrittenOf(currentRecording)

    return if (fetchedDateWrittenMs <= 0L) {
        LocalDateTime.now()
    } else {
        Instant.ofEpochMilli(fetchedDateWrittenMs).atZone(ZoneId.systemDefault()).toLocalDateTime()
    }
}

@Composable
private fun RecordingMainInfo(
    fileDateWrittenText: String,
    fileDurationMs: Int,
    isLegacy: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            MediumTitleText(fileDateWrittenText, true)
            if (fileDurationMs != 0) {
                Column(
                    modifier = Modifier.background(
                        MaterialTheme.colorScheme.onPrimary.copy(
                            alpha = 0.2f
                        ), RoundedCornerShape(10.dp)
                    )
                ) {
                    LittleBodyText(
                        text = RecordingService.formatDurationMsToMinutesSecs(
                            fileDurationMs
                        ), modifier = Modifier.padding(3.dp)
                    )
                }
            }
            if (isLegacy) {
                Column(
                    modifier = Modifier.background(
                        MaterialTheme.colorScheme.onPrimary.copy(
                            alpha = 0.2f
                        ), RoundedCornerShape(10.dp)
                    )
                ) {
                    LittleBodyText(
                        text = "Legacy", modifier = Modifier.padding(3.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WavyProgressSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onTertiary,
    trackColor: Color = MaterialTheme.colorScheme.primary,
    currentMs: Int,
    totalDurationMs: Int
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

    Column(modifier = modifier) {
        Slider(
            value = value,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            modifier = Modifier.fillMaxWidth(),
            thumb = {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .background(color, CircleShape)
                )
            },
            track = { sliderState ->
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(20.dp)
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
                        val amplitude = 3.dp.toPx()

                        wavePath.moveTo(0f, centerY + sin(phase).toFloat() * amplitude)
                        var x = 0f
                        while (x <= activeWidth) {
                            val y =
                                centerY + sin((x / waveLength) * 2 * Math.PI + phase).toFloat() * amplitude
                            wavePath.lineTo(x, y)
                            x += 2f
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
        Spacer(modifier = Modifier.height(5.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LittleBodyText(
                formatTimeMs(currentMs)
            )
            LittleBodyText(
                formatTimeMs(totalDurationMs)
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

@Composable
private fun entryBackground(): Color = lerp(
    MaterialTheme.colorScheme.surface,
    MaterialTheme.colorScheme.onSurface,
    ENTRY_BACKGROUND_BLEND
)

private const val ENTRY_BACKGROUND_BLEND = 0.08f

data class PendingDeletionState(
    val fileName: String, val recLocalDateTime: LocalDateTime?
)