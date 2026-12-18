package com.barryburgle.gameapp.ui.tool

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.barryburgle.gameapp.dao.setting.SettingDao
import com.barryburgle.gameapp.event.ToolEvent
import com.barryburgle.gameapp.model.enums.DataExchangeTypeEnum
import com.barryburgle.gameapp.service.csv.AbstractCsvService
import com.barryburgle.gameapp.service.csv.CSVFindService
import com.barryburgle.gameapp.service.csv.ChallengeCsvService
import com.barryburgle.gameapp.service.csv.DateCsvService
import com.barryburgle.gameapp.service.csv.DateModelCsvService
import com.barryburgle.gameapp.service.csv.DatePhaseCsvService
import com.barryburgle.gameapp.service.csv.LeadCsvService
import com.barryburgle.gameapp.service.csv.PinPointCsvService
import com.barryburgle.gameapp.service.csv.PingCsvService
import com.barryburgle.gameapp.service.csv.RecordingReviewCsvService
import com.barryburgle.gameapp.service.csv.SentPingCsvService
import com.barryburgle.gameapp.service.csv.SessionCsvService
import com.barryburgle.gameapp.service.csv.SetCsvService
import com.barryburgle.gameapp.service.csv.SettingCsvService
import com.barryburgle.gameapp.service.exchange.DataExchangeService
import com.barryburgle.gameapp.ui.input.dialog.text.WavyPlaceholder
import com.barryburgle.gameapp.ui.tool.state.ToolsState
import com.barryburgle.gameapp.ui.tool.utils.FilenameComposable
import com.barryburgle.gameapp.ui.tool.utils.RowTitle
import com.barryburgle.gameapp.ui.utilities.FolderPickerTextbox
import com.barryburgle.gameapp.ui.utilities.button.IconShadowButton
import com.barryburgle.gameapp.ui.utilities.text.body.LittleBodyText
import com.barryburgle.gameapp.ui.utilities.text.title.LargeTitleText
import java.io.FileNotFoundException

@Composable
fun DataExchangeCard(
    cardTitle: String,
    cardSubtitle: String,
    state: ToolsState,
    modifier: Modifier,
    sessionCsvService: SessionCsvService,
    leadCsvService: LeadCsvService,
    dateCsvService: DateCsvService,
    setCsvService: SetCsvService,
    challengeCsvService: ChallengeCsvService,
    pinPointCsvService: PinPointCsvService,
    pingCsvService: PingCsvService,
    sentPingCsvService: SentPingCsvService,
    datePhaseCsvService: DatePhaseCsvService,
    dateModelCsvService: DateModelCsvService,
    recordingReviewCsvService: RecordingReviewCsvService,
    settingCsvService: SettingCsvService,
    csvFindService: CSVFindService,
    folderPicker: (onFolderPicked: (String) -> Unit) -> Unit,
    onEvent: (ToolEvent) -> Unit
) {
    // Expansion lives only in memory: the cards always come back collapsed.
    var isExpanded by remember { mutableStateOf(false) }
    val expandArrowRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        label = "dataExchangeExpandArrow"
    )
    var icon: ImageVector? = null
    if (DataExchangeTypeEnum.EXPORT.type.equals(cardTitle)) {
        icon = Icons.Default.Upload
    } else if (DataExchangeTypeEnum.IMPORT.type.equals(cardTitle)) {
        icon = Icons.Default.Download
    }
    Card(
        modifier = modifier.animateContentSize(), colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ), shape = MaterialTheme.shapes.large
    ) {
        val textFieldColumnWidth = 265.dp
        val localContext = LocalContext.current.applicationContext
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
                                if (DataExchangeTypeEnum.EXPORT.type == cardTitle) {
                                    DataExchangeService.exportAll(
                                        state,
                                        state.exportHeader,
                                        localContext
                                    )
                                } else if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                    DataExchangeService.importAll(
                                        state,
                                        false,
                                        csvFindService,
                                        localContext,
                                        onEvent
                                    )
                                }
                            },
                            imageVector = icon!!,
                            contentDescription = cardTitle,
                            title = cardTitle + " all",
                            color = MaterialTheme.colorScheme.primaryContainer,
                            iconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.width(120.dp)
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
                        // TODO: header setting should be unique across the two DataExchangeCard instances to avoid exporting with header and importing without -> crash
                        RowTitle(
                            "${cardTitle} folder:", "Header:", textFieldColumnWidth
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.width(textFieldColumnWidth),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FolderPickerTextbox(
                                    value = if (DataExchangeTypeEnum.EXPORT.type == cardTitle) {
                                        state.exportFolder
                                    } else if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                        state.importFolder
                                    } else "",
                                    placeholder = "${cardTitle.lowercase()} folder",
                                    folderPicker = folderPicker,
                                    onValueChange = {
                                        if (DataExchangeTypeEnum.EXPORT.type == cardTitle) {
                                            onEvent(ToolEvent.SetExportFolder(it))
                                        } else if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                            onEvent(ToolEvent.SetImportFolder(it))
                                        }
                                    }
                                )
                            }
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                var checked = if (DataExchangeTypeEnum.EXPORT.type == cardTitle) {
                                    state.exportHeader
                                } else if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                    state.importHeader
                                } else false
                                val thumbColor by animateColorAsState(
                                    targetValue = if (checked) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
                                    animationSpec = tween(durationMillis = 500)
                                )
                                val trackColor by animateColorAsState(
                                    targetValue = if (checked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surface,
                                    animationSpec = tween(durationMillis = 500)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceAround
                                ) {
                                    Spacer(modifier = Modifier.width(0.dp))
                                    Switch(
                                        checked = checked,
                                        onCheckedChange = {
                                            checked = it
                                            if (DataExchangeTypeEnum.EXPORT.type == cardTitle) {
                                                onEvent(ToolEvent.SetExportHeader(it))
                                            } else if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                                onEvent(ToolEvent.SetImportHeader(it))
                                            }
                                        },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = thumbColor,
                                            checkedTrackColor = trackColor,
                                            uncheckedThumbColor = thumbColor,
                                            uncheckedTrackColor = trackColor
                                        ),
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            WavyPlaceholder("Tap the button on the side to ${cardTitle.lowercase()} single files")
                            IconShadowButton(
                                onClick = { isExpanded = !isExpanded },
                                imageVector = Icons.Default.ExpandMore,
                                contentDescription = if (isExpanded) {
                                    "Collapse ${cardTitle.lowercase()} card"
                                } else {
                                    "Expand ${cardTitle.lowercase()} card"
                                },
                                iconModifier = Modifier.rotate(expandArrowRotation)
                            )
                        }
                        if (isExpanded) {
                            FilenameComposable(
                                cardTitle = cardTitle,
                                icon,
                                "session",
                                textFieldColumnWidth,
                                localContext,
                                if (DataExchangeTypeEnum.EXPORT.type == cardTitle) {
                                    state.exportSessionsFileName
                                } else if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                    state.importSessionsFileName
                                } else "",
                                buttonFunction = {
                                    importExportButtonFunction(
                                        cardTitle,
                                        sessionCsvService,
                                        state.importFolder,
                                        state.exportFolder,
                                        state.importSessionsFileName,
                                        state.exportSessionsFileName,
                                        state.importHeader,
                                        state.exportHeader,
                                        state.allSessions,
                                        onEvent,
                                        localContext,
                                        ToolEvent::SetAllSessions
                                    )
                                },
                                reloadFunction = {
                                    if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                        onEvent(
                                            ToolEvent.SetImportSessionsFileName(
                                                csvFindService.getLastFilenameInFolder(
                                                    state.importFolder,
                                                    "session"
                                                )
                                            )
                                        )
                                    }
                                },
                                filenameOnEvent = {
                                    if (DataExchangeTypeEnum.EXPORT.type == cardTitle) {
                                        onEvent(ToolEvent.SetExportSessionsFileName(it))
                                    } else if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                        onEvent(ToolEvent.SetImportSessionsFileName(it))
                                    }
                                })
                            FilenameComposable(
                                cardTitle = cardTitle,
                                icon,
                                "lead",
                                textFieldColumnWidth,
                                localContext,
                                if (DataExchangeTypeEnum.EXPORT.type == cardTitle) {
                                    state.exportLeadsFileName
                                } else if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                    state.importLeadsFileName
                                } else "",
                                buttonFunction = {
                                    importExportButtonFunction(
                                        cardTitle,
                                        leadCsvService,
                                        state.importFolder,
                                        state.exportFolder,
                                        state.importLeadsFileName,
                                        state.exportLeadsFileName,
                                        state.importHeader,
                                        state.exportHeader,
                                        state.allLeads,
                                        onEvent,
                                        localContext,
                                        ToolEvent::SetAllLeads
                                    )
                                },
                                reloadFunction = {
                                    if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                        onEvent(
                                            ToolEvent.SetImportLeadsFileName(
                                                csvFindService.getLastFilenameInFolder(
                                                    state.importFolder,
                                                    "lead"
                                                )
                                            )
                                        )
                                    }
                                },
                                filenameOnEvent = {
                                    if (DataExchangeTypeEnum.EXPORT.type == cardTitle) {
                                        onEvent(ToolEvent.SetExportLeadsFileName(it))
                                    } else if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                        onEvent(ToolEvent.SetImportLeadsFileName(it))
                                    }
                                })
                            FilenameComposable(
                                cardTitle = cardTitle,
                                icon,
                                "date",
                                textFieldColumnWidth,
                                localContext,
                                if (DataExchangeTypeEnum.EXPORT.type == cardTitle) {
                                    state.exportDatesFileName
                                } else if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                    state.importDatesFileName
                                } else "",
                                buttonFunction = {
                                    importExportButtonFunction(
                                        cardTitle,
                                        dateCsvService,
                                        state.importFolder,
                                        state.exportFolder,
                                        state.importDatesFileName,
                                        state.exportDatesFileName,
                                        state.importHeader,
                                        state.exportHeader,
                                        state.allDates,
                                        onEvent,
                                        localContext,
                                        ToolEvent::SetAllDates
                                    )
                                },
                                reloadFunction = {
                                    if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                        onEvent(
                                            ToolEvent.SetImportDatesFileName(
                                                csvFindService.getLastFilenameInFolder(
                                                    state.importFolder,
                                                    "date"
                                                )
                                            )
                                        )
                                    }
                                },
                                filenameOnEvent = {
                                    if (DataExchangeTypeEnum.EXPORT.type == cardTitle) {
                                        onEvent(ToolEvent.SetExportDatesFileName(it))
                                    } else if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                        onEvent(ToolEvent.SetImportDatesFileName(it))
                                    }
                                }
                            )
                            FilenameComposable(
                                cardTitle = cardTitle,
                                icon,
                                "set",
                                textFieldColumnWidth,
                                localContext,
                                if (DataExchangeTypeEnum.EXPORT.type == cardTitle) {
                                    state.exportSetsFileName
                                } else if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                    state.importSetsFileName
                                } else "",
                                buttonFunction = {
                                    importExportButtonFunction(
                                        cardTitle,
                                        setCsvService,
                                        state.importFolder,
                                        state.exportFolder,
                                        state.importSetsFileName,
                                        state.exportSetsFileName,
                                        state.importHeader,
                                        state.exportHeader,
                                        state.allSets,
                                        onEvent,
                                        localContext,
                                        ToolEvent::SetAllSets
                                    )
                                },
                                reloadFunction = {
                                    if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                        onEvent(
                                            ToolEvent.SetImportSetsFileName(
                                                csvFindService.getLastFilenameInFolder(
                                                    state.importFolder,
                                                    "set"
                                                )
                                            )
                                        )
                                    }
                                },
                                filenameOnEvent = {
                                    if (DataExchangeTypeEnum.EXPORT.type == cardTitle) {
                                        onEvent(ToolEvent.SetExportSetsFileName(it))
                                    } else if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                        onEvent(ToolEvent.SetImportSetsFileName(it))
                                    }
                                }
                            )
                            FilenameComposable(
                                cardTitle = cardTitle,
                                icon,
                                "challenge",
                                textFieldColumnWidth,
                                localContext,
                                if (DataExchangeTypeEnum.EXPORT.type == cardTitle) {
                                    state.exportChallengesFileName
                                } else if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                    state.importChallengesFileName
                                } else "", buttonFunction = {
                                    importExportButtonFunction(
                                        cardTitle,
                                        challengeCsvService,
                                        state.importFolder,
                                        state.exportFolder,
                                        state.importChallengesFileName,
                                        state.exportChallengesFileName,
                                        state.importHeader,
                                        state.exportHeader,
                                        state.allChallenges,
                                        onEvent,
                                        localContext,
                                        ToolEvent::SetAllChallenges
                                    )
                                },
                                reloadFunction = {
                                    if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                        onEvent(
                                            ToolEvent.SetImportChallengesFileName(
                                                csvFindService.getLastFilenameInFolder(
                                                    state.importFolder,
                                                    "challenge"
                                                )
                                            )
                                        )
                                    }
                                },
                                filenameOnEvent = {
                                    if (DataExchangeTypeEnum.EXPORT.type == cardTitle) {
                                        onEvent(ToolEvent.SetExportChallengesFileName(it))
                                    } else if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                        onEvent(ToolEvent.SetImportChallengesFileName(it))
                                    }
                                }
                            )
                            FilenameComposable(
                                cardTitle = cardTitle,
                                icon,
                                "pinpoint",
                                textFieldColumnWidth,
                                localContext,
                                if (DataExchangeTypeEnum.EXPORT.type == cardTitle) {
                                    state.exportPinPointsFileName
                                } else if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                    state.importPinPointsFileName
                                } else "",
                                buttonFunction = {
                                    importExportButtonFunction(
                                        cardTitle,
                                        pinPointCsvService,
                                        state.importFolder,
                                        state.exportFolder,
                                        state.importPinPointsFileName,
                                        state.exportPinPointsFileName,
                                        state.importHeader,
                                        state.exportHeader,
                                        state.allPinPoints,
                                        onEvent,
                                        localContext,
                                        ToolEvent::SetAllPinPoints
                                    )
                                },
                                reloadFunction = {
                                    if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                        onEvent(
                                            ToolEvent.SetImportPinPointsFileName(
                                                csvFindService.getLastFilenameInFolder(
                                                    state.importFolder,
                                                    "pinpoint"
                                                )
                                            )
                                        )
                                    }
                                },
                                filenameOnEvent = {
                                    if (DataExchangeTypeEnum.EXPORT.type == cardTitle) {
                                        onEvent(ToolEvent.SetExportPinPointsFileName(it))
                                    } else if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                        onEvent(ToolEvent.SetImportPinPointsFileName(it))
                                    }
                                }
                            )
                            FilenameComposable(
                                cardTitle = cardTitle,
                                icon,
                                "ping",
                                textFieldColumnWidth,
                                localContext,
                                if (DataExchangeTypeEnum.EXPORT.type == cardTitle) {
                                    state.exportPingsFileName
                                } else if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                    state.importPingsFileName
                                } else "",
                                buttonFunction = {
                                    importExportButtonFunction(
                                        cardTitle,
                                        pingCsvService,
                                        state.importFolder,
                                        state.exportFolder,
                                        state.importPingsFileName,
                                        state.exportPingsFileName,
                                        state.importHeader,
                                        state.exportHeader,
                                        state.allPings,
                                        onEvent,
                                        localContext,
                                        ToolEvent::SetAllPings
                                    )
                                },
                                reloadFunction = {
                                    if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                        onEvent(
                                            ToolEvent.SetImportPingsFileName(
                                                csvFindService.getLastFilenameInFolder(
                                                    state.importFolder,
                                                    "ping"
                                                )
                                            )
                                        )
                                    }
                                },
                                filenameOnEvent = {
                                    if (DataExchangeTypeEnum.EXPORT.type == cardTitle) {
                                        onEvent(ToolEvent.SetExportPingsFileName(it))
                                    } else if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                        onEvent(ToolEvent.SetImportPingsFileName(it))
                                    }
                                }
                            )
                            FilenameComposable(
                                cardTitle = cardTitle,
                                icon,
                                "sent ping",
                                textFieldColumnWidth,
                                localContext,
                                if (DataExchangeTypeEnum.EXPORT.type == cardTitle) {
                                    state.exportSentPingsFileName
                                } else if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                    state.importSentPingsFileName
                                } else "",
                                buttonFunction = {
                                    importExportButtonFunction(
                                        cardTitle,
                                        sentPingCsvService,
                                        state.importFolder,
                                        state.exportFolder,
                                        state.importSentPingsFileName,
                                        state.exportSentPingsFileName,
                                        state.importHeader,
                                        state.exportHeader,
                                        state.allSentPings,
                                        onEvent,
                                        localContext,
                                        ToolEvent::SetAllSentPings
                                    )
                                },
                                reloadFunction = {
                                    if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                        onEvent(
                                            ToolEvent.SetImportSentPingsFileName(
                                                csvFindService.getLastFilenameInFolder(
                                                    state.importFolder,
                                                    "sent_ping"
                                                )
                                            )
                                        )
                                    }
                                },
                                filenameOnEvent = {
                                    if (DataExchangeTypeEnum.EXPORT.type == cardTitle) {
                                        onEvent(ToolEvent.SetExportSentPingsFileName(it))
                                    } else if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                        onEvent(ToolEvent.SetImportSentPingsFileName(it))
                                    }
                                }
                            )
                            FilenameComposable(
                                cardTitle = cardTitle,
                                icon,
                                "date phase",
                                textFieldColumnWidth,
                                localContext,
                                if (DataExchangeTypeEnum.EXPORT.type == cardTitle) {
                                    state.exportDatePhasesFileName
                                } else if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                    state.importDatePhasesFileName
                                } else "",
                                buttonFunction = {
                                    importExportButtonFunction(
                                        cardTitle,
                                        datePhaseCsvService,
                                        state.importFolder,
                                        state.exportFolder,
                                        state.importDatePhasesFileName,
                                        state.exportDatePhasesFileName,
                                        state.importHeader,
                                        state.exportHeader,
                                        state.allDatePhases,
                                        onEvent,
                                        localContext,
                                        ToolEvent::SetAllDatePhases
                                    )
                                },
                                reloadFunction = {
                                    if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                        onEvent(
                                            ToolEvent.SetImportDatePhasesFileName(
                                                csvFindService.getLastFilenameInFolder(
                                                    state.importFolder,
                                                    "date_phase"
                                                )
                                            )
                                        )
                                    }
                                },
                                filenameOnEvent = {
                                    if (DataExchangeTypeEnum.EXPORT.type == cardTitle) {
                                        onEvent(ToolEvent.SetExportDatePhasesFileName(it))
                                    } else if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                        onEvent(ToolEvent.SetImportDatePhasesFileName(it))
                                    }
                                }
                            )
                            FilenameComposable(
                                cardTitle = cardTitle,
                                icon,
                                "date model",
                                textFieldColumnWidth,
                                localContext,
                                if (DataExchangeTypeEnum.EXPORT.type == cardTitle) {
                                    state.exportDateModelsFileName
                                } else if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                    state.importDateModelsFileName
                                } else "",
                                buttonFunction = {
                                    importExportButtonFunction(
                                        cardTitle,
                                        dateModelCsvService,
                                        state.importFolder,
                                        state.exportFolder,
                                        state.importDateModelsFileName,
                                        state.exportDateModelsFileName,
                                        state.importHeader,
                                        state.exportHeader,
                                        state.allDateModels,
                                        onEvent,
                                        localContext,
                                        ToolEvent::SetAllDateModels
                                    )
                                },
                                reloadFunction = {
                                    if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                        onEvent(
                                            ToolEvent.SetImportDateModelsFileName(
                                                csvFindService.getLastFilenameInFolder(
                                                    state.importFolder,
                                                    "date_model"
                                                )
                                            )
                                        )
                                    }
                                },
                                filenameOnEvent = {
                                    if (DataExchangeTypeEnum.EXPORT.type == cardTitle) {
                                        onEvent(ToolEvent.SetExportDateModelsFileName(it))
                                    } else if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                        onEvent(ToolEvent.SetImportDateModelsFileName(it))
                                    }
                                }
                            )
                            FilenameComposable(
                                cardTitle = cardTitle,
                                icon,
                                "recording review",
                                textFieldColumnWidth,
                                localContext,
                                if (DataExchangeTypeEnum.EXPORT.type == cardTitle) {
                                    state.exportRecordingReviewsFileName
                                } else if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                    state.importRecordingReviewsFileName
                                } else "",
                                buttonFunction = {
                                    importExportButtonFunction(
                                        cardTitle,
                                        recordingReviewCsvService,
                                        state.importFolder,
                                        state.exportFolder,
                                        state.importRecordingReviewsFileName,
                                        state.exportRecordingReviewsFileName,
                                        state.importHeader,
                                        state.exportHeader,
                                        state.allRecordingReviews,
                                        onEvent,
                                        localContext,
                                        ToolEvent::SetAllRecordingReviews
                                    )
                                },
                                reloadFunction = {
                                    if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                        onEvent(
                                            ToolEvent.SetImportRecordingReviewsFileName(
                                                csvFindService.getLastFilenameInFolder(
                                                    state.importFolder,
                                                    "recording_review"
                                                )
                                            )
                                        )
                                    }
                                },
                                filenameOnEvent = {
                                    if (DataExchangeTypeEnum.EXPORT.type == cardTitle) {
                                        onEvent(ToolEvent.SetExportRecordingReviewsFileName(it))
                                    } else if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                        onEvent(ToolEvent.SetImportRecordingReviewsFileName(it))
                                    }
                                }
                            )
                            FilenameComposable(
                                cardTitle = cardTitle,
                                icon,
                                "setting",
                                textFieldColumnWidth,
                                localContext,
                                if (DataExchangeTypeEnum.EXPORT.type == cardTitle) {
                                    state.exportSettingsFileName
                                } else if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                    state.importSettingsFileName
                                } else "",
                                buttonFunction = {
                                    importExportButtonFunction(
                                        cardTitle,
                                        settingCsvService,
                                        state.importFolder,
                                        state.exportFolder,
                                        state.importSettingsFileName,
                                        state.exportSettingsFileName,
                                        state.importHeader,
                                        state.exportHeader,
                                        // We need to filter out from backup the changelog because it causes backup validation
                                        // problems: no need to store it as publicly available
                                        state.allSettings.filterNot { it.id == SettingDao.LATEST_CHANGELOG_ID },
                                        onEvent,
                                        localContext,
                                        ToolEvent::SetAllSettings
                                    )
                                },
                                reloadFunction = {
                                    if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                        onEvent(
                                            ToolEvent.SetImportSettingsFileName(
                                                csvFindService.getLastFilenameInFolder(
                                                    state.importFolder,
                                                    "setting"
                                                )
                                            )
                                        )
                                    }
                                },
                                filenameOnEvent = {
                                    if (DataExchangeTypeEnum.EXPORT.type == cardTitle) {
                                        onEvent(ToolEvent.SetExportSettingsFileName(it))
                                    } else if (DataExchangeTypeEnum.IMPORT.type == cardTitle) {
                                        onEvent(ToolEvent.SetImportSettingsFileName(it))
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun <T : Any> importExportButtonFunction(
    cardTitle: String,
    service: AbstractCsvService<T>,
    importFolder: String,
    exportFolder: String,
    importFileName: String,
    exportFileName: String,
    importHeader: Boolean,
    exportHeader: Boolean,
    objects: List<T>? = null,
    onEvent: (ToolEvent) -> Unit,
    localContext: Context?,
    createImportEvent: ((List<T>) -> ToolEvent)? = null
): Boolean =
    when (cardTitle) {
        DataExchangeTypeEnum.EXPORT.type -> {
            DataExchangeService.exportAndValidate(
                service,
                exportFolder,
                exportFileName,
                exportHeader,
                objects
            )
        }

        DataExchangeTypeEnum.IMPORT.type -> {
            try {
                val importedRows = service.importRows(
                    importFolder,
                    importFileName,
                    importHeader
                )

                createImportEvent?.let { createEvent ->
                    onEvent(createEvent(importedRows))
                }

                true
            } catch (fileNotFoundException: FileNotFoundException) {
                Toast.makeText(
                    localContext,
                    fileNotFoundException.message,
                    Toast.LENGTH_SHORT
                ).show()
                false
            }
        }

        else -> false
    }