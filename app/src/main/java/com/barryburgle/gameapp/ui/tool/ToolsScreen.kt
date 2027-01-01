package com.barryburgle.gameapp.ui.tool

import android.content.pm.PackageInfo
import android.net.Uri
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.barryburgle.gameapp.event.ToolEvent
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
import com.barryburgle.gameapp.service.recording.LegacyCacheDiagnostics
import com.barryburgle.gameapp.service.recording.RecordingService
import com.barryburgle.gameapp.ui.tool.dialog.DeleteDialog
import com.barryburgle.gameapp.ui.tool.dialog.LegacyRecordingsCacheDialog
import com.barryburgle.gameapp.ui.tool.dialog.LegacyRecordingsCacheProgress
import com.barryburgle.gameapp.ui.tool.dialog.LegacyRecordingsCacheResultDialog
import com.barryburgle.gameapp.ui.tool.state.ToolsState
import com.barryburgle.gameapp.ui.utilities.BlurStatusBar
import com.barryburgle.gameapp.ui.utilities.dialog.DialogOverlayState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsScreen(
    state: ToolsState,
    onEvent: (ToolEvent) -> Unit,
    spaceFromLeft: Dp,
    spaceFromTop: Dp,
    spaceFromBottom: Dp
) {
    val context = LocalContext.current
    val packageInfo: PackageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
    val versionName = packageInfo.versionName
    val sessionCsvService = SessionCsvService()
    val leadCsvService = LeadCsvService()
    val dateCsvService = DateCsvService()
    val setCsvService = SetCsvService()
    val challengeCsvService = ChallengeCsvService()
    val pinPointCsvService = PinPointCsvService()
    val pingCsvService = PingCsvService()
    val sentPingCsvService = SentPingCsvService()
    val datePhaseCsvService = DatePhaseCsvService()
    val dateModelCsvService = DateModelCsvService()
    val recordingReviewCsvService = RecordingReviewCsvService()
    val settingCsvService = SettingCsvService()
    val csvFindService = CSVFindService()
    val coroutineScope = rememberCoroutineScope()
    var legacyCacheProgress by remember {
        mutableStateOf<LegacyRecordingsCacheProgress?>(null)
    }
    var legacyCacheDiagnostics by remember {
        mutableStateOf<LegacyCacheDiagnostics?>(null)
    }
    var onFolderPicked by remember { mutableStateOf<((String) -> Unit)?>(null) }
    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            val documentId = runCatching { DocumentsContract.getTreeDocumentId(uri) }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: uri.lastPathSegment?.takeIf { it.isNotBlank() }
            if (documentId != null) {
                // "primary:Downloads/foo" -> "Downloads/foo".
                // "<sd-uuid>:foo" -> "SD card name/foo".
                val volumeId = documentId.substringBefore(":", missingDelimiterValue = "")
                val relativePath = documentId
                    .substringAfter(":", missingDelimiterValue = documentId)
                    .trim('/')
                val folder = if (volumeId.isBlank() || volumeId == "primary") {
                    relativePath
                } else {
                    val volumeName = context.getSystemService(StorageManager::class.java)
                        ?.storageVolumes
                        ?.firstOrNull { it.uuid.equals(volumeId, ignoreCase = true) }
                        ?.getDescription(context)
                        ?.takeIf { it.isNotBlank() }
                        ?: volumeId
                    if (relativePath.isEmpty()) volumeName else "$volumeName/$relativePath"
                }
                onFolderPicked?.invoke(folder)
            }
        }
    }
    val folderPicker: (onFolderPicked: (String) -> Unit) -> Unit = { onPicked ->
        onFolderPicked = onPicked
        folderPickerLauncher.launch(null)
    }
    val cacheLegacyRecordings: (String) -> Unit = { folder ->
        legacyCacheProgress = LegacyRecordingsCacheProgress(0, 0, 0)
        legacyCacheDiagnostics = null
        coroutineScope.launch {
            try {
                RecordingService.generateLegacyRecordingsCache(
                    context = context.applicationContext,
                    folder = folder,
                    sessions = state.allSessions,
                    sets = state.allSets,
                    dates = state.allDates,
                    onDiagnostics = { diagnostics ->
                        legacyCacheDiagnostics = diagnostics
                    },
                    onProgress = { processed, total, cached ->
                        legacyCacheProgress = LegacyRecordingsCacheProgress(
                            processed = processed,
                            total = total,
                            cached = cached
                        )
                    }
                )
            } catch (e: Exception) {
                Log.e("ToolsScreen", "Failed to build the legacy recordings cache", e)
            } finally {
                legacyCacheProgress = null
            }
        }
    }
    val blurBackground by animateDpAsState(
        targetValue = if (DialogOverlayState.isDialogOpen) 10.dp else 0.dp,
        animationSpec = tween(durationMillis = 350),
        label = "blurBackground"
    )
    if (state.isCleaning) {
        DeleteDialog(state = state, onEvent = onEvent, "Clear data", csvFindService)
    }
    legacyCacheProgress?.let { progress ->
        LegacyRecordingsCacheDialog(progress)
    }
    if (legacyCacheProgress == null) {
        legacyCacheDiagnostics?.let { diagnostics ->
            LegacyRecordingsCacheResultDialog(diagnostics) {
                legacyCacheDiagnostics = null
            }
        }
    }
    Scaffold(
        topBar = {
            BlurStatusBar()
        },
    ) { padding ->
        val dataExchangeCardModifier = Modifier
            .width(LocalConfiguration.current.screenWidthDp.dp - spaceFromLeft * 2)
            .shadow(
                elevation = 5.dp, shape = MaterialTheme.shapes.large
            )
        val settingsCardModifier =
            Modifier
                .width(LocalConfiguration.current.screenWidthDp.dp - spaceFromLeft * 2)
                .shadow(
                    elevation = 5.dp, shape = MaterialTheme.shapes.large
                )
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .blur(blurBackground)
                .offset(
                    y = spaceFromTop - 20.dp
                ), verticalArrangement = Arrangement.spacedBy(spaceFromLeft)
        ) {
            item {
                Spacer(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.background)
                        .height(30.dp)
                )
            }
            val sessionsCountDesc =
                if (state.allSessions.isEmpty()) "" else "${state.allSessions.size} sessions, "
            val leadsCountDesc =
                if (state.allLeads.isEmpty()) "" else "${state.allLeads.size} leads, "
            val setsCountDesc = if (state.allSets.isEmpty()) "" else "${state.allSets.size} sets, "
            val datesCountDesc =
                if (state.allDates.isEmpty()) "" else "${state.allDates.size} dates, "
            val challengesCountDesc =
                if (state.allChallenges.isEmpty()) "" else "${state.allChallenges.size} challenges, "
            val pinpointCountDesc =
                if (state.allPinPoints.isEmpty()) "" else "${state.allPinPoints.size} pin points, "
            val pingCountDesc =
                if (state.allPings.isEmpty()) "" else "${state.allPings.size} pings, "
            val sentPingCountDesc =
                if (state.allSentPings.isEmpty()) "" else "${state.allSentPings.size} sent pings, "
            val datePhaseCountDesc =
                if (state.allDatePhases.isEmpty()) "" else "${state.allDatePhases.size} date phases, "
            val dateModelCountDesc =
                if (state.allDateModels.isEmpty()) "" else "${state.allDateModels.size} date models, "
            val recordingReviewCountDesc =
                if (state.allRecordingReviews.isEmpty()) "" else "${state.allRecordingReviews.size} recording reviews, "
            val settingsCountDesc =
                if (state.allSettings.isEmpty()) "." else "${state.allSettings.size} settings."

            item {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.width(spaceFromLeft))
                    DataEntryCard(
                        state = state, onEvent = onEvent, modifier = settingsCardModifier
                    )
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.width(spaceFromLeft))
                    LiveSessionCard(
                        state = state, onEvent = onEvent, modifier = settingsCardModifier
                    )
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.width(spaceFromLeft))
                    GameCard(
                        state = state, onEvent = onEvent, modifier = settingsCardModifier
                    )
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.width(spaceFromLeft))
                    ChallengeCard(
                        state = state, onEvent = onEvent, modifier = settingsCardModifier
                    )
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.width(spaceFromLeft))
                    RecordingsCard(
                        state = state,
                        onEvent = onEvent,
                        modifier = settingsCardModifier,
                        folderPicker = folderPicker,
                        onLegacyRecordingsFolderPicked = cacheLegacyRecordings
                    )
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.width(spaceFromLeft))
                    RadioCard(
                        state = state,
                        modifier = settingsCardModifier,
                        folderPicker = folderPicker,
                        onEvent = onEvent
                    )
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.width(spaceFromLeft))
                    DashboardCard(
                        state = state, onEvent = onEvent, modifier = settingsCardModifier
                    )
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.width(spaceFromLeft))
                    ThemeCard(
                        state = state, onEvent = onEvent, modifier = settingsCardModifier
                    )
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.width(spaceFromLeft))
                    ShareCard(
                        state = state, onEvent = onEvent, modifier = settingsCardModifier
                    )
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.width(spaceFromLeft))
                    BackupCard(
                        cardTitle = "Backup",
                        cardSubtitle = csvFindService.getLastBackupDate(state.exportFolder + "/" + state.backupFolder),
                        state = state,
                        onEvent = onEvent,
                        modifier = settingsCardModifier,
                        csvFindService = csvFindService,
                        folderPicker = folderPicker
                    )
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.width(spaceFromLeft))
                    DataExchangeCard(
                        cardTitle = "Export",
                        cardSubtitle = "Holding ${sessionsCountDesc}${leadsCountDesc}${setsCountDesc}${datesCountDesc}${challengesCountDesc}${pinpointCountDesc}${pingCountDesc}${sentPingCountDesc}${datePhaseCountDesc}${dateModelCountDesc}${recordingReviewCountDesc}${settingsCountDesc}",
                        state = state,
                        onEvent = onEvent,
                        modifier = dataExchangeCardModifier,
                        sessionCsvService = sessionCsvService,
                        leadCsvService = leadCsvService,
                        dateCsvService = dateCsvService,
                        setCsvService = setCsvService,
                        challengeCsvService = challengeCsvService,
                        pinPointCsvService = pinPointCsvService,
                        pingCsvService = pingCsvService,
                        sentPingCsvService = sentPingCsvService,
                        datePhaseCsvService = datePhaseCsvService,
                        dateModelCsvService = dateModelCsvService,
                        recordingReviewCsvService = recordingReviewCsvService,
                        settingCsvService = settingCsvService,
                        csvFindService = csvFindService,
                        folderPicker = folderPicker
                    )
                }
            }
            item {
                // TODO: when pressing on "Import all" of the following card should we refresh all the import filenames? Or ask the user if he wants to refresh all the filenames or keep the current?
                // TODO: investigate why when importing without header the row count at db is the same - 1 as if we imported the file with the header set to on
                Row(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.width(spaceFromLeft))
                    DataExchangeCard(
                        cardTitle = "Import",
                        cardSubtitle = "Found ${csvFindService.findCsvFiles(state.importFolder).size} csv files in your import folder",
                        state = state,
                        onEvent = onEvent,
                        modifier = dataExchangeCardModifier,
                        sessionCsvService = sessionCsvService,
                        leadCsvService = leadCsvService,
                        dateCsvService = dateCsvService,
                        setCsvService = setCsvService,
                        challengeCsvService = challengeCsvService,
                        pinPointCsvService = pinPointCsvService,
                        pingCsvService = pingCsvService,
                        sentPingCsvService = sentPingCsvService,
                        datePhaseCsvService = datePhaseCsvService,
                        dateModelCsvService = dateModelCsvService,
                        recordingReviewCsvService = recordingReviewCsvService,
                        settingCsvService = settingCsvService,
                        csvFindService = csvFindService,
                        folderPicker = folderPicker
                    )
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.width(spaceFromLeft))
                    DeleteCard(
                        cardTitle = "Wipe out",
                        state = state,
                        onEvent = onEvent,
                        modifier = settingsCardModifier
                    )
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.width(spaceFromLeft))
                    CreditsCard(
                        state = state,
                        onEvent = onEvent,
                        modifier = settingsCardModifier,
                        currentVersion = versionName,
                        context = context
                    )
                }
            }
            item {
                Spacer(
                    modifier = Modifier.height(spaceFromTop + spaceFromBottom + spaceFromLeft * 2)
                )
            }
        }
    }
}
