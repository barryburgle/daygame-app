package com.barryburgle.gameapp.ui.input.card

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PersonAddAlt1
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.barryburgle.gameapp.event.GameEvent
import com.barryburgle.gameapp.model.challenge.AchievedChallenge
import com.barryburgle.gameapp.model.challenge.Challenge
import com.barryburgle.gameapp.model.date.Date
import com.barryburgle.gameapp.model.enums.EventTypeEnum
import com.barryburgle.gameapp.model.game.SortableGameEvent
import com.barryburgle.gameapp.model.lead.Lead
import com.barryburgle.gameapp.model.ping.Ping
import com.barryburgle.gameapp.model.ping.SentPing
import com.barryburgle.gameapp.model.recording.RecordingState
import com.barryburgle.gameapp.model.session.AbstractSession
import com.barryburgle.gameapp.model.session.PinPoint
import com.barryburgle.gameapp.model.set.SingleSet
import com.barryburgle.gameapp.service.EntityService.Companion.getParsedHour
import com.barryburgle.gameapp.service.EntityService.Companion.getTime
import com.barryburgle.gameapp.service.FormatService
import com.barryburgle.gameapp.service.bitmap.BitmapService
import com.barryburgle.gameapp.service.notification.PersistentNotificationService
import com.barryburgle.gameapp.service.recording.RecordingService
import com.barryburgle.gameapp.ui.input.EventRecording
import com.barryburgle.gameapp.ui.input.card.body.ChallengeBody
import com.barryburgle.gameapp.ui.input.card.body.DateBody
import com.barryburgle.gameapp.ui.input.card.body.LegacyRecordingSearchStatus
import com.barryburgle.gameapp.ui.input.card.body.LiveSessionBody
import com.barryburgle.gameapp.ui.input.card.body.SessionBody
import com.barryburgle.gameapp.ui.input.card.body.SetBody
import com.barryburgle.gameapp.ui.input.dialog.MapDialog
import com.barryburgle.gameapp.ui.input.dialog.shareEvent
import com.barryburgle.gameapp.ui.input.dialog.text.WavyTextComponent
import com.barryburgle.gameapp.ui.input.liveSessionPulsingColor
import com.barryburgle.gameapp.ui.output.LeadCard
import com.barryburgle.gameapp.ui.output.rememberLeadTimelineEvents
import com.barryburgle.gameapp.ui.tool.dialog.ConfirmButton
import com.barryburgle.gameapp.ui.tool.dialog.DismissButton
import com.barryburgle.gameapp.ui.utilities.button.IconShadowButton
import com.barryburgle.gameapp.ui.utilities.dialog.TrackDialogOverlay
import com.barryburgle.gameapp.ui.utilities.text.body.LittleBodyText
import com.barryburgle.gameapp.ui.utilities.text.body.MediumBodyText
import com.barryburgle.gameapp.ui.utilities.text.title.LargeTitleText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

@ExperimentalMaterial3Api
@Composable
fun EventCard(
    sortableGameEvent: SortableGameEvent,
    leads: List<Lead>,
    pinPoints: List<PinPoint>,
    onEvent: (GameEvent) -> Unit,
    modifier: Modifier = Modifier,
    simplePlusOneReport: Boolean,
    neverShareLeadInfo: Boolean,
    copyReportOnClipboard: Boolean,
    isLiveSession: Boolean = false,
    followCount: Boolean = true,
    liveSessionShareEnabled: Boolean = false,
    recordingState: RecordingState = RecordingState(),
    recordings: List<EventRecording> = emptyList(),
    recordingsEnabled: Boolean = false,
    legacyRecordingFolder: String = "",
    syncLegacyRecordings: Boolean = false,
    pullOClockReminderInterval: Int = 7,
    allSessions: List<AbstractSession> = emptyList(),
    allSets: List<SingleSet> = emptyList(),
    allDates: List<Date> = emptyList(),
    allPings: List<Ping> = emptyList(),
    allSentPings: List<SentPing> = emptyList(),
    allPinPoints: List<PinPoint> = emptyList()
) {
    val clipboardManager: ClipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val localContext = context.applicationContext
    val coroutineScope = rememberCoroutineScope()
    val graphicsLayer = rememberGraphicsLayer()

    var liveSessionTime: Long = 0
    var liveSessionLeads: Int = 0
    var showCancelLiveSessionConfirmDialog by remember { mutableStateOf(false) }
    var showDeleteSessionConfirmDialog by remember { mutableStateOf(false) }
    var showDeleteSetConfirmDialog by remember { mutableStateOf(false) }
    var showDeleteDateConfirmDialog by remember { mutableStateOf(false) }
    var showDeleteChallengeConfirmDialog by remember { mutableStateOf(false) }
    var showMapDialog by remember { mutableStateOf(false) }

    val cardShape = MaterialTheme.shapes.large
    val isRecording = recordingState.state.isRecording()

    val legacyEventId = when (val event = sortableGameEvent.event) {
        is AbstractSession -> event.id
        is SingleSet -> event.id
        is Date -> event.id
        else -> null
    }
    val legacyCacheKey = RecordingService.legacyEventKey(
        sortableGameEvent.classType,
        legacyEventId
    )
    val legacyStartHour = when (val event = sortableGameEvent.event) {
        is AbstractSession -> event.startHour
        is SingleSet -> event.startHour
        is Date -> event.startHour
        else -> null
    }
    var legacySearchStatus by remember(
        legacyCacheKey,
        legacyStartHour,
        legacyRecordingFolder,
        syncLegacyRecordings
    ) {
        mutableStateOf(
            if (syncLegacyRecordings && legacyStartHour != null) {
                LegacyRecordingSearchStatus.SEARCHING
            } else {
                LegacyRecordingSearchStatus.DISABLED
            }
        )
    }
    var legacyRecordings by remember(
        legacyCacheKey,
        legacyStartHour,
        legacyRecordingFolder,
        syncLegacyRecordings
    ) {
        mutableStateOf(emptyList<EventRecording>())
    }

    LaunchedEffect(
        legacyCacheKey,
        legacyStartHour,
        legacyRecordingFolder,
        syncLegacyRecordings
    ) {
        if (!syncLegacyRecordings || legacyCacheKey == null || legacyStartHour == null) {
            legacySearchStatus = LegacyRecordingSearchStatus.DISABLED
            legacyRecordings = emptyList()
            return@LaunchedEffect
        }

        legacySearchStatus = LegacyRecordingSearchStatus.SEARCHING
        legacyRecordings = emptyList()
        val foundPaths = withContext(Dispatchers.IO) {
            RecordingService.findLegacyRecordingsForEvent(
                context = localContext,
                folder = legacyRecordingFolder,
                eventKey = legacyCacheKey,
                startHour = legacyStartHour
            )
        }
        legacyRecordings = foundPaths.map { EventRecording(it, true) }
        legacySearchStatus = if (foundPaths.isEmpty()) {
            LegacyRecordingSearchStatus.NOT_FOUND
        } else {
            LegacyRecordingSearchStatus.FOUND
        }
    }
    // The legacy folder can be the same as the app recordings folder, so keep one entry per path.
    val allRecordings = (recordings + legacyRecordings).distinctBy { it.filePath }

    val infiniteTransition = rememberInfiniteTransition(label = "recordingHalo")
    val haloAlpha by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "haloAlpha"
    )

    val cardModifier = modifier.then(
        if (isRecording) {
            Modifier
                .shadow(
                    elevation = (24 * haloAlpha).dp,
                    shape = cardShape,
                    spotColor = Color.Red.copy(alpha = haloAlpha),
                    ambientColor = Color.Red.copy(alpha = haloAlpha)
                )
                .clip(cardShape)
                .drawWithContent {
                    drawContent()

                    val haloWidthPx = 18.dp.toPx()
                    val cornerRadiusPx = 16.dp.toPx()

                    val outerPath = Path().apply {
                        addRoundRect(
                            RoundRect(
                                rect = Rect(0f, 0f, size.width, size.height),
                                cornerRadius = CornerRadius(cornerRadiusPx)
                            )
                        )
                    }

                    val innerPath = Path().apply {
                        addRoundRect(
                            RoundRect(
                                rect = Rect(
                                    haloWidthPx,
                                    haloWidthPx,
                                    size.width - haloWidthPx,
                                    size.height - haloWidthPx
                                ),
                                cornerRadius = CornerRadius(
                                    (cornerRadiusPx - haloWidthPx).coerceAtLeast(
                                        0f
                                    )
                                )
                            )
                        )
                    }

                    val haloBorderMask = Path().apply {
                        op(outerPath, innerPath, PathOperation.Difference)
                    }

                    clipPath(haloBorderMask) {
                        val solidRed = Color.Red.copy(alpha = 0.65f * haloAlpha)
                        val fadeRed = Color.Red.copy(alpha = 0.25f * haloAlpha)
                        val transparentRed = Color.Red.copy(alpha = 0f)

                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(solidRed, fadeRed, transparentRed),
                                startY = 0f,
                                endY = haloWidthPx
                            )
                        )

                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(transparentRed, fadeRed, solidRed),
                                startY = size.height - haloWidthPx,
                                endY = size.height
                            )
                        )

                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(solidRed, fadeRed, transparentRed),
                                startX = 0f,
                                endX = haloWidthPx
                            )
                        )

                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(transparentRed, fadeRed, solidRed),
                                startX = size.width - haloWidthPx,
                                endX = size.width
                            )
                        )
                    }
                }
        } else {
            Modifier
        }
    )

    if (showCancelLiveSessionConfirmDialog) {
        DeleteConfirmationDialog(
            "Live Session",
            "Do you want to stop the current Live Session without saving result?",
            onConfirmRequest = {
                onEvent(GameEvent.RollbackAllPinPoints(sortableGameEvent.event as AbstractSession))
                onEvent(GameEvent.DeleteSession(sortableGameEvent.event as AbstractSession))
                val intent = Intent(context, PersistentNotificationService::class.java)
                context.stopService(intent)
                showCancelLiveSessionConfirmDialog = false
            },
            onDismissRequest = {
                showCancelLiveSessionConfirmDialog = false
            },
        )
    }
    if (showDeleteSessionConfirmDialog) {
        DeleteConfirmationDialog(
            "Session",
            "Do you want to delete this session?",
            onConfirmRequest = {
                onEvent(
                    GameEvent.DeleteSession(
                        sortableGameEvent.event as AbstractSession
                    )
                )
                showDeleteSessionConfirmDialog = false
            },
            onDismissRequest = {
                showDeleteSessionConfirmDialog = false
            },
        )
    }
    if (showDeleteSetConfirmDialog) {
        DeleteConfirmationDialog(
            "Set",
            "Do you want to delete this set?",
            onConfirmRequest = {
                onEvent(
                    GameEvent.DeleteSet(
                        sortableGameEvent.event as SingleSet
                    )
                )
                showDeleteSetConfirmDialog = false
            },
            onDismissRequest = {
                showDeleteSetConfirmDialog = false
            },
        )
    }
    if (showDeleteDateConfirmDialog) {
        DeleteConfirmationDialog(
            "Date",
            "Do you want to delete this date?",
            onConfirmRequest = {
                onEvent(
                    GameEvent.DeleteDate(
                        sortableGameEvent.event as Date
                    )
                )
                showDeleteDateConfirmDialog = false
            },
            onDismissRequest = {
                showDeleteDateConfirmDialog = false
            },
        )
    }
    if (showDeleteChallengeConfirmDialog) {
        DeleteConfirmationDialog(
            "Challenge",
            "Do you want to delete this challenge?",
            onConfirmRequest = {
                onEvent(
                    GameEvent.DeleteChallenge(
                        (sortableGameEvent.event as AchievedChallenge).challenge
                    )
                )
                showDeleteChallengeConfirmDialog = false
            },
            onDismissRequest = {
                showDeleteChallengeConfirmDialog = false
            },
        )
    }

    if (showMapDialog) {
        MapDialog(
            pinPoints = pinPoints,
            leads = leads,
            zoomOnOpen = if (isLiveSession) 18.5 else 17.0,
            onEvent = onEvent
        ) {
            showMapDialog = false
        }
    }

    Card(
        modifier = cardModifier, colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ), shape = cardShape
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.SpaceEvenly
            ) {
                Column(
                    modifier = Modifier
                        .padding(5.dp)
                        .fillMaxWidth()
                ) {
                    var eventDuration = sortableGameEvent.event.getHeaderDuration()
                    if (isLiveSession) {
                        val session = sortableGameEvent.event as AbstractSession
                        val nowLocalDateTime = LocalDateTime.now()
                        val nowTime = getParsedHour(
                            session.date.substring(0, 10),
                            nowLocalDateTime.toLocalTime().toString().substring(0, 5)
                        )
                        val startTime = getParsedHour(
                            session.startHour.substring(0, 10), session.startHour.substring(11, 16)
                        )
                        liveSessionTime = getTime(startTime, nowTime)
                        eventDuration =
                            liveSessionTime.toString() + "'"
                    }
                    eventHeader(
                        listOf(
                            sortableGameEvent.event.getHeaderWeekday().take(3),
                            sortableGameEvent.event.getHeaderDate(),
                            sortableGameEvent.event.getHeaderTime(),
                            eventDuration
                        )
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            if (isLiveSession) {
                                Icon(
                                    imageVector = Icons.Default.Timer,
                                    contentDescription = "Live session",
                                    tint = liveSessionPulsingColor(),
                                    modifier = Modifier.height(25.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = sortableGameEvent.event.getEventIcon(),
                                    contentDescription = "Event icon",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.height(25.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(7.dp))
                            var eventTitle = sortableGameEvent.event.getEventTitle()
                            if (isLiveSession) {
                                eventTitle = "Live " + eventTitle.lowercase()
                            }
                            LargeTitleText(eventTitle, true)
                        }
                        Row(
                            modifier = Modifier.width(160.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconShadowButton(
                                onClick = {
                                    coroutineScope.launch {
                                        var leadsToShare = leads
                                        if (neverShareLeadInfo) {
                                            leadsToShare = listOf()
                                        }
                                        var report =
                                            sortableGameEvent.event.shareReport(leadsToShare)
                                        report = when (sortableGameEvent.classType) {
                                            AbstractSession::class.java.simpleName -> {
                                                val abstractSession =
                                                    sortableGameEvent.event as AbstractSession
                                                abstractSession.shareSessionReport(
                                                    leadsToShare, pinPoints
                                                )
                                            }

                                            Date::class.java.simpleName -> {
                                                val eventDate = sortableGameEvent.event as Date
                                                eventDate.shareDateReport(
                                                    leadsToShare, simplePlusOneReport
                                                )
                                            }

                                            AchievedChallenge::class.java.simpleName -> {
                                                val achievedChallenge =
                                                    sortableGameEvent.event as AchievedChallenge
                                                achievedChallenge.getAchievedChallengeReport(false)
                                            }

                                            else -> report
                                        }

                                        val bitmap = try {
                                            graphicsLayer.toImageBitmap().asAndroidBitmap()
                                        } catch (e: Exception) {
                                            e.printStackTrace()
                                            null
                                        }

                                        val imageUri = bitmap?.let {
                                            BitmapService.saveBitmapToCache(
                                                context, it
                                            )
                                        }

                                        if (copyReportOnClipboard) {
                                            if (imageUri != null) {
                                                val systemClipboard =
                                                    context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                                val clipData = ClipData.newUri(
                                                    context.contentResolver,
                                                    "Event Report",
                                                    imageUri
                                                ).apply {
                                                    addItem(ClipData.Item(report))
                                                }
                                                systemClipboard.setPrimaryClip(clipData)
                                            } else {
                                                clipboardManager.setText(AnnotatedString(report))
                                            }
                                            Toast.makeText(
                                                localContext,
                                                "${sortableGameEvent.event.getEventTitle()} report & card copied",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }

                                        val sendIntent: Intent = Intent().apply {
                                            action = Intent.ACTION_SEND
                                            putExtra(Intent.EXTRA_TEXT, report)
                                            if (imageUri != null) {
                                                putExtra(Intent.EXTRA_STREAM, imageUri)
                                                type = "image/png"
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            } else {
                                                type = "text/plain"
                                            }
                                        }

                                        val eventDescription = when (sortableGameEvent.classType) {
                                            AbstractSession::class.java.simpleName -> " session "
                                            Date::class.java.simpleName -> " date "
                                            SingleSet::class.java.simpleName -> " set "
                                            Challenge::class.java.simpleName -> " challenge "
                                            else -> " "
                                        }

                                        val shareIntent = Intent.createChooser(
                                            sendIntent, "Share${eventDescription}report"
                                        )
                                        shareIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        localContext.startActivity(shareIntent)
                                    }
                                },
                                imageVector = Icons.Default.Share,
                                contentDescription = "Share Event"
                            )
                            if (isLiveSession) {
                                IconShadowButton(
                                    onClick = {
                                        var liveSession = sortableGameEvent.event as AbstractSession
                                        if (followCount) {
                                            onEvent(
                                                GameEvent.SetContactsLive(
                                                    liveSession, liveSession.contacts + 1, true
                                                )
                                            )
                                        }
                                        liveSessionLeads += 1
                                        onEvent(GameEvent.SwitchSaveLeadToLiveSession)
                                        onEvent(GameEvent.SetLeadSessionId(liveSession.id!!))
                                        onEvent(GameEvent.SwitchJustSaved)
                                        onEvent(GameEvent.ShowLeadDialog(true, true))
                                        shareEvent(
                                            liveSessionShareEnabled,
                                            copyReportOnClipboard,
                                            "lead",
                                            "\uD83D\uDC67",
                                            localContext,
                                            clipboardManager
                                        )

                                    },
                                    imageVector = Icons.Default.PersonAddAlt1,
                                    contentDescription = "Add Lead to Live Session"
                                )
                            } else {
                                IconShadowButton(
                                    onClick = {
                                        onEvent(GameEvent.EmptyLeads)
                                        if (AbstractSession::class.java.simpleName.equals(
                                                sortableGameEvent.classType
                                            )
                                        ) {
                                            // TODO: here the code should call all the setters for the session and feed them with data from the actual session to edit
                                            leads.forEach { lead ->
                                                onEvent(
                                                    GameEvent.SetLead(
                                                        lead
                                                    )
                                                )
                                            }
                                            onEvent(
                                                GameEvent.EditSession(
                                                    sortableGameEvent.event as AbstractSession
                                                )
                                            )
                                            onEvent(
                                                GameEvent.ShowDialog(
                                                    false, true, EventTypeEnum.SESSION
                                                )
                                            )
                                        }
                                        if (SingleSet::class.java.simpleName.equals(
                                                sortableGameEvent.classType
                                            )
                                        ) {
                                            // TODO: here the code should call all the setters for the set and feed them with data from the actual set to edit
                                            onEvent(
                                                GameEvent.SetConversation((sortableGameEvent.event as SingleSet).conversation)
                                            )
                                            onEvent(
                                                GameEvent.SetContact((sortableGameEvent.event as SingleSet).contact)
                                            )
                                            onEvent(
                                                GameEvent.SetInstantDate((sortableGameEvent.event as SingleSet).instantDate)
                                            )
                                            onEvent(
                                                GameEvent.SetRecorded((sortableGameEvent.event as SingleSet).recorded)
                                            )
                                            onEvent(
                                                GameEvent.EditSet(
                                                    sortableGameEvent.event as SingleSet
                                                )
                                            )
                                            onEvent(
                                                GameEvent.ShowDialog(
                                                    false, true, EventTypeEnum.SET
                                                )
                                            )
                                        }
                                        if (Date::class.java.simpleName.equals(sortableGameEvent.classType)) {
                                            // TODO: here the code should call all the setters for the date and feed them with data from the actual date to edit
                                            onEvent(
                                                GameEvent.SetPull((sortableGameEvent.event as Date).pull)
                                            )
                                            onEvent(
                                                GameEvent.SetBounce((sortableGameEvent.event as Date).bounce)
                                            )
                                            onEvent(
                                                GameEvent.SetKiss((sortableGameEvent.event as Date).kiss)
                                            )
                                            onEvent(
                                                GameEvent.SetLay((sortableGameEvent.event as Date).lay)
                                            )
                                            onEvent(
                                                GameEvent.SetRecorded((sortableGameEvent.event as Date).recorded)
                                            )
                                            onEvent(
                                                GameEvent.EditDate(
                                                    sortableGameEvent.event as Date
                                                )
                                            )
                                            onEvent(
                                                GameEvent.ShowDialog(
                                                    false, true, EventTypeEnum.DATE
                                                )
                                            )
                                        }
                                        if (AchievedChallenge::class.java.simpleName.equals(
                                                sortableGameEvent.classType
                                            )
                                        ) {
                                            onEvent(
                                                GameEvent.SetChallengeName((sortableGameEvent.event as AchievedChallenge).challenge.name!!)
                                            )
                                            onEvent(
                                                GameEvent.SetChallengeDescription((sortableGameEvent.event as AchievedChallenge).challenge.description!!)
                                            )
                                            onEvent(
                                                GameEvent.SetChallengeStartDate((sortableGameEvent.event as AchievedChallenge).challenge.startDate)
                                            )
                                            val startDate =
                                                FormatService.parseDate((sortableGameEvent.event as AchievedChallenge).challenge.startDate)
                                            val endDate =
                                                FormatService.parseDate((sortableGameEvent.event as AchievedChallenge).challenge.endDate)
                                            val duration =
                                                ChronoUnit.DAYS.between(startDate, endDate)
                                            onEvent(
                                                GameEvent.SetChallengeDuration(duration.toString())
                                            )
                                            onEvent(
                                                GameEvent.SetChallengeType((sortableGameEvent.event as AchievedChallenge).challenge.type)
                                            )
                                            onEvent(
                                                GameEvent.SetChallengeGoal((sortableGameEvent.event as AchievedChallenge).challenge.goal.toString())
                                            )
                                            onEvent(
                                                GameEvent.SetChallengeTweetUrl((sortableGameEvent.event as AchievedChallenge).challenge.tweetUrl!!)
                                            )
                                            onEvent(
                                                GameEvent.EditChallenge(
                                                    (sortableGameEvent.event as AchievedChallenge).challenge
                                                )
                                            )
                                            onEvent(
                                                GameEvent.ShowDialog(
                                                    false, true, EventTypeEnum.CHALLENGE
                                                )
                                            )
                                        }
                                    },
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit Event"
                                )
                            }
                            if (isLiveSession) {
                                IconShadowButton(
                                    onClick = {
                                        onEvent(
                                            GameEvent.StopLiveSession(sortableGameEvent.event as AbstractSession)
                                        )
                                        val intent = Intent(
                                            context, PersistentNotificationService::class.java
                                        )
                                        context.stopService(intent)
                                    },
                                    onLongClick = {
                                        showCancelLiveSessionConfirmDialog = true
                                    },
                                    imageVector = Icons.Default.Stop,
                                    contentDescription = "Stop Live Session",
                                    iconColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                            } else {
                                IconShadowButton(
                                    onClick = {
                                        if (AbstractSession::class.java.simpleName.equals(
                                                sortableGameEvent.classType
                                            )
                                        ) {
                                            showDeleteSessionConfirmDialog = true
                                        }
                                        if (SingleSet::class.java.simpleName.equals(
                                                sortableGameEvent.classType
                                            )
                                        ) {
                                            showDeleteSetConfirmDialog = true
                                        }
                                        if (Date::class.java.simpleName.equals(sortableGameEvent.classType)) {
                                            showDeleteDateConfirmDialog = true
                                        }
                                        if (AchievedChallenge::class.java.simpleName.equals(
                                                sortableGameEvent.classType
                                            )
                                        ) {
                                            showDeleteChallengeConfirmDialog = true
                                        }
                                    },
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete Event",
                                    iconColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .padding(5.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        CardSection {
                            if (isLiveSession) {
                                LiveSessionBody(
                                    liveSessionTime,
                                    10.sp,
                                    15.sp,
                                    onEvent,
                                    sortableGameEvent.event as AbstractSession,
                                    liveSessionLeads,
                                    liveSessionShareEnabled,
                                    copyReportOnClipboard,
                                    recordingState,
                                    allRecordings,
                                    recordingsEnabled,
                                    legacySearchStatus,
                                    pinPoints,
                                    leads,
                                    pullOClockReminderInterval
                                )
                            } else if (AbstractSession::class.java.simpleName.equals(
                                    sortableGameEvent.classType
                                )
                            ) {
                                SessionBody(
                                    sortableGameEvent.event as AbstractSession,
                                    pinPoints,
                                    leads,
                                    50.sp,
                                    10.sp,
                                    15.sp,
                                    onEvent,
                                    recordingState,
                                    allRecordings,
                                    recordingsEnabled,
                                    legacySearchStatus
                                )
                            }
                            if (SingleSet::class.java.simpleName.equals(sortableGameEvent.classType)) {
                                val set = sortableGameEvent.event as SingleSet
                                SetBody(
                                    set, 10.sp, 15.sp,
                                    onEvent,
                                    recordingState,
                                    allRecordings,
                                    recordingsEnabled,
                                    legacySearchStatus
                                )
                            }
                            if (Date::class.java.simpleName.equals(sortableGameEvent.classType)) {
                                val date = sortableGameEvent.event as Date
                                DateBody(
                                    date, 10.sp, 15.sp,
                                    onEvent,
                                    recordingState,
                                    allRecordings,
                                    recordingsEnabled,
                                    legacySearchStatus
                                )
                            }
                            if (AchievedChallenge::class.java.simpleName.equals(sortableGameEvent.classType)) {
                                ChallengeBody(
                                    sortableGameEvent.event as AchievedChallenge,
                                    40.sp,
                                    10.sp
                                )
                            }
                        }
                        if (!AchievedChallenge::class.java.simpleName.equals(sortableGameEvent.classType)) {
                            Spacer(modifier = Modifier.height(7.dp))
                            val semiOpaqueBackground = MaterialTheme.colorScheme.surface
                            CardSection {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(0.85f)
                                    ) {
                                        if (leads == null || leads.isEmpty()) {
                                            LittleBodyText("No leads")
                                        } else {
                                            LittleBodyText("Leads:")
                                            Spacer(modifier = Modifier.height(7.dp))
                                            LeadsRow(
                                                semiOpaqueBackground,
                                                leads,
                                                onEvent,
                                                allSessions,
                                                allSets,
                                                allDates,
                                                allPings,
                                                allSentPings,
                                                allPinPoints
                                            )
                                        }
                                    }
                                    if (AbstractSession::class.java.simpleName.equals(
                                            sortableGameEvent.classType
                                        ) || SingleSet::class.java.simpleName.equals(
                                            sortableGameEvent.classType
                                        ) || isLiveSession
                                    ) {
                                        // TODO: we should move this button on the right end side of the pinpoints timeline bar, but this means
                                        // that we then need to introduce a showMapDialog flag on state and switch it through GameEvent
                                        IconShadowButton(
                                            onClick = {
                                                showMapDialog = true
                                            },
                                            imageVector = Icons.Default.Map,
                                            contentDescription = "Map"
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(7.dp))
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth()
                        ) {
                            var stickingPoints = sortableGameEvent.event.getEventStickingPoints()
                            var sectionDescription = "Sticking points"
                            if (AchievedChallenge::class.java.simpleName.equals(
                                    sortableGameEvent.classType
                                )
                            ) {
                                sectionDescription = "Description"
                            }
                            CardSection {
                                if (isLiveSession) {
                                    WavyTextComponent(
                                        value = (sortableGameEvent.event as AbstractSession).stickingPoints,
                                        placeholder = "sticking points",
                                        singleLine = false,
                                        onCopyClick = {
                                            if (stickingPoints != null) {
                                                clipboardManager.setText(
                                                    AnnotatedString(
                                                        stickingPoints
                                                    )
                                                )
                                                Toast.makeText(
                                                    localContext,
                                                    "Sticking points copied",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    ) {
                                        onEvent(
                                            GameEvent.SetLiveStickingPoints(
                                                sortableGameEvent.event as AbstractSession, it
                                            )
                                        )
                                    }
                                } else {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .fillMaxHeight()
                                        ) {
                                            val noSectionContentSentence =
                                                "No ${sectionDescription.lowercase()}"
                                            if (stickingPoints == null || stickingPoints.isBlank()) {
                                                LittleBodyText(noSectionContentSentence)
                                            } else {
                                                LittleBodyText("${sectionDescription}:")
                                                Spacer(modifier = Modifier.height(5.dp))
                                                MediumBodyText(if (stickingPoints != null) stickingPoints else noSectionContentSentence)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun eventHeader(headerParts: List<String>) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 2.dp, top = 2.dp, end = 2.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val validParts = headerParts.filter { !it.isNullOrEmpty() }

        validParts.forEachIndexed { index, part ->
            Column(
                modifier = Modifier
                    .background(
                        MaterialTheme.colorScheme.onPrimary.copy(0.1f),
                        shape = RoundedCornerShape(15.dp)
                    )
            ) {
                Row(
                    modifier = Modifier.padding(
                        start = 12.dp,
                        top = 7.dp,
                        end = 12.dp,
                        bottom = 7.dp
                    )
                ) {
                    LittleBodyText(part)
                }
            }
        }
    }
}

@Composable
private fun LeadsRow(
    semiOpaqueBackground: Color,
    leads: List<Lead>,
    onEvent: (GameEvent) -> Unit,
    allSessions: List<AbstractSession> = emptyList(),
    allSets: List<SingleSet> = emptyList(),
    allDates: List<Date> = emptyList(),
    allPings: List<Ping> = emptyList(),
    allSentPings: List<SentPing> = emptyList(),
    allPinPoints: List<PinPoint> = emptyList()
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp)
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = getEventCardLeadsBrush(
                        semiOpaqueBackground
                    )
                )
            }, verticalAlignment = Alignment.CenterVertically
    ) {
        item {
            Spacer(modifier = Modifier.width(15.dp))
        }
        for (lead in leads) {
            item {
                val localContext = LocalContext.current.applicationContext
                val uriHandler = LocalUriHandler.current
                LeadCard(
                    lead = lead, events = rememberLeadTimelineEvents(
                        lead = lead,
                        allSessions = allSessions,
                        allSets = allSets,
                        allDates = allDates,
                        allPings = allPings,
                        allSentPings = allSentPings,
                        allPinPoints = allPinPoints
                    ), onEditClick = {
                        onEvent(
                            GameEvent.EditLead(
                                lead, true
                            )
                        )
                        onEvent(
                            GameEvent.ShowLeadDialog(
                                false, false
                            )
                        )
                    })
            }
            item {
                Spacer(modifier = Modifier.width(10.dp))
            }
        }
        item {
            Spacer(modifier = Modifier.width(35.dp))
        }
    }
}

@Composable
fun DeleteConfirmationDialog(
    title: String, description: String, onConfirmRequest: () -> Unit, onDismissRequest: () -> Unit
) {
    TrackDialogOverlay()
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.shadow(elevation = 10.dp),
        onDismissRequest = onDismissRequest,
        title = {
            LargeTitleText(text = "Delete " + title, true)
        },
        text = {
            LittleBodyText(description)
        },
        confirmButton = {
            ConfirmButton {
                onConfirmRequest()
            }
        },
        dismissButton = {
            DismissButton {
                onDismissRequest()
            }
        })
}

fun getEventCardLeadsBrush(semiOpaqueBackground: Color): Brush {
    return Brush.horizontalGradient(
        0.0f to semiOpaqueBackground,
        0.01f to semiOpaqueBackground.copy(alpha = 0.95f),
        0.02f to semiOpaqueBackground.copy(alpha = 0.6f),
        0.03f to semiOpaqueBackground.copy(alpha = 0.2f),
        0.05f to semiOpaqueBackground.copy(alpha = 0f),
        0.88f to semiOpaqueBackground.copy(alpha = 0f),
        0.91f to semiOpaqueBackground.copy(alpha = 0.3f),
        0.94f to semiOpaqueBackground.copy(alpha = 0.65f),
        0.97f to semiOpaqueBackground.copy(alpha = 0.99f),
        1.0f to semiOpaqueBackground
    )
}