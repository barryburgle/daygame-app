package com.barryburgle.gameapp.ui.input.card.body

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.barryburgle.gameapp.R
import com.barryburgle.gameapp.event.GameEvent
import com.barryburgle.gameapp.model.enums.SetSortType
import com.barryburgle.gameapp.model.recording.RecordingState
import com.barryburgle.gameapp.model.set.SingleSet
import com.barryburgle.gameapp.ui.input.EventRecording
import com.barryburgle.gameapp.ui.utilities.RecordingsView
import com.barryburgle.gameapp.ui.utilities.animation.AnimatedStaggeredItem
import com.barryburgle.gameapp.ui.utilities.button.TweetLinkButton
import com.barryburgle.gameapp.ui.utilities.quantifier.DescribedIcon
import com.barryburgle.gameapp.ui.utilities.quantifier.DescribedQuantifier

@Composable
fun SetBody(
    set: SingleSet,
    descriptionFontSize: TextUnit,
    perfFontSize: TextUnit,
    onEvent: (GameEvent) -> Unit,
    recordingState: RecordingState = RecordingState(),
    recordings: List<EventRecording> = emptyList(),
    recordingsEnabled: Boolean = false
) {
    Row(
        modifier = Modifier
            .padding(5.dp)
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        AnimatedStaggeredItem(index = 0) {
            DescribedIcon(
                SetSortType.CONVERSATION.getField(),
                SetSortType.NO_CONVERSATION.getField(),
                descriptionFontSize,
                R.drawable.chat_w,
                set.conversation
            )
        }
        AnimatedStaggeredItem(index = 1) {
            DescribedIcon(
                SetSortType.CONTACT.getField(),
                SetSortType.NO_CONTACT.getField(),
                descriptionFontSize,
                R.drawable.contact_w,
                set.contact
            )
        }
        AnimatedStaggeredItem(index = 2) {
            DescribedIcon(
                SetSortType.INSTANT_DATE.getField(),
                SetSortType.NO_INSTANT_DATE.getField(),
                descriptionFontSize,
                R.drawable.idate_w,
                set.instantDate
            )
        }
        AnimatedStaggeredItem(index = 3) {
            DescribedIcon(
                SetSortType.RECORDED.getField(),
                SetSortType.NOT_RECORDED.getField(),
                descriptionFontSize,
                R.drawable.microphone_w,
                set.recorded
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
        AnimatedStaggeredItem(index = 4) {
            DescribedQuantifier(
                quantity = "${set.location}",
                quantityFontSize = perfFontSize,
                description = "Location",
                descriptionFontSize = descriptionFontSize
            )
        }
        AnimatedStaggeredItem(index = 5) {
            TweetLinkButton(set.tweetUrl)
        }
    }
    if (recordings.isNotEmpty()) {
        Spacer(modifier = Modifier.height(12.dp))
        AnimatedStaggeredItem(index = 8) {
            RecordingsView(
                recordingState = recordingState,
                recordings = recordings,
                recordingsEnabled = recordingsEnabled,
                onTapPlaybackPlay = { onEvent(GameEvent.TapPlaybackPlay(it)) },
                onTapPlaybackPause = { onEvent(GameEvent.TapPlaybackPause) },
                onTapRecordingDelete = { onEvent(GameEvent.TapRecordingDelete(it)) },
                onSetPlaybackPosition = { onEvent(GameEvent.SetPlaybackPosition(it)) }
            )
        }
    }
}