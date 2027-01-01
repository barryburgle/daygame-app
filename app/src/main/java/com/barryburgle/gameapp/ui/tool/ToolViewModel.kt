package com.barryburgle.gameapp.ui.tool

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barryburgle.gameapp.dao.challenge.ChallengeDao
import com.barryburgle.gameapp.dao.date.DateDao
import com.barryburgle.gameapp.dao.date.DateModelDao
import com.barryburgle.gameapp.dao.date.DatePhaseDao
import com.barryburgle.gameapp.dao.lead.LeadDao
import com.barryburgle.gameapp.dao.ping.PingDao
import com.barryburgle.gameapp.dao.ping.SentPingDao
import com.barryburgle.gameapp.dao.pinpoint.PinPointDao
import com.barryburgle.gameapp.dao.recording.RecordingReviewDao
import com.barryburgle.gameapp.dao.session.AbstractSessionDao
import com.barryburgle.gameapp.dao.set.SetDao
import com.barryburgle.gameapp.dao.setting.SettingDao
import com.barryburgle.gameapp.event.ToolEvent
import com.barryburgle.gameapp.model.challenge.AchievedChallenge
import com.barryburgle.gameapp.model.date.Date
import com.barryburgle.gameapp.model.date.DateModel
import com.barryburgle.gameapp.model.date.DatePhase
import com.barryburgle.gameapp.model.enums.AudioPlaybackEffectPercent
import com.barryburgle.gameapp.model.enums.AudioRecordingQualityEnum
import com.barryburgle.gameapp.model.lead.Lead
import com.barryburgle.gameapp.model.ping.Ping
import com.barryburgle.gameapp.model.ping.SentPing
import com.barryburgle.gameapp.model.recording.RecordingReview
import com.barryburgle.gameapp.model.session.AbstractSession
import com.barryburgle.gameapp.model.session.PinPoint
import com.barryburgle.gameapp.model.set.SingleSet
import com.barryburgle.gameapp.model.setting.Setting
import com.barryburgle.gameapp.service.recording.RecordingService
import com.barryburgle.gameapp.ui.CombineEighteen
import com.barryburgle.gameapp.ui.CombineFive
import com.barryburgle.gameapp.ui.CombineFour
import com.barryburgle.gameapp.ui.CombineFourteen
import com.barryburgle.gameapp.ui.CombineFiftheen
import com.barryburgle.gameapp.ui.CombineSix
import com.barryburgle.gameapp.ui.CombineTwelve
import com.barryburgle.gameapp.ui.CombineTwentyone
import com.barryburgle.gameapp.ui.tool.state.ToolsState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ToolViewModel(
    private val abstractSessionDao: AbstractSessionDao,
    private val leadDao: LeadDao,
    private val dateDao: DateDao,
    private val setDao: SetDao,
    private val challengeDao: ChallengeDao,
    private val pinPointDao: PinPointDao,
    private val pingDao: PingDao,
    private val sentPingDao: SentPingDao,
    private val datePhaseDao: DatePhaseDao,
    private val dateModelDao: DateModelDao,
    private val recordingReviewDao: RecordingReviewDao,
    private val settingDao: SettingDao
) : ViewModel() {
    private val _state =
        MutableStateFlow(ToolsState())

    private val settingsBeingWritten = mutableMapOf<String, String>()

    private fun settingText(settingId: String, fromDatabase: String, inMemory: String): String {
        val writtenValue = settingsBeingWritten[settingId] ?: return fromDatabase
        if (writtenValue == fromDatabase) {
            settingsBeingWritten.remove(settingId)
            return fromDatabase
        }
        return inMemory
    }

    private fun persistSetting(setting: Setting) {
        settingsBeingWritten[setting.id] = setting.value
        viewModelScope.launch { settingDao.insert(setting) }
    }

    val _allEntitiesState: Flow<AllEntitiesState> = CombineTwelve(
        abstractSessionDao.getAll(),
        leadDao.getAll(),
        dateDao.getAll(),
        setDao.getAll(),
        challengeDao.getAll(),
        pinPointDao.getAll(),
        pingDao.getAll(),
        sentPingDao.getAll(),
        datePhaseDao.getAll(),
        dateModelDao.getAll(),
        recordingReviewDao.getAll(),
        settingDao.getAll()
    ) { allSessions, allLeads, allDates, allSets, allChallenges, allPinPoints, allPings, allSentPings, allDatePhases, allDateModels, allRecordingReviews, allSettings ->
        AllEntitiesState(
            allSessions = allSessions,
            allLeads = allLeads,
            allDates = allDates,
            allSets = allSets,
            allChallenges = allChallenges,
            allPinPoints = allPinPoints,
            allPings = allPings,
            allSentPings = allSentPings,
            allDatePhases = allDatePhases,
            allDateModels = allDateModels,
            allRecordingReviews = allRecordingReviews,
            allSettings = allSettings
        )
    }
    val _settingFilenameState: Flow<SettingFilenameState> = CombineEighteen(
        settingDao.getExportSessionsFilename(),
        settingDao.getImportSessionsFilename(),
        settingDao.getExportLeadsFilename(),
        settingDao.getImportLeadsFilename(),
        settingDao.getExportSetsFilename(),
        settingDao.getImportSetsFilename(),
        settingDao.getExportChallengesFilename(),
        settingDao.getImportChallengesFilename(),
        settingDao.getExportPinPointsFilename(),
        settingDao.getImportPinPointsFilename(),
        settingDao.getExportPingsFilename(),
        settingDao.getImportPingsFilename(),
        settingDao.getExportSentPingsFilename(),
        settingDao.getImportSentPingsFilename(),
        settingDao.getExportRecordingReviewsFilename(),
        settingDao.getImportRecordingReviewsFilename(),
        settingDao.getExportSettingsFilename(),
        settingDao.getImportSettingsFilename()
    ) { exportSessions, importSessions, exportLeads, importLeads, exportSets, importSets, exportChallenges, importChallenges, exportPinPoints, importPinPoints, exportPings, importPings, exportSentPings, importSentPings, exportRecordingReviews, importRecordingReviews, exportSettings, importSettings ->
        SettingFilenameState(
            exportSessionsFilename = exportSessions,
            importSessionsFilename = importSessions,
            exportLeadsFilename = exportLeads,
            importLeadsFilename = importLeads,
            exportSetsFilename = exportSets,
            importSetsFilename = importSets,
            exportChallengesFilename = exportChallenges,
            importChallengesFilename = importChallenges,
            exportPinPointsFilename = exportPinPoints,
            importPinPointsFilename = importPinPoints,
            exportPingsFilename = exportPings,
            importPingsFilename = importPings,
            exportSentPingsFilename = exportSentPings,
            importSentPingsFilename = importSentPings,
            exportRecordingReviewsFilename = exportRecordingReviews,
            importRecordingReviewsFilename = importRecordingReviews,
            exportSettingsFilename = exportSettings,
            importSettingsFilename = importSettings,
        )
    }
    val _dateFilenameState: Flow<DateFilenameState> = CombineSix(
        settingDao.getExportDatesFilename(),
        settingDao.getImportDatesFilename(),
        settingDao.getExportDatePhasesFilename(),
        settingDao.getImportDatePhasesFilename(),
        settingDao.getExportDateModelsFilename(),
        settingDao.getImportDateModelsFilename()
    ) { exportDates, importDates, exportDatePhases, importDatePhases, exportDateModels, importDateModels ->
        DateFilenameState(
            exportDatesFilename = exportDates,
            importDatesFilename = importDates,
            exportDatePhasesFilename = exportDatePhases,
            importDatePhasesFilename = importDatePhases,
            exportDateModelsFilename = exportDateModels,
            importDateModelsFilename = importDateModels
        )
    }
    val _importExportSettingState: Flow<ImportExportSettingState> = CombineFive(
        settingDao.getExportFolder(),
        settingDao.getImportFolder(),
        settingDao.getExportHeaderFlag(),
        settingDao.getImportHeaderFlag(),
        settingDao.getBackupActiveFlag()
    ) { exportFolder, importFolder, exportHeader, importHeader, backupActive ->
        ImportExportSettingState(
            exportFolder = exportFolder,
            importFolder = importFolder,
            exportHeader = exportHeader,
            importHeader = importHeader,
            backupActive = backupActive
        )
    }
    val _generalSettingState: Flow<GeneralSettingState> = CombineFourteen(
        settingDao.getBackupFolder(),
        settingDao.getNotificationTime(),
        settingDao.getSuggestLeadsNationality(),
        settingDao.getShownNationalities(),
        settingDao.getThemeSysFollow(),
        settingDao.getTheme(),
        settingDao.getSimplePlusOneReport(),
        settingDao.getNeverShareLeadInfo(),
        settingDao.getCopyReportOnClipboard(),
        settingDao.getShowCurrentWeekSummary(),
        settingDao.getShowCurrentMonthSummary(),
        settingDao.getShowCurrentChallengeSummary(),
        settingDao.getArchiveBackupFolder(),
        settingDao.getIsCleaning()
    ) { backupFolder, notificationTime, suggestLeadsNationality, shownNationalities, themeSysFollow, themeId, simplePlusOneReport, neverShareLead, copyReportOnClipboard, showCurrentWeekSummary, showCurrentMonthSummary, showCurrentChallengeSummary, archiveBackupFolder, isCleaning ->
        GeneralSettingState(
            backupFolder = backupFolder,
            notificationTime = notificationTime,
            suggestLeadsNationality = suggestLeadsNationality,
            shownNationalities = shownNationalities,
            themeSysFollow = themeSysFollow,
            themeId = themeId,
            simplePlusOneReport = simplePlusOneReport,
            neverShareLeadInfo = neverShareLead,
            copyReportOnClipboard = copyReportOnClipboard,
            showCurrentWeekSummary = showCurrentWeekSummary,
            showCurrentMonthSummary = showCurrentMonthSummary,
            showCurrentChallengeSummary = showCurrentChallengeSummary,
            archiveBackupFolder = archiveBackupFolder,
            isCleaning = isCleaning
        )
    }

    val _liveSessionSettingState: Flow<LiveSessionSettingState> = CombineFiftheen(
        settingDao.getPinPointInteractions(),
        settingDao.getGenerateiDate(),
        settingDao.getFollowCount(),
        settingDao.getWriteHerAfterReminderEnabled(),
        settingDao.getWriteHerReminderInterval(),
        settingDao.getPullOClockReminderInterval(),
        settingDao.getAudioRecordingQuality(),
        settingDao.getTriggerPullOClockWithRecordingsEnabled(),
        settingDao.getStopRecordingOnNewEntryEnabled(),
        settingDao.getLiveSessionNotificationEnabled(),
        settingDao.getLiveSessionSittingReminderEnabled(),
        settingDao.getLiveSessionSittingReminderInterval(),
        settingDao.getShowStickingPointsInLiveSessionNotificationEnabled(),
        settingDao.getLiveSessionShareEnabled(),
        settingDao.getLiveSessionShakeDiceEnabled()
    ) { pinPointInteractions, generateiDate, followCount, writeHerAfterReminderEnabled, writeHerReminderInterval, pullOClockReminderInterval, audioRecordingQuality, triggerPullOClockWithRecordingsEnable, stopRecordingOnNewEntryEnable, liveSessionNotificationEnabled, liveSessionSittingReminderEnabled, liveSessionSittingReminderInterval, showStickingPointsInLiveSessionNotificationEnabled, liveSessionShareEnabled, liveSessionShakeDiceEnabled ->
        LiveSessionSettingState(
            pinPointInteractions = pinPointInteractions,
            generateiDate = generateiDate,
            followCount = followCount,
            writeHerAfterReminderEnabled = writeHerAfterReminderEnabled,
            writeHerReminderInterval = writeHerReminderInterval,
            pullOClockReminderInterval = pullOClockReminderInterval,
            audioRecordingQuality = audioRecordingQuality,
            triggerPullOClockWithRecordingsEnable = triggerPullOClockWithRecordingsEnable,
            stopRecordingOnNewEntryEnable = stopRecordingOnNewEntryEnable,
            liveSessionNotificationEnabled = liveSessionNotificationEnabled,
            liveSessionSittingReminderEnabled = liveSessionSittingReminderEnabled,
            liveSessionSittingReminderInterval = liveSessionSittingReminderInterval,
            showStickingPointsInLiveSessionNotificationEnabled = showStickingPointsInLiveSessionNotificationEnabled,
            liveSessionShareEnabled = liveSessionShareEnabled,
            liveSessionShakeDiceEnabled = liveSessionShakeDiceEnabled
        )
    }
    private val _averageLast = settingDao.getAverageLast()
    private val _latestAvailable = settingDao.getLatestAvailable()
    private val _latestPublishDate = settingDao.getLatestPublishDate()
    private val _latestChangelog = settingDao.getLatestChangelog()
    private val _latestDownloadUrl = settingDao.getLatestDownloadUrl()
    private val _lastSessionsShown = settingDao.getLastSessionsShown()
    private val _lastWeeksShown = settingDao.getLastWeeksShown()
    private val _lastMonthsShown = settingDao.getLastMonthsShown()
    private val _recordingsFolder = settingDao.getRecordingsFolder()
    private val _recordingsEnabled = settingDao.getRecordingsEnabled()
    private val _syncLegacyRecordings = settingDao.getSyncLegacyRecordings()
    private val _legacyRecordingsFolder = settingDao.getLegacyRecordingsFolder()
    private val _radioFolder = settingDao.getRadioFolder()
    private val _radioEnabled = settingDao.getRadioEnabled()
    private val _radioStartFromBeginning = settingDao.getRadioStartFromBeginning()
    private val _radioSettings = kotlinx.coroutines.flow.combine(
        _radioFolder, _radioEnabled, _radioStartFromBeginning
    ) { folder, enabled, startFromBeginning ->
        Triple(folder, enabled, startFromBeginning)
    }
    private val _playbackEffectsSettings = CombineFour(
        settingDao.getNoiseSuppressionEnabled(),
        settingDao.getNoiseSuppressionPercent(),
        settingDao.getAudioCompressionEnabled(),
        settingDao.getAudioCompressionPercent()
    ) { noiseSuppressionEnabled, noiseSuppressionPercent, audioCompressionEnabled, audioCompressionPercent ->
        PlaybackEffectsSettingState(
            noiseSuppressionEnabled = noiseSuppressionEnabled,
            noiseSuppressionPercent = noiseSuppressionPercent,
            audioCompressionEnabled = audioCompressionEnabled,
            audioCompressionPercent = audioCompressionPercent
        )
    }
    val state =
        CombineTwentyone(
            _state,
            _allEntitiesState,
            _importExportSettingState,
            _settingFilenameState,
            _dateFilenameState,
            _generalSettingState,
            _liveSessionSettingState,
            _averageLast,
            _latestAvailable,
            _latestPublishDate,
            _latestChangelog,
            _latestDownloadUrl,
            _lastSessionsShown,
            _lastWeeksShown,
            _lastMonthsShown,
            _recordingsFolder,
            _recordingsEnabled,
            _syncLegacyRecordings,
            _legacyRecordingsFolder,
            _playbackEffectsSettings,
            _radioSettings
        ) { state, allEntitiesState, importExportSettingState, settingFilenameState, dateFilenameState, generalSettingState, liveSessionSettingState, averageLast, latestAvailable, latestPublishDate, latestChangelog, latestDownloadUrl, lastSessionsShown, lastWeeksShown, lastMonthsShown, recordingsFolder, recordingsEnabled, syncLegacyRecordings, legacyRecordingsFolder, playbackEffectsSettings, radioSettings ->
            state.copy(
                exportSessionsFileName = settingText(
                    SettingDao.EXPORT_SESSIONS_FILE_NAME_ID,
                    settingFilenameState.exportSessionsFilename,
                    state.exportSessionsFileName
                ),
                importSessionsFileName = settingText(
                    SettingDao.IMPORT_SESSIONS_FILE_NAME_ID,
                    settingFilenameState.importSessionsFilename,
                    state.importSessionsFileName
                ),
                exportLeadsFileName = settingText(
                    SettingDao.EXPORT_LEADS_FILE_NAME_ID,
                    settingFilenameState.exportLeadsFilename,
                    state.exportLeadsFileName
                ),
                importLeadsFileName = settingText(
                    SettingDao.IMPORT_LEADS_FILE_NAME_ID,
                    settingFilenameState.importLeadsFilename,
                    state.importLeadsFileName
                ),
                exportDatesFileName = settingText(
                    SettingDao.EXPORT_DATES_FILE_NAME_ID,
                    dateFilenameState.exportDatesFilename,
                    state.exportDatesFileName
                ),
                importDatesFileName = settingText(
                    SettingDao.IMPORT_DATES_FILE_NAME_ID,
                    dateFilenameState.importDatesFilename,
                    state.importDatesFileName
                ),
                exportDatePhasesFileName = settingText(
                    SettingDao.EXPORT_DATE_PHASES_FILE_NAME_ID,
                    dateFilenameState.exportDatePhasesFilename,
                    state.exportDatePhasesFileName
                ),
                importDatePhasesFileName = settingText(
                    SettingDao.IMPORT_DATE_PHASES_FILE_NAME_ID,
                    dateFilenameState.importDatePhasesFilename,
                    state.importDatePhasesFileName
                ),
                exportDateModelsFileName = settingText(
                    SettingDao.EXPORT_DATE_MODELS_FILE_NAME_ID,
                    dateFilenameState.exportDateModelsFilename,
                    state.exportDateModelsFileName
                ),
                importDateModelsFileName = settingText(
                    SettingDao.IMPORT_DATE_MODELS_FILE_NAME_ID,
                    dateFilenameState.importDateModelsFilename,
                    state.importDateModelsFileName
                ),
                exportRecordingReviewsFileName = settingText(
                    SettingDao.EXPORT_RECORDING_REVIEWS_FILE_NAME_ID,
                    settingFilenameState.exportRecordingReviewsFilename,
                    state.exportRecordingReviewsFileName
                ),
                importRecordingReviewsFileName = settingText(
                    SettingDao.IMPORT_RECORDING_REVIEWS_FILE_NAME_ID,
                    settingFilenameState.importRecordingReviewsFilename,
                    state.importRecordingReviewsFileName
                ),
                exportSetsFileName = settingText(
                    SettingDao.EXPORT_SETS_FILE_NAME_ID,
                    settingFilenameState.exportSetsFilename,
                    state.exportSetsFileName
                ),
                importSetsFileName = settingText(
                    SettingDao.IMPORT_SETS_FILE_NAME_ID,
                    settingFilenameState.importSetsFilename,
                    state.importSetsFileName
                ),
                exportChallengesFileName = settingText(
                    SettingDao.EXPORT_CHALLENGES_FILE_NAME_ID,
                    settingFilenameState.exportChallengesFilename,
                    state.exportChallengesFileName
                ),
                importChallengesFileName = settingText(
                    SettingDao.IMPORT_CHALLENGES_FILE_NAME_ID,
                    settingFilenameState.importChallengesFilename,
                    state.importChallengesFileName
                ),
                exportPinPointsFileName = settingText(
                    SettingDao.EXPORT_PINPOINTS_FILE_NAME_ID,
                    settingFilenameState.exportPinPointsFilename,
                    state.exportPinPointsFileName
                ),
                importPinPointsFileName = settingText(
                    SettingDao.IMPORT_PINPOINTS_FILE_NAME_ID,
                    settingFilenameState.importPinPointsFilename,
                    state.importPinPointsFileName
                ),
                exportPingsFileName = settingText(
                    SettingDao.EXPORT_PINGS_FILE_NAME_ID,
                    settingFilenameState.exportPingsFilename,
                    state.exportPingsFileName
                ),
                importPingsFileName = settingText(
                    SettingDao.IMPORT_PINGS_FILE_NAME_ID,
                    settingFilenameState.importPingsFilename,
                    state.importPingsFileName
                ),
                exportSentPingsFileName = settingText(
                    SettingDao.EXPORT_SENT_PINGS_FILE_NAME_ID,
                    settingFilenameState.exportSentPingsFilename,
                    state.exportSentPingsFileName
                ),
                importSentPingsFileName = settingText(
                    SettingDao.IMPORT_SENT_PINGS_FILE_NAME_ID,
                    settingFilenameState.importSentPingsFilename,
                    state.importSentPingsFileName
                ),
                exportSettingsFileName = settingText(
                    SettingDao.EXPORT_SETTINGS_FILE_NAME_ID,
                    settingFilenameState.exportSettingsFilename,
                    state.exportSettingsFileName
                ),
                importSettingsFileName = settingText(
                    SettingDao.IMPORT_SETTINGS_FILE_NAME_ID,
                    settingFilenameState.importSettingsFilename,
                    state.importSettingsFileName
                ),
                archiveBackupFolder = generalSettingState.archiveBackupFolder.toBoolean(),
                isCleaning = generalSettingState.isCleaning.toBoolean(),
                themeSysFollow = generalSettingState.themeSysFollow.toBoolean(),
                theme = generalSettingState.themeId,
                exportFolder = settingText(
                    SettingDao.EXPORT_FOLDER_ID,
                    importExportSettingState.exportFolder,
                    state.exportFolder
                ),
                importFolder = settingText(
                    SettingDao.IMPORT_FOLDER_ID,
                    importExportSettingState.importFolder,
                    state.importFolder
                ),
                backupFolder = settingText(
                    SettingDao.BACKUP_FOLDER_ID,
                    generalSettingState.backupFolder,
                    state.backupFolder
                ),
                notificationTime = generalSettingState.notificationTime,
                allSessions = allEntitiesState.allSessions,
                allLeads = allEntitiesState.allLeads,
                allDates = allEntitiesState.allDates,
                allSets = allEntitiesState.allSets,
                allChallenges = allEntitiesState.allChallenges,
                allPinPoints = allEntitiesState.allPinPoints,
                allPings = allEntitiesState.allPings,
                allSentPings = allEntitiesState.allSentPings,
                allDatePhases = allEntitiesState.allDatePhases,
                allDateModels = allEntitiesState.allDateModels,
                allRecordingReviews = allEntitiesState.allRecordingReviews,
                allSettings = allEntitiesState.allSettings,
                lastSessionAverageQuantity = averageLast,
                exportHeader = importExportSettingState.exportHeader.toBoolean(),
                importHeader = importExportSettingState.importHeader.toBoolean(),
                backupActive = importExportSettingState.backupActive.toBoolean(),
                pinPointInteractions = liveSessionSettingState.pinPointInteractions.toBoolean(),
                generateiDate = liveSessionSettingState.generateiDate.toBoolean(),
                latestAvailable = latestAvailable,
                latestPublishDate = latestPublishDate,
                latestChangelog = latestChangelog,
                latestDownloadUrl = latestDownloadUrl,
                lastSessionsShown = lastSessionsShown,
                lastWeeksShown = lastWeeksShown,
                lastMonthsShown = lastMonthsShown,
                followCount = liveSessionSettingState.followCount.toBoolean(),
                suggestLeadsNationality = generalSettingState.suggestLeadsNationality.toBoolean(),
                writeHerAfterReminderEnabled = liveSessionSettingState.writeHerAfterReminderEnabled.toBoolean(),
                writeHerReminderInterval = liveSessionSettingState.writeHerReminderInterval.toInt(),
                pullOClockReminderInterval = liveSessionSettingState.pullOClockReminderInterval.toInt(),
                audioRecordingQuality = liveSessionSettingState.audioRecordingQuality,
                triggerPullOClockWithRecordingsEnable = liveSessionSettingState.triggerPullOClockWithRecordingsEnable.toBoolean(),
                stopRecordingOnNewEntryEnable = liveSessionSettingState.stopRecordingOnNewEntryEnable.toBoolean(),
                shownNationalities = generalSettingState.shownNationalities.toInt(),
                simplePlusOneReport = generalSettingState.simplePlusOneReport.toBoolean(),
                neverShareLeadInfo = generalSettingState.neverShareLeadInfo.toBoolean(),
                copyReportOnClipboard = generalSettingState.copyReportOnClipboard.toBoolean(),
                showCurrentWeekSummary = generalSettingState.showCurrentWeekSummary.toBoolean(),
                showCurrentMonthSummary = generalSettingState.showCurrentMonthSummary.toBoolean(),
                showCurrentChallengeSummary = generalSettingState.showCurrentChallengeSummary.toBoolean(),
                recordingsFolder = recordingsFolder,
                recordingsEnabled = recordingsEnabled.toBoolean(),
                syncLegacyRecordings = syncLegacyRecordings.toBoolean(),
                noiseSuppressionEnabled = playbackEffectsSettings.noiseSuppressionEnabled.toBoolean(),
                noiseSuppressionPercent = AudioPlaybackEffectPercent.fromStored(
                    playbackEffectsSettings.noiseSuppressionPercent
                ),
                audioCompressionEnabled = playbackEffectsSettings.audioCompressionEnabled.toBoolean(),
                audioCompressionPercent = AudioPlaybackEffectPercent.fromStored(
                    playbackEffectsSettings.audioCompressionPercent
                ),
                legacyRecordingsFolder = legacyRecordingsFolder,
                radioFolder = radioSettings.first,
                radioEnabled = radioSettings.second.toBoolean(),
                radioStartFromBeginning = radioSettings.third.toBoolean(),
                liveSessionNotificationEnabled = liveSessionSettingState.liveSessionNotificationEnabled.toBoolean(),
                liveSessionSittingReminderEnabled = liveSessionSettingState.liveSessionSittingReminderEnabled.toBoolean(),
                liveSessionSittingReminderInterval = liveSessionSettingState.liveSessionSittingReminderInterval.toInt(),
                liveSessionShareEnabled = liveSessionSettingState.liveSessionShareEnabled.toBoolean(),
                liveSessionShakeDiceEnabled = liveSessionSettingState.liveSessionShakeDiceEnabled.toBoolean(),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ToolsState())

    fun onEvent(event: ToolEvent) {
        when (event) {
            is ToolEvent.SetExportSessionsFileName -> {
                _state.update {
                    it.copy(
                        exportSessionsFileName = event.exportSessionsFileName
                    )
                }
                val exportSessionsFileName = _state.value.exportSessionsFileName
                val setting =
                    Setting(SettingDao.EXPORT_SESSIONS_FILE_NAME_ID, exportSessionsFileName)
                persistSetting(setting)
            }

            is ToolEvent.SetImportSessionsFileName -> {
                _state.update {
                    it.copy(
                        importSessionsFileName = event.importSessionsFileName
                    )
                }
                val importSessionsFileName = _state.value.importSessionsFileName
                val setting =
                    Setting(SettingDao.IMPORT_SESSIONS_FILE_NAME_ID, importSessionsFileName)
                persistSetting(setting)
            }

            is ToolEvent.SetExportLeadsFileName -> {
                _state.update {
                    it.copy(
                        exportLeadsFileName = event.exportLeadsFileName
                    )
                }
                val exportLeadsFileName = _state.value.exportLeadsFileName
                val setting = Setting(SettingDao.EXPORT_LEADS_FILE_NAME_ID, exportLeadsFileName)
                persistSetting(setting)
            }

            is ToolEvent.SetImportLeadsFileName -> {
                _state.update {
                    it.copy(
                        importLeadsFileName = event.importLeadsFileName
                    )
                }
                val importLeadsFileName = _state.value.importLeadsFileName
                val setting = Setting(SettingDao.IMPORT_LEADS_FILE_NAME_ID, importLeadsFileName)
                persistSetting(setting)
            }

            is ToolEvent.SetExportDatesFileName -> {
                _state.update {
                    it.copy(
                        exportDatesFileName = event.exportDatesFileName
                    )
                }
                val exportDatesFileName = _state.value.exportDatesFileName
                val setting = Setting(SettingDao.EXPORT_DATES_FILE_NAME_ID, exportDatesFileName)
                persistSetting(setting)
            }

            is ToolEvent.SetImportDatesFileName -> {
                _state.update {
                    it.copy(
                        importDatesFileName = event.importDatesFileName
                    )
                }
                val importDatesFileName = _state.value.importDatesFileName
                val setting = Setting(SettingDao.IMPORT_DATES_FILE_NAME_ID, importDatesFileName)
                persistSetting(setting)
            }

            is ToolEvent.SetExportSetsFileName -> {
                _state.update {
                    it.copy(
                        exportSetsFileName = event.exportSetsFileName
                    )
                }
                val exportSetsFileName = _state.value.exportSetsFileName
                val setting = Setting(SettingDao.EXPORT_SETS_FILE_NAME_ID, exportSetsFileName)
                persistSetting(setting)
            }

            is ToolEvent.SetImportSetsFileName -> {
                _state.update {
                    it.copy(
                        importSetsFileName = event.importSetsFileName
                    )
                }
                val importSetsFileName = _state.value.importSetsFileName
                val setting = Setting(SettingDao.IMPORT_SETS_FILE_NAME_ID, importSetsFileName)
                persistSetting(setting)
            }

            is ToolEvent.SetExportChallengesFileName -> {
                _state.update {
                    it.copy(
                        exportChallengesFileName = event.exportChallengesFileName
                    )
                }
                val exportChallengesFileName = _state.value.exportChallengesFileName
                val setting =
                    Setting(SettingDao.EXPORT_CHALLENGES_FILE_NAME_ID, exportChallengesFileName)
                persistSetting(setting)
            }

            is ToolEvent.SetImportChallengesFileName -> {
                _state.update {
                    it.copy(
                        importChallengesFileName = event.importChallengesFileName
                    )
                }
                val importChallengesFileName = _state.value.importChallengesFileName
                val setting =
                    Setting(SettingDao.IMPORT_CHALLENGES_FILE_NAME_ID, importChallengesFileName)
                persistSetting(setting)
            }

            is ToolEvent.SetExportPinPointsFileName -> {
                _state.update {
                    it.copy(
                        exportPinPointsFileName = event.exportPinPointsFileName
                    )
                }
                val exportPinPointsFileName = _state.value.exportPinPointsFileName
                val setting =
                    Setting(SettingDao.EXPORT_PINPOINTS_FILE_NAME_ID, exportPinPointsFileName)
                persistSetting(setting)
            }

            is ToolEvent.SetImportPinPointsFileName -> {
                _state.update {
                    it.copy(
                        importPinPointsFileName = event.importPinPointsFileName
                    )
                }
                val importPinPointsFileName = _state.value.importPinPointsFileName
                val setting =
                    Setting(SettingDao.IMPORT_PINPOINTS_FILE_NAME_ID, importPinPointsFileName)
                persistSetting(setting)
            }

            is ToolEvent.SetExportPingsFileName -> {
                _state.update {
                    it.copy(
                        exportPingsFileName = event.exportPingsFileName
                    )
                }
                val exportPingsFileName = _state.value.exportPingsFileName
                val setting =
                    Setting(SettingDao.EXPORT_PINGS_FILE_NAME_ID, exportPingsFileName)
                persistSetting(setting)
            }

            is ToolEvent.SetExportSentPingsFileName -> {
                _state.update {
                    it.copy(
                        exportSentPingsFileName = event.exportSentPingsFileName
                    )
                }
                val exportSentPingsFileName = _state.value.exportSentPingsFileName
                val setting =
                    Setting(SettingDao.EXPORT_SENT_PINGS_FILE_NAME_ID, exportSentPingsFileName)
                persistSetting(setting)
            }

            is ToolEvent.SetImportPingsFileName -> {
                _state.update {
                    it.copy(
                        importPingsFileName = event.importPingsFileName
                    )
                }
                val importPingsFileName = _state.value.importPingsFileName
                val setting =
                    Setting(SettingDao.IMPORT_PINGS_FILE_NAME_ID, importPingsFileName)
                persistSetting(setting)
            }

            is ToolEvent.SetExportDatePhasesFileName -> {
                _state.update {
                    it.copy(
                        exportDatePhasesFileName = event.exportDatePhasesFileName
                    )
                }
                val exportDatePhasesFileName = _state.value.exportDatePhasesFileName
                val setting =
                    Setting(SettingDao.EXPORT_DATE_PHASES_FILE_NAME_ID, exportDatePhasesFileName)
                persistSetting(setting)
            }

            is ToolEvent.SetImportDatePhasesFileName -> {
                _state.update {
                    it.copy(
                        importDatePhasesFileName = event.importDatePhasesFileName
                    )
                }
                val importDatePhasesFileName = _state.value.importDatePhasesFileName
                val setting =
                    Setting(SettingDao.IMPORT_DATE_PHASES_FILE_NAME_ID, importDatePhasesFileName)
                persistSetting(setting)
            }

            is ToolEvent.SetExportDateModelsFileName -> {
                _state.update {
                    it.copy(
                        exportDateModelsFileName = event.exportDateModelsFileName
                    )
                }
                val exportDateModelsFileName = _state.value.exportDateModelsFileName
                val setting =
                    Setting(SettingDao.EXPORT_DATE_MODELS_FILE_NAME_ID, exportDateModelsFileName)
                persistSetting(setting)
            }

            is ToolEvent.SetImportDateModelsFileName -> {
                _state.update {
                    it.copy(
                        importDateModelsFileName = event.importDateModelsFileName
                    )
                }
                val importDateModelsFileName = _state.value.importDateModelsFileName
                val setting =
                    Setting(SettingDao.IMPORT_DATE_MODELS_FILE_NAME_ID, importDateModelsFileName)
                persistSetting(setting)
            }

            is ToolEvent.SetExportRecordingReviewsFileName -> {
                _state.update {
                    it.copy(
                        exportRecordingReviewsFileName = event.exportRecordingReviewsFileName
                    )
                }
                val exportRecordingReviewsFileName = _state.value.exportRecordingReviewsFileName
                val setting = Setting(
                    SettingDao.EXPORT_RECORDING_REVIEWS_FILE_NAME_ID,
                    exportRecordingReviewsFileName
                )
                persistSetting(setting)
            }

            is ToolEvent.SetImportRecordingReviewsFileName -> {
                _state.update {
                    it.copy(
                        importRecordingReviewsFileName = event.importRecordingReviewsFileName
                    )
                }
                val importRecordingReviewsFileName = _state.value.importRecordingReviewsFileName
                val setting = Setting(
                    SettingDao.IMPORT_RECORDING_REVIEWS_FILE_NAME_ID,
                    importRecordingReviewsFileName
                )
                persistSetting(setting)
            }

            is ToolEvent.SetExportSettingsFileName -> {
                _state.update {
                    it.copy(
                        exportSettingsFileName = event.exportSettingsFileName
                    )
                }
                val exportSettingsFileName = _state.value.exportSettingsFileName
                val setting =
                    Setting(SettingDao.EXPORT_SETTINGS_FILE_NAME_ID, exportSettingsFileName)
                persistSetting(setting)
            }

            is ToolEvent.SetImportSentPingsFileName -> {
                _state.update {
                    it.copy(
                        importSentPingsFileName = event.importSentPingsFileName
                    )
                }
                val importSentPingsFileName = _state.value.importSentPingsFileName
                val setting =
                    Setting(SettingDao.IMPORT_SENT_PINGS_FILE_NAME_ID, importSentPingsFileName)
                persistSetting(setting)
            }

            is ToolEvent.SetImportSettingsFileName -> {
                _state.update {
                    it.copy(
                        importSettingsFileName = event.importSettingsFileName
                    )
                }
                val importSettingsFileName = _state.value.importSettingsFileName
                val setting =
                    Setting(SettingDao.IMPORT_SETTINGS_FILE_NAME_ID, importSettingsFileName)
                persistSetting(setting)
            }

            is ToolEvent.SetExportFolder -> {
                _state.update {
                    it.copy(
                        exportFolder = event.exportFolder
                    )
                }
                val exportFolder = _state.value.exportFolder
                val setting = Setting(SettingDao.EXPORT_FOLDER_ID, exportFolder)
                persistSetting(setting)
            }

            is ToolEvent.SetImportFolder -> {
                _state.update {
                    it.copy(
                        importFolder = event.importFolder
                    )
                }
                val importFolder = _state.value.importFolder
                val setting = Setting(SettingDao.IMPORT_FOLDER_ID, importFolder)
                persistSetting(setting)
            }

            is ToolEvent.SetBackupFolder -> {
                _state.update {
                    it.copy(
                        backupFolder = event.backupFolder
                    )
                }
                val backupFolder = _state.value.backupFolder
                val setting = Setting(SettingDao.BACKUP_FOLDER_ID, backupFolder)
                persistSetting(setting)
            }

            is ToolEvent.SwitchRecordingsEnabled -> {
                val enabled = state.value.recordingsEnabled
                viewModelScope.launch {
                    settingDao.insert(
                        Setting(SettingDao.RECORDINGS_ENABLED_ID, enabled.not().toString())
                    )
                }
            }

            is ToolEvent.SwitchSyncLegacyRecordingsFolder -> {
                val enabled = state.value.syncLegacyRecordings
                viewModelScope.launch {
                    settingDao.insert(
                        Setting(SettingDao.SYNC_LEGACY_RECORDINGS_ID, enabled.not().toString())
                    )
                }
            }

            is ToolEvent.SwitchNoiseSuppressionEnabled -> {
                val enabled = state.value.noiseSuppressionEnabled
                viewModelScope.launch {
                    settingDao.insert(
                        Setting(
                            SettingDao.NOISE_SUPPRESSION_ENABLED_ID,
                            enabled.not().toString()
                        )
                    )
                }
            }

            is ToolEvent.SetNoiseSuppressionPercent -> {
                viewModelScope.launch {
                    settingDao.insert(
                        Setting(
                            SettingDao.NOISE_SUPPRESSION_PERCENT_ID,
                            event.percent.coerceIn(
                                AudioPlaybackEffectPercent.MIN,
                                AudioPlaybackEffectPercent.MAX
                            ).toString()
                        )
                    )
                }
            }

            is ToolEvent.SwitchAudioCompressionEnabled -> {
                val enabled = state.value.audioCompressionEnabled
                viewModelScope.launch {
                    settingDao.insert(
                        Setting(
                            SettingDao.AUDIO_COMPRESSION_ENABLED_ID,
                            enabled.not().toString()
                        )
                    )
                }
            }

            is ToolEvent.SetAudioCompressionPercent -> {
                viewModelScope.launch {
                    settingDao.insert(
                        Setting(
                            SettingDao.AUDIO_COMPRESSION_PERCENT_ID,
                            event.percent.coerceIn(
                                AudioPlaybackEffectPercent.MIN,
                                AudioPlaybackEffectPercent.MAX
                            ).toString()
                        )
                    )
                }
            }

            is ToolEvent.SwitchShowLegacyRecordingsWarning -> {
                _state.update {
                    it.copy(
                        showLegacyRecordingsWarning = _state.value.showLegacyRecordingsWarning.not()
                    )
                }
            }

            is ToolEvent.SetRecordingsFolder -> {
                // change recordings folder and move the existing files to it
                val previousFolder = state.value.recordingsFolder
                viewModelScope.launch {
                    settingDao.insert(
                        Setting(SettingDao.RECORDINGS_FOLDER_ID, event.recordingsFolder)
                    )
                    withContext(Dispatchers.IO) {
                        RecordingService.moveRecordings(previousFolder, event.recordingsFolder)
                    }
                }
            }

            is ToolEvent.SetLegacyRecordingsFolder -> {
                viewModelScope.launch {
                    settingDao.insert(
                        Setting(
                            SettingDao.LEGACY_RECORDINGS_FOLDER_ID,
                            event.legacyRecordingsFolder
                        )
                    )
                }
            }

            is ToolEvent.ResetLegacyRecordingsFolder -> {
                viewModelScope.launch {
                    settingDao.deleteById(
                        SettingDao.LEGACY_RECORDINGS_FOLDER_ID
                    )
                }
            }

            is ToolEvent.SetRadioFolder -> {
                viewModelScope.launch {
                    settingDao.insert(
                        Setting(
                            SettingDao.RADIO_FOLDER_ID,
                            event.radioFolder
                        )
                    )
                }
            }

            is ToolEvent.ResetRadioFolder -> {
                viewModelScope.launch {
                    settingDao.deleteById(
                        SettingDao.RADIO_FOLDER_ID
                    )
                }
            }

            is ToolEvent.SwitchRadioEnabled -> {
                val enabled = state.value.radioEnabled
                viewModelScope.launch {
                    settingDao.insert(
                        Setting(SettingDao.RADIO_ENABLED_ID, enabled.not().toString())
                    )
                }
            }

            is ToolEvent.SwitchRadioStartFromBeginning -> {
                val enabled = state.value.radioStartFromBeginning
                viewModelScope.launch {
                    settingDao.insert(
                        Setting(
                            SettingDao.RADIO_START_FROM_BEGINNING_ID,
                            enabled.not().toString()
                        )
                    )
                }
            }

            is ToolEvent.SetAllSessions -> {
                _state.update {
                    it.copy(
                        allSessions = event.allSessions
                    )
                }
                val allSessions = _state.value.allSessions
                viewModelScope.launch { abstractSessionDao.batchInsert(allSessions) }
            }

            is ToolEvent.SetAllLeads -> {
                _state.update {
                    it.copy(
                        allLeads = event.allLeads
                    )
                }
                val allLeads = _state.value.allLeads
                viewModelScope.launch { leadDao.batchInsert(allLeads) }
            }

            is ToolEvent.SetAllDates -> {
                _state.update {
                    it.copy(
                        allDates = event.allDates
                    )
                }
                val allDates = _state.value.allDates
                viewModelScope.launch { dateDao.batchInsert(allDates) }
            }

            is ToolEvent.SetAllSets -> {
                _state.update {
                    it.copy(
                        allSets = event.allSets
                    )
                }
                val allSets = _state.value.allSets
                viewModelScope.launch { setDao.batchInsert(allSets) }
            }

            is ToolEvent.SetAllChallenges -> {
                _state.update {
                    it.copy(
                        allChallenges = event.allChallenges
                    )
                }
                val allChallenges = _state.value.allChallenges
                viewModelScope.launch { challengeDao.batchInsert(allChallenges.map { it.challenge }) }
            }

            is ToolEvent.SetAllPinPoints -> {
                _state.update {
                    it.copy(
                        allPinPoints = event.allPinPoints
                    )
                }
                val allPinPoints = _state.value.allPinPoints
                viewModelScope.launch { pinPointDao.batchInsert(allPinPoints) }
            }

            is ToolEvent.SetAllPings -> {
                _state.update {
                    it.copy(
                        allPings = event.allPings
                    )
                }
                val allPings = _state.value.allPings
                viewModelScope.launch { pingDao.batchInsert(allPings) }
            }

            is ToolEvent.SetAllSentPings -> {
                _state.update {
                    it.copy(
                        allSentPings = event.allSentPings
                    )
                }
                val allSentPings = _state.value.allSentPings
                viewModelScope.launch { sentPingDao.batchInsert(allSentPings) }
            }

            is ToolEvent.SetAllDatePhases -> {
                _state.update {
                    it.copy(
                        allDatePhases = event.allDatePhases
                    )
                }
                val allDatePhases = _state.value.allDatePhases
                viewModelScope.launch { datePhaseDao.batchInsert(allDatePhases) }
            }

            is ToolEvent.SetAllDateModels -> {
                _state.update {
                    it.copy(
                        allDateModels = event.allDateModels
                    )
                }
                val allDateModels = _state.value.allDateModels
                viewModelScope.launch { dateModelDao.batchInsert(allDateModels) }
            }

            is ToolEvent.SetAllRecordingReviews -> {
                _state.update {
                    it.copy(
                        allRecordingReviews = event.allRecordingReviews
                    )
                }
                val allRecordingReviews = _state.value.allRecordingReviews
                viewModelScope.launch { recordingReviewDao.batchInsert(allRecordingReviews) }
            }

            is ToolEvent.SetAllSettings -> {
                _state.update {
                    it.copy(
                        allSettings = event.allSettings
                    )
                }
                val allSettings = _state.value.allSettings
                viewModelScope.launch {
                    settingDao.batchInsert(allSettings)
                    settingsBeingWritten.clear()
                }
            }

            is ToolEvent.SetLastSessionAverageQuantity -> {
                _state.update {
                    it.copy(
                        lastSessionAverageQuantity = minMaxLimiter(
                            event.lastSessionAverageQuantity.toInt(),
                            1,
                            10
                        )
                    )
                }
                val lastSessionAverageQuantity = _state.value.lastSessionAverageQuantity
                val setting = Setting(
                    SettingDao.LAST_SESSION_AVERAGE_QUANTITY_ID,
                    lastSessionAverageQuantity.toString()
                )
                persistSetting(setting)
            }

            is ToolEvent.SetLastSessionsShown -> {
                _state.update {
                    it.copy(
                        lastSessionsShown = minMaxLimiter(event.lastSessionsShown.toInt(), 1, 15)
                    )
                }
                val lastSessionsShown = _state.value.lastSessionsShown
                val setting = Setting(
                    SettingDao.LAST_SESSIONS_SHOWN_ID,
                    lastSessionsShown.toString()
                )
                persistSetting(setting)
            }

            is ToolEvent.SetLastWeeksShown -> {
                _state.update {
                    it.copy(
                        lastWeeksShown = minMaxLimiter(event.lastWeeksShown.toInt(), 1, 12)
                    )
                }
                val lastWeeksShown = _state.value.lastWeeksShown
                val setting = Setting(
                    SettingDao.LAST_WEEKS_SHOWN_ID,
                    lastWeeksShown.toString()
                )
                persistSetting(setting)
            }

            is ToolEvent.SetLastMonthsShown -> {
                _state.update {
                    it.copy(
                        lastMonthsShown = minMaxLimiter(event.lastMonthsShown.toInt(), 1, 12)
                    )
                }
                val lastMonthsShown = _state.value.lastMonthsShown
                val setting = Setting(
                    SettingDao.LAST_MONTHS_SHOWN_ID,
                    lastMonthsShown.toString()
                )
                persistSetting(setting)
            }

            is ToolEvent.SetNotificationTime -> {
                _state.update {
                    it.copy(
                        notificationTime = event.notificationTime
                    )
                }
                val notificationTime = _state.value.notificationTime
                val setting = Setting(SettingDao.NOTIFICATION_TIME_ID, notificationTime)
                persistSetting(setting)
            }

            is ToolEvent.SwitchExportHeader -> {
                _state.update {
                    it.copy(
                        exportHeader = _state.value.exportHeader.not()
                    )
                }
                val exportHeader = _state.value.exportHeader
                val setting = Setting(SettingDao.EXPORT_HEADER_ID, exportHeader.toString())
                persistSetting(setting)
            }

            is ToolEvent.SwitchImportHeader -> {
                _state.update {
                    it.copy(
                        importHeader = _state.value.importHeader.not()
                    )
                }
                val importHeader = _state.value.importHeader
                val setting = Setting(SettingDao.IMPORT_HEADER_ID, importHeader.toString())
                persistSetting(setting)
            }

            is ToolEvent.SwitchBackupBeforeUpdate -> {
                _state.update {
                    it.copy(
                        backupBeforeUpdate = _state.value.backupBeforeUpdate.not()
                    )
                }
            }

            is ToolEvent.SwitchBackupActive -> {
                _state.update {
                    it.copy(
                        backupActive = _state.value.backupActive.not()
                    )
                }
                val backupActive = _state.value.backupActive
                val setting = Setting(SettingDao.BACKUP_ACTIVE_ID, backupActive.toString())
                persistSetting(setting)
            }

            is ToolEvent.SetLastBackup -> {
                _state.update {
                    it.copy(
                        lastBackup = minMaxLimiter(event.lastBackup.toInt(), 1, 10)
                    )
                }
                val lastBackup = _state.value.lastBackup
                val setting = Setting(SettingDao.BACKUP_NUMBER_ID, lastBackup.toString())
                persistSetting(setting)
            }

            is ToolEvent.SwitchShowChangelog -> {
                _state.update {
                    it.copy(
                        showChangelog = _state.value.showChangelog.not()
                    )
                }
            }

            is ToolEvent.SwitchBackupBeforeUpdate -> {
                _state.update {
                    it.copy(
                        backupBeforeUpdate = _state.value.backupBeforeUpdate.not()
                    )
                }
            }

            is ToolEvent.SwitchGenerateiDate -> {
                _state.update {
                    it.copy(
                        generateiDate = _state.value.generateiDate.not()
                    )
                }
                val generateiDate = _state.value.generateiDate
                val setting = Setting(SettingDao.GENERATE_IDATE_ID, generateiDate.toString())
                persistSetting(setting)
            }

            is ToolEvent.SwitchPinPointInteractions -> {
                _state.update {
                    it.copy(
                        pinPointInteractions = _state.value.pinPointInteractions.not()
                    )
                }
                val pinPointInteractions = _state.value.pinPointInteractions
                val setting =
                    Setting(SettingDao.PINPOINT_INTERACTIONS_ID, pinPointInteractions.toString())
                persistSetting(setting)
            }

            is ToolEvent.SwitchFollowCount -> {
                _state.update {
                    it.copy(
                        followCount = _state.value.followCount.not()
                    )
                }
                val followCount = _state.value.followCount
                val setting = Setting(SettingDao.FOLLOW_COUNT_ID, followCount.toString())
                persistSetting(setting)
            }

            is ToolEvent.SwitchSuggestLeadsNationality -> {
                _state.update {
                    it.copy(
                        suggestLeadsNationality = _state.value.suggestLeadsNationality.not()
                    )
                }
                val suggestLeadsNationality = _state.value.suggestLeadsNationality
                val setting = Setting(
                    SettingDao.SUGGEST_LEADS_NATIONALITY_ID,
                    suggestLeadsNationality.toString()
                )
                persistSetting(setting)
            }

            is ToolEvent.SetShownNationalities -> {
                _state.update {
                    it.copy(
                        shownNationalities = minMaxLimiter(event.shownNationalities.toInt(), 1, 8)
                    )
                }
                val shownNationalities = _state.value.shownNationalities
                val setting = Setting(
                    SettingDao.SHOWN_NATIONALITIES_ID,
                    shownNationalities.toString()
                )
                persistSetting(setting)
            }

            is ToolEvent.SwitchArchiveBackupFolder -> {
                _state.update {
                    it.copy(
                        archiveBackupFolder = _state.value.archiveBackupFolder.not()
                    )
                }
                val archiveBackupFolder = _state.value.archiveBackupFolder
                val setting =
                    Setting(SettingDao.ARCHIVE_BACKUP_FOLDER_ID, archiveBackupFolder.toString())
                persistSetting(setting)
            }

            is ToolEvent.SwitchDeleteSessions -> {
                _state.update {
                    it.copy(
                        deleteSessions = _state.value.deleteSessions.not()
                    )
                }
            }

            is ToolEvent.SwitchDeleteLeads -> {
                _state.update {
                    it.copy(
                        deleteLeads = _state.value.deleteLeads.not()
                    )
                }
            }

            is ToolEvent.SwitchDeleteDates -> {
                _state.update {
                    it.copy(
                        deleteDates = _state.value.deleteDates.not()
                    )
                }
            }

            is ToolEvent.SwitchDeleteChallenges -> {
                _state.update {
                    it.copy(
                        deleteChallenges = _state.value.deleteChallenges.not()
                    )
                }
            }

            is ToolEvent.SwitchDeletePinPoints -> {
                _state.update {
                    it.copy(
                        deletePinPoints = _state.value.deletePinPoints.not()
                    )
                }
            }

            is ToolEvent.SwitchDeletePings -> {
                _state.update {
                    it.copy(
                        deletePings = _state.value.deletePings.not()
                    )
                }
            }

            is ToolEvent.SwitchDeleteSentPings -> {
                _state.update {
                    it.copy(
                        deleteSentPings = _state.value.deleteSentPings.not()
                    )
                }
            }

            is ToolEvent.SwitchDeleteDatePhases -> {
                _state.update {
                    it.copy(
                        deleteDatePhases = _state.value.deleteDatePhases.not()
                    )
                }
            }

            is ToolEvent.SwitchDeleteDateModels -> {
                _state.update {
                    it.copy(
                        deleteDateModels = _state.value.deleteDateModels.not()
                    )
                }
            }

            is ToolEvent.SwitchDeleteRecordingReviews -> {
                _state.update {
                    it.copy(
                        deleteRecordingReviews = _state.value.deleteRecordingReviews.not()
                    )
                }
            }

            is ToolEvent.SwitchDeleteSettings -> {
                _state.update {
                    it.copy(
                        deleteSettings = _state.value.deleteSettings.not()
                    )
                }
            }

            is ToolEvent.SwitchDeleteSets -> {
                _state.update {
                    it.copy(
                        deleteSets = _state.value.deleteSets.not()
                    )
                }
            }

            is ToolEvent.SwitchIsCleaning -> {
                _state.update {
                    it.copy(
                        isCleaning = _state.value.isCleaning.not()
                    )
                }
                val isCleaning = _state.value.isCleaning
                val setting =
                    Setting(SettingDao.IS_CLEANING_ID, isCleaning.toString())
                persistSetting(setting)
            }

            is ToolEvent.SwitchThemeSysFollow -> {
                _state.update {
                    it.copy(
                        themeSysFollow = _state.value.themeSysFollow.not()
                    )
                }
                val themeSysFollow = _state.value.themeSysFollow
                val setting =
                    Setting(SettingDao.THEME_SYS_FOLLOW_ID, themeSysFollow.toString())
                persistSetting(setting)
            }

            is ToolEvent.SwitchSimplePlusOneReport -> {
                _state.update {
                    it.copy(
                        simplePlusOneReport = _state.value.simplePlusOneReport.not()
                    )
                }
                val simplePlusOneReport = _state.value.simplePlusOneReport
                val setting =
                    Setting(SettingDao.SIMPLE_PLUS_ONE_REPORT_ID, simplePlusOneReport.toString())
                persistSetting(setting)
            }

            is ToolEvent.SwitchNeverShareLeadInfo -> {
                _state.update {
                    it.copy(
                        neverShareLeadInfo = _state.value.neverShareLeadInfo.not()
                    )
                }
                val neverShareLeadInfo = _state.value.neverShareLeadInfo
                val setting =
                    Setting(SettingDao.NEVER_SHARE_LEAD_INFO_ID, neverShareLeadInfo.toString())
                persistSetting(setting)
            }

            is ToolEvent.SwitchCopyReportOnClipboard -> {
                _state.update {
                    it.copy(
                        copyReportOnClipboard = _state.value.copyReportOnClipboard.not()
                    )
                }
                val copyReportOnClipboard = _state.value.copyReportOnClipboard
                val setting =
                    Setting(
                        SettingDao.COPY_REPORT_ON_CLIPBOARD_ID,
                        copyReportOnClipboard.toString()
                    )
                persistSetting(setting)
            }

            is ToolEvent.SwitchShowCurrentWeekSummary -> {
                _state.update {
                    it.copy(
                        showCurrentWeekSummary = _state.value.showCurrentWeekSummary.not()
                    )
                }
                val showCurrentWeekSummary = _state.value.showCurrentWeekSummary
                val setting =
                    Setting(
                        SettingDao.SHOW_CURRENT_WEEK_SUMMARY_ID,
                        showCurrentWeekSummary.toString()
                    )
                persistSetting(setting)
            }

            is ToolEvent.SwitchShowCurrentMonthSummary -> {
                _state.update {
                    it.copy(
                        showCurrentMonthSummary = _state.value.showCurrentMonthSummary.not()
                    )
                }
                val showCurrentMonthSummary = _state.value.showCurrentMonthSummary
                val setting =
                    Setting(
                        SettingDao.SHOW_CURRENT_MONTH_SUMMARY_ID,
                        showCurrentMonthSummary.toString()
                    )
                persistSetting(setting)
            }

            is ToolEvent.SwitchShowCurrentChallengeSummary -> {
                _state.update {
                    it.copy(
                        showCurrentChallengeSummary = _state.value.showCurrentChallengeSummary.not()
                    )
                }
                val showCurrentChallengeSummary = _state.value.showCurrentChallengeSummary
                val setting =
                    Setting(
                        SettingDao.SHOW_CURRENT_CHALLENGE_SUMMARY_ID,
                        showCurrentChallengeSummary.toString()
                    )
                persistSetting(setting)
            }

            is ToolEvent.SetIncrementChallengeGoal -> {
                _state.update {
                    it.copy(
                        incrementChallengeGoal = minMaxLimiter(
                            event.incrementChallengeGoal.toInt(),
                            1,
                            50
                        )
                    )
                }
                val incrementChallengeGoal = _state.value.incrementChallengeGoal
                val setting = Setting(
                    SettingDao.INCREMENT_CHALLENGE_GOAL_ID,
                    incrementChallengeGoal.toString()
                )
                persistSetting(setting)
            }

            is ToolEvent.SetDefaultChallengeGoal -> {
                _state.update {
                    it.copy(
                        defaultChallengeGoal = minMaxLimiter(
                            event.defaultChallengeGoal.toInt(),
                            1,
                            100
                        )
                    )
                }
                val defaultSetsChallengeGoal = _state.value.defaultChallengeGoal
                val setting = Setting(
                    SettingDao.DEFAULT_CHALLENGE_GOAL_ID,
                    defaultSetsChallengeGoal.toString()
                )
                persistSetting(setting)
            }

            is ToolEvent.SetTheme -> {
                _state.update {
                    it.copy(
                        theme = event.themeId
                    )
                }
                val setting =
                    Setting(SettingDao.THEME_ID, _state.value.theme)
                persistSetting(setting)
            }

            is ToolEvent.SetDeleteConfirmationPrompt -> {
                _state.update {
                    it.copy(
                        deleteConfirmationPrompt = event.deleteConfirmationPrompt
                    )
                }
            }

            is ToolEvent.DeleteAllSessions -> {
                val folder = state.value.recordingsFolder
                viewModelScope.launch {
                    abstractSessionDao.deleteAll()
                    // all audio recordings are deleted too, these avoids issues when creating
                    // new sessions
                    // TODO: better approach? warn user about this?
                    withContext(Dispatchers.IO) {
                        RecordingService.deleteAllRecordings(folder)
                    }
                }
            }

            is ToolEvent.DeleteAllLeads -> {
                viewModelScope.launch { leadDao.deleteAll() }
            }

            is ToolEvent.DeleteAllDates -> {
                viewModelScope.launch { dateDao.deleteAll() }
            }

            is ToolEvent.DeleteAllSets -> {
                viewModelScope.launch { setDao.deleteAll() }
            }

            is ToolEvent.DeleteAllChallenges -> {
                viewModelScope.launch { challengeDao.deleteAll() }
            }

            is ToolEvent.DeleteAllPinPoints -> {
                viewModelScope.launch { pinPointDao.deleteAll() }
            }

            is ToolEvent.DeleteAllPings -> {
                viewModelScope.launch { pingDao.deleteAll() }
            }

            is ToolEvent.DeleteAllSentPings -> {
                viewModelScope.launch { sentPingDao.deleteAll() }
            }

            is ToolEvent.DeleteAllDatePhases -> {
                viewModelScope.launch { datePhaseDao.deleteAll() }
            }

            is ToolEvent.DeleteAllDateModels -> {
                viewModelScope.launch { dateModelDao.deleteAll() }
            }

            is ToolEvent.DeleteAllRecordingReviews -> {
                viewModelScope.launch { recordingReviewDao.deleteAll() }
            }

            is ToolEvent.DeleteAllSettings -> {
                viewModelScope.launch { settingDao.deleteAll() }
            }

            is ToolEvent.SwitchLiveSessionNotification -> {
                _state.update {
                    it.copy(
                        liveSessionNotificationEnabled = _state.value.liveSessionNotificationEnabled.not()
                    )
                }
                val liveSessionNotificationEnabled = _state.value.liveSessionNotificationEnabled
                val setting =
                    Setting(
                        SettingDao.LIVE_SESSION_NOTIFICATION_ENABLED_ID,
                        liveSessionNotificationEnabled.toString()
                    )
                persistSetting(setting)
            }

            is ToolEvent.SwitchLiveSessionSittingReminder -> {
                _state.update {
                    it.copy(
                        liveSessionSittingReminderEnabled = _state.value.liveSessionSittingReminderEnabled.not()
                    )
                }
                val liveSessionSittingReminderEnabled =
                    _state.value.liveSessionSittingReminderEnabled
                val setting =
                    Setting(
                        SettingDao.LIVE_SESSION_SITTING_REMINDER_ENABLED_ID,
                        liveSessionSittingReminderEnabled.toString()
                    )
                persistSetting(setting)
            }

            is ToolEvent.SetLiveSessionSittingReminderInterval -> {
                _state.update {
                    it.copy(
                        liveSessionSittingReminderInterval = event.interval.toInt()
                    )
                }
                val liveSessionSittingReminderInterval =
                    _state.value.liveSessionSittingReminderInterval
                val setting =
                    Setting(
                        SettingDao.LIVE_SESSION_SITTING_REMINDER_INTERVAL_ID,
                        liveSessionSittingReminderInterval.toString()
                    )
                persistSetting(setting)
            }

            is ToolEvent.SwitchWriteHerReminder -> {
                _state.update {
                    it.copy(
                        writeHerAfterReminderEnabled = _state.value.writeHerAfterReminderEnabled.not()
                    )
                }
                val writeHerAfterReminderEnabled =
                    _state.value.writeHerAfterReminderEnabled
                val setting =
                    Setting(
                        SettingDao.WRITE_HER_REMINDER_ENABLED_ID,
                        writeHerAfterReminderEnabled.toString()
                    )
                persistSetting(setting)
            }

            is ToolEvent.SetWriteHerReminderInterval -> {
                _state.update {
                    it.copy(
                        writeHerReminderInterval = event.interval.toInt()
                    )
                }
                val writeHerReminderInterval =
                    _state.value.writeHerReminderInterval
                val setting =
                    Setting(
                        SettingDao.WRITE_HER_REMINDER_INTERVAL_ID,
                        writeHerReminderInterval.toString()
                    )
                persistSetting(setting)
            }

            is ToolEvent.SwitchLiveSessionShare -> {
                _state.update {
                    it.copy(
                        liveSessionShareEnabled = _state.value.liveSessionShareEnabled.not()
                    )
                }
                val liveSessionShareEnabled = _state.value.liveSessionShareEnabled
                val setting =
                    Setting(
                        SettingDao.LIVE_SESSION_SHARE_ENABLED_ID,
                        liveSessionShareEnabled.toString()
                    )
                persistSetting(setting)
            }

            is ToolEvent.SwitchLiveSessionShakeDice -> {
                _state.update {
                    it.copy(
                        liveSessionShakeDiceEnabled = _state.value.liveSessionShakeDiceEnabled.not()
                    )
                }
                val liveSessionShakeDiceEnabled = _state.value.liveSessionShakeDiceEnabled
                val setting =
                    Setting(
                        SettingDao.LIVE_SESSION_SHAKE_DICE_ENABLED_ID,
                        liveSessionShakeDiceEnabled.toString()
                    )
                persistSetting(setting)
            }

            is ToolEvent.SwitchShowStickingPointsInLiveSessionNotification -> {
                _state.update {
                    it.copy(
                        showStickingPointsInLiveSessionNotificationEnabled = _state.value.showStickingPointsInLiveSessionNotificationEnabled.not()
                    )
                }
                val showStickingPointsInNotificationEnabled =
                    _state.value.showStickingPointsInLiveSessionNotificationEnabled
                val setting =
                    Setting(
                        SettingDao.SHOW_STICKING_POINTS_IN_LIVE_SESSION_NOTIFICATION_ID,
                        showStickingPointsInNotificationEnabled.toString()
                    )
                persistSetting(setting)
            }

            is ToolEvent.SetPullOClockReminderInterval -> {
                _state.update {
                    it.copy(
                        pullOClockReminderInterval = event.interval.toInt()
                    )
                }
                val pullOClockReminderInterval =
                    _state.value.pullOClockReminderInterval
                val setting =
                    Setting(
                        SettingDao.PULL_O_CLOCK_REMINDER_INTERVAL_ID,
                        pullOClockReminderInterval.toString()
                    )
                persistSetting(setting)
            }

            is ToolEvent.SetAudioRecordingQuality -> {
                _state.update {
                    it.copy(
                        audioRecordingQuality = AudioRecordingQualityEnum.fromInt(event.audioRecordingQuality)
                            .description
                    )
                }
                val audioRecordingQuality =
                    _state.value.audioRecordingQuality
                val setting =
                    Setting(
                        SettingDao.AUDIO_RECORDING_QUALITY_ID,
                        audioRecordingQuality
                    )
                persistSetting(setting)
            }

            is ToolEvent.SwitchTriggerPullOClockWithRecordings -> {
                val enabled = state.value.triggerPullOClockWithRecordingsEnable
                viewModelScope.launch {
                    settingDao.insert(
                        Setting(
                            SettingDao.TRIGGER_PULL_O_CLOCK_WITH_RECORDINGS_ENABLED_ID,
                            enabled.not().toString()
                        )
                    )
                }
            }

            is ToolEvent.SwitchStopRecordingOnNewEntryEnable -> {
                val enabled = state.value.stopRecordingOnNewEntryEnable
                viewModelScope.launch {
                    settingDao.insert(
                        Setting(
                            SettingDao.STOP_RECORDING_ON_NEW_ENTRY_ENABLED_ID,
                            enabled.not().toString()
                        )
                    )
                }
            }
        }
    }

    fun minMaxLimiter(count: Int, min: Int, max: Int): Int {
        var newCount = count
        if (newCount < min) {
            newCount = min
        } else if (newCount > max) {
            newCount = max
        }
        return newCount
    }
}

data class ImportExportSettingState(
    val exportFolder: String,
    val importFolder: String,
    val exportHeader: String,
    val importHeader: String,
    val backupActive: String
)

data class SettingFilenameState(
    val exportSessionsFilename: String,
    val importSessionsFilename: String,
    val exportLeadsFilename: String,
    val importLeadsFilename: String,
    val exportSetsFilename: String,
    val importSetsFilename: String,
    val exportChallengesFilename: String,
    val importChallengesFilename: String,
    val exportPinPointsFilename: String,
    val importPinPointsFilename: String,
    val exportPingsFilename: String,
    val importPingsFilename: String,
    val exportSentPingsFilename: String,
    val importSentPingsFilename: String,
    val exportRecordingReviewsFilename: String,
    val importRecordingReviewsFilename: String,
    val exportSettingsFilename: String,
    val importSettingsFilename: String
)

data class DateFilenameState(
    val exportDatesFilename: String,
    val importDatesFilename: String,
    val exportDatePhasesFilename: String,
    val importDatePhasesFilename: String,
    val exportDateModelsFilename: String,
    val importDateModelsFilename: String,
)

data class GeneralSettingState(
    val backupFolder: String,
    val notificationTime: String,
    val suggestLeadsNationality: String,
    val shownNationalities: String,
    val themeSysFollow: String,
    val themeId: String,
    val simplePlusOneReport: String,
    val neverShareLeadInfo: String,
    val copyReportOnClipboard: String,
    val showCurrentWeekSummary: String,
    val showCurrentMonthSummary: String,
    val showCurrentChallengeSummary: String,
    val archiveBackupFolder: String,
    val isCleaning: String
)

data class LiveSessionSettingState(
    val pinPointInteractions: String,
    val generateiDate: String,
    val followCount: String,
    val writeHerAfterReminderEnabled: String,
    val writeHerReminderInterval: String,
    val pullOClockReminderInterval: String,
    val audioRecordingQuality: String,
    val triggerPullOClockWithRecordingsEnable: String,
    val stopRecordingOnNewEntryEnable: String,
    val liveSessionNotificationEnabled: String,
    val liveSessionSittingReminderEnabled: String,
    val liveSessionSittingReminderInterval: String,
    val showStickingPointsInLiveSessionNotificationEnabled: String,
    val liveSessionShareEnabled: String,
    val liveSessionShakeDiceEnabled: String
)

data class PlaybackEffectsSettingState(
    val noiseSuppressionEnabled: String,
    val noiseSuppressionPercent: String,
    val audioCompressionEnabled: String,
    val audioCompressionPercent: String
)

data class AllEntitiesState(
    val allSessions: List<AbstractSession>,
    val allLeads: List<Lead>,
    val allDates: List<Date>,
    val allSets: List<SingleSet>,
    val allChallenges: List<AchievedChallenge>,
    val allPinPoints: List<PinPoint>,
    val allPings: List<Ping>,
    val allSentPings: List<SentPing>,
    val allDatePhases: List<DatePhase>,
    val allDateModels: List<DateModel>,
    val allRecordingReviews: List<RecordingReview>,
    val allSettings: List<Setting>
)