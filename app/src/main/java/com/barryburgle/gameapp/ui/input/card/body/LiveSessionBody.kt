package com.barryburgle.gameapp.ui.input.card.body

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.barryburgle.gameapp.event.GameEvent
import com.barryburgle.gameapp.model.enums.EventTypeEnum
import com.barryburgle.gameapp.model.lead.Lead
import com.barryburgle.gameapp.model.recording.RecordingState
import com.barryburgle.gameapp.model.recording.RecordingStateEnum
import com.barryburgle.gameapp.model.session.AbstractSession
import com.barryburgle.gameapp.model.session.PinPoint
import com.barryburgle.gameapp.service.AbstractSessionService
import com.barryburgle.gameapp.service.FormatService
import com.barryburgle.gameapp.ui.input.EventRecording
import com.barryburgle.gameapp.ui.input.ShakeToRollDice
import com.barryburgle.gameapp.ui.input.rememberDiceRollState
import com.barryburgle.gameapp.ui.input.dialog.LiveSessionInputButtons
import com.barryburgle.gameapp.ui.input.dialog.text.WavyPlaceholder
import com.barryburgle.gameapp.ui.utilities.quantifier.DescribedQuantifier
import com.barryburgle.gameapp.ui.utilities.timeline.Timeline

@Composable
fun LiveSessionBody(
    sessionTime: Long,
    descriptionFontSize: TextUnit,
    perfFontSize: TextUnit,
    onEvent: (GameEvent) -> Unit,
    abstractSession: AbstractSession,
    liveSessionLeads: Int,
    liveSessionShareEnabled: Boolean,
    copyReportOnClipboard: Boolean,
    recordingState: RecordingState = RecordingState(),
    recordings: List<EventRecording> = emptyList(),
    recordingsEnabled: Boolean = false,
    legacySearchStatus: LegacyRecordingSearchStatus = LegacyRecordingSearchStatus.DISABLED,
    pinPoints: List<PinPoint>,
    leads: List<Lead>,
    pullOClockReminderInterval: Int,
    onMapClick: (() -> Unit)? = null,
    onAddLead: () -> Unit = {},
    liveSessionShakeDiceEnabled: Boolean = false
) {
    val diceRollState = rememberDiceRollState()
    ShakeToRollDice(enabled = liveSessionShakeDiceEnabled, state = diceRollState)
    var setsCount = abstractSession.sets + liveSessionLeads
    var convosCount = abstractSession.convos + liveSessionLeads
    var contactsCount = abstractSession.contacts + liveSessionLeads
    LiveSessionInputButtons(
        setsCount = setsCount,
        convosCount = convosCount,
        contactsCount = contactsCount,
        onSetsChange = { newVal ->
            onEvent(GameEvent.SetSetsLive(abstractSession, newVal))
        },
        onConvosChange = { newVal, isIncreasing ->
            onEvent(GameEvent.SetConvosLive(abstractSession, newVal, isIncreasing))
        },
        onContactsChange = { newVal, isIncreasing ->
            onEvent(GameEvent.SetContactsLive(abstractSession, newVal, isIncreasing))
        },
        liveSessionShareEnabled = liveSessionShareEnabled,
        copyReportOnClipboard = copyReportOnClipboard,
        onEvent = onEvent,
        pullOClockReminderInterval = pullOClockReminderInterval,
        recordingState = recordingState,
        showRecordingButtons = recordingsEnabled,
        liveSessionShakeDiceEnabled = liveSessionShakeDiceEnabled,
        onRollDice = { diceRollState.roll() },
        onAddLead = onAddLead,
        onTapRecordingStart = {
            onEvent(GameEvent.TapRecordingStart(abstractSession.id!!, pullOClockReminderInterval))
        },
        onTapRecordingStop = { onEvent(GameEvent.TapRecordingStop) },
        onTapRecordingDiscard = { onEvent(GameEvent.TapRecordingDiscard(it)) },
    )
    val isRecording = recordingState.state == RecordingStateEnum.RECORDING
    if (isRecording || liveSessionShakeDiceEnabled) {
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            WavyPlaceholder(
                text = if (isRecording) {
                    "Long press the stop button to discard recording"
                } else {
                    "Shake your phone to roll the Daygame Dice"
                }
            )
        }
    }
    Spacer(modifier = Modifier.height(12.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        DescribedQuantifier(
            quantity = FormatService.getPerc(
                AbstractSessionService.computeConvoRatio(
                    convosCount,
                    setsCount
                )
            ),
            quantityFontSize = perfFontSize,
            description = "Conversation\nRatio",
            descriptionFontSize = descriptionFontSize
        )
        DescribedQuantifier(
            quantity = FormatService.getPerc(
                AbstractSessionService.computeContactRatio(
                    contactsCount,
                    setsCount
                )
            ),
            quantityFontSize = perfFontSize,
            description = "Contact\nRatio",
            descriptionFontSize = descriptionFontSize
        )
        DescribedQuantifier(
            quantity = "${
                AbstractSessionService.computeIndex(
                    setsCount,
                    convosCount,
                    contactsCount,
                    sessionTime
                )
            }",
            quantityFontSize = perfFontSize,
            description = "Index",
            descriptionFontSize = descriptionFontSize
        )
        DescribedQuantifier(
            quantity = "${
                AbstractSessionService.computeApproachTime(
                    sessionTime,
                    setsCount
                )
            }",
            quantityFontSize = perfFontSize,
            description = "Minutes\nper set",
            descriptionFontSize = descriptionFontSize
        )
    }
    if (pinPoints.isNotEmpty()) {
        Spacer(modifier = Modifier.height(12.dp))
        Timeline(
            abstractSession,
            pinPoints,
            sessionTime,
            leads,
            onEvent,
            modifier = Modifier.fillMaxWidth(),
            onMapClick = onMapClick
        )
    }
    EventRecordingsSection(
        legacySearchStatus = legacySearchStatus,
        recordingState = recordingState,
        recordings = recordings,
        recordingsEnabled = recordingsEnabled,
        onEvent = onEvent,
        showWhenEmpty = true,
        eventType = EventTypeEnum.SESSION.getField(),
        eventId = abstractSession.id,
        recordingDate = abstractSession.startHour
    )
}