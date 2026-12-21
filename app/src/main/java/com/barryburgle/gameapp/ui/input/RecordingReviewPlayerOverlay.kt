package com.barryburgle.gameapp.ui.input

import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.barryburgle.gameapp.event.GameEvent
import com.barryburgle.gameapp.event.RecordingReviewEvent
import com.barryburgle.gameapp.model.enums.AudioPlaybackEffectPercent
import com.barryburgle.gameapp.model.recording.ActiveRecordingReviewSession
import com.barryburgle.gameapp.model.recording.RecordingReview
import com.barryburgle.gameapp.model.recording.RecordingState
import com.barryburgle.gameapp.model.recording.RecordingStateEnum
import com.barryburgle.gameapp.service.FormatService
import com.barryburgle.gameapp.service.recording.RecordingNoteMarker
import com.barryburgle.gameapp.service.recording.RecordingReviewService
import com.barryburgle.gameapp.service.recording.RecordingService
import com.barryburgle.gameapp.ui.input.dialog.RecordingNoteDialog
import com.barryburgle.gameapp.ui.input.dialog.text.WavyTextComponent
import com.barryburgle.gameapp.ui.input.recording.RecordingPlayerInterface
import com.barryburgle.gameapp.ui.utilities.button.IconShadowButton
import com.barryburgle.gameapp.ui.utilities.text.body.LittleBodyText
import com.barryburgle.gameapp.ui.utilities.text.title.MediumTitleText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.roundToInt

val ReviewPlayerHandleHeight = 22.dp
val ReviewPlayerPanelHeight = 264.dp
val CollapsedReviewPlayerPanelHeight = 200.dp

// TODO: Input and Radar currently keep separate review player state while sharing this
//  presentational overlay. Later this should depend on one centralized recordings playback
//  coordinator (state + commands + notification) instead of duplicating the events.
@Composable
fun RecordingReviewPlayerOverlay(
    session: ActiveRecordingReviewSession?,
    existingReview: RecordingReview?,
    recordingState: RecordingState,
    bottomBarHeight: Dp,
    onEvent: (GameEvent) -> Unit,
    modifier: Modifier = Modifier,
    noiseSuppressionEnabled: Boolean = false,
    noiseSuppressionPercent: Int = AudioPlaybackEffectPercent.getDefault(),
    audioCompressionEnabled: Boolean = false,
    audioCompressionPercent: Int = AudioPlaybackEffectPercent.getDefault()
) {
    if (session == null) return
    val localContext = LocalContext.current.applicationContext
    val clipboardManager: ClipboardManager = LocalClipboardManager.current
    val playbackAvailable = remember(session.recordingPath) {
        val path = session.recordingPath
        !path.isNullOrBlank() && File(path).exists()
    }
    var durationMs by remember(session.recordingPath) { mutableIntStateOf(0) }
    var recordingDateTime by remember(session.recordingPath) {
        mutableStateOf<LocalDateTime?>(null)
    }
    LaunchedEffect(session.recordingPath) {
        if (!session.recordingPath.isNullOrBlank()) {
            val path = session.recordingPath
            val (loadedDuration, loadedDateTime) = withContext(Dispatchers.IO) {
                val duration = RecordingService.durationOf(path)
                val dateWrittenMs = RecordingService.dateWrittenOf(path)
                val dateTime = if (dateWrittenMs <= 0L) {
                    LocalDateTime.now()
                } else {
                    Instant.ofEpochMilli(dateWrittenMs)
                        .atZone(ZoneId.systemDefault())
                        .toLocalDateTime()
                }
                duration to dateTime
            }
            durationMs = loadedDuration
            recordingDateTime = loadedDateTime
        } else {
            durationMs = 0
            recordingDateTime = null
        }
    }
    val effectiveDurationMs = if (durationMs > 0) durationMs else 60_000
    val isThisPlaying = recordingState.state == RecordingStateEnum.PLAYING &&
            !session.recordingPath.isNullOrBlank() &&
            recordingState.activeFilePath == session.recordingPath
    // Opening a recording starts playing its voice memo right away.
    LaunchedEffect(session.recordingPath, session.eventType, session.eventId, playbackAvailable) {
        val path = session.recordingPath
        if (playbackAvailable && !path.isNullOrBlank() && !isThisPlaying) {
            onEvent(GameEvent.TapPlaybackPlay(path))
        }
    }
    var progress by remember(session.recordingPath, session.eventType, session.eventId) {
        mutableFloatStateOf(0f)
    }
    var isDraggingTimeline by remember { mutableStateOf(false) }

    LaunchedEffect(isThisPlaying, isDraggingTimeline, effectiveDurationMs) {
        if (isThisPlaying && !isDraggingTimeline) {
            val stepMs = 100L
            while (isThisPlaying && !isDraggingTimeline) {
                delay(stepMs)
                val next = (progress + (stepMs.toFloat() / effectiveDurationMs)).coerceAtMost(1f)
                progress = next
                if (next >= 1f) {
                    onEvent(GameEvent.TapPlaybackPause)
                    break
                }
            }
        }
    }

    val currentPositionMs =
        (progress * effectiveDurationMs).toInt().coerceIn(0, effectiveDurationMs)
    val reviewBody = existingReview?.body.orEmpty()
    val markers = remember(reviewBody, effectiveDurationMs) {
        RecordingReviewService.extractMarkers(reviewBody, effectiveDurationMs)
    }

    // TODO: shouldn't the following functions defines in some ViewModel classes? Why are they here?
    val seekToMs: (Int) -> Unit = { targetMs ->
        val clampedMs = targetMs.coerceIn(0, effectiveDurationMs)
        progress = clampedMs.toFloat() / effectiveDurationMs
        onEvent(GameEvent.SetPlaybackPosition(clampedMs))
        onEvent(RecordingReviewEvent.SeekRecordingReviewTo(clampedMs))
    }

    val togglePlayPause: () -> Unit = {
        val path = session.recordingPath
        if (isThisPlaying) {
            onEvent(GameEvent.TapPlaybackPause)
        } else if (!path.isNullOrBlank()) {
            if (progress >= 1f) progress = 0f
            onEvent(GameEvent.TapPlaybackPlay(path))
        }
    }

    val triggerTakeNote: () -> Unit = {
        if (isThisPlaying) {
            onEvent(GameEvent.TapPlaybackPause)
        }
        onEvent(RecordingReviewEvent.OpenAddRecordingNoteDialog(currentPositionMs))
    }

    val sliderOnValueChange: (Float) -> Unit = { newProgress ->
        isDraggingTimeline = true
        progress = newProgress.coerceIn(0f, 1f)
    }

    val sliderOnValueChangeFinished: () -> Unit = {
        isDraggingTimeline = false
        seekToMs((progress * effectiveDurationMs).toInt())
    }

    val recordingFileName = session.recordingPath
        ?.let { File(it).name }
        ?.takeIf { it.isNotBlank() }
    val eventLabel = session.eventType.lowercase()
    // recordingDate carries the event start moment (session/set/date startHour).
    val eventStartHour = session.recordingDate.takeIf { it.isNotBlank() }
    val eventDateText = eventStartHour?.let {
        runCatching { FormatService.getDate(it) }.getOrNull()
    }
    val eventTimeText = eventStartHour?.let {
        runCatching { FormatService.getTime(it) }.getOrNull()
    }
    val recordingDateTimeText = recordingDateTime?.format(FormatService.DATE_TIME_FORMATTER)
        ?: "Recording"
    val headerTitle = if (eventDateText != null && eventTimeText != null) {
        "Recording from $eventLabel on $eventDateText at $eventTimeText"
    } else {
        "Recording from $eventLabel"
    }
    val headerSubtitle = recordingFileName.orEmpty()

    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        label = "reviewTimelineProgress"
    )

    var riseFraction by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(session.recordingPath, session.eventType, session.eventId) {
        riseFraction = 0f
        riseFraction = 1f
    }
    val animatedRise by animateFloatAsState(
        targetValue = riseFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "riseFromNavBar"
    )

    val density = LocalDensity.current
    val screenHeightDp = LocalConfiguration.current.screenHeightDp.dp
    val previousExpandedHeight = (screenHeightDp * 0.78f).coerceAtLeast(360.dp)
    val expandedHeight = previousExpandedHeight * 0.75f
    val handleHeight = ReviewPlayerHandleHeight
    // A single 0..1 fraction drives the height of the notes area, so pressing the arrow,
    // dragging the pill and settling after a fling all share the exact same animation.
    var isCollapsed by remember(
        session.recordingPath,
        session.eventType,
        session.eventId
    ) { mutableStateOf(session.isCollapsed) }

    val showEffectControls = !isCollapsed
    val targetPlayerPanelHeight = when {
        !playbackAvailable -> 0.dp
        showEffectControls -> ReviewPlayerPanelHeight
        else -> CollapsedReviewPlayerPanelHeight
    }
    val playerPanelHeight by animateDpAsState(
        targetValue = targetPlayerPanelHeight,
        label = "reviewPlayerPanelHeight"
    )
    val notesExpandedHeight =
        (expandedHeight - handleHeight - playerPanelHeight).coerceAtLeast(120.dp)
    val expandFraction = remember {
        Animatable(if (session.isCollapsed) 0f else 1f)
    }
    var isDraggingExpand by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(expandFraction.value) }
    val fraction = if (isDraggingExpand) dragFraction else expandFraction.value
    val scope = rememberCoroutineScope()
    val settleSpec = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    LaunchedEffect(isCollapsed) {
        if (!isDraggingExpand) {
            expandFraction.animateTo(
                targetValue = if (isCollapsed) 0f else 1f,
                animationSpec = settleSpec
            )
        }
    }

    val setCollapsed: (Boolean) -> Unit = { collapsed ->
        if (isCollapsed != collapsed) {
            isCollapsed = collapsed
            onEvent(RecordingReviewEvent.SetRecordingReviewCollapsed(collapsed))
        }
    }

    val notesHeight = notesExpandedHeight * fraction
    val cardHeight = handleHeight + notesHeight + playerPanelHeight
    val cornerRadius = lerp(18.dp, 24.dp, fraction)
    val notesPx = with(density) { notesExpandedHeight.toPx() }.coerceAtLeast(1f)
    val cardHeightPx = with(density) { cardHeight.toPx() }
    val entrySlideOffsetPx = cardHeightPx * (1f - animatedRise)
    val notesContentAlpha = fraction.coerceIn(0f, 1f)
    val notesContentTranslationPx = with(density) {
        ((1f - fraction) * 16.dp.toPx())
    }
    val handleAlpha = if (isCollapsed) 0.7f else 0.4f

    val onMarkerClick: (RecordingNoteMarker) -> Unit = { marker ->
        seekToMs(marker.positionMs)
        Toast.makeText(localContext, marker.lineText, Toast.LENGTH_SHORT).show()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
    ) {
        // Scrim: only while the player is expanded, it keeps the screen behind the
        // player unreactive to touches. Tapping anywhere outside the card behaves
        // like the collapse arrow. Once minimized the screen behind is interactive again.
        if (!isCollapsed) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures {
                            setCollapsed(true)
                        }
                    }
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = bottomBarHeight),
            contentAlignment = Alignment.BottomCenter
        ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(cardHeight)
                .offset {
                    IntOffset(
                        x = 0,
                        y = entrySlideOffsetPx.roundToInt()
                    )
                }
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent()
                        }
                    }
                }
                .clip(RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius)),
            shape = RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius),
            color = MaterialTheme.colorScheme.primary
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Drag handle: dragging down collapses, dragging up reveals the notes
                // progressively once the player is collapsed.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(handleHeight)
                        .pointerInput(notesPx) {
                            detectVerticalDragGestures(
                                onDragStart = {
                                    dragFraction = expandFraction.value
                                    isDraggingExpand = true
                                    scope.launch { expandFraction.stop() }
                                },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    dragFraction = (dragFraction - dragAmount / notesPx)
                                        .coerceIn(0f, 1f)
                                },
                                onDragEnd = {
                                    val targetCollapsed = dragFraction < 0.5f
                                    scope.launch {
                                        expandFraction.snapTo(dragFraction)
                                        isDraggingExpand = false
                                        if (isCollapsed != targetCollapsed) {
                                            isCollapsed = targetCollapsed
                                            onEvent(
                                                RecordingReviewEvent.SetRecordingReviewCollapsed(
                                                    targetCollapsed
                                                )
                                            )
                                        } else {
                                            expandFraction.animateTo(
                                                targetValue = if (targetCollapsed) 0f else 1f,
                                                animationSpec = settleSpec
                                            )
                                        }
                                    }
                                },
                                onDragCancel = {
                                    scope.launch {
                                        expandFraction.snapTo(dragFraction)
                                        isDraggingExpand = false
                                        expandFraction.animateTo(
                                            targetValue = if (isCollapsed) 0f else 1f,
                                            animationSpec = settleSpec
                                        )
                                    }
                                }
                            )
                        }
                        .pointerInput(Unit) {
                            detectTapGestures {
                                if (!isDraggingExpand && expandFraction.value < 0.5f) {
                                    setCollapsed(false)
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                    alpha = handleAlpha
                                )
                            )
                    )
                }

                // Notes are revealed by dragging the pill up: the area grows above the
                // fixed player panel while its content fades and slides in. The gradient
                // at the bottom mirrors the fade the list gets under the input top bar.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(notesHeight)
                        .clipToBounds()
                ) {
                    if (fraction > 0.001f) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(notesExpandedHeight)
                                .padding(horizontal = 16.dp)
                                .graphicsLayer {
                                    alpha = notesContentAlpha
                                    translationY = notesContentTranslationPx
                                }
                        ) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    MediumTitleText(text = headerTitle)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    if (headerSubtitle.isNotBlank()) {
                                        LittleBodyText(text = headerSubtitle)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    IconShadowButton(
                                        onClick = { setCollapsed(true) },
                                        imageVector = Icons.Default.ExpandMore,
                                        contentDescription = "Collapse to mini player"
                                    )
                                    IconShadowButton(
                                        onClick = {
                                            onEvent(RecordingReviewEvent.CloseRecordingReviewPlayer)
                                        },
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Close review player"
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            WavyTextComponent(
                                value = reviewBody,
                                placeholder = "recording's review",
                                singleLine = false,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp),
                                onCopyClick = {
                                    clipboardManager.setText(AnnotatedString(reviewBody))
                                    Toast.makeText(
                                        localContext,
                                        "Sticking points copied",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            ) { updated ->
                                onEvent(
                                    RecordingReviewEvent.UpdateRecordingReviewBody(
                                        body = updated
                                    )
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(30.dp)
                                .graphicsLayer {
                                    alpha = (1f - fraction).coerceIn(0f, 1f)
                                }
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                            MaterialTheme.colorScheme.primary
                                        )
                                    )
                                )
                        )
                    }
                }

                // Fixed lower player: progress bar, markers, filename and controls.
                if (playbackAvailable) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(playerPanelHeight)
                    ) {
                        RecordingPlayerInterface(
                            togglePlayPause = togglePlayPause,
                            triggerTakeNote = triggerTakeNote,
                            sliderOnValueChange = sliderOnValueChange,
                            sliderOnValueChangeFinished = sliderOnValueChangeFinished,
                            seekToMs = seekToMs,
                            currentPositionMs = currentPositionMs,
                            effectiveDurationMs = effectiveDurationMs,
                            isThisPlaying = isThisPlaying,
                            dateTimeText = recordingDateTimeText,
                            animatedProgress = animatedProgress,
                            noiseSuppressionEnabled = noiseSuppressionEnabled,
                            noiseSuppressionPercent = noiseSuppressionPercent,
                            audioCompressionEnabled = audioCompressionEnabled,
                            audioCompressionPercent = audioCompressionPercent,
                            onToggleNoiseSuppression = {
                                onEvent(GameEvent.SwitchNoiseSuppressionEnabled)
                            },
                            onNoiseSuppressionPercentChange = {
                                onEvent(GameEvent.SetNoiseSuppressionPercent(it))
                            },
                            onToggleAudioCompression = {
                                onEvent(GameEvent.SwitchAudioCompressionEnabled)
                            },
                            onAudioCompressionPercentChange = {
                                onEvent(GameEvent.SetAudioCompressionPercent(it))
                            },
                            showEffectControls = showEffectControls,
                            markers = markers,
                            onMarkerClick = onMarkerClick,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }
        }
        }
    }
    if (session.isNoteDialogOpen) {
        RecordingNoteDialog(
            positionMs = session.notePositionMs,
            onDismiss = { onEvent(RecordingReviewEvent.DismissAddRecordingNoteDialog) },
            onSave = { isPositive, text ->
                onEvent(
                    RecordingReviewEvent.SaveRecordingNote(
                        isPositive = isPositive,
                        noteText = text,
                        positionMs = session.notePositionMs
                    )
                )
            }
        )
    }
}
