package com.barryburgle.gameapp.ui.tool

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.barryburgle.gameapp.dao.setting.SettingDao
import com.barryburgle.gameapp.event.ToolEvent
import com.barryburgle.gameapp.service.radio.RadioService
import com.barryburgle.gameapp.ui.tool.dialog.ConfirmButton
import com.barryburgle.gameapp.ui.tool.dialog.DismissButton
import com.barryburgle.gameapp.ui.tool.state.ToolsState
import com.barryburgle.gameapp.ui.utilities.FolderPickerTextbox
import com.barryburgle.gameapp.ui.utilities.dialog.TrackDialogOverlay
import com.barryburgle.gameapp.ui.utilities.setting.IconButtonSetting
import com.barryburgle.gameapp.ui.utilities.setting.SwitchSetting
import com.barryburgle.gameapp.ui.utilities.text.body.LittleBodyText
import com.barryburgle.gameapp.ui.utilities.text.title.LargeTitleText
import com.barryburgle.gameapp.ui.utilities.text.title.SmallTitleText
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadioCard(
    state: ToolsState,
    modifier: Modifier,
    folderPicker: (onFolderPicked: (String) -> Unit) -> Unit,
    onEvent: (ToolEvent) -> Unit
) {
    val localContext = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val radioState by RadioService.state.collectAsState()
    var typedRadioFolder by remember(state.radioFolder) { mutableStateOf(state.radioFolder) }
    var resetConfirmation by remember { mutableStateOf(false) }
    var rescanConfirmation by remember { mutableStateOf(false) }
    var resetHistoryConfirmation by remember { mutableStateOf(false) }

    if (rescanConfirmation) {
        TrackDialogOverlay()
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.shadow(elevation = 10.dp),
            onDismissRequest = { rescanConfirmation = false },
            title = { LargeTitleText(text = "Rescan radio folder") },
            text = {
                LittleBodyText(
                    "Do you really want to rescan ${state.radioFolder.ifBlank { SettingDao.DEFAULT_RADIO_FOLDER }}? " +
                            "Already played timestamps of files that still exist will be kept."
                )
            },
            confirmButton = {
                ConfirmButton {
                    scope.launch {
                        RadioService.rescanFolder(localContext, state.radioFolder)
                    }
                    rescanConfirmation = false
                }
            },
            dismissButton = {
                DismissButton { rescanConfirmation = false }
            })
    }

    if (resetHistoryConfirmation) {
        TrackDialogOverlay()
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.shadow(elevation = 10.dp),
            onDismissRequest = { resetHistoryConfirmation = false },
            title = { LargeTitleText(text = "Reset listening history") },
            text = {
                LittleBodyText(
                    "Do you really want to reset the radio listening history? Every item will " +
                            "be treated as never played and the selection starts again from a blank sheet."
                )
            },
            confirmButton = {
                ConfirmButton {
                    scope.launch {
                        RadioService.resetListeningHistory(localContext)
                    }
                    resetHistoryConfirmation = false
                }
            },
            dismissButton = {
                DismissButton { resetHistoryConfirmation = false }
            })
    }

    if (resetConfirmation) {
        TrackDialogOverlay()
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.shadow(elevation = 10.dp),
            onDismissRequest = { resetConfirmation = false },
            title = { LargeTitleText(text = "Reset radio folder path") },
            text = {
                LittleBodyText(
                    "Do you really want to reset the radio folder path to /storage/emulated/0/${SettingDao.DEFAULT_RADIO_FOLDER}?"
                )
            },
            confirmButton = {
                ConfirmButton {
                    onEvent(ToolEvent.ResetRadioFolder)
                    resetConfirmation = false
                }
            },
            dismissButton = {
                DismissButton { resetConfirmation = false }
            })
    }

    GenericSettingsCard("Daygame Radio", modifier) {
        SwitchSetting(
            text = "Enable Daygame Radio",
            flag = state.radioEnabled,
            description = "The Daygame Radio streams 24/7 your files from local folders to you, in totally random order. Get surprised by what is streaming on your next session!"
        ) {
            onEvent(ToolEvent.SwitchRadioEnabled)
        }
        Spacer(modifier = Modifier.height(8.dp))
        LittleBodyText(
            "Pick a folder with your own daygame media. The Daygame app scans, caches and then plays those back to you as a live radio avoiding repeating the same item for ${RadioService.COOLDOWN_DAYS} days."
        )
        Spacer(modifier = Modifier.height(8.dp))
        val radioStreamingFromBeginning =
            if (state.radioStartFromBeginning) "always" else "not necessarily"
        SwitchSetting(
            text = "Stream files from beginning",
            flag = state.radioStartFromBeginning,
            description = "When tuning in or jumping between radio frequencies a new random file will be played, $radioStreamingFromBeginning from the beginning."
        ) {
            onEvent(ToolEvent.SwitchRadioStartFromBeginning)
        }
        Spacer(modifier = Modifier.height(8.dp))
        SmallTitleText("Radio content folder:")
        Spacer(modifier = Modifier.height(8.dp))
        FolderPickerTextbox(
            value = typedRadioFolder,
            placeholder = "radio folder",
            folderPicker = folderPicker,
            firstCustomActionIcon = Icons.Default.RestartAlt,
            firstCustomAction = { resetConfirmation = true },
            secondCustomActionIcon = Icons.Default.Refresh,
            secondCustomAction = { rescanConfirmation = true },
            onValueChange = {
                typedRadioFolder = it
                onEvent(ToolEvent.SetRadioFolder(it))
            },
            onFolderPicked = { picked ->
                typedRadioFolder = picked
                onEvent(ToolEvent.SetRadioFolder(picked))
                scope.launch {
                    RadioService.rescanFolder(localContext, picked)
                }
            }
        )
        Spacer(modifier = Modifier.height(8.dp))
        when {
            !state.radioEnabled && !radioState.isScanning -> {
                LittleBodyText(
                    "Enable Daygame Radio to scan and play this folder."
                )
            }

            radioState.isScanning -> {
                LittleBodyText(
                    "Scanning radio folder: ${radioState.scanProcessed}/${radioState.scanTotal}"
                )
            }

            radioState.folder == (state.radioFolder.ifBlank { SettingDao.DEFAULT_RADIO_FOLDER }) -> {
                LittleBodyText(
                    "Found ${radioState.items.size} radio item${if (radioState.items.size == 1) "" else "s"} in ${radioState.folder}"
                )
            }

            else -> {
                LittleBodyText("Scanning ${state.radioFolder.ifBlank { SettingDao.DEFAULT_RADIO_FOLDER }}...")
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        LittleBodyText(
            "The app will scan this folder and cache its files (path, title and duration) in " +
                    "/storage/emulated/0/${state.radioFolder.ifBlank { SettingDao.DEFAULT_RADIO_FOLDER }}"
        )
        Spacer(modifier = Modifier.height(8.dp))
        IconButtonSetting(
            text = "Reset listening history",
            imageVector = Icons.Default.Replay,
            description = "Clear every played item so the selection starts again from a blank sheet.",
            contentDescription = "Reset listening history",
            onClick = { resetHistoryConfirmation = true }
        )
    }
}
