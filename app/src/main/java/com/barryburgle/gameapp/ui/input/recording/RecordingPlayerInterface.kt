package com.barryburgle.gameapp.ui.input.recording

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.barryburgle.gameapp.service.recording.RecordingNoteMarker
import com.barryburgle.gameapp.ui.utilities.text.title.MediumTitleText

@Composable
fun RecordingPlayerInterface(
    togglePlayPause: () -> Unit,
    triggerTakeNote: () -> Unit,
    sliderOnValueChange: (Float) -> Unit,
    sliderOnValueChangeFinished: () -> Unit,
    seekToMs: (Int) -> Unit,
    currentPositionMs: Int,
    effectiveDurationMs: Int,
    animatedProgress: Float,
    isThisPlaying: Boolean,
    dateTimeText: String,
    modifier: Modifier = Modifier,
    markers: List<RecordingNoteMarker> = emptyList(),
    onMarkerClick: (RecordingNoteMarker) -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(5.dp)
    ) {
        WavyProgressSlider(
            value = animatedProgress,
            onValueChange = sliderOnValueChange,
            onValueChangeFinished = sliderOnValueChangeFinished,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            currentMs = currentPositionMs,
            totalDurationMs = effectiveDurationMs,
            markers = markers,
            onMarkerClick = onMarkerClick
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 10.dp, bottom = 8.dp, top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                MediumTitleText(
                    text = dateTimeText, black = true
                )
                Spacer(modifier = Modifier.height(6.dp))
                RecordingPlayerButtons(
                    togglePlayPause, triggerTakeNote, seekToMs, currentPositionMs, isThisPlaying
                )
            }
        }
    }
}
