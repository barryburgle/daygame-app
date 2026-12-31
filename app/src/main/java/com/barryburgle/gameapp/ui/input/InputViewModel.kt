package com.barryburgle.gameapp.ui.input

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barryburgle.gameapp.dao.challenge.ChallengeDao
import com.barryburgle.gameapp.dao.date.AggregatedDatesDao
import com.barryburgle.gameapp.dao.date.DateDao
import com.barryburgle.gameapp.dao.date.DateModelDao
import com.barryburgle.gameapp.dao.date.DatePhaseDao
import com.barryburgle.gameapp.dao.lead.LeadDao
import com.barryburgle.gameapp.dao.ping.PingDao
import com.barryburgle.gameapp.dao.ping.SentPingDao
import com.barryburgle.gameapp.dao.pinpoint.PinPointDao
import com.barryburgle.gameapp.dao.recording.RecordingReviewDao
import com.barryburgle.gameapp.dao.session.AbstractSessionDao
import com.barryburgle.gameapp.dao.session.AggregatedSessionsDao
import com.barryburgle.gameapp.dao.set.SetDao
import com.barryburgle.gameapp.dao.setting.SettingDao
import com.barryburgle.gameapp.event.GameEvent
import com.barryburgle.gameapp.event.RecordingReviewEvent
import com.barryburgle.gameapp.model.challenge.AchievedChallenge
import com.barryburgle.gameapp.model.date.Date
import com.barryburgle.gameapp.model.enums.AudioPlaybackEffectPercent
import com.barryburgle.gameapp.model.enums.AudioRecordingQualityEnum
import com.barryburgle.gameapp.model.enums.ChallengeSortType
import com.barryburgle.gameapp.model.enums.DateSortType
import com.barryburgle.gameapp.model.enums.DateTypeEnum
import com.barryburgle.gameapp.model.enums.EventTypeEnum
import com.barryburgle.gameapp.model.enums.GameEventSortType
import com.barryburgle.gameapp.model.enums.RecordingActionEnum
import com.barryburgle.gameapp.model.enums.SessionSortType
import com.barryburgle.gameapp.model.enums.SetSortType
import com.barryburgle.gameapp.model.game.SortableGameEvent
import com.barryburgle.gameapp.model.pinpoint.PinPointTypeEnum
import com.barryburgle.gameapp.model.recording.ActiveRecordingReviewSession
import com.barryburgle.gameapp.model.recording.RecordingReview
import com.barryburgle.gameapp.model.recording.RecordingStateEnum
import com.barryburgle.gameapp.model.setting.Setting
import com.barryburgle.gameapp.model.session.AbstractSession
import com.barryburgle.gameapp.model.session.PinPoint
import com.barryburgle.gameapp.model.set.SingleSet
import com.barryburgle.gameapp.notification.AndroidNotificationScheduler
import com.barryburgle.gameapp.service.EntityService
import com.barryburgle.gameapp.service.FormatService
import com.barryburgle.gameapp.service.batch.BatchSessionService
import com.barryburgle.gameapp.service.challenge.ChallengeService
import com.barryburgle.gameapp.service.date.DateService
import com.barryburgle.gameapp.service.recording.RecordingReviewService
import com.barryburgle.gameapp.service.recording.RecordingService
import com.barryburgle.gameapp.service.set.SetService
import com.barryburgle.gameapp.ui.CombineEight
import com.barryburgle.gameapp.ui.CombineEighteen
import com.barryburgle.gameapp.ui.CombineNineteen
import com.barryburgle.gameapp.ui.CombineFive
import com.barryburgle.gameapp.ui.CombineNine
import com.barryburgle.gameapp.ui.CombineSeven
import com.barryburgle.gameapp.ui.CombineSeventeen
import com.barryburgle.gameapp.ui.CombineTwentyone
import com.barryburgle.gameapp.ui.input.dialog.InputDialogConstant
import com.barryburgle.gameapp.ui.input.state.DialogSettingsState
import com.barryburgle.gameapp.ui.input.state.ExportSettingsState
import com.barryburgle.gameapp.ui.input.state.InputState
import com.barryburgle.gameapp.ui.input.state.RecordingsSettingsState
import com.barryburgle.gameapp.ui.input.state.ShareSettingsState
import com.barryburgle.gameapp.ui.input.state.SortTypeState
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalCoroutinesApi::class)
class InputViewModel(
    private val context: Context,
    private val abstractSessionDao: AbstractSessionDao,
    private val settingDao: SettingDao,
    private val leadDao: LeadDao,
    private val dateDao: DateDao,
    private val setDao: SetDao,
    private val challengeDao: ChallengeDao,
    private val pingDao: PingDao,
    private val sentPingDao: SentPingDao,
    private val pinPointDao: PinPointDao,
    private val dateModelDao: DateModelDao,
    private val datePhaseDao: DatePhaseDao,
    private val recordingReviewDao: RecordingReviewDao,
    private val aggregatedSessionsDao: AggregatedSessionsDao,
    private val aggregatedDatesDao: AggregatedDatesDao,
) : ViewModel() {

    val notificationScheduler = AndroidNotificationScheduler(context)
    val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
    private val _batchSessionService = BatchSessionService()
    private val _dateService = DateService()
    private val _setService = SetService()
    private val _challengeService = ChallengeService()
    private val _sessionSortType = MutableStateFlow(SessionSortType.DATE)
    private val _allSessions = _sessionSortType.flatMapLatest { sortType ->
        when (sortType) {
            SessionSortType.DATE -> abstractSessionDao.getByDate()
            SessionSortType.SETS -> abstractSessionDao.getBySets()
            SessionSortType.CONVOS -> abstractSessionDao.getByConvos()
            SessionSortType.CONTACS -> abstractSessionDao.getByContacts()
            SessionSortType.SESSION_TIME -> abstractSessionDao.getBySessionTime()
            SessionSortType.APPROACH_TIME -> abstractSessionDao.getByApproachTime()
            SessionSortType.CONVO_RATIO -> abstractSessionDao.getByConvoRatio()
            SessionSortType.REJECTION_RATIO -> abstractSessionDao.getByRejectionRatio()
            SessionSortType.CONTACT_RATIO -> abstractSessionDao.getByContactRatio()
            SessionSortType.INDEX -> abstractSessionDao.getByIndex()
            SessionSortType.DAY_OF_WEEK -> abstractSessionDao.getByDayOfWeek()
            SessionSortType.WEEK_NUMBER -> abstractSessionDao.getByWeekNumber()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyList())
    private val _allLeads = leadDao.getAll()
    private val _dateSortType = MutableStateFlow(DateSortType.DATE)
    private val _allDates = _dateSortType.flatMapLatest { sortType ->
        when (sortType) {
            DateSortType.DATE -> dateDao.getByDate()
            DateSortType.LEAD -> dateDao.getByLead()
            DateSortType.LOCATION -> dateDao.getByLocation()
            DateSortType.DATE_TIME -> dateDao.getByDateTime()
            DateSortType.COST -> dateDao.getByCost()
            DateSortType.DATE_NUMBER -> dateDao.getByDateNumber()
            DateSortType.DATE_TYPE -> dateDao.getByDateType()
            DateSortType.PULL -> dateDao.getPulled()
            DateSortType.NOT_PULL -> dateDao.getNotPulled()
            DateSortType.BOUNCE -> dateDao.getBounced()
            DateSortType.NOT_BOUNCE -> dateDao.getNotBounced()
            DateSortType.KISS -> dateDao.getKissed()
            DateSortType.NOT_KISS -> dateDao.getNotKissed()
            DateSortType.LAY -> dateDao.getLaid()
            DateSortType.NOT_LAY -> dateDao.getNotLaid()
            DateSortType.RECORD -> dateDao.getRecorded()
            DateSortType.NOT_RECORD -> dateDao.getNotRecorded()
            DateSortType.DAY_OF_WEEK -> dateDao.getByDayOfWeek()
            DateSortType.WEEK_NUMBER -> dateDao.getByWeekNumber()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyList())
    private val _setSortType = MutableStateFlow(SetSortType.DATE)
    private val _allSets = _setSortType.flatMapLatest { sortType ->
        when (sortType) {
            SetSortType.DATE -> setDao.getByDate()
            SetSortType.START_HOUR -> setDao.getByStartHour()
            SetSortType.SET_TIME -> setDao.getBySetTime()
            SetSortType.LOCATION -> setDao.getByLocation()
            SetSortType.LEAD -> setDao.getByLead()
            SetSortType.CONVERSATION -> setDao.getConversed()
            SetSortType.NO_CONVERSATION -> setDao.getNotConversed()
            SetSortType.CONTACT -> setDao.getContact()
            SetSortType.NO_CONTACT -> setDao.getNotContact()
            SetSortType.INSTANT_DATE -> setDao.getInstantDated()
            SetSortType.NO_INSTANT_DATE -> setDao.getNotInstantDated()
            SetSortType.RECORDED -> setDao.getRecorded()
            SetSortType.NOT_RECORDED -> setDao.getNotRecorded()
            SetSortType.DAY_OF_WEEK -> setDao.getByDayOfWeek()
            SetSortType.WEEK_NUMBER -> setDao.getByWeekNumber()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyList())
    private val _challengeSortType = MutableStateFlow(ChallengeSortType.END_DATE)
    private val _allChallenges = _challengeSortType.flatMapLatest { sortType ->
        when (sortType) {
            ChallengeSortType.START_DATE -> challengeDao.getByStartDate()
            ChallengeSortType.END_DATE -> challengeDao.getByEndDate()
            ChallengeSortType.TYPE -> challengeDao.getByChallengeType()
            ChallengeSortType.GOAL -> challengeDao.getByChallengeGoal()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyList())
    private val _allPinPoints = pinPointDao.getAll()
    private val _allPings = pingDao.getAll()
    private val _allSentPings = sentPingDao.getAll()
    private val _allDateModels = dateModelDao.getAll()
    private val _allDatePhases = datePhaseDao.getAll()
    private val _allRecordingReviews = recordingReviewDao.getAll()
    private val _allSettings = settingDao.getAll()
    private val _notificationTime = settingDao.getNotificationTime()
    private val _exportSessionsFileName = settingDao.getExportSessionsFilename()
    private val _exportLeadsFileName = settingDao.getExportLeadsFilename()
    private val _exportDatesFileName = settingDao.getExportDatesFilename()
    private val _exportSetsFileName = settingDao.getExportSetsFilename()
    private val _exportChallengesFileName = settingDao.getExportChallengesFilename()
    private val _exportFolder = settingDao.getExportFolder()
    private val _backupFolder = settingDao.getBackupFolder()
    private val _backupActive = settingDao.getBackupActiveFlag()
    private val _lastBackup = settingDao.getBackupNumber()
    private val _generateiDate = settingDao.getGenerateiDate()
    private val _pinPointInteractions = settingDao.getPinPointInteractions()
    private val _followCount = settingDao.getFollowCount()
    private val _suggestLeadsNationality = settingDao.getSuggestLeadsNationality()
    private val _shownNationalities = settingDao.getShownNationalities()
    private val _simplePlusOneReport = settingDao.getSimplePlusOneReport()
    private val _neverShareLeadInfo = settingDao.getNeverShareLeadInfo()
    private val _copyReportOnClipboard = settingDao.getCopyReportOnClipboard()
    private val _incrementChallengeGoal = settingDao.getIncrementChallengeGoal()
    private val _defaultChallengeGoal = settingDao.getDefaultChallengeGoal()
    private val _showCurrentWeekSummary = settingDao.getShowCurrentWeekSummary()
    private val _showCurrentMonthSummary = settingDao.getShowCurrentMonthSummary()
    private val _showCurrentChallengeSummary = settingDao.getShowCurrentChallengeSummary()
    private val _theme = settingDao.getTheme()
    private val _liveSessionNotificationEnabled = settingDao.getLiveSessionNotificationEnabled()
    private val _liveSessionSittingReminderEnabled =
        settingDao.getLiveSessionSittingReminderEnabled()
    private val _liveSessionSittingReminderInterval =
        settingDao.getLiveSessionSittingReminderInterval()
    private val _liveSessionShareEnabled = settingDao.getLiveSessionShareEnabled()
    private val _liveSessionShakeDiceEnabled = settingDao.getLiveSessionShakeDiceEnabled()
    private val _writeHerAfterReminderEnabled = settingDao.getWriteHerAfterReminderEnabled()
    private val _writeHerReminderInterval = settingDao.getWriteHerReminderInterval()
    private val _pullOClockReminderInterval = settingDao.getPullOClockReminderInterval()
    private val _audioRecordingQuality = settingDao.getAudioRecordingQuality()
    private val _triggerPullOClockWithRecordingsEnable =
        settingDao.getTriggerPullOClockWithRecordingsEnabled()
    private val _stopRecordingOnNewEntryEnable =
        settingDao.getStopRecordingOnNewEntryEnabled()
    private val _sessionsByWeek = aggregatedSessionsDao.groupStatsByWeekNumber()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyList())
    private val _sessionsByMonth = aggregatedSessionsDao.groupStatsByMonth()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyList())
    private val _datesByWeek = aggregatedDatesDao.groupStatsByWeekNumber()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyList())
    private val _datesByMonth = aggregatedDatesDao.groupStatsByMonth()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyList())

    val _showSessions = MutableStateFlow(true)
    val _showSets = MutableStateFlow(true)
    val _showDates = MutableStateFlow(true)
    val _showChallenges = MutableStateFlow(true)
    private val _gameEventSortType = MutableStateFlow(GameEventSortType.DATE)
    val _allEvents: Flow<List<SortableGameEvent>> = CombineNine(
        _showSessions,
        _showSets,
        _showDates,
        _showChallenges,
        _allSessions,
        _allDates,
        _allSets,
        _allChallenges,
        _gameEventSortType
    ) { showSessions, showSets, showDates, showChallenges, allSessions, allDates, allSets, allChallenges, gameEventSortType ->
        val flagsTriple = Triple(showSessions, showSets, showDates)
        val eventsTriple = Triple(allSessions, allDates, allSets)
        listOf(flagsTriple, showChallenges, eventsTriple, allChallenges, gameEventSortType)
    }.flatMapLatest { (flagsTriple, showChallenges, eventsTriple, allChallenges, gameEventSortType) ->
        val (showSessions, showSets, showDates) = flagsTriple as Triple<Boolean, Boolean, Boolean>
        val showChallenges = showChallenges as Boolean
        val (allSessions, allDates, allSets) = eventsTriple as Triple<List<AbstractSession>, List<Date>, List<SingleSet>>
        val combinedList = mutableListOf<SortableGameEvent>().apply {
            if (showSessions) addAll(allSessions.map {
                SortableGameEvent(
                    it.insertTime,
                    it.date,
                    it.dayOfWeek,
                    AbstractSession::class.java.simpleName,
                    it
                )
            }) else removeIf { it.classType == AbstractSession::class.java.simpleName }
            if (showSets) addAll(allSets.map {
                SortableGameEvent(
                    it.insertTime,
                    it.date,
                    it.dayOfWeek,
                    SingleSet::class.java.simpleName,
                    it
                )
            }) else removeIf { it.classType == SingleSet::class.java.simpleName }
            if (showDates) addAll(allDates.map {
                SortableGameEvent(
                    it.insertTime,
                    it.date!!,
                    it.dayOfWeek,
                    Date::class.java.simpleName,
                    it
                )
            }) else removeIf { it.classType == Date::class.java.simpleName }
            if (showChallenges) addAll((allChallenges as List<AchievedChallenge>).map {
                SortableGameEvent(
                    it.challenge.insertTime,
                    it.challenge.startDate,
                    0,
                    AchievedChallenge::class.java.simpleName,
                    it
                )
            }) else removeIf { it.classType == AchievedChallenge::class.java.simpleName }
        }
        if ((showSessions && !showDates && !showSets && !showChallenges) || (!showSessions && showDates && !showSets && !showChallenges) || (!showSessions && !showDates && showSets && !showChallenges) || (!showSessions && !showDates && !showSets && showChallenges)) {
            flowOf(
                combinedList
            )
        } else {
            when (gameEventSortType) {
                GameEventSortType.DATE -> {
                    flowOf(
                        combinedList.sortedWith(
                            compareByDescending<SortableGameEvent> { it.eventDate }
                        )
                    )
                }

                GameEventSortType.DAY_OF_WEEK -> {
                    flowOf(
                        combinedList.sortedWith(
                            compareByDescending<SortableGameEvent> { it.dayOfWeek }
                        )
                    )
                }

                else -> {
                    flowOf(
                        combinedList.sortedWith(
                            compareByDescending<SortableGameEvent> { it.eventDate }
                                .thenByDescending { it.insertTime }
                        )
                    )
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val _mostPopularLeadsNationalities = leadDao.getNationalityHistogram()
    private val _state = MutableStateFlow(InputState())
    val _exportSettings = CombineNineteen(
        _allSessions,
        _allLeads,
        _allDates,
        _allSets,
        _allChallenges,
        _allPinPoints,
        _allSettings,
        _exportSessionsFileName,
        _exportLeadsFileName,
        _exportDatesFileName,
        _exportSetsFileName,
        _exportChallengesFileName,
        _exportFolder,
        _backupFolder,
        _backupActive,
        _lastBackup,
        _allDateModels,
        _allDatePhases,
        _allRecordingReviews
    ) { allSessions, allLeads, allDates, allSets, allChallenges, allPinPoints, allSettings, exportSessionsFileName, exportLeadsFileName, exportDatesFileName, exportSetsFileName, exportChallengesFileName, exportFolder, backupFolder, backupActive, lastBackup, allDateModels, allDatePhases, allRecordingReviews ->
        ExportSettingsState(
            allSessions = allSessions,
            allLeads = allLeads,
            allDates = allDates,
            allSets = allSets,
            allChallenges = allChallenges,
            allPinPoints = allPinPoints,
            allDateModels = allDateModels,
            allDatePhases = allDatePhases,
            allRecordingReviews = allRecordingReviews,
            allSettings = allSettings,
            exportSessionsFileName = exportSessionsFileName,
            exportLeadsFileName = exportLeadsFileName,
            exportDatesFileName = exportDatesFileName,
            exportSetsFileName = exportSetsFileName,
            exportChallengesFileName = exportChallengesFileName,
            exportFolder = exportFolder,
            backupFolder = backupFolder,
            backupActive = backupActive.toBoolean(),
            lastBackup = lastBackup.toInt()
        )
    }
    val _dialogSettings = CombineEighteen(
        _notificationTime,
        _generateiDate,
        _pinPointInteractions,
        _followCount,
        _suggestLeadsNationality,
        _incrementChallengeGoal,
        _defaultChallengeGoal,
        _liveSessionNotificationEnabled,
        _liveSessionSittingReminderEnabled,
        _liveSessionSittingReminderInterval,
        _liveSessionShareEnabled,
        _writeHerAfterReminderEnabled,
        _writeHerReminderInterval,
        _pullOClockReminderInterval,
        _audioRecordingQuality,
        _triggerPullOClockWithRecordingsEnable,
        _stopRecordingOnNewEntryEnable,
        _liveSessionShakeDiceEnabled
    ) { notificationTime, generateiDate, pinPointInteractions, followCount, suggestLeadsNationality, incrementChallengeGoal, defaultChallengeGoal, liveSessionNotificationEnabled, liveSessionSittingReminderEnabled, liveSessionSittingReminderInterval, liveSessionShareEnabled, writeHerAfterReminderEnabled, writeHerReminderInterval, pullOClockReminderInterval, audioRecordingQuality, triggerPullOClockWithRecordingsEnable, stopRecordingOnNewEntryEnable, liveSessionShakeDiceEnabled ->
        DialogSettingsState(
            notificationTime = notificationTime,
            generateiDate = generateiDate.toBoolean(),
            pinPointInteractions = pinPointInteractions.toBoolean(),
            followCount = followCount.toBoolean(),
            suggestLeadsNationality = suggestLeadsNationality.toBoolean(),
            incrementChallengeGoal = incrementChallengeGoal,
            defaultChallengeGoal = defaultChallengeGoal,
            liveSessionNotificationEnabled = liveSessionNotificationEnabled.toBoolean(),
            liveSessionSittingReminderEnabled = liveSessionSittingReminderEnabled.toBoolean(),
            liveSessionSittingReminderInterval = liveSessionSittingReminderInterval.toInt(),
            liveSessionShareEnabled = liveSessionShareEnabled.toBoolean(),
            writeHerAfterReminderEnabled = writeHerAfterReminderEnabled.toBoolean(),
            writeHerReminderInterval = writeHerReminderInterval.toInt(),
            pullOClockReminderInterval = pullOClockReminderInterval.toInt(),
            audioRecordingQuality = audioRecordingQuality,
            triggerPullOClockWithRecordingsEnable = triggerPullOClockWithRecordingsEnable.toBoolean(),
            stopRecordingOnNewEntryEnable = stopRecordingOnNewEntryEnable.toBoolean(),
            liveSessionShakeDiceEnabled = liveSessionShakeDiceEnabled.toBoolean()
        )
    }
    val _shareSettings = CombineSeven(
        _shownNationalities,
        _simplePlusOneReport,
        _neverShareLeadInfo,
        _copyReportOnClipboard,
        _showCurrentWeekSummary,
        _showCurrentMonthSummary,
        _showCurrentChallengeSummary,
    ) { shownNationalities, simplePlusOneReport, neverShareLeadInfo, copyReportOnClipboard, showCurrentWeekSummary, showCurrentMonthSummary, showCurrentChallengeSummary ->
        ShareSettingsState(
            shownNationalities = shownNationalities.toInt(),
            simplePlusOneReport = simplePlusOneReport.toBoolean(),
            neverShareLeadInfo = neverShareLeadInfo.toBoolean(),
            copyReportOnClipboard = copyReportOnClipboard.toBoolean(),
            showCurrentWeekSummary = showCurrentWeekSummary.toBoolean(),
            showCurrentMonthSummary = showCurrentMonthSummary.toBoolean(),
            showCurrentChallengeSummary = showCurrentChallengeSummary.toBoolean()
        )
    }

    private val _recordingsEnabled = settingDao.getRecordingsEnabled()
    private val _recordingsFolder = settingDao.getRecordingsFolder()
    private val _syncLegacyRecordings = settingDao.getSyncLegacyRecordings()
    private val _legacyRecordingsFolder = settingDao.getLegacyRecordingsFolder()
    private val _noiseSuppressionEnabled = settingDao.getNoiseSuppressionEnabled()
    private val _noiseSuppressionPercent = settingDao.getNoiseSuppressionPercent()
    private val _audioCompressionEnabled = settingDao.getAudioCompressionEnabled()
    private val _audioCompressionPercent = settingDao.getAudioCompressionPercent()
    private val _recordingsSettings = CombineEight(
        _recordingsEnabled,
        _recordingsFolder,
        _syncLegacyRecordings,
        _legacyRecordingsFolder,
        _noiseSuppressionEnabled,
        _noiseSuppressionPercent,
        _audioCompressionEnabled,
        _audioCompressionPercent
    ) { recordingsEnabled, recordingsFolder, syncLegacyRecordings, legacyRecordingsFolder, noiseSuppressionEnabled, noiseSuppressionPercent, audioCompressionEnabled, audioCompressionPercent ->
        RecordingsSettingsState(
            recordingsEnabled = recordingsEnabled.toBoolean(),
            recordingsFolder = recordingsFolder,
            syncLegacyRecordings = syncLegacyRecordings.toBoolean(),
            legacyRecordingsFolder = legacyRecordingsFolder,
            noiseSuppressionEnabled = noiseSuppressionEnabled.toBoolean(),
            noiseSuppressionPercent = AudioPlaybackEffectPercent.fromStored(noiseSuppressionPercent),
            audioCompressionEnabled = audioCompressionEnabled.toBoolean(),
            audioCompressionPercent = AudioPlaybackEffectPercent.fromStored(audioCompressionPercent)
        )
    }

    // the folder contents change when the recorder state changes (new file created), when the user
    // deletes a row, and when the folder setting itself changes. each triggers a re-scan.
    // the lambda here is triggered for any of that changes
    private val _recordings = combine(
        RecordingService.state,
        RecordingService.recordingsVersion,
        _recordingsFolder
    ) { _, _, folder -> RecordingService.listRecordings(folder) }
        .distinctUntilChanged() // trigger only if contents actually changed
        .flowOn(Dispatchers.IO) // avoids blocking the UI during file I/O

    val _sortTypes = CombineFive(
        _sessionSortType,
        _dateSortType,
        _setSortType,
        _challengeSortType,
        _gameEventSortType
    ) { sessionSortType, dateSortType, setSortType, challengeSortType, gameEventSortType ->
        SortTypeState(
            sessionSortType = sessionSortType,
            dateSortType = dateSortType,
            setSortType = setSortType,
            challengeSortType = challengeSortType,
            gameEventSortType = gameEventSortType
        )
    }
    val state = CombineTwentyone(
        _state,
        _exportSettings,
        _dialogSettings,
        _shareSettings,
        _recordingsSettings,
        _sortTypes,
        _allEvents,
        _allPings,
        _allSentPings,
        _showSessions,
        _showSets,
        _showDates,
        _showChallenges,
        _mostPopularLeadsNationalities,
        _sessionsByWeek,
        _sessionsByMonth,
        _datesByWeek,
        _datesByMonth,
        _theme,
        RecordingService.state,
        _recordings
    ) { state, exportSettings, dialogSettings, shareSettings, recordingsSettings, sortTypes,
        allEvents, allPings, allSentPings, showSessions, showSets, showDates, showChallenges,
        mostPopularLeadsNationalities, sessionsByWeek, sessionsByMonth, datesByWeek, datesByMonth,
        theme, recordingState, recordings ->
        state.copy(
            allSessions = exportSettings.allSessions,
            allLeads = exportSettings.allLeads,
            allDates = exportSettings.allDates,
            allSets = exportSettings.allSets,
            allChallenges = exportSettings.allChallenges,
            allPinPoints = exportSettings.allPinPoints,
            allPings = allPings,
            allSentPings = allSentPings,
            allSettings = exportSettings.allSettings,
            sessionSortType = sortTypes.sessionSortType,
            dateSortType = sortTypes.dateSortType,
            setSortType = sortTypes.setSortType,
            challengeSortType = sortTypes.challengeSortType,
            allEvents = allEvents,
            notificationTime = dialogSettings.notificationTime,
            exportSessionsFileName = exportSettings.exportSessionsFileName,
            exportLeadsFileName = exportSettings.exportLeadsFileName,
            exportDatesFileName = exportSettings.exportDatesFileName,
            exportSetsFileName = exportSettings.exportSetsFileName,
            exportChallengesFileName = exportSettings.exportChallengesFileName,
            exportFolder = exportSettings.exportFolder,
            backupFolder = exportSettings.backupFolder,
            backupActive = exportSettings.backupActive,
            lastBackup = exportSettings.lastBackup,
            showSessions = showSessions,
            showSets = showSets,
            showDates = showDates,
            showChallenges = showChallenges,
            gameEventSortType = sortTypes.gameEventSortType,
            generateiDate = dialogSettings.generateiDate,
            pinPointInteractions = dialogSettings.pinPointInteractions,
            followCount = dialogSettings.followCount,
            suggestLeadsNationality = dialogSettings.suggestLeadsNationality,
            incrementChallengeGoal = dialogSettings.incrementChallengeGoal,
            defaultChallengeGoal = dialogSettings.defaultChallengeGoal,
            shownNationalities = shareSettings.shownNationalities,
            simplePlusOneReport = shareSettings.simplePlusOneReport,
            neverShareLeadInfo = shareSettings.neverShareLeadInfo,
            copyReportOnClipboard = shareSettings.copyReportOnClipboard,
            showCurrentWeekSummary = shareSettings.showCurrentWeekSummary,
            showCurrentMonthSummary = shareSettings.showCurrentMonthSummary,
            showCurrentChallengeSummary = shareSettings.showCurrentChallengeSummary,
            theme = theme,
            liveSessionNotificationEnabled = dialogSettings.liveSessionNotificationEnabled,
            liveSessionSittingReminderEnabled = dialogSettings.liveSessionSittingReminderEnabled,
            liveSessionSittingReminderInterval = dialogSettings.liveSessionSittingReminderInterval,
            liveSessionShareEnabled = dialogSettings.liveSessionShareEnabled,
            liveSessionShakeDiceEnabled = dialogSettings.liveSessionShakeDiceEnabled,
            writeHerAfterReminderEnabled = dialogSettings.writeHerAfterReminderEnabled,
            writeHerReminderInterval = dialogSettings.writeHerReminderInterval,
            pullOClockReminderInterval = dialogSettings.pullOClockReminderInterval,
            audioRecordingQuality = dialogSettings.audioRecordingQuality,
            mostPopularLeadsNationalities = mostPopularLeadsNationalities,
            sessionsByWeek = sessionsByWeek,
            sessionsByMonth = sessionsByMonth,
            datesByWeek = datesByWeek,
            datesByMonth = datesByMonth,
            recordingsEnabled = recordingsSettings.recordingsEnabled,
            recordingsFolder = recordingsSettings.recordingsFolder,
            syncLegacyRecordings = recordingsSettings.syncLegacyRecordings,
            legacyRecordingsFolder = recordingsSettings.legacyRecordingsFolder,
            noiseSuppressionEnabled = recordingsSettings.noiseSuppressionEnabled,
            noiseSuppressionPercent = recordingsSettings.noiseSuppressionPercent,
            audioCompressionEnabled = recordingsSettings.audioCompressionEnabled,
            audioCompressionPercent = recordingsSettings.audioCompressionPercent,
            recordingState = recordingState.copy(
                triggerPullOClockWithRecordingsEnable = dialogSettings.triggerPullOClockWithRecordingsEnable,
                stopRecordingOnNewEntryEnable = dialogSettings.stopRecordingOnNewEntryEnable
            ),
            recordings = recordings,
            allDateModels = exportSettings.allDateModels,
            allDatePhases = exportSettings.allDatePhases,
            allRecordingReviews = exportSettings.allRecordingReviews,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), InputState())

    fun onEvent(event: GameEvent) {
        when (event) {

            is GameEvent.EditSession -> {
                _state.update {
                    it.copy(
                        editAbstractSession = event.abstractSession,
                        date = if (event.abstractSession.date.length >= 10) event.abstractSession.date.substring(
                            0,
                            10
                        ) else event.abstractSession.date,
                        startHour = if (event.abstractSession.startHour.length >= 16) event.abstractSession.startHour.substring(
                            11,
                            16
                        ) else event.abstractSession.startHour,
                        endHour = if (event.abstractSession.endHour.length >= 16) event.abstractSession.endHour.substring(
                            11,
                            16
                        ) else event.abstractSession.endHour,
                        sets = event.abstractSession.sets.toString(),
                        convos = event.abstractSession.convos.toString(),
                        contacts = event.abstractSession.contacts.toString(),
                        stickingPoints = if (event.abstractSession.stickingPoints == InputDialogConstant.EMPTY_STICKING_POINTS) "" else event.abstractSession.stickingPoints
                    )
                }
            }

            is GameEvent.SetLeadSessionId -> {
                _state.update {
                    it.copy(
                        leadSessionId = event.leadSessionId
                    )
                }
            }

            is GameEvent.EditLead -> {
                _state.update {
                    if (event.isUpdatingLead) {
                        it.copy(
                            isUpdatingLead = event.isUpdatingLead,
                            editLiveLeadIndex = null,
                            leadId = event.lead.id,
                            leadInsertTime = event.lead.insertTime,
                            leadSessionId = event.lead.sessionId,
                            leadName = event.lead.name,
                            leadContact = event.lead.contact,
                            leadNationality = event.lead.nationality,
                            leadAge = event.lead.age,
                            leadContactLookupKey = event.lead.contactLookupKey,
                            leadInstagramUrl = event.lead.instagramUrl
                        )
                    } else {
                        it.copy(
                            isUpdatingLead = false,
                            editLiveLeadIndex = event.liveLeadIndex,
                            leadName = event.lead.name,
                            leadContact = event.lead.contact,
                            leadNationality = event.lead.nationality,
                            leadAge = event.lead.age,
                            leadContactLookupKey = event.lead.contactLookupKey,
                            leadInstagramUrl = event.lead.instagramUrl
                        )
                    }
                }
            }

            is GameEvent.DeleteSession -> {
                notificationScheduler.cancel(AndroidNotificationScheduler.SITTING_REMINDER_REQUEST_CODE)
                // if the recorder or the player is on one of this session's files, stop it first
                val recorder = RecordingService.state.value
                val activeIsThisSessions = RecordingService.recordingsOf(
                    event.abstractSession.id,
                    listOfNotNull(recorder.activeFilePath)
                ).isNotEmpty()
                if (activeIsThisSessions) {
                    if (recorder.state.isRecording()) {
                        stopRecording()
                    } else if (recorder.state.isPlaying()) {
                        stopPlayback()
                    }
                }
                val folder = state.value.recordingsFolder
                viewModelScope.launch {
                    pinPointDao.deleteAllBySourceEventIdAndSourceEventType(
                        event.abstractSession.id!!,
                        EventTypeEnum.SESSION.getField().lowercase()
                    )
                    abstractSessionDao.deleteById(event.abstractSession.id!!)
                    // delete recording files safely in IO thread
                    withContext(Dispatchers.IO) {
                        RecordingService.deleteRecordingsOf(folder, event.abstractSession.id!!)
                    }
                }
            }

            is GameEvent.DeleteLead -> {
                if (_state.value.isUpdatingLead) {
                    viewModelScope.launch {
                        leadDao.deleteById(event.leadId)
                    }
                } else {
                    _state.update {
                        it.copy(
                            leads = it.leads.filter { lead -> lead.id != event.leadId }
                        )
                    }
                }
            }

            is GameEvent.HideDialog -> {
                _state.update {
                    it.copy(
                        isAddingSession = false,
                        isUpdatingSession = false,
                        isAddingDate = false,
                        isUpdatingDate = false,
                        isAddingSet = false,
                        isUpdatingSet = false,
                        isAddingChallenge = false,
                        isUpdatingChallenge = false
                    )
                }
            }

            is GameEvent.HideLeadDialog -> {
                _state.update {
                    it.copy(
                        isAddingLead = false,
                        isUpdatingLead = false,
                        editLiveLeadIndex = null
                    )
                }
            }

            is GameEvent.ScheduleLiveSessionSittingReminder -> {
                val time = LocalDateTime.now().plusMinutes(event.interval.toLong())
                notificationScheduler.schedule(
                    AndroidNotificationScheduler.SITTING_REMINDER_REQUEST_CODE,
                    time,
                    "Time to sit down!",
                    "You've been walking way too much, make your session more sustainable and rest a bit",
                    event.interval,
                    AndroidNotificationScheduler.TIMER_NOTIFICATION_LINK_VALUE
                )
            }

            is GameEvent.SchedulePullOClockReminder -> {
                val time = LocalDateTime.now().plusMinutes(event.interval.toLong())
                notificationScheduler.schedule(
                    AndroidNotificationScheduler.PULL_REMINDER_REQUEST_CODE,
                    time,
                    "It's time!",
                    "This is the gentle reminder you asked for" // TODO: tapping the notification should open phone dial or IG (settable by user)
                )
            }

            is GameEvent.ScheduleWriteHerAfterReminder -> {
                val time = LocalDateTime.now().plusMinutes(event.interval.toLong())
                notificationScheduler.schedule(
                    AndroidNotificationScheduler.WRITE_HER_AFTER_REQUEST_CODE,
                    time,
                    "Time to write her!",
                    "You met ${event.leadDesc} ${event.interval} minutes ago, don't let it go cold",
                    null, // Notification is not recurring, so we do not foward with recurring interval
                    event.leadLink
                )
            }

            GameEvent.SaveAbstractSession ->
                viewModelScope.launch {
                    val abstractSession = _batchSessionService.init(
                        id = null,
                        date = if (_state.value.date.isBlank()) state.value.date else _state.value.date,
                        startHour = if (_state.value.startHour.isBlank()) state.value.startHour else _state.value.startHour,
                        endHour = if (_state.value.endHour.isBlank()) state.value.endHour else _state.value.endHour,
                        sets = if (_state.value.sets.isBlank()) state.value.sets else _state.value.sets,
                        convos = if (_state.value.convos.isBlank()) state.value.convos else _state.value.convos,
                        contacts = if (_state.value.contacts.isBlank()) state.value.contacts else _state.value.contacts,
                        stickingPoints = if (_state.value.stickingPoints.equals(InputDialogConstant.EMPTY_STICKING_POINTS)) "" else if (_state.value.stickingPoints.isBlank()) state.value.stickingPoints else _state.value.stickingPoints,
                    )
                    var sessionId: Long? = 0L
                    if (state.value.isAddingSession || state.value.isAddingLiveSession) {
                        sessionId = abstractSessionDao.insert(abstractSession)
                        val time = LocalTime.parse(
                            state.value.notificationTime,
                            DateTimeFormatter.ofPattern("HH:mm")
                        )
                        val tomorrowDate = LocalDate.now().plusDays(1)
                        notificationScheduler.schedule(
                            AndroidNotificationScheduler.STICKING_POINTS_REQUEST_CODE,
                            LocalDateTime.of(tomorrowDate, time),
                            "Review your sticking points",
                            "Sticking points from session on ${
                                FormatService.getDate(
                                    abstractSession.date
                                )
                            } at ${FormatService.getTime(abstractSession.startHour)}:\n\n${abstractSession.stickingPoints}"
                        )
                    } else if (state.value.isUpdatingSession) {
                        abstractSession.id = state.value.editAbstractSession!!.id
                        sessionId = abstractSession.id
                        abstractSession.insertTime = state.value.editAbstractSession!!.insertTime
                        abstractSessionDao.insert(abstractSession)
                    }
                    for (lead in state.value.leads) {
                        lead.insertTime = abstractSession.insertTime
                        lead.sessionId = sessionId
                        leadDao.insert(lead)
                    }
                    _state.update {
                        it.copy(
                            date = "",
                            startHour = "",
                            endHour = "",
                            sets = "",
                            convos = "",
                            contacts = "",
                            stickingPoints = "",
                            sessionSortType = SessionSortType.DATE,
                            isAddingSession = false,
                            isAddingLiveSession = false,
                            isUpdatingSession = false,
                            isAddingLead = false,
                            leads = emptyList(),
                            editLiveLeadIndex = null,
                            leadName = "",
                            leadContact = "",
                            leadNationality = "",
                            countryName = "",
                            leadAge = 0,
                            justSaved = true
                        )
                    }
                }

            is GameEvent.SetDate -> {
                _state.update {
                    it.copy(
                        date = event.date
                    )
                }
            }

            is GameEvent.SetStartHour -> {
                _state.update {
                    it.copy(
                        startHour = event.startHour
                    )
                }
            }

            is GameEvent.SetEndHour -> {
                _state.update {
                    it.copy(
                        endHour = event.endHour
                    )
                }
            }

            is GameEvent.SetSets -> {
                _state.update {
                    it.copy(
                        sets = event.sets
                    )
                }
            }

            is GameEvent.SetSetsLive -> {
                if (RecordingService.state.value.state.isRecording() && state.value.recordingState.stopRecordingOnNewEntryEnable) {
                    stopRecording()
                    Toast.makeText(context, "Recording saved", Toast.LENGTH_SHORT).show()
                }
                viewModelScope.launch {
                    var abstractSession = event.abstractSession
                    if (event.sets > abstractSession.sets && state.value.pinPointInteractions) {
                        savePinPointWithLocation(
                            PinPointTypeEnum.SET,
                            abstractSession.id!!,
                            EventTypeEnum.SESSION
                        )
                    } else if (event.sets < abstractSession.sets) {
                        pinPointDao.deleteLastPinPointBySourceEventIdAndSourceEventTypeAndType(
                            abstractSession.id!!,
                            EventTypeEnum.SESSION.getField().lowercase(),
                            PinPointTypeEnum.SET.getField()
                        )
                    }
                    abstractSession = abstractSession.copy(sets = event.sets)
                    abstractSessionDao.insert(abstractSession)
                }
            }

            is GameEvent.SetConvos -> {
                val oldConvos =
                    _state.value.convos.toIntOrNull() ?: _state.value.editAbstractSession?.convos
                    ?: 0
                val newConvos = event.convos.toIntOrNull() ?: 0
                _state.update { it.copy(convos = event.convos) }
                if (state.value.followCount && newConvos > oldConvos) {
                    val currentSets =
                        (_state.value.sets.toIntOrNull() ?: _state.value.editAbstractSession?.sets
                        ?: 0) + 1
                    _state.update { it.copy(sets = currentSets.toString()) }
                }
            }

            is GameEvent.SetConvosLive -> {
                if (RecordingService.state.value.state.isRecording() && state.value.recordingState.stopRecordingOnNewEntryEnable) {
                    stopRecording()
                    Toast.makeText(context, "Recording saved", Toast.LENGTH_SHORT).show()
                }
                viewModelScope.launch {
                    var abstractSession = event.abstractSession
                    if (event.isIncreasing) {
                        if (state.value.pinPointInteractions) {
                            savePinPointWithLocation(
                                PinPointTypeEnum.CONVERSATION,
                                abstractSession.id!!,
                                EventTypeEnum.SESSION
                            )
                        }
                    } else if (event.convos < abstractSession.convos) {
                        pinPointDao.deleteLastPinPointBySourceEventIdAndSourceEventTypeAndType(
                            abstractSession.id!!,
                            EventTypeEnum.SESSION.getField().lowercase(),
                            PinPointTypeEnum.CONVERSATION.getField()
                        )
                    }
                    abstractSession = abstractSession.copy(
                        sets = if (state.value.followCount && event.isIncreasing) abstractSession.sets + 1 else abstractSession.sets,
                        convos = event.convos
                    )
                    abstractSessionDao.insert(abstractSession)
                }
            }

            is GameEvent.SetContacts -> {
                val oldContacts = _state.value.contacts.toIntOrNull()
                    ?: _state.value.editAbstractSession?.contacts ?: 0
                val newContacts = event.contacts.toIntOrNull() ?: 0
                _state.update { it.copy(contacts = event.contacts) }
                if (state.value.followCount && newContacts > oldContacts) {
                    val currentSets =
                        (_state.value.sets.toIntOrNull() ?: _state.value.editAbstractSession?.sets
                        ?: 0) + 1
                    val currentConvos = (_state.value.convos.toIntOrNull()
                        ?: _state.value.editAbstractSession?.convos ?: 0) + 1
                    _state.update {
                        it.copy(
                            sets = currentSets.toString(),
                            convos = currentConvos.toString()
                        )
                    }
                }
            }

            is GameEvent.SetContactsLive -> {
                if (RecordingService.state.value.state.isRecording() && state.value.recordingState.stopRecordingOnNewEntryEnable) {
                    stopRecording()
                    Toast.makeText(context, "Recording saved", Toast.LENGTH_SHORT).show()
                }
                viewModelScope.launch {
                    var abstractSession = event.abstractSession
                    if (event.isIncreasing) {
                        if (state.value.pinPointInteractions) {
                            savePinPointWithLocation(
                                PinPointTypeEnum.CONTACT,
                                abstractSession.id!!,
                                EventTypeEnum.SESSION
                            )
                        }
                    } else if (event.contacts < abstractSession.contacts) {
                        pinPointDao.deleteLastPinPointBySourceEventIdAndSourceEventTypeAndType(
                            abstractSession.id!!,
                            EventTypeEnum.SESSION.getField().lowercase(),
                            PinPointTypeEnum.CONTACT.getField()
                        )
                    }
                    abstractSession = abstractSession.copy(
                        sets = if (state.value.followCount && event.isIncreasing) abstractSession.sets + 1 else abstractSession.sets,
                        convos = if (state.value.followCount && event.isIncreasing) abstractSession.convos + 1 else abstractSession.convos,
                        contacts = event.contacts
                    )
                    abstractSessionDao.insert(abstractSession)
                }
            }

            is GameEvent.RollbackContactPinPointForLeadInsertDismissal -> {
                viewModelScope.launch {
                    pinPointDao.deleteLastPinPointBySourceEventIdAndSourceEventTypeAndType(
                        event.sessionId,
                        EventTypeEnum.SESSION.getField().lowercase(),
                        PinPointTypeEnum.CONTACT.getField()
                    )
                }
            }

            is GameEvent.RollbackAllPinPoints -> {
                viewModelScope.launch {
                    pinPointDao.deleteAllBySourceEventIdAndSourceEventType(
                        event.abstractSession.id!!,
                        EventTypeEnum.SESSION.getField().lowercase()
                    )
                }
            }

            is GameEvent.DeletePinPoint -> {
                viewModelScope.launch {
                    pinPointDao.deleteById(event.pinPoint.id!!)
                }
            }

            is GameEvent.TapRecordingStart -> {
                if (state.value.triggerPullOClockWithRecordingsEnable) {
                    val time = LocalDateTime.now().plusMinutes(event.interval.toLong())
                    notificationScheduler.schedule(
                        AndroidNotificationScheduler.PULL_REMINDER_REQUEST_CODE,
                        time,
                        "It's time!",
                        "This is the gentle reminder you asked for" // TODO: tapping the notification should open phone dial or IG (settable by user)
                    )
                }
                if (ActivityCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    Toast.makeText(
                        context,
                        "Microphone permission needed, enable it in app settings",
                        Toast.LENGTH_LONG
                    ).show()
                } else if (!RecordingService.state.value.state.isRecording()) {
                    startRecording(
                        event.sessionId, state.value.recordingsFolder,
                        AudioRecordingQualityEnum.fromKey(state.value.audioRecordingQuality).bitrate,
                        AudioRecordingQualityEnum.fromKey(state.value.audioRecordingQuality).sampleRate
                    )
                }
            }

            is GameEvent.TapRecordingStop -> {
                if (RecordingService.state.value.state.isRecording()) {
                    stopRecording()
                    Toast.makeText(context, "Recording saved", Toast.LENGTH_SHORT).show()
                }
            }

            is GameEvent.TapRecordingDiscard -> {
                if (RecordingService.state.value.state.isRecording()) {
                    discardRecording(state.value.recordingsFolder)
                    Toast.makeText(context, "Recording discarded", Toast.LENGTH_SHORT).show()
                }
            }

            is GameEvent.TapPlaybackPlay -> {
                if (RecordingService.state.value.state.isRecording()) {
                    Toast.makeText(context, "Stop the recording first", Toast.LENGTH_SHORT).show()
                } else {
                    startPlayback(
                        event.filePath,
                        AudioRecordingQualityEnum.fromKey(state.value.audioRecordingQuality).bitrate,
                        AudioRecordingQualityEnum.fromKey(state.value.audioRecordingQuality).sampleRate
                    )
                }
            }

            is GameEvent.TapPlaybackPause -> {
                if (RecordingService.state.value.state == RecordingStateEnum.PLAYING) {
                    pausePlayback()
                }
            }

            is GameEvent.SetPlaybackPosition -> {
                if (RecordingService.state.value.state.isPlaying()) {
                    seekPlayback(event.positionMs)
                }
            }

            is GameEvent.SwitchNoiseSuppressionEnabled -> {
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

            is GameEvent.SetNoiseSuppressionPercent -> {
                viewModelScope.launch {
                    settingDao.insert(
                        Setting(
                            SettingDao.NOISE_SUPPRESSION_PERCENT_ID,
                            AudioPlaybackEffectPercent.sanitize(event.percent).toString()
                        )
                    )
                }
            }

            is GameEvent.SwitchAudioCompressionEnabled -> {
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

            is GameEvent.SetAudioCompressionPercent -> {
                viewModelScope.launch {
                    settingDao.insert(
                        Setting(
                            SettingDao.AUDIO_COMPRESSION_PERCENT_ID,
                            AudioPlaybackEffectPercent.sanitize(event.percent).toString()
                        )
                    )
                }
            }

            is GameEvent.TapRecordingDelete -> {
                if (RecordingService.state.value.state.isRecording()) {
                    Toast.makeText(context, "Stop the recording first", Toast.LENGTH_SHORT).show()
                } else {
                    // stop the player before deleting the file
                    if (RecordingService.state.value.activeFilePath == event.filePath) {
                        stopPlayback()
                    }
                    viewModelScope.launch(Dispatchers.IO) {
                        RecordingService.deleteRecording(event.filePath)
                    }
                }
            }

            is GameEvent.StopLiveSession -> {
                notificationScheduler.cancel(AndroidNotificationScheduler.SITTING_REMINDER_REQUEST_CODE)
                if (RecordingService.state.value.state.isRecording()) {
                    stopRecording()
                } else if (RecordingService.state.value.state.isPlaying()) {
                    stopPlayback()
                }
                viewModelScope.launch {
                    val abstractSession = _batchSessionService.init(
                        id = event.abstractSession.id.toString(),
                        date = event.abstractSession.date.substring(0, 10),
                        startHour = event.abstractSession.startHour.substring(11, 16),
                        endHour = LocalDateTime.now().toString().substring(11, 16),
                        sets = event.abstractSession.sets.toString(),
                        convos = event.abstractSession.convos.toString(),
                        contacts = event.abstractSession.contacts.toString(),
                        stickingPoints = event.abstractSession.stickingPoints,
                    )
                    abstractSessionDao.insert(abstractSession)
                    _state.update {
                        it.copy(
                            justSaved = true
                        )
                    }
                }
            }

            is GameEvent.SetStickingPoints -> {
                _state.update {
                    it.copy(
                        stickingPoints = event.stickingPoints
                    )
                }
            }

            is GameEvent.SetLiveStickingPoints -> {
                viewModelScope.launch {
                    var abstractSession = event.abstractSession
                    abstractSession.stickingPoints = event.stickingPoints
                    abstractSessionDao.insert(abstractSession)
                }
            }

            is GameEvent.SetIsAddingLiveSession -> {
                _state.update {
                    it.copy(
                        isAddingLiveSession = true
                    )
                }
            }

            is GameEvent.ShowDialog -> {
                if (EventTypeEnum.SESSION.equals(event.eventType)) {
                    _state.update {
                        it.copy(
                            isAddingSession = event.addEvent,
                            isUpdatingSession = event.updateEvent
                        )
                    }
                } else if (EventTypeEnum.SET.equals(event.eventType)) {
                    _state.update {
                        it.copy(
                            isAddingSet = event.addEvent,
                            isUpdatingSet = event.updateEvent
                        )
                    }
                } else if (EventTypeEnum.DATE.equals(event.eventType)) {
                    _state.update {
                        it.copy(
                            isAddingDate = event.addEvent,
                            isUpdatingDate = event.updateEvent
                        )
                    }
                } else if (EventTypeEnum.CHALLENGE.equals(event.eventType)) {
                    _state.update {
                        it.copy(
                            isAddingChallenge = event.addEvent,
                            isUpdatingChallenge = event.updateEvent
                        )
                    }
                }
                if (_state.value.isAddingSession) {
                    onEvent(GameEvent.EmptyLeads)
                }
            }

            is GameEvent.ShowLeadDialog -> {
                _state.update {
                    it.copy(
                        isAddingLead = event.addLead,
                        saveLeadToLiveSession = event.saveLeadToLiveSession
                    )
                }
            }

            is GameEvent.SortSessions -> {
                _sessionSortType.value = event.sessionSortType
            }

            is GameEvent.SaveLead -> {
                viewModelScope.launch {
                    val pinpointId = pinPointDao.getLastContactPinPointId()
                    event.lead.pinPointId = pinpointId
                    if (event.lead.insertTime.isBlank()) {
                        event.lead.insertTime = OffsetDateTime.now().toString()
                    }
                    leadDao.insert(event.lead)
                    _state.update {
                        it.copy(
                            justSaved = true
                        )
                    }
                }
            }

            is GameEvent.SetLead -> {
                _state.update {
                    val index = it.editLiveLeadIndex
                    val updatedLeads = if (index != null && index in it.leads.indices) {
                        it.leads.toMutableList().also { leads ->
                            leads[index] = event.lead
                        }
                    } else {
                        it.leads + event.lead
                    }
                    it.copy(
                        leads = updatedLeads,
                        editLiveLeadIndex = null
                    )
                }
            }

            is GameEvent.EmptyLeads -> {
                _state.update {
                    it.copy(
                        leads = emptyList()
                    )
                }
            }

            is GameEvent.SetLeadName -> {
                _state.update {
                    it.copy(
                        leadName = event.name
                    )
                }
            }

            is GameEvent.SetLeadContact -> {
                _state.update {
                    it.copy(
                        leadContact = event.contact
                    )
                }
            }

            is GameEvent.SetLeadCountrySearch -> {
                _state.update {
                    it.copy(
                        countrySearch = event.countrySearch
                    )
                }
            }

            is GameEvent.SetLeadCountryName -> {
                _state.update {
                    it.copy(
                        countryName = event.countryName
                    )
                }
            }

            is GameEvent.SetLeadNationality -> {
                _state.update {
                    it.copy(
                        leadNationality = event.nationality
                    )
                }
            }

            is GameEvent.SetLeadAge -> {
                _state.update {
                    it.copy(
                        leadAge = event.age.toLong()
                    )
                }
            }

            is GameEvent.SetLeadContactLookupKey -> {
                _state.update {
                    it.copy(
                        leadContactLookupKey = event.contactLookupKey
                    )
                }
            }

            is GameEvent.SetLeadInstagramUrl -> {
                _state.update {
                    it.copy(
                        leadInstagramUrl = event.instagramUrl
                    )
                }
            }

            is GameEvent.SwitchJustSaved -> {
                _state.update {
                    it.copy(
                        justSaved = _state.value.justSaved.not()
                    )
                }
            }

            is GameEvent.SwitchShowFlag -> {
                if (event.flagNumber == 0) {
                    _showSessions.value = !_showSessions.value
                }
                if (event.flagNumber == 1) {
                    _showSets.value = !_showSets.value
                }
                if (event.flagNumber == 2) {
                    _showDates.value = !_showDates.value
                }
                if (event.flagNumber == 3) {
                    _showChallenges.value = !_showChallenges.value
                }
            }

            is GameEvent.SaveDate -> {
                viewModelScope.launch {
                    val date = _dateService.init(
                        id = null,
                        leadId = if (_state.value.leadId == 0L) state.value.leadId else _state.value.leadId,
                        location = if (_state.value.location.isBlank()) state.value.location else _state.value.location,
                        date = if (_state.value.date.isBlank()) state.value.date else _state.value.date,
                        startHour = if (_state.value.startHour.isBlank()) state.value.startHour else _state.value.startHour,
                        endHour = if (_state.value.endHour.isBlank()) state.value.endHour else _state.value.endHour,
                        cost = if (_state.value.cost.isBlank()) state.value.cost.toInt() else _state.value.cost.toInt(),
                        dateNumber = if (_state.value.dateNumber.isBlank()) state.value.dateNumber.toInt() else _state.value.dateNumber.toInt(),
                        dateType = if (_state.value.dateType.isBlank()) state.value.dateType else _state.value.dateType,
                        pull = if (!_state.value.pull) state.value.pull else _state.value.pull,
                        bounce = if (!_state.value.bounce) state.value.bounce else _state.value.bounce,
                        kiss = if (!_state.value.kiss) state.value.kiss else _state.value.kiss,
                        lay = if (!_state.value.lay) state.value.lay else _state.value.lay,
                        recorded = if (!_state.value.recorded) state.value.recorded else _state.value.recorded,
                        stickingPoints = if (_state.value.stickingPoints.equals(InputDialogConstant.EMPTY_STICKING_POINTS)) "" else if (_state.value.stickingPoints.isBlank()) state.value.stickingPoints else _state.value.stickingPoints,
                        tweetUrl = if (_state.value.tweetUrl.isBlank()) state.value.tweetUrl else _state.value.tweetUrl
                    )
                    if (state.value.isUpdatingDate) {
                        date.id = state.value.editDate!!.id
                        date.insertTime = state.value.editDate!!.insertTime
                    }
                    dateDao.insert(date)
                    _state.update {
                        it.copy(
                            leadId = 0L,
                            location = "",
                            date = "",
                            startHour = "",
                            endHour = "",
                            cost = "0",
                            dateNumber = "0",
                            dateType = "",
                            pull = false,
                            bounce = false,
                            kiss = false,
                            lay = false,
                            recorded = false,
                            stickingPoints = "",
                            tweetUrl = "",
                            dateSortType = DateSortType.DATE,
                            isAddingDate = false,
                            isUpdatingDate = false,
                            justSaved = true
                        )
                    }
                }
            }

            is GameEvent.SetLeadId -> {
                _state.update {
                    it.copy(
                        leadId = event.leadId
                    )
                }
            }

            is GameEvent.SetLocation -> {
                _state.update {
                    it.copy(
                        location = event.location
                    )
                }
            }

            is GameEvent.SetCost -> {
                _state.update {
                    it.copy(
                        cost = event.cost
                    )
                }
            }

            is GameEvent.SetDateNumber -> {
                _state.update {
                    it.copy(
                        dateNumber = event.dateNumber
                    )
                }
            }

            is GameEvent.SetDateType -> {
                _state.update {
                    it.copy(
                        dateType = event.dateType
                    )
                }
            }

            is GameEvent.SwitchPull -> {
                _state.update {
                    it.copy(
                        pull = _state.value.pull.not()
                    )
                }
            }

            is GameEvent.SwitchBounce -> {
                _state.update {
                    it.copy(
                        bounce = _state.value.bounce.not()
                    )
                }
            }

            is GameEvent.SwitchKiss -> {
                _state.update {
                    it.copy(
                        kiss = _state.value.kiss.not()
                    )
                }
            }

            is GameEvent.SwitchLay -> {
                _state.update {
                    it.copy(
                        lay = _state.value.lay.not()
                    )
                }
            }

            is GameEvent.SwitchRecorded -> {
                _state.update {
                    it.copy(
                        recorded = _state.value.recorded.not()
                    )
                }
            }

            is GameEvent.SetPull -> {
                _state.update {
                    it.copy(
                        pull = event.pull!!
                    )
                }
            }

            is GameEvent.SetBounce -> {
                _state.update {
                    it.copy(
                        bounce = event.bounce!!
                    )
                }
            }

            is GameEvent.SetKiss -> {
                _state.update {
                    it.copy(
                        kiss = event.kiss!!
                    )
                }
            }

            is GameEvent.SetLay -> {
                _state.update {
                    it.copy(
                        lay = event.lay!!
                    )
                }
            }

            is GameEvent.SetRecorded -> {
                _state.update {
                    it.copy(
                        recorded = event.recorded!!
                    )
                }
            }

            is GameEvent.SetTweetUrl -> {
                _state.update {
                    it.copy(
                        tweetUrl = event.tweetUrl
                    )
                }
            }

            is GameEvent.DeleteDate -> {
                viewModelScope.launch {
                    dateDao.deleteById(event.date.id!!)
                }
            }

            is GameEvent.EditDate -> {
                _state.update {
                    it.copy(
                        editDate = event.date,
                        leadId = event.date.leadId ?: 0L,
                        location = event.date.location ?: "",
                        date = if (event.date.date != null && event.date.date!!.length >= 10) event.date.date!!.substring(
                            0,
                            10
                        ) else event.date.date ?: "",
                        startHour = if (event.date.startHour.length >= 16) event.date.startHour.substring(
                            11,
                            16
                        ) else event.date.startHour,
                        endHour = if (event.date.endHour.length >= 16) event.date.endHour.substring(
                            11,
                            16
                        ) else event.date.endHour,
                        cost = (event.date.cost ?: 0).toString(),
                        dateNumber = event.date.dateNumber.toString(),
                        dateType = event.date.dateType,
                        pull = event.date.pull,
                        bounce = event.date.bounce,
                        kiss = event.date.kiss,
                        lay = event.date.lay,
                        recorded = event.date.recorded,
                        stickingPoints = if (event.date.stickingPoints == InputDialogConstant.EMPTY_STICKING_POINTS) "" else event.date.stickingPoints
                            ?: "",
                        tweetUrl = event.date.tweetUrl ?: ""
                    )
                }
            }


            is GameEvent.EmptyLead -> {
                _state.update {
                    it.copy(
                        lead = null
                    )
                }
            }

            is GameEvent.SortDates -> {
                _dateSortType.value = event.sortType
            }

            is GameEvent.SaveSet -> {
                viewModelScope.launch {
                    val isAddingSet = state.value.isAddingSet
                    val isUpdatingSet = state.value.isUpdatingSet
                    var dateId: Long? = null
                    if (isAddingSet && !isUpdatingSet && _state.value.generateiDate && _state.value.instantDate) {
                        val date = _dateService.init(
                            id = null,
                            leadId = if (_state.value.leadId == 0L) state.value.leadId else _state.value.leadId,
                            location = if (_state.value.location.isBlank()) state.value.location else _state.value.location,
                            date = if (_state.value.date.isBlank()) state.value.date else _state.value.date,
                            startHour = if (_state.value.startHour.isBlank()) state.value.startHour else _state.value.startHour,
                            endHour = if (_state.value.endHour.isBlank()) state.value.endHour else _state.value.endHour,
                            cost = 0,
                            dateNumber = 0,
                            dateType = DateTypeEnum.DRINK.getType(),
                            pull = false,
                            bounce = false,
                            kiss = false,
                            lay = false,
                            recorded = if (!_state.value.recorded) state.value.recorded else _state.value.recorded,
                            stickingPoints = if (_state.value.stickingPoints.isBlank()) state.value.stickingPoints else _state.value.stickingPoints,
                            tweetUrl = if (_state.value.tweetUrl.isBlank()) state.value.tweetUrl else _state.value.tweetUrl
                        )
                        dateId = dateDao.insert(date)
                    }
                    val set = _setService.init(
                        id = null,
                        date = if (_state.value.date.isBlank()) state.value.date else _state.value.date,
                        startHour = if (_state.value.startHour.isBlank()) state.value.startHour else _state.value.startHour,
                        endHour = if (_state.value.endHour.isBlank()) state.value.endHour else _state.value.endHour,
                        sessionId = if (_state.value.sessionId == 0L) state.value.sessionId else _state.value.sessionId,
                        location = if (_state.value.location.isBlank()) state.value.location else _state.value.location,
                        conversation = if (!_state.value.conversation) state.value.conversation else _state.value.conversation,
                        contact = if (!_state.value.contact) state.value.contact else _state.value.contact,
                        instantDate = if (!_state.value.instantDate) state.value.instantDate else _state.value.instantDate,
                        recorded = if (!_state.value.recorded) state.value.recorded else _state.value.recorded,
                        leadId = if (_state.value.leadId == 0L) state.value.leadId else _state.value.leadId,
                        dateId = dateId,
                        stickingPoints = if (_state.value.stickingPoints.equals(InputDialogConstant.EMPTY_STICKING_POINTS)) "" else if (_state.value.stickingPoints.isBlank()) state.value.stickingPoints else _state.value.stickingPoints,
                        tweetUrl = if (_state.value.tweetUrl.isBlank()) state.value.tweetUrl else _state.value.tweetUrl
                    )
                    var leadId = 0L
                    if (isAddingSet) {
                        if (!state.value.leads.isEmpty()) {
                            val lead = state.value.leads[0]
                            lead.insertTime = set.insertTime
                            leadId = leadDao.insert(lead)
                        }
                        if (leadId != 0L) {
                            set.leadId = leadId
                        }
                    } else if (isUpdatingSet) {
                        set.id = state.value.editSet!!.id
                        set.insertTime = state.value.editSet!!.insertTime
                    }
                    var setId: Long = setDao.insert(set)
                    val pinPointType = when {
                        _state.value.contact -> PinPointTypeEnum.CONTACT
                        _state.value.conversation -> PinPointTypeEnum.CONVERSATION
                        else -> PinPointTypeEnum.SET
                    }
                    when {
                        isAddingSet ->
                            if (state.value.pinPointInteractions) {
                                savePinPointWithLocation(
                                    pinPointType,
                                    setId,
                                    EventTypeEnum.SET
                                )
                            }

                        isUpdatingSet -> pinPointDao.updatePinpointTypeForSetPinPoint(
                            setId,
                            pinPointType.getField()
                        )
                    }
                    if (isAddingSet && !isUpdatingSet && _state.value.generateiDate && _state.value.instantDate) {
                        val date = _dateService.init(
                            id = dateId.toString(),
                            leadId = leadId,
                            location = if (_state.value.location.isBlank()) state.value.location else _state.value.location,
                            date = if (_state.value.date.isBlank()) state.value.date else _state.value.date,
                            startHour = if (_state.value.startHour.isBlank()) state.value.startHour else _state.value.startHour,
                            endHour = if (_state.value.endHour.isBlank()) state.value.endHour else _state.value.endHour,
                            cost = 0,
                            dateNumber = 0,
                            dateType = DateTypeEnum.DRINK.getType(),
                            pull = false,
                            bounce = false,
                            kiss = false,
                            lay = false,
                            recorded = if (!_state.value.recorded) state.value.recorded else _state.value.recorded,
                            stickingPoints = if (_state.value.stickingPoints.isBlank()) state.value.stickingPoints else _state.value.stickingPoints,
                            tweetUrl = if (_state.value.tweetUrl.isBlank()) state.value.tweetUrl else _state.value.tweetUrl
                        )
                        dateDao.insert(date)
                    }
                    _state.update {
                        it.copy(
                            date = "",
                            startHour = "",
                            endHour = "",
                            sessionId = 0L,
                            location = "",
                            conversation = false,
                            contact = false,
                            instantDate = false,
                            recorded = false,
                            leadId = 0L,
                            dateId = 0L,
                            stickingPoints = "",
                            tweetUrl = "",
                            setSortType = SetSortType.DATE,
                            isAddingSet = false,
                            isUpdatingSet = false,
                            justSaved = true
                        )
                    }
                }
            }

            is GameEvent.SetSessionId -> {
                _state.update {
                    it.copy(
                        sessionId = event.sessionId
                    )
                }
            }

            is GameEvent.SetDateId -> {
                _state.update {
                    it.copy(
                        dateId = event.dateId
                    )
                }
            }

            is GameEvent.SwitchConversation -> {
                _state.update {
                    it.copy(
                        conversation = _state.value.conversation.not()
                    )
                }
            }

            is GameEvent.SwitchContact -> {
                _state.update {
                    it.copy(
                        contact = _state.value.contact.not()
                    )
                }
            }

            is GameEvent.SwitchInstantDate -> {
                _state.update {
                    it.copy(
                        instantDate = _state.value.instantDate.not()
                    )
                }
            }

            is GameEvent.SortSets -> {
                _setSortType.value = event.sortType
            }

            is GameEvent.SortGameEvents -> {
                _gameEventSortType.value = event.gameEventSortType
            }

            is GameEvent.DeleteSet -> {
                viewModelScope.launch {
                    pinPointDao.deleteAllBySourceEventIdAndSourceEventType(
                        event.set.id!!,
                        EventTypeEnum.SET.getField().lowercase()
                    )
                    setDao.deleteById(event.set.id!!)
                }
            }

            is GameEvent.EditSet -> {
                _state.update {
                    it.copy(
                        editSet = event.set,
                        date = if (event.set.date.length >= 10) event.set.date.substring(
                            0,
                            10
                        ) else event.set.date,
                        startHour = if (event.set.startHour.length >= 16) event.set.startHour.substring(
                            11,
                            16
                        ) else event.set.startHour,
                        endHour = if (event.set.endHour.length >= 16) event.set.endHour.substring(
                            11,
                            16
                        ) else event.set.endHour,
                        sessionId = event.set.sessionId ?: 0L,
                        location = event.set.location ?: "",
                        leadId = event.set.leadId ?: 0L,
                        stickingPoints = if (event.set.stickingPoints == InputDialogConstant.EMPTY_STICKING_POINTS) "" else event.set.stickingPoints,
                        tweetUrl = event.set.tweetUrl ?: "",
                        conversation = event.set.conversation,
                        contact = event.set.contact,
                        instantDate = event.set.instantDate,
                        recorded = event.set.recorded
                    )
                }
            }

            is GameEvent.SetConversation -> {
                _state.update {
                    it.copy(
                        conversation = event.conversation!!
                    )
                }
            }

            is GameEvent.SetContact -> {
                _state.update {
                    it.copy(
                        contact = event.contact!!
                    )
                }
            }

            is GameEvent.SetInstantDate -> {
                _state.update {
                    it.copy(
                        instantDate = event.instantDate!!
                    )
                }
            }

            is GameEvent.SaveChallenge -> {
                viewModelScope.launch {
                    val isUpdatingChallenge = state.value.isUpdatingChallenge
                    var challengeId: Long? = null
                    val challenge = _challengeService.init(
                        id = null,
                        name = if (_state.value.challengeName.isBlank()) state.value.challengeName else _state.value.challengeName,
                        description = if (_state.value.challengeDescription.isBlank()) state.value.challengeDescription else _state.value.challengeDescription,
                        startDate = if (_state.value.challengeStartDate.isBlank()) LocalDate.parse(
                            OffsetDateTime.now().toString().take(10)
                        ) else LocalDate.parse(_state.value.challengeStartDate.take(10)),
                        duration = if (_state.value.challengeDuration.isBlank()) state.value.challengeDuration else _state.value.challengeDuration,
                        type = if (_state.value.challengeType.isBlank()) state.value.challengeType else _state.value.challengeType,
                        goal = if (_state.value.challengeGoal.isBlank()) state.value.challengeGoal else _state.value.challengeGoal,
                        tweetUrl = if (_state.value.challengeTweetUrl.isBlank()) state.value.challengeTweetUrl else _state.value.challengeTweetUrl
                    )
                    if (isUpdatingChallenge) {
                        // TODO: to test once you can edit challenges from card
                        challenge.id = state.value.editChallenge!!.id
                        challenge.insertTime = state.value.editChallenge!!.insertTime
                    }
                    challengeDao.insert(challenge)
                    _state.update {
                        it.copy(
                            challengeName = "",
                            challengeDescription = "",
                            challengeStartDate = "",
                            challengeDuration = "",
                            challengeType = "",
                            challengeGoal = "",
                            challengeTweetUrl = "",
                            isAddingChallenge = false,
                            isUpdatingChallenge = false,
                            justSaved = true
                        )
                    }
                }
            }

            is GameEvent.SetChallengeName -> {
                _state.update {
                    it.copy(
                        challengeName = event.challengeName
                    )
                }
            }

            is GameEvent.SetChallengeDescription -> {
                _state.update {
                    it.copy(
                        challengeDescription = event.challengeDescription
                    )
                }
            }

            is GameEvent.SetChallengeStartDate -> {
                _state.update {
                    it.copy(
                        challengeStartDate = event.challengeStartDate
                    )
                }
            }

            is GameEvent.SetChallengeDuration -> {
                _state.update {
                    it.copy(
                        challengeDuration = event.challengeDuration
                    )
                }
            }

            is GameEvent.SetChallengeType -> {
                _state.update {
                    it.copy(
                        challengeType = event.challengeType
                    )
                }
            }

            is GameEvent.SetChallengeGoal -> {
                _state.update {
                    it.copy(
                        challengeGoal = event.challengeGoal
                    )
                }
            }

            is GameEvent.SetChallengeTweetUrl -> {
                _state.update {
                    it.copy(
                        challengeTweetUrl = event.challengeTweetUrl
                    )
                }
            }

            is GameEvent.SortChallenges -> {
                _challengeSortType.value = event.sortType
            }

            is GameEvent.DeleteChallenge -> {
                viewModelScope.launch {
                    challengeDao.deleteById(event.challenge.id!!)
                }
            }

            is GameEvent.EditChallenge -> {
                _state.update {
                    it.copy(
                        editChallenge = event.challenge
                    )
                }
            }

            is GameEvent.SwitchSaveLeadToLiveSession -> {
                _state.update {
                    it.copy(
                        saveLeadToLiveSession = _state.value.saveLeadToLiveSession.not()
                    )
                }
            }

            is GameEvent.ShowDateMetronomeDialog -> {
                _state.update {
                    it.copy(
                        showDateMetronomeDialog = true
                    )
                }
            }

            is GameEvent.HideDateMetronomeDialog -> {
                _state.update {
                    it.copy(
                        showDateMetronomeDialog = false
                    )
                }
            }

            is GameEvent.ShowDateModelDialog -> {
                _state.update {
                    it.copy(
                        showDateModelDialog = true
                    )
                }
            }

            is GameEvent.HideDateModelDialog -> {
                _state.update {
                    it.copy(
                        showDateModelDialog = false
                    )
                }
            }

            is GameEvent.ShowDatePhaseDialog -> {
                _state.update {
                    it.copy(
                        showDatePhaseDialog = true
                    )
                }
            }

            is GameEvent.HideDatePhaseDialog -> {
                _state.update {
                    it.copy(
                        showDatePhaseDialog = false
                    )
                }
            }

            is GameEvent.EditDateModel -> {
                _state.update {
                    it.copy(
                        editDateModel = event.dateModel,
                        showDateModelDialog = true
                    )
                }
            }

            is GameEvent.DeleteDateModel -> {
                viewModelScope.launch {
                    dateModelDao.deleteById(event.dateModelId)
                }
            }

            is GameEvent.SaveDateModel -> {
                viewModelScope.launch {
                    dateModelDao.insert(event.dateModel)
                }
            }

            is GameEvent.SaveNewDatePhasesOrderToDateModel -> {
                viewModelScope.launch {
                    dateModelDao.updateDatePhases(event.dateModelId, event.datePhaseIds)
                }
            }

            is GameEvent.EditDatePhase -> {
                _state.update {
                    it.copy(
                        editDatePhase = event.datePhase,
                        showDatePhaseDialog = true,
                        dateModelIdToAddDatePhase = event.dateModelId
                    )
                }
            }

            is GameEvent.SaveDatePhase -> {
                viewModelScope.launch {
                    val datePhaseId = datePhaseDao.insert(event.datePhase)
                    if (event.dateModelId != null) {
                        dateModelDao.addDatePhaseToModel(event.dateModelId, datePhaseId)
                    }
                }
            }

            is GameEvent.DeleteDatePhase -> {
                viewModelScope.launch {
                    datePhaseDao.deleteById(event.datePhaseId)
                }
            }

            is GameEvent.ScheduleDateMetronomeNotifications -> {
                if (event.datePhases.isNotEmpty()) {
                    var totalProgressiveDuration = 0L
                    for (index in 0 until event.datePhases.size - 1) {
                        var time: LocalDateTime? = null
                        val nextPhaseHint =
                            if (index + 1 <= event.datePhases.size - 1) "\nNext: " + event.datePhases.get(
                                index + 1
                            ).title else ""
                        if (index == 0) {
                            notificationScheduler.schedule(
                                AndroidNotificationScheduler.DATE_METRONOME_REQUEST_CODE_START + index,
                                LocalDateTime.now().plusSeconds(2),
                                event.datePhases.get(index).title,
                                "Duration: " + event.datePhases.get(index).duration + "\n" + event.datePhases.get(
                                    index
                                ).description + nextPhaseHint
                            )
                        }
                        totalProgressiveDuration += event.datePhases.get(index).duration
                        time = LocalDateTime.now().plusMinutes(totalProgressiveDuration)
                        notificationScheduler.schedule(
                            AndroidNotificationScheduler.DATE_METRONOME_REQUEST_CODE_START + index + 1,
                            time,
                            event.datePhases.get(index + 1).title,
                            "Duration: " + event.datePhases.get(index + 1).duration + "\n" + event.datePhases.get(
                                index + 1
                            ).description + nextPhaseHint
                        )
                    }
                }
            }

            is RecordingReviewEvent.OpenRecordingReviewPlayer -> {
                val session = ActiveRecordingReviewSession(
                    eventType = event.eventType,
                    eventId = event.eventId,
                    recordingPath = event.recordingPath,
                    recordingDate = event.recordingDate,
                    isCollapsed = false,
                    isNoteDialogOpen = false,
                    notePositionMs = event.initialPositionMs
                )
                val draftReview = RecordingReview(
                    eventType = event.eventType,
                    eventId = event.eventId,
                    recordingPath = event.recordingPath,
                    recordingDate = event.recordingDate,
                    body = ""
                )
                _state.update {
                    it.copy(
                        activeRecordingReviewSession = session,
                        activeRecordingReview = draftReview
                    )
                }
                viewModelScope.launch {
                    val persisted = recordingReviewDao.getByKey(
                        event.eventType,
                        event.eventId,
                        event.recordingPath
                    ) ?: return@launch
                    _state.update { current ->
                        val active = current.activeRecordingReviewSession
                        val activeReview = current.activeRecordingReview
                        val sameSession = active != null &&
                                active.eventType == event.eventType &&
                                active.eventId == event.eventId &&
                                active.recordingPath == event.recordingPath
                        if (sameSession && activeReview?.body.isNullOrEmpty()) {
                            current.copy(activeRecordingReview = persisted)
                        } else {
                            current
                        }
                    }
                }
            }

            is RecordingReviewEvent.CloseRecordingReviewPlayer -> {
                if (RecordingService.state.value.state.isPlaying()) {
                    stopPlayback()
                }
                _state.update {
                    it.copy(
                        activeRecordingReviewSession = null,
                        activeRecordingReview = null
                    )
                }
            }

            is RecordingReviewEvent.SetRecordingReviewCollapsed -> {
                _state.update { current ->
                    current.copy(
                        activeRecordingReviewSession = current.activeRecordingReviewSession?.copy(
                            isCollapsed = event.collapsed
                        )
                    )
                }
            }

            is RecordingReviewEvent.OpenAddRecordingNoteDialog -> {
                _state.update { current ->
                    current.copy(
                        activeRecordingReviewSession = current.activeRecordingReviewSession?.copy(
                            isNoteDialogOpen = true,
                            notePositionMs = event.positionMs
                        )
                    )
                }
            }

            is RecordingReviewEvent.DismissAddRecordingNoteDialog -> {
                _state.update { current ->
                    current.copy(
                        activeRecordingReviewSession = current.activeRecordingReviewSession?.copy(
                            isNoteDialogOpen = false
                        )
                    )
                }
            }

            is RecordingReviewEvent.SaveRecordingNote -> {
                val current = _state.value
                val session = current.activeRecordingReviewSession
                if (session != null) {
                    val existing = current.activeRecordingReview ?: RecordingReview(
                        eventType = session.eventType,
                        eventId = session.eventId,
                        recordingPath = session.recordingPath,
                        recordingDate = session.recordingDate,
                        body = ""
                    )
                    val updatedBody = RecordingReviewService.appendNoteToBody(
                        existingBody = existing.body.orEmpty(),
                        positionMs = event.positionMs,
                        isPositive = event.isPositive,
                        noteText = event.noteText
                    )
                    val updatedReview = existing.copy(body = updatedBody)
                    _state.update {
                        it.copy(
                            activeRecordingReviewSession = session.copy(isNoteDialogOpen = false),
                            activeRecordingReview = updatedReview
                        )
                    }
                    persistRecordingReview(updatedReview)
                }
            }

            is RecordingReviewEvent.UpdateRecordingReviewBody -> {
                val current = _state.value
                val session = current.activeRecordingReviewSession
                if (session != null) {
                    val existing = current.activeRecordingReview ?: RecordingReview(
                        eventType = session.eventType,
                        eventId = session.eventId,
                        recordingPath = session.recordingPath,
                        recordingDate = session.recordingDate,
                        body = event.body
                    )
                    val updatedReview = existing.copy(body = event.body)
                    _state.update {
                        it.copy(activeRecordingReview = updatedReview)
                    }
                    persistRecordingReview(updatedReview)
                }
            }

            is RecordingReviewEvent.SeekRecordingReviewTo -> {
                _state.update { current ->
                    current.copy(
                        activeRecordingReviewSession = current.activeRecordingReviewSession?.copy(
                            notePositionMs = event.positionMs
                        )
                    )
                }
            }
        }
    }

    // TODO: Input and Radar currently keep separate review/playback state and commands. Extract
    //  this handling (session persistence + recorder commands) into one centralized recordings
    //  playback coordinator shared by both screens.
    private val recordingReviewSaveMutex = Mutex()

    private fun persistRecordingReview(review: RecordingReview) {
        viewModelScope.launch {
            recordingReviewSaveMutex.withLock {
                val existing = recordingReviewDao.getByKey(
                    review.eventType,
                    review.eventId,
                    review.recordingPath
                )
                if (existing == null) {
                    recordingReviewDao.insert(review.copy(id = 0))
                } else {
                    recordingReviewDao.update(review.copy(id = existing.id))
                }
            }
        }
    }

    // generic wrapper for RecordingService commands
    private fun recorderCommand(action: String) {
        context.startService(
            Intent(context, RecordingService::class.java).apply {
                this.action = action
            })
    }

    // the one command that needs foreground-service mode, which Android requires before the
    // mic can run with the app in the background
    private fun startRecording(sessionId: Long, folder: String, bitRate: Int, sampleRate: Int) {
        context.startForegroundService(
            Intent(context, RecordingService::class.java).apply {
                action = RecordingActionEnum.START_RECORDING.action
                putExtra(RecordingService.EXTRA_SESSION_ID, sessionId)
                putExtra(RecordingService.EXTRA_FOLDER, folder)
                putExtra(RecordingService.EXTRA_BIT_RATE, bitRate)
                putExtra(RecordingService.EXTRA_SAMPLE_RATE, sampleRate)
            })
    }

    private fun stopRecording() = recorderCommand(RecordingActionEnum.STOP_RECORDING.action)

    private fun discardRecording(folder: String) {
        context.startForegroundService(
            Intent(context, RecordingService::class.java).apply {
                action = RecordingActionEnum.DISCARD_RECORDING.action
                putExtra(RecordingService.EXTRA_FOLDER, folder)
            })
    }

    private fun startPlayback(filePath: String, bitRate: Int, sampleRate: Int) {
        context.startService(
            Intent(context, RecordingService::class.java).apply {
                action = RecordingActionEnum.START_PLAYBACK.action
                putExtra(RecordingService.EXTRA_FILE_PATH, filePath)
                putExtra(RecordingService.EXTRA_BIT_RATE, bitRate)
                putExtra(RecordingService.EXTRA_SAMPLE_RATE, sampleRate)
            })
    }

    private fun stopPlayback() = recorderCommand(RecordingActionEnum.STOP_PLAYBACK.action)
    private fun pausePlayback() = recorderCommand(RecordingActionEnum.PAUSE_PLAYBACK.action)

    private fun seekPlayback(positionMs: Int) {
        context.startService(
            Intent(context, RecordingService::class.java).apply {
                action = RecordingActionEnum.SEEK_PLAYBACK.action
                putExtra(RecordingService.EXTRA_POSITION_MS, positionMs)
            })
    }

    @SuppressLint("MissingPermission")
    private fun savePinPointWithLocation(
        pinPointType: PinPointTypeEnum,
        sourceEventId: Long,
        sourceEventType: EventTypeEnum
    ) {
        if (ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED && ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            val locationRequest = CurrentLocationRequest.Builder()
                .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
                .setDurationMillis(5000)
                .build()
            fusedLocationClient.getCurrentLocation(locationRequest, null)
                .addOnSuccessListener { location ->
                    val longitude = location?.longitude ?: 0.0
                    val latitude = location?.latitude ?: 0.0
                    viewModelScope.launch {
                        val pinPointLocalDateTime = LocalDateTime.now()
                        pinPointDao.insert(
                            PinPoint(
                                id = null,
                                sourceEventId = sourceEventId,
                                sourceEventType = sourceEventType.getField().lowercase(),
                                pinPointType = pinPointType.getField(),
                                localTimestamp = pinPointLocalDateTime.toString()
                                    .substring(0, 19) + "Z",
                                longitude = longitude,
                                latitude = latitude,
                                dayOfWeek = EntityService.getDayOfWeek(pinPointLocalDateTime).value
                            )
                        )
                    }
                }
        }
    }
}
