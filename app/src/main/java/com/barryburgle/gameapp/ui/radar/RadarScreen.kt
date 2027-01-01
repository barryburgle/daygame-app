package com.barryburgle.gameapp.ui.radar

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.barryburgle.gameapp.event.GameEvent
import com.barryburgle.gameapp.event.RadarEvent
import com.barryburgle.gameapp.model.lead.Lead
import com.barryburgle.gameapp.model.ping.Ping
import com.barryburgle.gameapp.model.ping.SentPing
import com.barryburgle.gameapp.service.exchange.DataExchangeService
import com.barryburgle.gameapp.ui.input.RadarLeadDialog
import com.barryburgle.gameapp.ui.input.RecordingReviewPlayerOverlay
import com.barryburgle.gameapp.ui.input.dialog.text.WavyPlaceholder
import com.barryburgle.gameapp.ui.input.dialog.text.WavyTextComponent
import com.barryburgle.gameapp.ui.output.Leadline
import com.barryburgle.gameapp.ui.output.dialog.LeadHistoryDialog
import com.barryburgle.gameapp.ui.output.rememberLeadTimelineEvents
import com.barryburgle.gameapp.ui.radar.dialog.PingEditDialog
import com.barryburgle.gameapp.ui.radar.state.RadarState
import com.barryburgle.gameapp.ui.recording.RecordingReviewCard
import com.barryburgle.gameapp.ui.recording.closestReviewLinkForLead
import com.barryburgle.gameapp.ui.recording.mergeRecordingReviewsWithRecordings
import com.barryburgle.gameapp.ui.recording.rememberEnrichedRecordingReview
import com.barryburgle.gameapp.ui.recording.toOpenReviewEvent
import com.barryburgle.gameapp.ui.theme.AlertHigh
import com.barryburgle.gameapp.ui.theme.AlertLow
import com.barryburgle.gameapp.ui.theme.AlertMid
import com.barryburgle.gameapp.ui.utilities.BasicAnimatedVisibility
import com.barryburgle.gameapp.ui.utilities.HorizontallyPagedCard
import com.barryburgle.gameapp.ui.utilities.button.IconShadowButton
import com.barryburgle.gameapp.ui.utilities.dialog.DialogOverlayState
import com.barryburgle.gameapp.ui.utilities.getClipData
import com.barryburgle.gameapp.ui.utilities.getShareableText
import com.barryburgle.gameapp.ui.radio.RadioTickerHeader
import com.barryburgle.gameapp.ui.utilities.selection.DottedHorizontalPager
import com.barryburgle.gameapp.ui.utilities.text.body.LittleBodyText
import com.barryburgle.gameapp.ui.utilities.text.title.MediumTitleText
import com.barryburgle.gameapp.widget.WidgetIntents

@Composable
fun RadarScreen(
    state: RadarState,
    onEvent: (RadarEvent) -> Unit,
    onGameEvent: (GameEvent) -> Unit,
    spaceFromLeft: Dp,
    spaceFromTop: Dp,
    spaceFromBottom: Dp,
    bottomBarHeight: Dp = 0.dp,
    deepLinkOpen: String? = null,
    deepLinkLeadId: Long? = null,
    deepLinkEventId: Int = 0,
    onDeepLinkHandled: () -> Unit = {}
) {
    var historyLead by remember { mutableStateOf<Lead?>(null) }
    LaunchedEffect(deepLinkEventId, deepLinkOpen, deepLinkLeadId, state.allLeads) {
        if (deepLinkLeadId != null &&
            (deepLinkOpen == WidgetIntents.OPEN_LEAD_HISTORY || deepLinkOpen == WidgetIntents.OPEN_LEAD_EDIT)
        ) {
            val lead = state.allLeads.firstOrNull { it.id == deepLinkLeadId }
            if (lead != null) {
                if (deepLinkOpen == WidgetIntents.OPEN_LEAD_EDIT) {
                    onEvent(RadarEvent.EditLead(lead, true))
                } else {
                    historyLead = lead
                }
                onDeepLinkHandled()
            } else if (state.allLeads.isNotEmpty()) {
                onDeepLinkHandled()
            }
        }
    }
    val recordingReviewsWithFiles = remember(
        state.allRecordingReviews,
        state.recordings,
        state.recordingsFolder,
        state.legacyRecordings,
        state.allSessions,
        state.allSets,
        state.allDates
    ) {
        mergeRecordingReviewsWithRecordings(
            reviews = state.allRecordingReviews,
            recordingFileNames = state.recordings,
            recordingsFolder = state.recordingsFolder,
            legacyRecordings = state.legacyRecordings,
            allSessions = state.allSessions,
            allSets = state.allSets,
            allDates = state.allDates
        )
    }
    val enrichedRecordingReview = rememberEnrichedRecordingReview(
        reviews = recordingReviewsWithFiles,
        allLeads = state.allLeads,
        allSessions = state.allSessions,
        allSets = state.allSets,
        allDates = state.allDates
    )
    val reviewPagerState = rememberPagerState(pageCount = { enrichedRecordingReview.size })
    var leadSearchQuery by remember { mutableStateOf("") }
    val filteredLeads = remember(state.allLeads, leadSearchQuery) {
        if (leadSearchQuery.isBlank()) state.allLeads
        else {
            state.allLeads.filter { lead ->
                lead.name.equals(leadSearchQuery.trim(), ignoreCase = true) ||
                        lead.name.contains(leadSearchQuery.trim(), ignoreCase = true)
            }
        }
    }
    val pingsByIdMap: Map<Long, Ping> = state.allPings.associateBy { it.id }
    val sentPingsByLeadIdMap: Map<Long, List<SentPing>> = state.allSentPings.groupBy { it.leadId }
    val pagerState = rememberPagerState(pageCount = { state.allPings.size })
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val systemClipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

    if (state.isUpdatingLead) {
        RadarLeadDialog(
            state = state,
            onEvent = onEvent,
            description = "Update the lead"
        )
    }
    if (state.showAddPingDialog) {
        PingEditDialog(onEvent)
    }
    if (state.showEditPingDialog && state.editPing != null) {
        PingEditDialog(onEvent, state.editPing)
    }
    LaunchedEffect(key1 = state.justSavedPingsOrSentPings, key2 = state.backupActive) {
        if (state.justSavedPingsOrSentPings && state.backupActive) {
            DataExchangeService.backupPingsAndSentPings(
                state.allPings,
                state.allSentPings,
                state.lastBackup,
                state.exportFolder,
                state.backupFolder
            )
            onEvent(RadarEvent.SwitchJustSavedPingsOrSentPings)
        }
    }

    val blurBackground by animateDpAsState(
        targetValue = if (DialogOverlayState.isDialogOpen) 10.dp else 0.dp,
        animationSpec = tween(durationMillis = 350),
        label = "blurBackground"
    )
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .blur(blurBackground)
                .offset(y = spaceFromTop - 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                RadioTickerHeader()
            }
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = spaceFromLeft, end = spaceFromLeft)
                    ) {
                        MediumTitleText("Listen back", true)
                        Spacer(modifier = Modifier.height(5.dp))
                        LittleBodyText(
                            "Here you can find your recordings reviews",
                            Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    if (enrichedRecordingReview.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = spaceFromLeft)
                                .height(90.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            WavyPlaceholder("No recording reviews yet")
                        }
                    } else {
                        DottedHorizontalPager(
                            items = enrichedRecordingReview,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clipToBounds(),
                            pageSpacing = 4.dp,
                            pagerState = reviewPagerState
                        ) { enrichedRecordingReview, _ ->
                            RecordingReviewCard(
                                enrichedRecordingReview = enrichedRecordingReview,
                                onClick = {
                                    onGameEvent(enrichedRecordingReview.review.toOpenReviewEvent())
                                },
                                onLeadClick = { lead -> historyLead = lead },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(215.dp)
                            )
                        }
                    }
                }
            }

            item {
                Row {
                    Spacer(
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.background)
                            .width(spaceFromLeft)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = spaceFromLeft),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.fillMaxWidth(0.83f)) {
                            MediumTitleText("Air traffic control", true)
                            LittleBodyText("Create, send and track your pings here. Every ping is a horizontally scrollable card that can contain text, link and media")
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            IconShadowButton(
                                onClick = { onEvent(RadarEvent.ShowPingEditDialog) },
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add ping"
                            )
                        }
                    }
                }
            }

            item {
                if (state.allPings.isEmpty()) {
                    Row {
                        Spacer(
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.background)
                                .width(spaceFromLeft)
                        )
                        Column(
                            modifier = Modifier
                                .height(100.dp)
                                .fillMaxWidth()
                                .padding(end = spaceFromLeft),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            WavyPlaceholder("Add some pings, they will come handy!")
                        }
                    }
                } else {
                    DottedHorizontalPager(
                        items = state.allPings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clipToBounds(),
                        pageSpacing = 4.dp,
                        pagerState = pagerState
                    ) { ping, _ ->
                        HorizontallyPagedCard(
                            title = ping.title,
                            description = ping.body,
                            clickableLink = ping.webUrl,
                            backgroundMediaLocalUrl = ping.localMediaUri,
                            firstActionButtonIcon = Icons.Default.ContentCopy,
                            onFirstActionButtonClick = {
                                systemClipboard.setPrimaryClip(
                                    getClipData(
                                        context,
                                        ping.title,
                                        ping.body,
                                        ping.webUrl,
                                        ping.localMediaUri
                                    )
                                )
                                Toast.makeText(
                                    context, "Ping copied to clipboard", Toast.LENGTH_SHORT
                                ).show()
                            },
                            onShareActionButtonClick = {
                                val shareableText = getShareableText(ping.body, ping.webUrl)
                                val sendIntent = Intent().apply {
                                    if (!ping.localMediaUri.isNullOrBlank()) {
                                        val imageUri = Uri.parse(ping.localMediaUri)
                                        action = Intent.ACTION_SEND
                                        putExtra(Intent.EXTRA_STREAM, imageUri)
                                        if (shareableText.isNotBlank()) {
                                            putExtra(Intent.EXTRA_TEXT, shareableText)
                                        }
                                        type = "image/*"
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    } else {
                                        action = Intent.ACTION_SEND
                                        putExtra(Intent.EXTRA_TEXT, shareableText)
                                        type = "text/plain"
                                    }
                                }
                                val shareIntent = Intent.createChooser(sendIntent, null)
                                context.startActivity(shareIntent)
                            },
                            onTouchToEditClick = {
                                onEvent(RadarEvent.EditPing(ping))
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(215.dp)
                        )
                    }
                }
            }

            item {
                Row(modifier = Modifier.padding(start = spaceFromLeft, end = spaceFromLeft)) {
                    LittleBodyText(
                        "Select your ping by scrolling the ping cards, and the list of leads will refresh exactly telling you which leads you already sent this ping to and which you didn't",
                        Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = spaceFromLeft, end = spaceFromLeft),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.fillMaxWidth(0.9f)) {
                            MediumTitleText("Leads", true)
                            Spacer(modifier = Modifier.height(5.dp))
                            LittleBodyText(
                                "Tick a box and the app will copy the ping to your clipboard, open the contact link and save the lead as pinged",
                                Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onEvent(RadarEvent.SwitchShowLeadLegend) },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = if (state.showLeadsLegend) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                                        contentDescription = "Leads legend",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.height(50.dp)
                                    )
                                }
                                LittleBodyText(
                                    "Show leads color legend",
                                    italic = true
                                )
                            }
                        }
                    }
                    BasicAnimatedVisibility(
                        visibilityFlag = state.showLeadsLegend,
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                start = spaceFromLeft,
                                end = spaceFromLeft,
                                top = 4.dp,
                                bottom = 4.dp
                            ),
                            horizontalArrangement = Arrangement.Start,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FlightControlLegendLead("0 - 4 days ago", AlertLow)
                            Spacer(modifier = Modifier.width(18.dp))
                            FlightControlLegendLead("5 - 7 days ago", AlertMid)
                            Spacer(modifier = Modifier.width(18.dp))
                            FlightControlLegendLead("8 + days ago", AlertHigh)
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .padding(start = spaceFromLeft, end = spaceFromLeft)
                        .fillMaxHeight()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(0.1f))
                            .border(
                                width = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                                shape = CircleShape
                            )
                    ) {
                        WavyTextComponent(
                            value = leadSearchQuery,
                            placeholder = "lead name",
                            singleLine = true,
                            disableDelete = true,
                            firstCustomActionIcon = if (leadSearchQuery.isBlank()) Icons.Default.Search else Icons.Default.Clear,
                            firstCustomAction = {
                                if (leadSearchQuery.isNotBlank()) {
                                    leadSearchQuery = ""
                                }
                            },
                            onValueChange = { leadSearchQuery = it }
                        )
                    }
                }
            }

            items(
                count = filteredLeads.size, key = { index -> filteredLeads[index].id }) { index ->
                val lead = filteredLeads[index]
                val relativeIndex =
                    (index - listState.firstVisibleItemIndex).coerceAtLeast(0)
                Row {
                    Spacer(
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.background)
                            .width(spaceFromLeft)
                    )
                    Box(
                        modifier = Modifier
                            .padding(end = spaceFromLeft)
                    ) {
                        val closestReview = closestReviewLinkForLead(lead, enrichedRecordingReview)
                        Leadline(
                            lead = lead,
                            events = rememberLeadTimelineEvents(
                                lead = lead,
                                allSessions = state.allSessions,
                                allSets = state.allSets,
                                allDates = state.allDates,
                                allPings = state.allPings,
                                allSentPings = state.allSentPings,
                                allPinPoints = state.allPinPoints,
                                enrichedRecordingReviews = enrichedRecordingReview
                            ),
                            onEditClick = { onEvent(RadarEvent.EditLead(lead, true)) },
                            linkedReview = closestReview?.review,
                            onReviewAccess = { review ->
                                onGameEvent(review.toOpenReviewEvent())
                            },
                            showCheckbox = true,
                            selectedPing = state.allPings.getOrNull(pagerState.currentPage),
                            sentPingsByLeadIdMap = sentPingsByLeadIdMap,
                            pingsByIdMap = pingsByIdMap,
                            onEvent = onEvent,
                            onClick = { historyLead = lead }
                        )
                    }
                }
            }

            item {
                Spacer(
                    modifier = Modifier
                        .height(spaceFromTop + spaceFromBottom + 120.dp)
                )
            }
        }

        val selectedHistoryLead = historyLead
        if (selectedHistoryLead != null) {
            LeadHistoryDialog(
                lead = selectedHistoryLead,
                events = rememberLeadTimelineEvents(
                    lead = selectedHistoryLead,
                    allSessions = state.allSessions,
                    allSets = state.allSets,
                    allDates = state.allDates,
                    allPings = state.allPings,
                    allSentPings = state.allSentPings,
                    allPinPoints = state.allPinPoints,
                    enrichedRecordingReviews = enrichedRecordingReview
                ),
                onDismissRequest = { historyLead = null },
                onOpenReview = { review ->
                    onGameEvent(review.toOpenReviewEvent())
                }
            )
        }

        // TODO: share this overlay host and its playback state with Input through one
        //  centralized recordings playback coordinator instead of duplicating it here.
        RecordingReviewPlayerOverlay(
            session = state.activeRecordingReviewSession,
            existingReview = state.activeRecordingReview,
            recordingState = state.recordingState,
            bottomBarHeight = bottomBarHeight,
            onEvent = onGameEvent,
            noiseSuppressionEnabled = state.noiseSuppressionEnabled,
            noiseSuppressionPercent = state.noiseSuppressionPercent,
            audioCompressionEnabled = state.audioCompressionEnabled,
            audioCompressionPercent = state.audioCompressionPercent,
            modifier = Modifier.zIndex(10f)
        )
    }
}

@Composable
fun FlightControlLegendLead(legend: String, legendColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier = Modifier
                .width(10.dp)
                .height(10.dp)
                .background(legendColor, shape = RoundedCornerShape(10.dp))
        ) {}
        Spacer(modifier = Modifier.width(7.dp))
        LittleBodyText(legend)
    }
}
