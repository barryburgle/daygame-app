package com.barryburgle.gameapp.service.exchange

import android.content.Context
import android.widget.Toast
import com.barryburgle.gameapp.dao.setting.SettingDao
import com.barryburgle.gameapp.event.ToolEvent
import com.barryburgle.gameapp.model.challenge.AchievedChallenge
import com.barryburgle.gameapp.model.date.Date
import com.barryburgle.gameapp.model.date.DateModel
import com.barryburgle.gameapp.model.date.DatePhase
import com.barryburgle.gameapp.model.lead.Lead
import com.barryburgle.gameapp.model.ping.Ping
import com.barryburgle.gameapp.model.ping.SentPing
import com.barryburgle.gameapp.model.recording.RecordingReview
import com.barryburgle.gameapp.model.session.AbstractSession
import com.barryburgle.gameapp.model.session.PinPoint
import com.barryburgle.gameapp.model.set.SingleSet
import com.barryburgle.gameapp.model.setting.Setting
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
import com.barryburgle.gameapp.ui.state.ExportState
import com.barryburgle.gameapp.ui.tool.state.ToolsState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException

class DataExchangeService {

    companion object {

        val sessionCsvService: SessionCsvService = SessionCsvService()
        val leadCsvService: LeadCsvService = LeadCsvService()
        val dateCsvService: DateCsvService = DateCsvService()
        val setCsvService: SetCsvService = SetCsvService()
        val challengeCsvService: ChallengeCsvService = ChallengeCsvService()
        val pinPointCsvService: PinPointCsvService = PinPointCsvService()
        val pingCsvService: PingCsvService = PingCsvService()
        val sentPingCsvService: SentPingCsvService = SentPingCsvService()
        val datePhaseCsvService: DatePhaseCsvService = DatePhaseCsvService()
        val dateModelCsvService: DateModelCsvService = DateModelCsvService()
        val recordingReviewCsvService: RecordingReviewCsvService = RecordingReviewCsvService()
        val settingCsvService: SettingCsvService = SettingCsvService()

        suspend fun backupPingsAndSentPings(
            allPings: List<Ping>,
            allSentPings: List<SentPing>,
            lastBackup: Int,
            exportFolder: String,
            backupFolder: String,
        ) {
            withContext(Dispatchers.IO) {
                val exportFolder = exportFolder + "/" + backupFolder
                backupAndClean(
                    pingCsvService,
                    allPings,
                    exportFolder,
                    pingCsvService.getBackupFileName(),
                    true,
                    lastBackup,
                    incrementalBackup = true,
                    clean = true
                )
                // TODO: keeping the last lastBackup sentPings backup seems not to work
                // All of the past backups are kept: find why and fix in the future
                backupAndClean(
                    sentPingCsvService,
                    allSentPings,
                    exportFolder,
                    sentPingCsvService.getBackupFileName(),
                    true,
                    lastBackup,
                    incrementalBackup = true,
                    clean = true
                )
            }
        }

        suspend fun backup(
            state: ExportState
        ) {
            withContext(Dispatchers.IO) {
                backupAllAndClean(
                    state.allSessions,
                    sessionCsvService.getBackupFileName(),
                    state.allLeads,
                    leadCsvService.getBackupFileName(),
                    state.allDates,
                    dateCsvService.getBackupFileName(),
                    state.allSets,
                    setCsvService.getBackupFileName(),
                    state.allChallenges,
                    challengeCsvService.getBackupFileName(),
                    state.allPinPoints,
                    pinPointCsvService.getBackupFileName(),
                    state.allPings,
                    pingCsvService.getBackupFileName(),
                    state.allSentPings,
                    sentPingCsvService.getBackupFileName(),
                    state.allDatePhases,
                    datePhaseCsvService.getBackupFileName(),
                    state.allDateModels,
                    dateModelCsvService.getBackupFileName(),
                    state.allRecordingReviews,
                    recordingReviewCsvService.getBackupFileName(),
                    state.allSettings,
                    settingCsvService.getBackupFileName(),
                    state.exportFolder + "/" + state.backupFolder,
                    true,
                    state.lastBackup
                )
            }
        }

        fun <T : Any> backupAndClean(
            service: AbstractCsvService<T>,
            objects: List<T>,
            exportFolder: String,
            fileName: String,
            exportHeader: Boolean,
            lastBackup: Int,
            incrementalBackup: Boolean,
            clean: Boolean,
        ) {
            fun exportValidAndClean() {
                val justExportedIsValid =
                    exportAndValidate(service, exportFolder, fileName, exportHeader)
                if (justExportedIsValid && clean) {
                    service.cleanBackupFolder(exportFolder, lastBackup)
                }
            }

            service.setExportObjects(objects)
            if (!incrementalBackup || !service.validateExportedFileAgainstExportState(
                    exportFolder,
                    exportHeader, // Validate against the same header setting used to write the file:
                    service.getBackupFileName()
                )
            ) {
                exportValidAndClean()
            }
        }

        fun <T : Any> exportAndValidate(
            service: AbstractCsvService<T>,
            exportFolder: String,
            fileName: String,
            exportHeader: Boolean,
            objects: List<T>? = null
        ): Boolean {
            if (objects != null) {
                service.setExportObjects(objects)
            }
            service.exportRows(exportFolder, fileName, exportHeader)
            val justExportedIsValid =
                service.validateExportedFileAgainstExportState(exportFolder, exportHeader, fileName)
            return justExportedIsValid
        }

        fun backupAllAndClean(
            allSessions: List<AbstractSession>,
            exportSessionsFileName: String,
            allLeads: List<Lead>,
            exportLeadsFileName: String,
            allDates: List<Date>,
            exportDatesFileName: String,
            allSets: List<SingleSet>,
            exportSetsFileName: String,
            allChallenges: List<AchievedChallenge>,
            exportChallengesFileName: String,
            allPinPoints: List<PinPoint>,
            exportPinPointsFileName: String,
            allPings: List<Ping>,
            exportPingsFileName: String,
            allSentPings: List<SentPing>,
            exportSentPingsFileName: String,
            allDatePhases: List<DatePhase>,
            exportDatePhasesFileName: String,
            allDateModels: List<DateModel>,
            exportDateModelsFileName: String,
            allRecordingReviews: List<RecordingReview>,
            exportRecordingReviewsFileName: String,
            allSettings: List<Setting>,
            exportSettingsFileName: String,
            exportFolder: String,
            exportHeader: Boolean,
            lastBackup: Int
        ) {
            backupAndClean(
                sessionCsvService,
                allSessions,
                exportFolder,
                exportSessionsFileName,
                exportHeader,
                lastBackup,
                true,
                true
            )
            backupAndClean(
                leadCsvService,
                allLeads,
                exportFolder,
                exportLeadsFileName,
                exportHeader,
                lastBackup,
                true,
                true
            )
            backupAndClean(
                dateCsvService,
                allDates,
                exportFolder,
                exportDatesFileName,
                exportHeader,
                lastBackup,
                true,
                true
            )
            backupAndClean(
                setCsvService,
                allSets,
                exportFolder,
                exportSetsFileName,
                exportHeader,
                lastBackup,
                true,
                true
            )
            backupAndClean(
                challengeCsvService,
                allChallenges,
                exportFolder,
                exportChallengesFileName,
                exportHeader,
                lastBackup,
                true,
                true
            )
            backupAndClean(
                pinPointCsvService,
                allPinPoints,
                exportFolder,
                exportPinPointsFileName,
                exportHeader,
                lastBackup,
                true,
                true
            )
            backupAndClean(
                pingCsvService,
                allPings,
                exportFolder,
                exportPingsFileName,
                exportHeader,
                lastBackup,
                true,
                true
            )
            backupAndClean(
                sentPingCsvService,
                allSentPings,
                exportFolder,
                exportSentPingsFileName,
                exportHeader,
                lastBackup,
                true,
                true
            )
            backupAndClean(
                datePhaseCsvService,
                allDatePhases,
                exportFolder,
                exportDatePhasesFileName,
                exportHeader,
                lastBackup,
                true,
                true
            )
            backupAndClean(
                dateModelCsvService,
                allDateModels,
                exportFolder,
                exportDateModelsFileName,
                exportHeader,
                lastBackup,
                true,
                true
            )
            backupAndClean(
                recordingReviewCsvService,
                allRecordingReviews,
                exportFolder,
                exportRecordingReviewsFileName,
                exportHeader,
                lastBackup,
                true,
                true
            )
            // We need to filter out from backup the changelog because it causes backup validation
            // problems: no need to store it as publicly available
            backupAndClean(
                settingCsvService,
                allSettings.filterNot { it.id == SettingDao.LATEST_CHANGELOG_ID },
                exportFolder,
                exportSettingsFileName,
                exportHeader,
                lastBackup,
                true,
                true
            )
        }

        fun export(
            allSessions: List<AbstractSession>,
            exportSessionsFileName: String,
            allLeads: List<Lead>,
            exportLeadsFileName: String,
            allDates: List<Date>,
            exportDatesFileName: String,
            allSets: List<SingleSet>,
            exportSetsFileName: String,
            allChallenges: List<AchievedChallenge>,
            exportChallengesFileName: String,
            allPinPoints: List<PinPoint>,
            exportPinPointsFileName: String,
            allDatePhases: List<DatePhase>,
            exportDatePhasesFileName: String,
            allDateModels: List<DateModel>,
            exportDateModelsFileName: String,
            allRecordingReviews: List<RecordingReview>,
            exportRecordingReviewsFileName: String,
            allSettings: List<Setting>,
            exportSettingsFileName: String,
            exportFolder: String,
            exportHeader: Boolean
        ): Boolean {
            val validSessionExport = exportAndValidate(
                sessionCsvService,
                exportFolder, exportSessionsFileName, exportHeader,
                allSessions
            )
            val validLeadExport = exportAndValidate(
                leadCsvService,
                exportFolder, exportLeadsFileName, exportHeader,
                allLeads
            )
            val validDateExport = exportAndValidate(
                dateCsvService,
                exportFolder, exportDatesFileName, exportHeader,
                allDates
            )
            val validSetExport = exportAndValidate(
                setCsvService,
                exportFolder, exportSetsFileName, exportHeader,
                allSets
            )
            val validChallengeExport = exportAndValidate(
                challengeCsvService,
                exportFolder, exportChallengesFileName, exportHeader,
                allChallenges
            )
            val validPinPointExport = exportAndValidate(
                pinPointCsvService,
                exportFolder, exportPinPointsFileName, exportHeader,
                allPinPoints
            )
            val validDatePhaseExport = exportAndValidate(
                datePhaseCsvService,
                exportFolder, exportDatePhasesFileName, exportHeader,
                allDatePhases
            )
            val validDateModelExport = exportAndValidate(
                dateModelCsvService,
                exportFolder, exportDateModelsFileName, exportHeader,
                allDateModels
            )
            val validRecordingReviewExport = exportAndValidate(
                recordingReviewCsvService,
                exportFolder, exportRecordingReviewsFileName, exportHeader,
                allRecordingReviews
            )
            // We need to filter out from export the changelog because it causes backup validation
            // problems: no need to store it as publicly available
            val validSettingExport = exportAndValidate(
                settingCsvService,
                exportFolder, exportSettingsFileName, exportHeader,
                allSettings.filterNot { it.id == SettingDao.LATEST_CHANGELOG_ID }
            )
            return validSessionExport && validLeadExport && validDateExport && validSetExport && validChallengeExport && validPinPointExport && validDatePhaseExport && validDateModelExport && validRecordingReviewExport && validSettingExport
        }

        fun import(
            importSessionsFileName: String,
            importLeadsFileName: String,
            importDatesFileName: String,
            importSetsFileName: String,
            importChallengesFileName: String,
            importPinPointsFileName: String,
            importPingsFileName: String,
            importSentPingsFileName: String,
            importDatePhasesFileName: String,
            importDateModelsFileName: String,
            importRecordingReviewsFileName: String,
            importSettingsFileName: String,
            importFolder: String,
            importHeader: Boolean,
            onEvent: (ToolEvent) -> Unit
        ): Boolean {
            fun <T> safeImport(importAction: () -> T, eventBuilder: (T) -> ToolEvent): Boolean {
                try {
                    onEvent(eventBuilder(importAction()))
                    return true
                } catch (e: java.io.FileNotFoundException) {
                    // File not found, skip importing this specific entity
                    return false
                }
            }

            var sessionsImported = safeImport(
                {
                    sessionCsvService.importRows(
                        importFolder,
                        importSessionsFileName,
                        importHeader
                    )
                },
                { ToolEvent.SetAllSessions(it) }
            )

            var leadsImported = safeImport(
                { leadCsvService.importRows(importFolder, importLeadsFileName, importHeader) },
                { ToolEvent.SetAllLeads(it) }
            )
            var datesImported = safeImport(
                { dateCsvService.importRows(importFolder, importDatesFileName, importHeader) },
                { ToolEvent.SetAllDates(it) }
            )
            var setsImported = safeImport(
                { setCsvService.importRows(importFolder, importSetsFileName, importHeader) },
                { ToolEvent.SetAllSets(it) }
            )
            var challengesImported = safeImport(
                {
                    challengeCsvService.importRows(
                        importFolder,
                        importChallengesFileName,
                        importHeader
                    )
                },
                { ToolEvent.SetAllChallenges(it) }
            )
            var pinPointsImported = safeImport(
                {
                    pinPointCsvService.importRows(
                        importFolder,
                        importPinPointsFileName,
                        importHeader
                    )
                },
                { ToolEvent.SetAllPinPoints(it) }
            )
            var pingsImported = safeImport(
                {
                    pingCsvService.importRows(
                        importFolder,
                        importPingsFileName,
                        importHeader
                    )
                },
                { ToolEvent.SetAllPings(it) }
            )
            var sentPingsImported = safeImport(
                {
                    sentPingCsvService.importRows(
                        importFolder,
                        importSentPingsFileName,
                        importHeader
                    )
                },
                { ToolEvent.SetAllSentPings(it) }
            )
            var datePhasesImported = safeImport(
                {
                    datePhaseCsvService.importRows(
                        importFolder,
                        importDatePhasesFileName,
                        importHeader
                    )
                },
                { ToolEvent.SetAllDatePhases(it) }
            )
            var dateModelsImported = safeImport(
                {
                    dateModelCsvService.importRows(
                        importFolder,
                        importDateModelsFileName,
                        importHeader
                    )
                },
                { ToolEvent.SetAllDateModels(it) }
            )
            var recordingReviewsImported = safeImport(
                {
                    recordingReviewCsvService.importRows(
                        importFolder,
                        importRecordingReviewsFileName,
                        importHeader
                    )
                },
                { ToolEvent.SetAllRecordingReviews(it) }
            )
            var settingsImported = safeImport(
                {
                    settingCsvService.importRows(
                        importFolder,
                        importSettingsFileName,
                        importHeader
                    )
                },
                { ToolEvent.SetAllSettings(it) }
            )
            return sessionsImported && leadsImported && datesImported && setsImported && challengesImported && pinPointsImported && pingsImported && sentPingsImported && datePhasesImported && dateModelsImported && recordingReviewsImported && settingsImported
        }

        fun exportAll(
            state: ExportState,
            exportHeader: Boolean,
            localContext: Context
        ) {
            val validExport = export(
                state.allSessions,
                state.exportSessionsFileName,
                state.allLeads,
                state.exportLeadsFileName,
                state.allDates,
                state.exportDatesFileName,
                state.allSets,
                state.exportSetsFileName,
                state.allChallenges,
                state.exportChallengesFileName,
                state.allPinPoints,
                state.exportPinPointsFileName,
                state.allDatePhases,
                state.exportDatePhasesFileName,
                state.allDateModels,
                state.exportDateModelsFileName,
                state.allRecordingReviews,
                state.exportRecordingReviewsFileName,
                state.allSettings,
                state.exportSettingsFileName,
                state.exportFolder,
                exportHeader
            )
            if (validExport) {
                Toast.makeText(
                    localContext,
                    "Successfully exported all tables",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                Toast.makeText(
                    localContext,
                    "Error: partially exported data",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        fun importAll(
            state: ToolsState,
            fromBackupFolder: Boolean,
            csvFindService: CSVFindService,
            localContext: Context,
            onEvent: (ToolEvent) -> Unit
        ) {
            try {
                val importSessionsFileName =
                    if (!fromBackupFolder) state.importSessionsFileName else csvFindService.getLastFilenameInFolder(
                        state.importFolder + "/" + state.backupFolder,
                        "session"
                    )
                val importLeadsFileName =
                    if (!fromBackupFolder) state.importLeadsFileName else csvFindService.getLastFilenameInFolder(
                        state.importFolder + "/" + state.backupFolder,
                        "lead"
                    )
                val importDatesFileName =
                    if (!fromBackupFolder) state.importDatesFileName else csvFindService.getLastFilenameInFolder(
                        state.importFolder + "/" + state.backupFolder,
                        "date"
                    )
                val importSetsFileName =
                    if (!fromBackupFolder) state.importSetsFileName else csvFindService.getLastFilenameInFolder(
                        state.importFolder + "/" + state.backupFolder,
                        "set"
                    )
                val importChallengesFileName =
                    if (!fromBackupFolder) state.importChallengesFileName else csvFindService.getLastFilenameInFolder(
                        state.importFolder + "/" + state.backupFolder,
                        "challenge"
                    )
                val importPinPointsFileName =
                    if (!fromBackupFolder) state.importPinPointsFileName else csvFindService.getLastFilenameInFolder(
                        state.importFolder + "/" + state.backupFolder,
                        "pinpoint"
                    )
                val importPingsFileName =
                    if (!fromBackupFolder) state.importPingsFileName else csvFindService.getLastFilenameInFolder(
                        state.importFolder + "/" + state.backupFolder,
                        "ping"
                    )
                val importSentPingsFileName =
                    if (!fromBackupFolder) state.importSentPingsFileName else csvFindService.getLastFilenameInFolder(
                        state.importFolder + "/" + state.backupFolder,
                        "sent_ping"
                    )
                val importDatePhasesFileName =
                    if (!fromBackupFolder) state.importDatePhasesFileName else csvFindService.getLastFilenameInFolder(
                        state.importFolder + "/" + state.backupFolder,
                        "date_phase"
                    )
                val importDateModelsFileName =
                    if (!fromBackupFolder) state.importDateModelsFileName else csvFindService.getLastFilenameInFolder(
                        state.importFolder + "/" + state.backupFolder,
                        "date_model"
                    )
                val importRecordingReviewsFileName =
                    if (!fromBackupFolder) state.importRecordingReviewsFileName else csvFindService.getLastFilenameInFolder(
                        state.importFolder + "/" + state.backupFolder,
                        "recording_review"
                    )
                val importSettingsFileName =
                    if (!fromBackupFolder) state.importSettingsFileName else csvFindService.getLastFilenameInFolder(
                        state.importFolder + "/" + state.backupFolder,
                        "setting"
                    )
                val importFolder =
                    if (!fromBackupFolder) state.importFolder else state.importFolder + "/" + state.backupFolder
                val allImported = import(
                    importSessionsFileName,
                    importLeadsFileName,
                    importDatesFileName,
                    importSetsFileName,
                    importChallengesFileName,
                    importPinPointsFileName,
                    importPingsFileName,
                    importSentPingsFileName,
                    importDatePhasesFileName,
                    importDateModelsFileName,
                    importRecordingReviewsFileName,
                    importSettingsFileName,
                    importFolder,
                    true,
                    onEvent
                )
                var importDescription = "all"
                if (!allImported) {
                    importDescription = "your"
                }
                Toast.makeText(
                    localContext,
                    "Successfully imported ${importDescription} tables",
                    Toast.LENGTH_SHORT
                ).show()
            } catch (fileNotFoundException: FileNotFoundException) {
                Toast.makeText(
                    localContext,
                    fileNotFoundException.message,
                    Toast.LENGTH_SHORT
                ).show()
            } catch (indexOutOfBoundsException: IndexOutOfBoundsException) {
                Toast.makeText(
                    localContext,
                    "Impossible to import backup: no files in backup folder",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
}