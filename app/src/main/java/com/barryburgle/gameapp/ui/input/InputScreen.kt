package com.barryburgle.gameapp.ui.input

import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.barryburgle.gameapp.R
import com.barryburgle.gameapp.event.GameEvent
import com.barryburgle.gameapp.model.date.Date
import com.barryburgle.gameapp.model.enums.EventTypeEnum
import com.barryburgle.gameapp.model.game.SortableGameEvent
import com.barryburgle.gameapp.model.lead.Lead
import com.barryburgle.gameapp.model.session.AbstractSession
import com.barryburgle.gameapp.model.session.PinPoint
import com.barryburgle.gameapp.model.set.SingleSet
import com.barryburgle.gameapp.service.FormatService
import com.barryburgle.gameapp.service.exchange.DataExchangeService
import com.barryburgle.gameapp.service.notification.PersistentNotificationService
import com.barryburgle.gameapp.service.radio.RadioService
import com.barryburgle.gameapp.service.recording.RecordingService
import com.barryburgle.gameapp.ui.radio.RadioTicker
import com.barryburgle.gameapp.ui.input.button.FloatingInputButton
import com.barryburgle.gameapp.ui.input.card.EventCard
import com.barryburgle.gameapp.ui.input.card.SummaryCard
import com.barryburgle.gameapp.ui.input.dialog.ChallengeDialog
import com.barryburgle.gameapp.ui.input.dialog.DateDialog
import com.barryburgle.gameapp.ui.input.dialog.DateMetronomeDialog
import com.barryburgle.gameapp.ui.input.dialog.DateModelEditDialog
import com.barryburgle.gameapp.ui.input.dialog.DatePhaseEditDialog
import com.barryburgle.gameapp.ui.input.dialog.SessionDialog
import com.barryburgle.gameapp.ui.input.dialog.SetDialog
import com.barryburgle.gameapp.ui.input.state.InputState
import com.barryburgle.gameapp.ui.recording.rememberEnrichedRecordingReview
import com.barryburgle.gameapp.ui.utilities.InsertInvite
import com.barryburgle.gameapp.ui.utilities.button.IconShadowButton
import com.barryburgle.gameapp.ui.utilities.dialog.DialogOverlayState
import com.barryburgle.gameapp.ui.utilities.dialog.passInitialValue
import com.barryburgle.gameapp.ui.utilities.selection.MultiChoiceButton
import com.barryburgle.gameapp.ui.utilities.text.body.LittleBodyText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val eventTypeChoiceValues = EventTypeEnum.getChoiceValues()
private val recordedFilterIndex = eventTypeChoiceValues.size
private val choiceIcons = eventTypeChoiceValues.map { it.getIcon()!! }
private val choiceDescriptions = eventTypeChoiceValues.map { it.getField() }

/**
 * True when the event has something to play: an app recording owned by its session, or a legacy
 * recording matched to it in the cache. Two set lookups, no filesystem access.
 */
private fun SortableGameEvent.hasRecordings(
    recordedSessionIds: Set<Long>,
    legacyRecordedKeys: Set<String>
): Boolean {
    val event = this.event
    val eventId = when (event) {
        is AbstractSession -> event.id
        is SingleSet -> event.id
        is Date -> event.id
        else -> null
    }
    if (event is AbstractSession && event.id in recordedSessionIds) return true
    val key = RecordingService.legacyEventKey(classType, eventId) ?: return false
    return key in legacyRecordedKeys
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InputScreen(
    state: InputState,
    onEvent: (GameEvent) -> Unit,
    spaceFromLeft: Dp,
    spaceFromTop: Dp,
    spaceFromBottom: Dp,
    bottomBarHeight: Dp,
    scrollToTopSignal: Int = 0
) {
    val clipboardManager: ClipboardManager = LocalClipboardManager.current
    val listState = rememberLazyListState()
    LaunchedEffect(scrollToTopSignal) {
        if (scrollToTopSignal > 0) {
            listState.animateScrollToItem(0)
        }
    }
    val coroutineScope = rememberCoroutineScope()
    val fabBarGap = 16.dp
    val fabEndMargin = 16.dp
    val fabPaintedSize = 48.dp * 1.3f
    var isRotated by remember { mutableStateOf(false) }
    var isExpanded by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val localContext = context.applicationContext
    val haptic = LocalHapticFeedback.current

    var topBarHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val topBarHeightDp = with(density) { topBarHeightPx.toDp() }

    // The type filters live in the ViewModel, the mic mode is UI-only: it is a "find my
    // recordings" lens, not a persisted event type. The 5th entry is stored "showing all" first,
    // so the segment looks active for "All" and steps back when the mic is on.
    val selectedOptions = remember {
        mutableStateListOf(true, true, true, true, true)
    }
    val onlyRecorded = !selectedOptions[recordedFilterIndex]
    // Cheap lookups used to decide whether an event has something to play.
    val recordedSessionIds = remember(state.recordings) {
        RecordingService.recordedSessionIds(state.recordings)
    }
    var legacyRecordedKeys by remember { mutableStateOf(emptySet<String>()) }
    LaunchedEffect(onlyRecorded, state.syncLegacyRecordings, state.legacyRecordingsFolder) {
        legacyRecordedKeys = if (onlyRecorded && state.syncLegacyRecordings) {
            withContext(Dispatchers.IO) {
                RecordingService.legacyEventKeysWithRecordings(
                    localContext,
                    state.legacyRecordingsFolder
                )
            }
        } else {
            emptySet()
        }
    }

    val recordingReviewLinks = rememberEnrichedRecordingReview(
        reviews = state.allRecordingReviews,
        allLeads = state.allLeads,
        allSessions = state.allSessions,
        allSets = state.allSets,
        allDates = state.allDates
    )

    // TODO: the filtering logic for events with associated recordings now stays on the interface as written here below.
    // We want to migrate & refactor that in the future integrating the event-recordings selection in the method SwitchShowFlag of GameEvent
    val displayedEvents = remember(onlyRecorded, state.allEvents, recordedSessionIds, legacyRecordedKeys) {
        if (!onlyRecorded) {
            state.allEvents
        } else {
            state.allEvents.filter { it.hasRecordings(recordedSessionIds, legacyRecordedKeys) }
        }
    }

    val isReviewPlayerExpanded =
        state.activeRecordingReviewSession?.let { !it.isCollapsed } == true
    val isReviewPlayerCollapsed =
        state.activeRecordingReviewSession?.isCollapsed == true
    val collapsedReviewHeight =
        if (isReviewPlayerCollapsed) ReviewPlayerHandleHeight + ReviewPlayerPanelHeight else 0.dp

    val blurBackground by animateDpAsState(
        targetValue = if (isExpanded or DialogOverlayState.isDialogOpen or isReviewPlayerExpanded) 10.dp else 0.dp,
        animationSpec = tween(durationMillis = 350),
        label = "blurBackground"
    )
    val fabBlur = if (isExpanded) 0.dp else blurBackground
    val rotationAngle by animateFloatAsState(
        targetValue = if (isRotated) -225f else 0f,
        animationSpec = tween(durationMillis = 650),
        label = "rotationAngle"
    )
    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(topBar = {
            Row(
                modifier = Modifier
                    .blur(blurBackground)
                    .wrapContentHeight()
                    .onGloballyPositioned { coordinates ->
                        topBarHeightPx = coordinates.size.height
                    }
            ) {
                gameTopBar(
                    state, onEvent, spaceFromLeft, selectedOptions
                )
            }
        }) { padding ->
            if (state.isAddingSession) {
                SessionDialog(state = state, onEvent = onEvent, "Add a session")
            }
            if (state.isUpdatingSession) {
                SessionDialog(state = state, onEvent = onEvent, "Edit a session")
            }
            if (state.isAddingLead) {
                InputLeadDialog(
                    state = state,
                    onEvent = onEvent,
                    if (state.editLiveLeadIndex != null) "Edit the lead" else "Add a lead"
                )
            }
            if (state.isUpdatingLead) {
                InputLeadDialog(state = state, onEvent = onEvent, "Update the lead")
            }
            if (state.isAddingDate) {
                DateDialog(state = state, onEvent = onEvent, "Add a date")
            }
            if (state.isUpdatingDate) {
                DateDialog(state = state, onEvent = onEvent, "Edit a date")
            }
            if (state.isAddingSet) {
                SetDialog(state = state, onEvent = onEvent, "Add a set")
            }
            if (state.isUpdatingSet) {
                SetDialog(state = state, onEvent = onEvent, "Edit a set")
            }
            if (state.isAddingChallenge) {
                ChallengeDialog(state = state, onEvent = onEvent, "Add a challenge")
            }
            if (state.isUpdatingChallenge) {
                ChallengeDialog(state = state, onEvent = onEvent, "Edit a challenge")
            }
            if (state.showDateMetronomeDialog) {
                DateMetronomeDialog(
                    allDateModels = state.allDateModels,
                    allDatePhases = state.allDatePhases,
                    copyDateModelToShareToClipboard = state.copyReportOnClipboard,
                    onEvent = onEvent
                )
            }
            if (state.showDateModelDialog) {
                DateModelEditDialog(
                    onEvent = onEvent,
                    dateModel = state.editDateModel,
                    datePhases = state.allDatePhases
                )
            }
            if (state.showDatePhaseDialog && state.dateModelIdToAddDatePhase != 0L) {
                DatePhaseEditDialog(
                    dialogTitle = if (state.editDatePhase != null) "Edit" else "Add",
                    onEvent = onEvent,
                    datePhase = state.editDatePhase,
                    dateModelId = state.dateModelIdToAddDatePhase
                )
            }
            LaunchedEffect(key1 = state.justSaved, key2 = state.backupActive) {
                if (state.justSaved && state.backupActive) {
                    DataExchangeService.backup(state)
                    onEvent(GameEvent.SwitchJustSaved)
                }
            }
            InsertInvite(state, blurBackground)
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(blurBackground),
                    verticalArrangement = Arrangement.spacedBy(spaceFromLeft),
                    contentPadding = PaddingValues(
                        top = topBarHeightDp + spaceFromLeft,
                        bottom = padding.calculateBottomPadding() + 5.dp
                    )
                ) {
                    var showingLiveSessionCard = false
                    if (!displayedEvents.isEmpty()) {
                        val sessionList =
                            displayedEvents.filter { it.classType == AbstractSession::class.java.simpleName }
                        if (!sessionList.isEmpty()) {
                            val lastSession = sessionList.first().event as AbstractSession
                            if (lastSession.startHour == lastSession.endHour) {
                                showingLiveSessionCard = true
                                item {
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        Spacer(modifier = Modifier.width(spaceFromLeft))
                                        EventCard(
                                            sessionList.first(),
                                            getLeads(state, sessionList.first()),
                                            getPinPoints(state, sessionList.first()),
                                            onEvent,
                                            Modifier
                                                .width(LocalConfiguration.current.screenWidthDp.dp - spaceFromLeft * 2)
                                                .shadow(
                                                    elevation = 5.dp, shape = MaterialTheme.shapes.large
                                                ),
                                            state.simplePlusOneReport,
                                            state.neverShareLeadInfo,
                                            state.copyReportOnClipboard,
                                            true,
                                            state.followCount,
                                            state.liveSessionShareEnabled,
                                            state.recordingState,
                                            getEventRecordings(
                                                sessionList.first(),
                                                state.recordings,
                                                state.recordingsFolder
                                            ),
                                            state.recordingsEnabled,
                                            state.legacyRecordingsFolder,
                                            state.syncLegacyRecordings,
                                            state.pullOClockReminderInterval,
                                            liveSessionShakeDiceEnabled = state.liveSessionShakeDiceEnabled,
                                            allSessions = state.allSessions,
                                            allSets = state.allSets,
                                            allDates = state.allDates,
                                            allPings = state.allPings,
                                            allSentPings = state.allSentPings,
                                            allPinPoints = state.allPinPoints,
                                            enrichedRecordingReviews = recordingReviewLinks
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (state.showCurrentWeekSummary || state.showCurrentMonthSummary || state.showCurrentChallengeSummary) {
                        item {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Spacer(modifier = Modifier.width(spaceFromLeft))
                                SummaryCard(
                                    state,
                                    Modifier
                                        .width(LocalConfiguration.current.screenWidthDp.dp - spaceFromLeft * 2)
                                        .shadow(
                                            elevation = 5.dp, shape = MaterialTheme.shapes.large
                                        )
                                )
                            }
                        }
                    }
                    itemsIndexed(displayedEvents) { index, sortableGameEvent ->
                        if (!(index == 0 && showingLiveSessionCard)) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Spacer(modifier = Modifier.width(spaceFromLeft))
                                EventCard(
                                    sortableGameEvent,
                                    getLeads(state, sortableGameEvent),
                                    getPinPoints(state, sortableGameEvent),
                                    onEvent,
                                    Modifier
                                        .width(LocalConfiguration.current.screenWidthDp.dp - spaceFromLeft * 2)
                                        .shadow(
                                            elevation = 5.dp, shape = MaterialTheme.shapes.large
                                        ),
                                    state.simplePlusOneReport,
                                    state.neverShareLeadInfo,
                                    state.copyReportOnClipboard,
                                    recordingState = state.recordingState,
                                    recordings = getEventRecordings(
                                        sortableGameEvent,
                                        state.recordings,
                                        state.recordingsFolder
                                    ),
                                    recordingsEnabled = state.recordingsEnabled,
                                    legacyRecordingFolder = state.legacyRecordingsFolder,
                                    syncLegacyRecordings = state.syncLegacyRecordings,
                                    allSessions = state.allSessions,
                                    allSets = state.allSets,
                                    allDates = state.allDates,
                                    allPings = state.allPings,
                                    allSentPings = state.allSentPings,
                                    allPinPoints = state.allPinPoints,
                                    enrichedRecordingReviews = recordingReviewLinks
                                )
                            }
                        }
                    }
                    item { Row(modifier = Modifier.height(spaceFromTop + spaceFromBottom * 2 + spaceFromLeft * 3)) {} }
                }
                EventFastScroller(
                    events = displayedEvents, listState = listState, coroutineScope = coroutineScope
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(if (isReviewPlayerCollapsed) 11f else 0f),
            contentAlignment = Alignment.BottomEnd
        ) {
            if (isExpanded) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(onTap = {
                                isExpanded = false
                                isRotated = false
                            })
                        }
                        .background(Color.Black.copy(alpha = 0.01f)) // Almost invisible
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .blur(fabBlur)
                    .padding(
                        end = fabEndMargin,
                        bottom = bottomBarHeight + fabBarGap + collapsedReviewHeight
                    )
            ) {
                Column(
                    modifier = Modifier
                        .height(500.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceAround
                ) {
                    AnimatedVisibility(
                        visible = isExpanded,
                        enter = floatingButtonEnterTransition(100),
                        exit = floatingButtonExitTransition(100)
                    ) {
                        FloatingInputButton(
                            description = "Date\nMetronome",
                            drawableRes = R.drawable.metronome,
                            animate = false,
                            animationColor = MaterialTheme.colorScheme.background
                        ) {
                            onEvent(GameEvent.ShowDateMetronomeDialog)
                            isExpanded = false
                            isRotated = false
                        }
                    }
                    AnimatedVisibility(
                        visible = isExpanded,
                        enter = floatingButtonEnterTransition(300),
                        exit = floatingButtonExitTransition(300)
                    ) {
                        FloatingInputButton(
                            EventTypeEnum.DATE.getIcon()!!, EventTypeEnum.DATE.getField(), false
                        ) {
                            onEvent(GameEvent.ShowDialog(true, false, EventTypeEnum.DATE))
                            isExpanded = false
                            isRotated = false
                        }
                    }
                    AnimatedVisibility(
                        visible = isExpanded,
                        enter = floatingButtonEnterTransition(500),
                        exit = floatingButtonExitTransition(500)
                    ) {
                        FloatingInputButton(
                            EventTypeEnum.SET.getIcon()!!, EventTypeEnum.SET.getField(), false
                        ) {
                            onEvent(GameEvent.ShowDialog(true, false, EventTypeEnum.SET))
                            isExpanded = false
                            isRotated = false
                        }
                    }
                    AnimatedVisibility(
                        visible = isExpanded,
                        enter = floatingButtonEnterTransition(700),
                        exit = floatingButtonExitTransition(700)
                    ) {
                        FloatingInputButton(
                            EventTypeEnum.SESSION.getIcon()!!,
                            EventTypeEnum.SESSION.getField(),
                            false
                        ) {
                            onEvent(GameEvent.ShowDialog(true, false, EventTypeEnum.SESSION))
                            isExpanded = false
                            isRotated = false
                        }
                    }
                    AnimatedVisibility(
                        visible = isExpanded,
                        enter = floatingButtonEnterTransition(900),
                        exit = floatingButtonExitTransition(900)
                    ) {
                        FloatingInputButton(
                            EventTypeEnum.CHALLENGE.getIcon()!!,
                            EventTypeEnum.CHALLENGE.getField(),
                            false
                        ) {
                            onEvent(GameEvent.ShowDialog(true, false, EventTypeEnum.CHALLENGE))
                            isExpanded = false
                            isRotated = false
                        }
                    }
                    AnimatedVisibility(
                        visible = isExpanded,
                        enter = floatingButtonEnterTransition(1100),
                        exit = floatingButtonExitTransition(1100)
                    ) {
                        FloatingInputButton(
                            Icons.Default.Timer, "Live\nSession", true, Color.Red
                        ) {
                            val dateTime = passInitialValue(true, null, "")
                            onEvent(
                                GameEvent.SetIsAddingLiveSession
                            )
                            onEvent(
                                GameEvent.SetDate(
                                    dateTime.dropLast(7)
                                )
                            )
                            val liveSessionStartHour = dateTime.substring(11, 16)
                            onEvent(
                                GameEvent.SetStartHour(
                                    liveSessionStartHour
                                )
                            )
                            onEvent(GameEvent.SaveAbstractSession)
                            isExpanded = false
                            isRotated = false
                            Toast.makeText(
                                localContext, "Live session started", Toast.LENGTH_SHORT
                            ).show()
                            if (state.liveSessionNotificationEnabled) {
                                val intent = Intent(
                                    context, PersistentNotificationService::class.java
                                ).apply {
                                    putExtra(
                                        PersistentNotificationService.LIVE_SESSIONS_START_HOUR,
                                        liveSessionStartHour
                                    )
                                    putExtra(
                                        PersistentNotificationService.IS_FOLLOW_COUNT_ACTIVE,
                                        state.followCount
                                    )
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    context.startForegroundService(intent)
                                } else {
                                    context.startService(intent)
                                }
                            }
                            if (state.liveSessionSittingReminderEnabled) {
                                onEvent(
                                    GameEvent.ScheduleLiveSessionSittingReminder(
                                        state.liveSessionSittingReminderInterval
                                    )
                                )
                            }
                            if (state.liveSessionShareEnabled) {
                                val liveSessionReport = "\uD83D\uDD34 Live Session started at ${
                                    FormatService.getTime(
                                        dateTime
                                    )
                                } on ${
                                    FormatService.getDate(
                                        dateTime
                                    )
                                }"
                                if (state.copyReportOnClipboard) {
                                    clipboardManager.setText(
                                        AnnotatedString(
                                            liveSessionReport
                                        )
                                    )
                                    Toast.makeText(
                                        localContext, "Live Session copied", Toast.LENGTH_SHORT
                                    ).show()
                                }
                                val sendIntent: Intent = Intent().apply {
                                    action = Intent.ACTION_SEND
                                    putExtra(
                                        Intent.EXTRA_TEXT, liveSessionReport
                                    )
                                    type = "text/plain"
                                }
                                val shareIntent = Intent.createChooser(
                                    sendIntent, "Share summary"
                                )
                                shareIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                localContext.startActivity(shareIntent)
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier.size(fabPaintedSize),
                    contentAlignment = Alignment.Center
                ) {
                    IconShadowButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            isRotated = !isRotated
                            isExpanded = !isExpanded
                        },
                        boxModifier = Modifier
                            .scale(1.3f)
                            .shadow(elevation = 10.dp, shape = CircleShape)
                            .clip(CircleShape)
                            .rotate(rotationAngle),
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add an event",
                        glowing = true
                    )
                }
            }
        }
        RecordingReviewPlayerOverlay(
            session = state.activeRecordingReviewSession,
            existingReview = state.activeRecordingReview,
            recordingState = state.recordingState,
            bottomBarHeight = bottomBarHeight,
            onEvent = onEvent,
            noiseSuppressionEnabled = state.noiseSuppressionEnabled,
            noiseSuppressionPercent = state.noiseSuppressionPercent,
            audioCompressionEnabled = state.audioCompressionEnabled,
            audioCompressionPercent = state.audioCompressionPercent,
            modifier = Modifier.zIndex(10f)
        )
    }
}

@Composable
fun BoxScope.EventFastScroller(
    events: List<SortableGameEvent>, listState: LazyListState, coroutineScope: CoroutineScope
) {
    if (events.isEmpty()) return
    var hoveredDate by remember { mutableStateOf<String?>(null) }
    var fingerY by remember { mutableStateOf(0f) }
    Box(
        modifier = Modifier
            .fillMaxHeight(0.60f)
            .width(25.dp)
            .align(Alignment.CenterEnd)
            .pointerInput(events) {
                detectDragGestures(onDragStart = { offset ->
                    fingerY = offset.y
                    val percentage = (offset.y / size.height).coerceIn(0f, 1f)
                    val index = (events.size * percentage).toInt().coerceIn(0, events.size - 1)
                    hoveredDate = events[index].eventDate
                    val targetScrollIndex = if (index == 0) 0 else index + 2
                    coroutineScope.launch { listState.scrollToItem(targetScrollIndex) }
                }, onDrag = { change, _ ->
                    fingerY = change.position.y
                    val percentage = (change.position.y / size.height).coerceIn(0f, 1f)
                    val index = (events.size * percentage).toInt().coerceIn(0, events.size - 1)
                    hoveredDate = events[index].eventDate
                    val targetScrollIndex = if (index == 0) 0 else index + 2
                    coroutineScope.launch { listState.scrollToItem(targetScrollIndex) }
                }, onDragEnd = { hoveredDate = null }, onDragCancel = { hoveredDate = null })
            }) {
        hoveredDate?.let { date ->
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(x = (-80).dp)
                    .graphicsLayer {
                        translationY = fingerY.minus(700)
                    }
                    .requiredWidth(90.dp)
                    .fillMaxWidth()
                    .shadow(8.dp, RoundedCornerShape(8.dp))
                    .background(
                        MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp)) {
                LittleBodyText(
                    FormatService.getDate(date), modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

private fun showAllSorter(
    showSessions: Boolean, showSets: Boolean, showDates: Boolean, showChallenges: Boolean
): Boolean {
    if ((showSessions && showSets) || (showSessions && showDates) || (showSessions && showChallenges) || (showSets && showDates) || (showSets && showChallenges) || (showDates && showChallenges)) {
        return true
    }
    return false
}

private fun showSessionSorter(
    showSessions: Boolean, showSets: Boolean, showDates: Boolean, showChallenges: Boolean
): Boolean {
    if (showSessions && !showSets && !showDates && !showChallenges) {
        return true
    }
    return false
}

private fun showSetSorter(
    showSessions: Boolean, showSets: Boolean, showDates: Boolean, showChallenges: Boolean
): Boolean {
    if (!showSessions && showSets && !showDates && !showChallenges) {
        return true
    }
    return false
}

private fun showDateSorter(
    showSessions: Boolean, showSets: Boolean, showDates: Boolean, showChallenges: Boolean
): Boolean {
    if (!showSessions && !showSets && showDates && !showChallenges) {
        return true
    }
    return false
}

private fun showChallengeSorter(
    showSessions: Boolean, showSets: Boolean, showDates: Boolean, showChallenges: Boolean
): Boolean {
    if (!showSessions && !showSets && !showDates && showChallenges) {
        return true
    }
    return false
}

@Composable
private fun floatingButtonExitTransition(time: Int) = slideOutVertically(
    targetOffsetY = { fullHeight -> -fullHeight }, animationSpec = tween(durationMillis = time)
) + fadeOut()

@Composable
private fun floatingButtonEnterTransition(time: Int) = slideInVertically(
    initialOffsetY = { fullHeight -> fullHeight }, animationSpec = tween(durationMillis = time)
) + fadeIn()

fun getLeads(state: InputState, sortableGameEvent: SortableGameEvent): List<Lead> {
    if (AbstractSession::class.java.simpleName.equals(sortableGameEvent.classType)) {
        val abstractSession = sortableGameEvent.event as AbstractSession
        return state.allLeads.filter { lead -> lead.sessionId == abstractSession.id }
    }
    if (SingleSet::class.java.simpleName.equals(sortableGameEvent.classType)) {
        val set = sortableGameEvent.event as SingleSet
        return state.allLeads.filter { lead -> lead.id == set.leadId }
    }
    if (Date::class.java.simpleName.equals(sortableGameEvent.classType)) {
        val date = sortableGameEvent.event as Date
        return state.allLeads.filter { lead -> lead.id == date.leadId }
    }
    return emptyList()
}

fun getPinPoints(state: InputState, sortableGameEvent: SortableGameEvent): List<PinPoint> {
    if (AbstractSession::class.java.simpleName.equals(sortableGameEvent.classType)) {
        val abstractSession = sortableGameEvent.event as AbstractSession
        return state.allPinPoints.filter { pinPoint ->
            pinPoint.sourceEventType == EventTypeEnum.SESSION.getField()
                .lowercase() && pinPoint.sourceEventId == abstractSession.id
        }
    }
    if (SingleSet::class.java.simpleName.equals(sortableGameEvent.classType)) {
        val set = sortableGameEvent.event as SingleSet
        return state.allPinPoints.filter { pinPoint ->
            pinPoint.sourceEventType == EventTypeEnum.SET.getField()
                .lowercase() && pinPoint.sourceEventId == set.id
        }
    }
    return emptyList()
}


@Composable
fun gameTopBar(
    state: InputState,
    onEvent: (GameEvent) -> Unit,
    spaceFromLeft: Dp,
    selectedOptions: SnapshotStateList<Boolean>
) {
    // The last segment is a mode, not a type: it reads "All" while checked, then becomes the mic.
    // Stored as "showing all", so checked = all events and unchecked = only recorded.
    val onlyRecorded = !selectedOptions[recordedFilterIndex]
    val context = LocalContext.current
    val radioState by RadioService.state.collectAsState()
    val icons: List<ImageVector?> = choiceIcons + if (onlyRecorded) Icons.Default.Mic else null
    val texts = List(choiceIcons.size) { "" } + "All"
    val descriptions =
        choiceDescriptions + if (onlyRecorded) "Only events with recordings" else "All events"
    val semiOpaqueBackground = MaterialTheme.colorScheme.background
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight()
    ) {
        val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(statusBarHeight)
                .background(color = MaterialTheme.colorScheme.background)
        ) {}
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                semiOpaqueBackground,
                                semiOpaqueBackground.copy(alpha = 0.7f),
                                androidx.compose.ui.graphics.Color.Transparent
                            ),
                        )
                    )
            ) {
                if (radioState.isEnabled && radioState.currentItem != null) {
                    RadioTicker(
                        state = radioState,
                        modifier = Modifier.padding(bottom = 6.dp),
                        onClick = { RadioService.onTickerTapped(context) }
                    )
                }
                Row(
                    modifier = Modifier
                        .padding(bottom = 5.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Spacer(modifier = Modifier.width(10.dp))
                    MultiChoiceButton(
                        icons = icons,
                        texts = texts,
                        contentDescriptions = descriptions,
                        modifier = Modifier.height(50.dp),
                        selectedOptions = selectedOptions
                    ) { index ->
                        // the button already flipped the selection: for the four types checked
                        // means "shown", for the last segment checked means "all events"
                        val nowShown = selectedOptions[index]
                        val message = if (index == recordedFilterIndex) {
                            if (nowShown) {
                                "Showing all events"
                            } else {
                                "Showing only events with a voice recording"
                            }
                        } else {
                            val noun = choiceDescriptions[index].lowercase() + "s"
                            if (nowShown) "Showing $noun" else "Hiding $noun"
                        }
                        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                        if (index != recordedFilterIndex) {
                            onEvent(GameEvent.SwitchShowFlag(index))
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                }
                EntitySorter(
                    showAllSorter(
                        state.showSessions, state.showSets, state.showDates, state.showChallenges
                    ), spaceFromLeft, EventTypeEnum.ALL, state, onEvent
                )
                EntitySorter(
                    showSessionSorter(
                        state.showSessions, state.showSets, state.showDates, state.showChallenges
                    ), spaceFromLeft, EventTypeEnum.SESSION, state, onEvent
                )
                EntitySorter(
                    showSetSorter(
                        state.showSessions, state.showSets, state.showDates, state.showChallenges
                    ), spaceFromLeft, EventTypeEnum.SET, state, onEvent
                )
                EntitySorter(
                    showDateSorter(
                        state.showSessions, state.showSets, state.showDates, state.showChallenges
                    ), spaceFromLeft, EventTypeEnum.DATE, state, onEvent
                )
                EntitySorter(
                    showChallengeSorter(
                        state.showSessions, state.showSets, state.showDates, state.showChallenges
                    ), spaceFromLeft, EventTypeEnum.CHALLENGE, state, onEvent
                )
            }
        }
    }
}

@Composable
fun liveSessionPulsingColor(
    initialColor: Color? = Color.Red, durationMillis: Int = 2000
): Color {
    val infiniteTransition = rememberInfiniteTransition(label = "icon-pulse-transition")
    val animatedColor by infiniteTransition.animateColor(
        initialValue = initialColor!!,
        targetValue = MaterialTheme.colorScheme.background,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulsing-icon-color"
    )
    return animatedColor
}

data class EventRecording(
    val filePath: String,
    val isLegacy: Boolean
)

fun getEventRecordings(
    sortableGameEvent: SortableGameEvent,
    daygameAppRecordings: List<String>,
    daygameAppRecordingsFolder: String,
): List<EventRecording> {
    if (AbstractSession::class.java.simpleName.equals(sortableGameEvent.classType)) {
        val abstractSession = sortableGameEvent.event as AbstractSession
        return RecordingService.recordingsOf(abstractSession.id, daygameAppRecordings)
            .map {
                EventRecording(
                    File(
                        RecordingService.recordingsFolder(daygameAppRecordingsFolder),
                        it
                    ).absolutePath,
                    false
                )
            }
    }
    return emptyList()
}