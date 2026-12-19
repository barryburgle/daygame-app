package com.barryburgle.gameapp.ui.tool

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.barryburgle.gameapp.dao.setting.SettingDao
import com.barryburgle.gameapp.event.ToolEvent
import com.barryburgle.gameapp.model.enums.AudioPlaybackEffectIntensityEnum
import com.barryburgle.gameapp.model.enums.AudioRecordingQualityEnum
import com.barryburgle.gameapp.model.recording.RecordingStateEnum
import com.barryburgle.gameapp.service.recording.RecordingService
import com.barryburgle.gameapp.ui.input.dialog.text.WavyPlaceholder
import com.barryburgle.gameapp.ui.tool.dialog.ConfirmButton
import com.barryburgle.gameapp.ui.tool.dialog.DismissButton
import com.barryburgle.gameapp.ui.tool.state.ToolsState
import com.barryburgle.gameapp.ui.utilities.BasicAnimatedVisibility
import com.barryburgle.gameapp.ui.utilities.FolderPickerTextbox
import com.barryburgle.gameapp.ui.utilities.setting.SliderSetting
import com.barryburgle.gameapp.ui.utilities.setting.SwitchSetting
import com.barryburgle.gameapp.ui.utilities.text.body.LittleBodyText
import com.barryburgle.gameapp.ui.utilities.text.title.LargeTitleText
import com.barryburgle.gameapp.ui.utilities.text.title.SmallTitleText

@ExperimentalMaterial3Api
@Composable
fun RecordingsCard(
    state: ToolsState,
    modifier: Modifier,
    folderPicker: (onFolderPicked: (String) -> Unit) -> Unit,
    onLegacyRecordingsFolderPicked: (String) -> Unit = {},
    onEvent: (ToolEvent) -> Unit
) {
    val localContext = LocalContext.current.applicationContext
    // check if permission was accepted
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            onEvent(ToolEvent.SwitchRecordingsEnabled)
        } else {
            // Android auto-denies after two refusals, so the dialog stops appearing: without this
            // the switch would look like it does nothing at all
            Toast.makeText(
                localContext,
                "Microphone permission needed, enable it in app settings",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // using remember: RecordingsCard re-runs from the top every time something on screen changes
    // If we just said var typedFolder = state.recordingsFolder, every re-run would create a
    // brand-new variable and your half-typed text would be wiped constantly. remember fixes that:
    // the first time, it runs the lambda and stores the result; on every re-run it skips the lambda
    // and hands back the stored value
    // mutableStateOf wraps a value in an observable box Compose watches reads and writes to it:
    // when the text field writes a new value into the box, Compose knows exactly which parts of the
    // UI read that box and redraws just those
    var typedRecordingsFolder by remember(state.recordingsFolder) { mutableStateOf(state.recordingsFolder) }
    var typedLegacyRecordingsFolder by remember(state.legacyRecordingsFolder) { mutableStateOf(state.legacyRecordingsFolder) }
    var moveAllRecordingsShowConfirmation by remember { mutableStateOf(false) }
    var resetLegacyRecordingsFolderShowConfirmation by remember { mutableStateOf(false) }
    val hasChange = typedRecordingsFolder != state.recordingsFolder

    // show path change confirmation, warn user about recording files about to be moved
    if (moveAllRecordingsShowConfirmation) {
        // number of existing recordings
        val movingCount = RecordingService.listRecordings(state.recordingsFolder)
            .count { RecordingService.isAppRecording(it) }
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.shadow(elevation = 10.dp),
            onDismissRequest = { moveAllRecordingsShowConfirmation = false },
            title = { LargeTitleText(text = "Move all recordings") },
            text = {
                LittleBodyText(
                    "Do you really want to move ${if (movingCount == 1) "" else "all the"} $movingCount recording${if (movingCount == 1) "" else "s"} to ${typedRecordingsFolder.ifBlank { SettingDao.DEFAULT_RECORDINGS_FOLDER }} folder?"
                )
            },
            confirmButton = {
                ConfirmButton {
                    onEvent(ToolEvent.SetRecordingsFolder(typedRecordingsFolder))
                    moveAllRecordingsShowConfirmation = false
                }
            },
            dismissButton = {
                DismissButton { moveAllRecordingsShowConfirmation = false }
            })
    }

    if (resetLegacyRecordingsFolderShowConfirmation) {
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.shadow(elevation = 10.dp),
            onDismissRequest = { resetLegacyRecordingsFolderShowConfirmation = false },
            title = { LargeTitleText(text = "Reset legacy recordings folder path") },
            text = {
                LittleBodyText(
                    "Do you really want to reset the legacy recordings folder path to /storage/emulated/0/${SettingDao.DEFAULT_LEGACY_RECORDINGS_FOLDER}?"
                )
            },
            confirmButton = {
                ConfirmButton {
                    onEvent(ToolEvent.ResetLegacyRecordingsFolder)
                    resetLegacyRecordingsFolderShowConfirmation = false
                }
            },
            dismissButton = {
                DismissButton { resetLegacyRecordingsFolderShowConfirmation = false }
            })
    }

    GenericSettingsCard("Recordings", modifier) {
        SwitchSetting(
            "Sync legacy recordings folder (beta)",
            state.syncLegacyRecordings,
            description = "Enable to choose a folder where you already have sets & dates recordings. Those recordings will be shown under the events as if they were recorded with the app"
        ) {
            onEvent(ToolEvent.SwitchSyncLegacyRecordingsFolder)
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (state.syncLegacyRecordings) {
            SmallTitleText("Legacy recordings folder:")
            Spacer(modifier = Modifier.height(8.dp))
            FolderPickerTextbox(
                value = typedLegacyRecordingsFolder,
                placeholder = "legacy recordings folder",
                folderPicker = folderPicker,
                firstCustomActionIcon = Icons.Default.RestartAlt,
                firstCustomAction = {
                    resetLegacyRecordingsFolderShowConfirmation = true
                },
                onValueChange = { onEvent(ToolEvent.SetLegacyRecordingsFolder(it)) },
                onFolderPicked = onLegacyRecordingsFolderPicked
            )
            Spacer(modifier = Modifier.height(8.dp))
            val foundLegacyRecordings =
                RecordingService.countLegacyRecordings(
                    localContext,
                    state.legacyRecordingsFolder
                )
            LittleBodyText("Found $foundLegacyRecordings legacy recordings in ${state.legacyRecordingsFolder}")
            Spacer(modifier = Modifier.height(8.dp))
            RecordingService.countLegacyEventsWithRecordings(
                localContext,
                state.legacyRecordingsFolder
            )?.let { matchedEvents ->
                LittleBodyText("Matching $matchedEvents events with legacy recordings")
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onEvent(ToolEvent.SwitchShowLegacyRecordingsWarning) },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = if (state.showLegacyRecordingsWarning) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                        contentDescription = "legacy recordings warning",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.height(50.dp)
                    )
                }
                LittleBodyText(
                    "⚠ Know more about the legacy recordings folder",
                    color = MaterialTheme.colorScheme.error
                )
            }
            BasicAnimatedVisibility(
                visibilityFlag = state.showLegacyRecordingsWarning,
            ) {
                LittleBodyText(
                    text = "In some cases, your legacy recording might be living in some unaccessible storage for Daygame app. Therefore, when selecting a folder you will not see recordings detected. To sync up your legacy recording with your events, you must then move all your legacy recording in a separate folder such as downloads, recordings, or a new folder you created on your device."
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            LittleBodyText("The app will scan the legacy recordings folder for sets & dates recordings while scrolling the events in the home screen. The complete path of the legacy recordings folder currently is: /storage/emulated/0/${state.legacyRecordingsFolder}")
            Spacer(modifier = Modifier.height(8.dp))
        }
        SwitchSetting(
            "Live Session recordings",
            state.recordingsEnabled,
            description = "Record sets during a Live Session and play it back from session cards"
        ) {
            if (state.recordingsEnabled) {
                if (RecordingService.state.value.state != RecordingStateEnum.IDLE) {
                    Toast.makeText(localContext, "Stop the recording first", Toast.LENGTH_SHORT)
                        .show()
                } else {
                    onEvent(ToolEvent.SwitchRecordingsEnabled)
                }
            } else if (ContextCompat.checkSelfPermission(
                    localContext, Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
            ) {
                onEvent(ToolEvent.SwitchRecordingsEnabled)
            } else {
                // enabling the feature is what asks for the mic, so the request arrives with context
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        SwitchSetting(
            "Noise suppression",
            state.noiseSuppressionEnabled,
            description = "Reduce background noise during playback. The original recording file is never modified"
        ) {
            onEvent(ToolEvent.SwitchNoiseSuppressionEnabled)
        }
        Spacer(modifier = Modifier.height(8.dp))
        SliderSetting(
            "Noise suppression intensity",
            "How strongly background noise is reduced during playback",
            state.noiseSuppressionIntensity,
            AudioPlaybackEffectIntensityEnum.getRange(),
            labels = AudioPlaybackEffectIntensityEnum.getLabels()
        ) {
            onEvent(ToolEvent.SetNoiseSuppressionIntensity(it))
        }
        Spacer(modifier = Modifier.height(8.dp))
        SwitchSetting(
            "Audio compression",
            state.audioCompressionEnabled,
            description = "Even out loudness during playback by compressing the dynamic range. The original recording file is never modified"
        ) {
            onEvent(ToolEvent.SwitchAudioCompressionEnabled)
        }
        Spacer(modifier = Modifier.height(8.dp))
        SliderSetting(
            "Audio compression intensity",
            "How strongly the playback volume is compressed",
            state.audioCompressionIntensity,
            AudioPlaybackEffectIntensityEnum.getRange(),
            labels = AudioPlaybackEffectIntensityEnum.getLabels()
        ) {
            onEvent(ToolEvent.SetAudioCompressionIntensity(it))
        }
        Spacer(modifier = Modifier.height(8.dp))
        // a folder for a feature that is off is noise
        if (state.recordingsEnabled) {
            Spacer(modifier = Modifier.height(8.dp))
            SmallTitleText("Daygame app recordings folder:")
            Spacer(modifier = Modifier.height(8.dp))
            FolderPickerTextbox(
                value = typedRecordingsFolder,
                placeholder = "recordings folder",
                folderPicker = folderPicker,
                firstCustomActionIcon = Icons.AutoMirrored.Filled.CompareArrows,
                firstCustomAction = {
                    if (RecordingService.state.value.state != RecordingStateEnum.IDLE) {
                        Toast.makeText(
                            localContext, "Stop the recording first", Toast.LENGTH_SHORT
                        ).show()
                    } else if (hasChange) {
                        moveAllRecordingsShowConfirmation = true
                    }
                },
                onValueChange = { typedRecordingsFolder = it }
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (!state.recordingsFolder.equals(typedRecordingsFolder)) {
                WavyPlaceholder("Touch the arrows icon on the side of the newly typed folder to move all the recordings to the new folder")
            }
            Spacer(modifier = Modifier.height(8.dp))
            val foundDaygameAppRecordings =
                RecordingService.listRecordings(state.recordingsFolder).size
            LittleBodyText("Found $foundDaygameAppRecordings recordings in ${state.recordingsFolder}")
            Spacer(modifier = Modifier.height(8.dp))
            LittleBodyText("The recordings folder will be created and managed directly under the folder: /storage/emulated/0/${state.recordingsFolder}")
            Spacer(modifier = Modifier.height(8.dp))
            SliderSetting(
                "Recordings quality",
                "The higher the recording quality the better it will sound the bigger the recording files",
                AudioRecordingQualityEnum.fromKey(state.audioRecordingQuality).value,
                AudioRecordingQualityEnum.getRange()
            ) {

                onEvent(ToolEvent.SetAudioRecordingQuality(it))
            }
            Spacer(modifier = Modifier.height(8.dp))
            SwitchSetting(
                "Trigger pull o'clock reminder just by recording",
                state.triggerPullOClockWithRecordingsEnable,
                description = "Before starting the set just press the red Record button with the Pull o'clock icon on top and the app will start recording and also send you the reminder to pull after ${state.pullOClockReminderInterval} minutes"
            ) {
                onEvent(ToolEvent.SwitchTriggerPullOClockWithRecordings)
            }
            Spacer(modifier = Modifier.height(8.dp))
            SwitchSetting(
                "Stop recording on new set/conversation/contact entry",
                state.stopRecordingOnNewEntryEnable,
                description = "Tapping any \"+\" Live Session card button will not only increase sets, conversations or contacts, but also stop the ongoing (if any) recording and save it"
            ) {
                onEvent(ToolEvent.SwitchStopRecordingOnNewEntryEnable)
            }
        }
    }
}
