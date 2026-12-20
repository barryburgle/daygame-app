package com.barryburgle.gameapp.ui.output

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.provider.ContactsContract
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.barryburgle.gameapp.event.RadarEvent
import com.barryburgle.gameapp.model.date.Date
import com.barryburgle.gameapp.model.enums.ContactTypeEnum
import com.barryburgle.gameapp.model.lead.Lead
import com.barryburgle.gameapp.model.ping.Ping
import com.barryburgle.gameapp.model.ping.SentPing
import com.barryburgle.gameapp.model.recording.RecordingReview
import com.barryburgle.gameapp.model.session.AbstractSession
import com.barryburgle.gameapp.model.session.PinPoint
import com.barryburgle.gameapp.model.set.SingleSet
import com.barryburgle.gameapp.service.FormatService
import com.barryburgle.gameapp.service.lead.LeadFilterService
import com.barryburgle.gameapp.ui.output.dialog.LeadHistoryDialog
import com.barryburgle.gameapp.ui.output.dialog.LeadTimelineEvent
import com.barryburgle.gameapp.ui.output.icon.LeadContactButtonIcon
import com.barryburgle.gameapp.ui.recording.EnrichedRecordingReview
import com.barryburgle.gameapp.ui.theme.AlertHigh
import com.barryburgle.gameapp.ui.theme.AlertLow
import com.barryburgle.gameapp.ui.theme.AlertMid
import com.barryburgle.gameapp.ui.utilities.animation.VerticalProgressBarBrush
import com.barryburgle.gameapp.ui.utilities.button.IconShadowButton
import com.barryburgle.gameapp.ui.utilities.getClipData
import com.barryburgle.gameapp.ui.utilities.text.body.LittleBodyText
import com.barryburgle.gameapp.ui.utilities.text.title.MediumTitleText
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit

@Composable
fun Leadline(
    lead: Lead,
    events: List<LeadTimelineEvent> = emptyList(),
    onEditClick: (() -> Unit)? = null,
    linkedReview: RecordingReview? = null,
    onReviewAccess: ((RecordingReview) -> Unit)? = null,
    showCheckbox: Boolean = false,
    selectedPing: Ping? = null,
    sentPingsByLeadIdMap: Map<Long, List<SentPing>> = emptyMap(),
    pingsByIdMap: Map<Long, Ping> = emptyMap(),
    onEvent: ((RadarEvent) -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showHistoryDialog by remember { mutableStateOf(false) }
    if (showHistoryDialog) {
        LeadHistoryDialog(
            lead = lead,
            events = events,
            onDismissRequest = { showHistoryDialog = false },
            onOpenReview = onReviewAccess?.let { accessReview ->
                { review ->
                    showHistoryDialog = false
                    accessReview(review)
                }
            }
        )
    }

    val context = LocalContext.current
    val systemClipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val uriHandler = LocalUriHandler.current

    val foundSentPing = if (selectedPing != null) {
        sentPingsByLeadIdMap[lead.id]?.find { it.pingId == selectedPing.id }
    } else null

    Box(
        modifier = modifier
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .shadow(
                elevation = 5.dp,
                shape = MaterialTheme.shapes.large
            )
    ) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .height(80.dp)
                .padding(horizontal = 6.dp, vertical = 2.dp)
                .background(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp)
                )
                .clickable {
                    if (onClick != null) onClick() else showHistoryDialog = true
                },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(8.dp)
                    .background(
                        brush = VerticalProgressBarBrush(
                            getLeadAlertColor(lead)
                        ), shape = RoundedCornerShape(
                            topStart = 10.dp, bottomStart = 10.dp
                        )
                    )
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.Center
            ) {
                MediumTitleText(
                    text = lead.getLeadTitle()
                )
                if (foundSentPing != null) {
                    LittleBodyText(
                        text = "Sent on ${
                            FormatService.getDate(
                                foundSentPing.sentHour
                            )
                        } at ${
                            FormatService.getTime(
                                foundSentPing.sentHour
                            )
                        }"
                    )
                } else {
                    val latestSentPing =
                        sentPingsByLeadIdMap[lead.id]?.maxByOrNull { it.sentHour }
                    val latestSentPingTitle =
                        latestSentPing?.let { pingsByIdMap[it.pingId]?.title }
                    if (latestSentPingTitle != null) {
                        val daysAgo =
                            getDaysFromNow(latestSentPing.sentHour)
                        val daysText =
                            if (daysAgo == 0L) "today" else if (daysAgo == 1L) "yesterday" else "$daysAgo days ago"
                        LittleBodyText(
                            text = "Sent ${latestSentPingTitle} ping $daysText"
                        )
                    } else {
                        LittleBodyText(text = "Lead met")
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(end = 4.dp)
            ) {
                if (linkedReview != null && onReviewAccess != null) {
                    IconShadowButton(
                        onClick = { onReviewAccess(linkedReview) },
                        imageVector = Icons.Default.EditNote,
                        contentDescription = "Open linked recording review"
                    )
                }
                if (onEditClick != null) {
                    IconShadowButton(
                        onClick = onEditClick,
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit lead"
                    )
                }
                LeadContactButtonIcon(lead)
                if (showCheckbox && selectedPing != null && onEvent != null) {
                    Checkbox(
                        modifier = Modifier
                            .scale(1.5f),
                        checked = foundSentPing != null,
                        onCheckedChange = { newlyChecked ->
                            onEvent(
                                RadarEvent.WriteSentPing(
                                    lead.id, selectedPing.id, newlyChecked
                                )
                            )
                            onEvent(RadarEvent.SwitchJustSavedPingsOrSentPings)
                            if (newlyChecked) {
                                systemClipboard.setPrimaryClip(
                                    getClipData(
                                        context,
                                        selectedPing.title,
                                        selectedPing.body,
                                        selectedPing.webUrl,
                                        selectedPing.localMediaUri
                                    )
                                )
                                Toast.makeText(
                                    context,
                                    "Ping copied to clipboard",
                                    Toast.LENGTH_SHORT
                                ).show()
                                if (lead.contact == ContactTypeEnum.NUMBER.getField() && lead.contactLookupKey != null) {
                                    try {
                                        val uri = Uri.withAppendedPath(
                                            ContactsContract.Contacts.CONTENT_LOOKUP_URI,
                                            lead.contactLookupKey
                                        )
                                        uriHandler.openUri(uri.toString())
                                    } catch (e: Exception) {
                                        Toast.makeText(
                                            context,
                                            "Could not open contact",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                } else if (lead.contact == ContactTypeEnum.SOCIAL.getField() && lead.instagramUrl != null && lead.instagramUrl!!.isNotBlank()) {
                                    uriHandler.openUri(lead.instagramUrl!!)
                                } else {
                                    Toast.makeText(
                                        context,
                                        "No contact found",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        })
                }
            }
        }
    }
}

@Composable
fun rememberLeadTimelineEvents(
    lead: Lead,
    allSessions: List<AbstractSession> = emptyList(),
    allSets: List<SingleSet> = emptyList(),
    allDates: List<Date> = emptyList(),
    allPings: List<Ping> = emptyList(),
    allSentPings: List<SentPing> = emptyList(),
    allPinPoints: List<PinPoint> = emptyList(),
    enrichedRecordingReviews: List<EnrichedRecordingReview> = emptyList()
): List<LeadTimelineEvent> {
    return remember(
        lead, allSessions, allSets, allDates, allPings, allSentPings, allPinPoints,
        enrichedRecordingReviews
    ) {
        LeadFilterService.buildLeadTimelineEvents(
            lead,
            allSessions,
            allSets,
            allDates,
            allPings,
            allSentPings,
            allPinPoints,
            enrichedRecordingReviews
        )
    }
}

@Composable
fun getLeadAlertColor(lead: Lead): Color {
    val daysDifference = getLeadDaysFromNow(lead)
    if (lead.insertTime.isEmpty()) {
        return AlertHigh
    }
    if (daysDifference > 7) {
        return AlertHigh
    }
    if (daysDifference > 4) {
        return AlertMid
    }
    return AlertLow
}

@Composable
private fun getLeadDaysFromNow(lead: Lead): Long {
    if (lead.insertTime.isEmpty()) {
        return 0L
    }
    return getDaysFromNow(lead.insertTime)
}

@Composable
fun getDaysFromNow(
    date: String
): Long {
    val formattedTime = FormatService.parseDate(date.substring(0, 16) + "Z")
    val daysDifference = ChronoUnit.DAYS.between(formattedTime, OffsetDateTime.now())
    return daysDifference
}