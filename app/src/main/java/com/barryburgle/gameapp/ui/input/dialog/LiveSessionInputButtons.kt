package com.barryburgle.gameapp.ui.input.dialog

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.PersonAddAlt1
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timelapse
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.barryburgle.gameapp.R
import com.barryburgle.gameapp.event.GameEvent
import com.barryburgle.gameapp.model.recording.RecordingState
import com.barryburgle.gameapp.model.recording.RecordingStateEnum
import com.barryburgle.gameapp.ui.input.CounterColumn
import com.barryburgle.gameapp.ui.input.card.DeleteConfirmationDialog
import com.barryburgle.gameapp.ui.utilities.selection.MultiChoiceButton
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class LiveSessionButtonAction {
    PULL_O_CLOCK,
    ROLL_DICE,
    RECORD,
    ADD_LEAD
}

@Composable
fun LiveSessionInputButtons(
    onSetsChange: (Int) -> Unit,
    onConvosChange: (Int, Boolean) -> Unit,
    onContactsChange: (Int, Boolean) -> Unit,
    setsCount: Int,
    convosCount: Int,
    contactsCount: Int,
    liveSessionShareEnabled: Boolean,
    copyReportOnClipboard: Boolean,
    onEvent: (GameEvent) -> Unit,
    pullOClockReminderInterval: Int,
    recordingState: RecordingState = RecordingState(),
    showRecordingButtons: Boolean = true,
    liveSessionShakeDiceEnabled: Boolean = false,
    onRollDice: () -> Unit = {},
    onAddLead: () -> Unit = {},
    onTapRecordingStart: () -> Unit = {},
    onTapRecordingStop: () -> Unit = {},
    onTapRecordingDiscard: (String) -> Unit = {}
) {
    // TODO: integrate this in session dialog: it works but only on the backend, leaving stale unchanged values on the dialog
    val localContext = LocalContext.current
    val clipboardManager: ClipboardManager = LocalClipboardManager.current
    var pendingDiscarding by remember { mutableStateOf<String?>(null) }
    pendingDiscarding?.let { fileName ->
        DeleteConfirmationDialog(
            "Recording",
            "Do you want to discard the ongoing recording?",
            onConfirmRequest = {
                onTapRecordingDiscard(recordingState.activeFilePath.orEmpty())
                Toast.makeText(
                    localContext,
                    "Record discarded",
                    Toast.LENGTH_SHORT
                )
                    .show()
                pendingDiscarding = null
            },
            onDismissRequest = { pendingDiscarding = null }
        )
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val plusButtonSecondImageVector =
                if (recordingState.stopRecordingOnNewEntryEnable && recordingState.state == RecordingStateEnum.RECORDING) Icons.Default.Stop else null
            CounterColumn(
                count = setsCount.toString(),
                label = if (setsCount != 1) "Sets" else "Set",
                iconRes = R.drawable.set_action,
                plusButtonSecondImageVector = plusButtonSecondImageVector,
                onIncrement = {
                    onSetsChange(setsCount + 1)
                    shareEvent(
                        liveSessionShareEnabled,
                        copyReportOnClipboard,
                        "set",
                        "\uD83C\uDFC3",
                        localContext,
                        clipboardManager
                    )
                },
                onDecrement = { onSetsChange(setsCount - 1) }
            )
            CounterColumn(
                count = convosCount.toString(),
                label = if (convosCount != 1) "Conversations" else "Conversation",
                iconRes = R.drawable.conversation_action,
                plusButtonSecondImageVector = plusButtonSecondImageVector,
                onIncrement = {
                    onConvosChange(convosCount + 1, true)
                    shareEvent(
                        liveSessionShareEnabled,
                        copyReportOnClipboard,
                        "conversation",
                        "\uD83D\uDCAC",
                        localContext,
                        clipboardManager
                    )
                },
                onDecrement = { onConvosChange(convosCount - 1, false) }
            )
            CounterColumn(
                count = contactsCount.toString(),
                label = if (contactsCount != 1) "Contacts" else "Contact",
                iconRes = R.drawable.contact_action,
                plusButtonSecondImageVector = plusButtonSecondImageVector,
                onIncrement = {
                    onContactsChange(contactsCount + 1, true)
                    shareEvent(
                        liveSessionShareEnabled,
                        copyReportOnClipboard,
                        "contact",
                        "\uD83D\uDCF2",
                        localContext,
                        clipboardManager
                    )
                },
                onDecrement = { onContactsChange(contactsCount - 1, false) }
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        val isRecording = recordingState.state == RecordingStateEnum.RECORDING
        val actions: List<LiveSessionButtonAction> = buildList {
            add(LiveSessionButtonAction.PULL_O_CLOCK)
            if (!liveSessionShakeDiceEnabled) {
                add(LiveSessionButtonAction.ROLL_DICE)
            }
            if (showRecordingButtons) {
                add(LiveSessionButtonAction.RECORD)
            }
            add(LiveSessionButtonAction.ADD_LEAD)
        }
        val selectedOptions: SnapshotStateList<Boolean> = remember(actions) {
            mutableStateListOf<Boolean>().apply {
                repeat(actions.size) { add(false) }
            }
        }
        val coroutineScope = rememberCoroutineScope()
        val icons: List<ImageVector?> = actions.map { action ->
            when (action) {
                LiveSessionButtonAction.PULL_O_CLOCK -> Icons.Default.Timelapse
                LiveSessionButtonAction.ROLL_DICE -> Icons.Default.Casino
                LiveSessionButtonAction.RECORD ->
                    if (isRecording) Icons.Default.Stop else Icons.Default.FiberManualRecord
                LiveSessionButtonAction.ADD_LEAD -> Icons.Default.PersonAddAlt1
            }
        }
        val secondaryIcons: List<ImageVector?> = actions.map { action ->
            if (action == LiveSessionButtonAction.ADD_LEAD && isRecording) Icons.Default.Stop else null
        }
        val texts = actions.map { action ->
            when (action) {
                LiveSessionButtonAction.PULL_O_CLOCK -> "Pull\nO'Clock"
                LiveSessionButtonAction.ROLL_DICE -> "Daygame\nDice"
                LiveSessionButtonAction.RECORD -> if (isRecording) "Stop" else "Record"
                LiveSessionButtonAction.ADD_LEAD ->
                    if (isRecording) "Stop rec and add lead" else "Add a\nLead"
            }
        }
        val contentDescriptions = actions.map { action ->
            when (action) {
                LiveSessionButtonAction.PULL_O_CLOCK -> "Pull O'Clock"
                LiveSessionButtonAction.ROLL_DICE -> "Roll Daygame Dice"
                LiveSessionButtonAction.RECORD ->
                    if (isRecording) "Stop recording" else "Record a set"
                LiveSessionButtonAction.ADD_LEAD ->
                    if (isRecording) "Stop recording and add lead" else "Add Lead to Live Session"
            }
        }
        val contentColors: List<Color?> = actions.map { action ->
            when (action) {
                LiveSessionButtonAction.RECORD -> MaterialTheme.colorScheme.error
                LiveSessionButtonAction.ADD_LEAD ->
                    if (isRecording) MaterialTheme.colorScheme.error else null
                else -> null
            }
        }
        val secondaryContentColors: List<Color?> = actions.map { action ->
            if (action == LiveSessionButtonAction.ADD_LEAD && isRecording) {
                MaterialTheme.colorScheme.error
            } else {
                null
            }
        }
        MultiChoiceButton(
            icons = icons,
            texts = texts,
            contentDescriptions = contentDescriptions,
            modifier = Modifier,
            selectedOptions = selectedOptions,
            onCheckedChange = { index ->
                when (actions.getOrNull(index)) {
                    LiveSessionButtonAction.PULL_O_CLOCK -> {
                        onEvent(GameEvent.SchedulePullOClockReminder(pullOClockReminderInterval))
                        Toast.makeText(localContext, "Pull reminder set", Toast.LENGTH_SHORT)
                            .show()
                    }
                    LiveSessionButtonAction.ROLL_DICE -> onRollDice()
                    LiveSessionButtonAction.RECORD -> {
                        if (isRecording) {
                            onTapRecordingStop()
                            Toast.makeText(localContext, "Recording stopped", Toast.LENGTH_SHORT)
                                .show()
                        } else {
                            onTapRecordingStart()
                            Toast.makeText(localContext, "Recording started", Toast.LENGTH_SHORT)
                                .show()
                            if (recordingState.triggerPullOClockWithRecordingsEnable) {
                                Toast.makeText(
                                    localContext,
                                    "Pull reminder set",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                    LiveSessionButtonAction.ADD_LEAD -> {
                        if (isRecording) {
                            onTapRecordingStop()
                            Toast.makeText(localContext, "Recording stopped", Toast.LENGTH_SHORT)
                                .show()
                        }
                        onAddLead()
                    }
                    null -> {}
                }
                coroutineScope.launch {
                    delay(180)
                    if (index in selectedOptions.indices) {
                        selectedOptions[index] = false
                    }
                }
            },
            fillMaxWidthFraction = 1f,
            showTextWithIcon = true,
            contentColors = contentColors,
            secondaryIcons = secondaryIcons,
            secondaryContentColors = secondaryContentColors,
            animateContentScale = false,
            onLongClick = { index ->
                if (actions.getOrNull(index) == LiveSessionButtonAction.RECORD) {
                    pendingDiscarding = recordingState.activeFilePath ?: ""
                }
            }
        )
    }
}

fun shareEvent(
    liveSessionShareEnabled: Boolean,
    copyReportOnClipboard: Boolean,
    eventType: String,
    eventEmoji: String,
    localContext: Context,
    clipboardManager: ClipboardManager
) {
    if (liveSessionShareEnabled) {
        val eventReport = "%s New %s done!".format(eventEmoji, eventType)
        if (copyReportOnClipboard) {
            clipboardManager.setText(
                AnnotatedString(
                    eventReport
                )
            )
            Toast.makeText(
                localContext,
                "Event copied",
                Toast.LENGTH_SHORT
            ).show()
        }
        val sendIntent: Intent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(
                Intent.EXTRA_TEXT,
                eventReport
            )
            type = "text/plain"
        }
        val shareIntent = Intent.createChooser(
            sendIntent,
            "Share report"
        )
        shareIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        localContext.startActivity(shareIntent)
    }
}
