package com.barryburgle.gameapp.ui.tool

import android.os.Environment
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.barryburgle.gameapp.event.GenericEvent
import com.barryburgle.gameapp.event.ToolEvent
import com.barryburgle.gameapp.service.csv.CSVFindService
import com.barryburgle.gameapp.service.exchange.DataExchangeService
import com.barryburgle.gameapp.ui.tool.state.ToolsState
import com.barryburgle.gameapp.ui.tool.utils.FolderComposable
import com.barryburgle.gameapp.ui.utilities.button.IconShadowButton
import com.barryburgle.gameapp.ui.utilities.setting.CountSetting
import com.barryburgle.gameapp.ui.utilities.setting.IconButtonSetting
import com.barryburgle.gameapp.ui.utilities.setting.SwitchSetting
import com.barryburgle.gameapp.ui.utilities.text.body.LittleBodyText
import com.barryburgle.gameapp.ui.utilities.text.title.LargeTitleText
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun BackupCard(
    cardTitle: String,
    cardSubtitle: String,
    state: ToolsState,
    modifier: Modifier,
    csvFindService: CSVFindService,
    folderPicker: (onFolderPicked: (String) -> Unit) -> Unit,
    onEvent: (ToolEvent) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    var icon: ImageVector? = Icons.Default.Backup
    Card(
        modifier = modifier, colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ), shape = MaterialTheme.shapes.large
    ) {
        val localContext = LocalContext.current.applicationContext
        val backupFolderPath =
            "/storage/emulated/0/${state.backupFolder}"
        val backupFolderExists = remember(state.backupFolder) {
            File(
                Environment.getExternalStorageDirectory(),
                "${state.backupFolder}"
            ).exists()
        }
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.SpaceEvenly
            ) {
                Column(
                    modifier = Modifier
                        .padding(5.dp)
                        .fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        LargeTitleText(cardTitle, true)
                        IconShadowButton(
                            onClick = {
                                coroutineScope.launch {
                                    DataExchangeService.backup(state)
                                    DataExchangeService.backupPingsAndSentPings(
                                        state.allPings,
                                        state.allSentPings,
                                        state.lastBackup,
                                        state.exportFolder,
                                        state.backupFolder
                                    )
                                    Toast.makeText(
                                        localContext,
                                        "Successfully backed up all tables",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            imageVector = icon!!,
                            contentDescription = cardTitle,
                            title = cardTitle + " all",
                            color = MaterialTheme.colorScheme.primaryContainer,
                            iconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.width(140.dp)
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(5.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.Start,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LittleBodyText(cardSubtitle)
                        FolderComposable(
                            "Backup folder:",
                            state.backupFolder,
                            "backup folder",
                            folderPicker,
                            if (backupFolderExists) {
                                "The backup folder is managed directly under the export folder: $backupFolderPath"
                            } else {
                                "Warning: the selected backup folder does not exist. Please select again another backup folder"
                            }
                        ) {
                            onEvent(ToolEvent.SetBackupFolder(it))
                        }
                        CountSetting(
                            text = "Keep last ${state.lastBackup} backups",
                            count = state.lastBackup,
                            description = "The app will keep only the last ${state.lastBackup} backups in the backup folder for all the backed up tables (min 1 to max 10)",
                            onEvent = onEvent as (GenericEvent) -> Unit,
                            saveEvent = ToolEvent::SetLastBackup
                        )
                        IconButtonSetting(
                            text = "Import all backups",
                            description = "Imports in the app's tables all the most-recent past backups present in the backup folder",
                            imageVector = Icons.Default.CloudDownload,
                            contentDescription = "Import all",
                            onClick = {
                                DataExchangeService.importAll(
                                    state,
                                    true,
                                    csvFindService,
                                    localContext,
                                    onEvent
                                )
                            })
                        SwitchSetting(
                            "Backup after each save", state.backupActive
                        ) {
                            onEvent(ToolEvent.SwitchBackupActive)
                        }
                        SwitchSetting(
                            "Backup before update", state.backupBeforeUpdate,
                            description = "Triggers backup creation when clicking on the link to download the newer Daygame App release in the Credits settings card"
                        ) {
                            onEvent(ToolEvent.SwitchBackupBeforeUpdate)
                        }
                    }
                }
            }
        }
    }
}