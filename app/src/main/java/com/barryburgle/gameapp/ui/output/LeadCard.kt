package com.barryburgle.gameapp.ui.output

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.barryburgle.gameapp.model.date.Date
import com.barryburgle.gameapp.model.enums.CountryEnum
import com.barryburgle.gameapp.model.lead.Lead
import com.barryburgle.gameapp.model.ping.Ping
import com.barryburgle.gameapp.model.ping.SentPing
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
import com.barryburgle.gameapp.ui.utilities.text.body.LittleBodyText
import com.barryburgle.gameapp.ui.utilities.text.title.MediumTitleText
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit

@Composable
fun LeadCard(
    lead: Lead,
    events: List<LeadTimelineEvent> = emptyList(),
    onEditClick: () -> Unit,
    shortCut: Boolean = false
) {
    var showLeadHistoryDialog by remember { mutableStateOf(false) }
    if (showLeadHistoryDialog) {
        LeadHistoryDialog(
            lead = lead,
            events = events,
            onDismissRequest = {
                showLeadHistoryDialog = false
            },
        )
    }
    val cardColor = MaterialTheme.colorScheme.surface
    var displayName = lead.name
    if (displayName.isNotBlank()) {
        var height = 120.dp
        if (shortCut) {
            height = 40.dp
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .shadow(
                    elevation = 10.dp, shape = MaterialTheme.shapes.large
                )
                .clickable {
                    showLeadHistoryDialog = true
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = cardColor, shape = RoundedCornerShape(5.dp)
                    )
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val daysDifference = getLeadDaysFromNow(lead)
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(8.dp)
                        .background(
                            brush = VerticalProgressBarBrush(
                                getLeadAlertColor(
                                    lead
                                )
                            ), shape = RoundedCornerShape(4.dp)
                        )
                ) {}
                Spacer(modifier = Modifier.width(8.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.Top,
                    horizontalAlignment = Alignment.Start
                ) {
                    if (!shortCut) {
                        MediumTitleText(lead.getLeadTitle())
                        Spacer(modifier = Modifier.height(5.dp))
                        if (lead.age != 0L) {
                            LittleBodyText("${lead.age} years old")
                        }
                        Spacer(modifier = Modifier.height(5.dp))
                        if (lead.nationality.isNotBlank()) {
                            LittleBodyText(CountryEnum.getCountryNameByAlpha3(lead.nationality))
                        }
                        Spacer(modifier = Modifier.height(5.dp))
                        if (lead.insertTime.isNotEmpty()) {
                            val halfSentence =
                                if (daysDifference == 0L) "today" else "${daysDifference} days ago"
                            LittleBodyText("Met ${halfSentence}")
                        }
                    } else {
                        val shortLeadTitle =
                            displayName.take(6) + "... " + CountryEnum.getFlagByAlpha3(lead.nationality) + " " + lead.age.toString()
                        LittleBodyText(shortLeadTitle)
                    }
                }
                if (!shortCut) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        IconShadowButton(
                            onClick = {
                                onEditClick()
                            }, imageVector = Icons.Default.Edit, contentDescription = "Edit"
                        )
                        Spacer(modifier = Modifier.height(5.dp))
                        LeadContactButtonIcon(lead)
                    }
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
    // TODO: color and leadName date should not come from insert time but from session date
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