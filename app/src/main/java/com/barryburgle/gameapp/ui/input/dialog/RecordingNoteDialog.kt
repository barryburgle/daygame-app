package com.barryburgle.gameapp.ui.input.dialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.barryburgle.gameapp.model.enums.RecordingReviewNoteTypeEnum
import com.barryburgle.gameapp.ui.input.dialog.text.WavyTextComponent
import com.barryburgle.gameapp.ui.tool.ScrollableSelector
import com.barryburgle.gameapp.ui.utilities.dialog.FlowDialog
import com.barryburgle.gameapp.ui.utilities.text.title.LargeTitleText
import com.barryburgle.gameapp.ui.utilities.text.title.SmallTitleText

@Composable
fun RecordingNoteDialog(
    positionMs: Int, onDismiss: () -> Unit, onSave: (isPositive: Boolean, noteText: String) -> Unit
) {
    var isPositive by remember { mutableStateOf(true) }
    var noteText by remember { mutableStateOf("") }
    val inferredMinute = (positionMs / 60_000).coerceAtLeast(0)

    FlowDialog(
        title = {
        Column {
            LargeTitleText(text = "New review point", true)
            SmallTitleText(text = "At minute $inferredMinute")
        }
    }, onConfirm = {
        onSave(isPositive, noteText)
    }, onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 70.dp, bottom = 70.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ScrollableSelector(
                    values = RecordingReviewNoteTypeEnum.entries,
                    selected = if (isPositive) RecordingReviewNoteTypeEnum.POSITIVE else RecordingReviewNoteTypeEnum.NEGATIVE
                ) { sortType ->
                    if (RecordingReviewNoteTypeEnum.POSITIVE == sortType) isPositive =
                        true else isPositive = false
                }
            }
            var placeholderDesc = if (isPositive) "went well ✅" else "could be improved ❌"
            WavyTextComponent(
                value = noteText,
                placeholder = "note about what $placeholderDesc",
                singleLine = false,
                disableDelete = false,
                onValueChange = {
                    noteText = it
                })
        }
    }
}