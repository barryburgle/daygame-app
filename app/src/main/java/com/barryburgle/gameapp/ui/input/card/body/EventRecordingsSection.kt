package com.barryburgle.gameapp.ui.input.card.body

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.barryburgle.gameapp.event.GameEvent
import com.barryburgle.gameapp.event.RecordingReviewEvent
import com.barryburgle.gameapp.model.recording.RecordingState
import com.barryburgle.gameapp.ui.input.EventRecording
import com.barryburgle.gameapp.ui.input.dialog.text.WavyPlaceholder
import com.barryburgle.gameapp.ui.utilities.RecordingsView

enum class LegacyRecordingSearchStatus {
    DISABLED,
    SEARCHING,
    NOT_FOUND,
    FOUND
}

@Composable
fun EventRecordingsSection(
    legacySearchStatus: LegacyRecordingSearchStatus,
    recordingState: RecordingState,
    recordings: List<EventRecording>,
    recordingsEnabled: Boolean,
    onEvent: (GameEvent) -> Unit,
    showWhenEmpty: Boolean = false,
    eventType: String = "set",
    eventId: Long? = null,
    recordingDate: String = ""
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(0.85f)
        ) {
            if (legacySearchStatus == LegacyRecordingSearchStatus.SEARCHING) {
                Spacer(modifier = Modifier.height(12.dp))
                WavyPlaceholder("Searching for any legacy recording...")
            }
        }
    }
    val visibleRecordings = if (recordingsEnabled) {
        recordings
    } else {
        recordings.filter { it.isLegacy }
    }
    val showRecordings = visibleRecordings.isNotEmpty() ||
            (showWhenEmpty && legacySearchStatus == LegacyRecordingSearchStatus.DISABLED && recordingsEnabled)
    if (showRecordings) {
        Spacer(modifier = Modifier.height(12.dp))
        RecordingsView(
            recordingState = recordingState,
            recordings = visibleRecordings,
            recordingsEnabled = true,
            onTapPlaybackPause = { onEvent(GameEvent.TapPlaybackPause) },
            onTapRecordingDelete = { onEvent(GameEvent.TapRecordingDelete(it)) },
            onOpenReview = { rec ->
                onEvent(
                    RecordingReviewEvent.OpenRecordingReviewPlayer(
                        eventType = eventType,
                        eventId = eventId,
                        recordingPath = rec.filePath,
                        recordingDate = recordingDate
                    )
                )
            }
        )
    }
}