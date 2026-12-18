package com.barryburgle.gameapp.ui.tool.dialog


import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.barryburgle.gameapp.event.ToolEvent
import com.barryburgle.gameapp.service.csv.CSVFindService
import com.barryburgle.gameapp.ui.input.dialog.text.WavyTextComponent
import com.barryburgle.gameapp.ui.tool.state.ToolsState
import com.barryburgle.gameapp.ui.tool.utils.Switch
import com.barryburgle.gameapp.ui.utilities.DialogConstant
import com.barryburgle.gameapp.ui.utilities.dialog.FlowDialog
import com.barryburgle.gameapp.ui.utilities.dialog.TrackDialogOverlay
import com.barryburgle.gameapp.ui.utilities.text.body.LittleBodyText
import com.barryburgle.gameapp.ui.utilities.text.title.LargeTitleText
import com.barryburgle.gameapp.ui.utilities.text.title.SmallTitleText

@Composable
fun DeleteDialog(
    state: ToolsState,
    onEvent: (ToolEvent) -> Unit,
    description: String,
    csvFindService: CSVFindService
) {
    TrackDialogOverlay()
    val localContext = LocalContext.current.applicationContext

    FlowDialog(
        modifier = Modifier.fillMaxWidth(0.8f),
        onDismissRequest = {
            onEvent(ToolEvent.SwitchIsCleaning)
        },
        onConfirm = {
            if (state.deleteConfirmationPrompt.isNotBlank() && state.deleteConfirmationPrompt.equals(
                    "delete"
                )
            ) {
                var deletionMessage = "Cleaned"
                if (state.archiveBackupFolder) {
                    csvFindService.archiveBackups(state.exportFolder, state.backupFolder)
                    deletionMessage = deletionMessage + " and archived backups"
                }
                if (state.deleteSessions) {
                    onEvent(ToolEvent.DeleteAllSessions)
                }
                if (state.deleteLeads) {
                    onEvent(ToolEvent.DeleteAllLeads)
                }
                if (state.deleteDates) {
                    onEvent(ToolEvent.DeleteAllDates)
                }
                if (state.deleteSets) {
                    onEvent(ToolEvent.DeleteAllSets)
                }
                if (state.deleteChallenges) {
                    onEvent(ToolEvent.DeleteAllChallenges)
                }
                if (state.deletePinPoints) {
                    onEvent(ToolEvent.DeleteAllPinPoints)
                }
                if (state.deletePings) {
                    onEvent(ToolEvent.DeleteAllPings)
                }
                if (state.deleteSentPings) {
                    onEvent(ToolEvent.DeleteAllSentPings)
                }
                if (state.deleteDatePhases) {
                    onEvent(ToolEvent.DeleteAllDatePhases)
                }
                if (state.deleteDateModels) {
                    onEvent(ToolEvent.DeleteAllDateModels)
                }
                if (state.deleteRecordingReviews) {
                    onEvent(ToolEvent.DeleteAllRecordingReviews)
                }
                if (state.deleteSettings) {
                    onEvent(ToolEvent.DeleteAllSettings)
                }
                onEvent(ToolEvent.SetDeleteConfirmationPrompt(""))
                Toast.makeText(localContext, deletionMessage, Toast.LENGTH_SHORT)
                    .show()
                onEvent(ToolEvent.SwitchIsCleaning)
            } else {
                Toast.makeText(localContext, "Misspelled \"delete\"", Toast.LENGTH_SHORT)
                    .show()
            }
        },

        title = {
            LargeTitleText(text = description)
        }) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 50.dp, bottom = 70.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(DialogConstant.ADD_LEAD_COLUMN_WIDTH),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LittleBodyText(getDeleteDescription(state))
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    deleteTableSwitch(
                        "sessions",
                        state.deleteSessions,
                        onEvent,
                        ToolEvent.SwitchDeleteSessions
                    )
                    deleteTableSwitch(
                        "leads",
                        state.deleteLeads,
                        onEvent,
                        ToolEvent.SwitchDeleteLeads
                    )
                    deleteTableSwitch(
                        "dates",
                        state.deleteDates,
                        onEvent,
                        ToolEvent.SwitchDeleteDates
                    )
                    deleteTableSwitch(
                        "sets",
                        state.deleteSets,
                        onEvent,
                        ToolEvent.SwitchDeleteSets
                    )
                    deleteTableSwitch(
                        "challenges",
                        state.deleteChallenges,
                        onEvent,
                        ToolEvent.SwitchDeleteChallenges
                    )
                    deleteTableSwitch(
                        "pinpoints",
                        state.deletePinPoints,
                        onEvent,
                        ToolEvent.SwitchDeletePinPoints
                    )
                    deleteTableSwitch(
                        "pings",
                        state.deletePings,
                        onEvent,
                        ToolEvent.SwitchDeletePings
                    )
                    deleteTableSwitch(
                        "sent pings",
                        state.deleteSentPings,
                        onEvent,
                        ToolEvent.SwitchDeleteSentPings
                    )
                    deleteTableSwitch(
                        "date phases",
                        state.deleteDatePhases,
                        onEvent,
                        ToolEvent.SwitchDeleteDatePhases
                    )
                    deleteTableSwitch(
                        "date models",
                        state.deleteDateModels,
                        onEvent,
                        ToolEvent.SwitchDeleteDateModels
                    )
                    deleteTableSwitch(
                        "recording reviews",
                        state.deleteRecordingReviews,
                        onEvent,
                        ToolEvent.SwitchDeleteRecordingReviews
                    )
                    deleteTableSwitch(
                        "settings",
                        state.deleteSettings,
                        onEvent,
                        ToolEvent.SwitchDeleteSettings
                    )
                }
            }
            WavyTextComponent(
                value = state.deleteConfirmationPrompt,
                placeholder = "\"delete\" to confirm",
                singleLine = true,
                disableDelete = true
            ) {
                onEvent(ToolEvent.SetDeleteConfirmationPrompt(it))
            }
        }
    }
}

private fun getDeleteDescription(state: ToolsState): String {
    if (!state.deleteSessions && !state.deleteLeads && !state.deleteDates && !state.deleteSets && !state.deleteChallenges && !state.deletePinPoints && !state.deletePings && !state.deleteSentPings && !state.deleteDatePhases && !state.deleteDateModels && !state.deleteRecordingReviews) {
        return "No tables will be deleted, please select at least one option"
    }
    val deleteSessionsDescription =
        if (state.deleteSessions) " ${state.allSessions.size} sessions," else ""
    val deleteLeadsDescription = if (state.deleteLeads) " ${state.allLeads.size} leads," else ""
    val deleteDatesDescription = if (state.deleteDates) " ${state.allDates.size} dates," else ""
    val deleteSetsDescription = if (state.deleteSets) " ${state.allSets.size} sets," else ""
    val deleteChallengesDescription =
        if (state.deleteChallenges) " ${state.allChallenges.size} challenges," else ""
    val deletePinPointsDescription =
        if (state.deletePinPoints) " ${state.allPinPoints.size} pinpoints," else ""
    val deletePingsDescription =
        if (state.deletePings) " ${state.allPings.size} pings," else ""
    val deleteSentPingsDescription =
        if (state.deleteSentPings) " ${state.allSentPings.size} sent pings," else ""
    val deleteDatePhasesDescription =
        if (state.deleteDatePhases) " ${state.allDatePhases.size} date phases," else ""
    val deleteDateModelsDescription =
        if (state.deleteDateModels) " ${state.allDateModels.size} date models," else ""
    val deleteRecordingReviewsDescription =
        if (state.deleteRecordingReviews) " ${state.allRecordingReviews.size} recording reviews," else ""
    val deleteDescription =
        "Deleting${deleteSessionsDescription}${deleteLeadsDescription}${deleteDatesDescription}${deleteSetsDescription}${deleteChallengesDescription}${deletePinPointsDescription}${deletePingsDescription}${deleteSentPingsDescription}${deleteDatePhasesDescription}${deleteDateModelsDescription}${deleteRecordingReviewsDescription}"
    return deleteDescription.dropLast(1)
}

@Composable
private fun deleteTableSwitch(
    description: String,
    flag: Boolean,
    onEvent: (ToolEvent) -> Unit,
    toolEvent: ToolEvent
) {
    val optionDescription =
        if (flag) "Deleting " + description else description.replaceFirstChar { it.uppercase() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        SmallTitleText(optionDescription)
        Spacer(modifier = Modifier.width(5.dp))
        Switch(flag) {
            onEvent(toolEvent)
        }
    }
}