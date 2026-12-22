package com.barryburgle.gameapp.ui.radar

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barryburgle.gameapp.dao.date.DateDao
import com.barryburgle.gameapp.dao.lead.LeadDao
import com.barryburgle.gameapp.dao.ping.PingDao
import com.barryburgle.gameapp.dao.ping.SentPingDao
import com.barryburgle.gameapp.dao.pinpoint.PinPointDao
import com.barryburgle.gameapp.dao.recording.RecordingReviewDao
import com.barryburgle.gameapp.dao.session.AbstractSessionDao
import com.barryburgle.gameapp.dao.set.SetDao
import com.barryburgle.gameapp.dao.setting.SettingDao
import com.barryburgle.gameapp.event.GameEvent
import com.barryburgle.gameapp.event.RadarEvent
import com.barryburgle.gameapp.event.RecordingReviewEvent
import com.barryburgle.gameapp.model.enums.AudioPlaybackEffectPercent
import com.barryburgle.gameapp.model.enums.RecordingActionEnum
import com.barryburgle.gameapp.model.ping.SentPing
import com.barryburgle.gameapp.model.recording.ActiveRecordingReviewSession
import com.barryburgle.gameapp.model.recording.LegacyRecordingLink
import com.barryburgle.gameapp.model.recording.RecordingReview
import com.barryburgle.gameapp.model.recording.RecordingStateEnum
import com.barryburgle.gameapp.model.setting.Setting
import com.barryburgle.gameapp.service.recording.RecordingReviewService
import com.barryburgle.gameapp.service.recording.RecordingService
import com.barryburgle.gameapp.ui.CombineFour
import com.barryburgle.gameapp.ui.CombineSix
import com.barryburgle.gameapp.ui.CombineSeventeen
import com.barryburgle.gameapp.ui.radar.state.RadarState
import com.barryburgle.gameapp.ui.utilities.dialog.passInitialValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private data class RadarRecordingsSettings(
    val recordingsEnabled: Boolean = false,
    val recordingsFolder: String = "",
    val noiseSuppressionEnabled: Boolean = false,
    val noiseSuppressionPercent: Int = AudioPlaybackEffectPercent.getDefault(),
    val audioCompressionEnabled: Boolean = false,
    val audioCompressionPercent: Int = AudioPlaybackEffectPercent.getDefault()
)

// TODO: Radar duplicates the recording-review session, persistence and playback command handling
//  that also lives in InputViewModel so Radar can stay independent from Input. This should be
//  extracted into one centralized recordings playback coordinator shared by Input and Radar.
class RadarViewModel(
    private val abstractSessionDao: AbstractSessionDao,
    private val settingDao: SettingDao,
    private val leadDao: LeadDao,
    private val dateDao: DateDao,
    private val setDao: SetDao,
    private val pingDao: PingDao,
    private val sentPingDao: SentPingDao,
    private val pinPointDao: PinPointDao,
    private val recordingReviewDao: RecordingReviewDao,
    private val context: Context,
) : ViewModel() {
    private val _state = MutableStateFlow(RadarState())
    private val _allSessions = abstractSessionDao.getAll()
    private val _allLeads = leadDao.getAll()
    private val _allDates = dateDao.getAll()
    private val _allSet = setDao.getAll()
    private val _allPing = pingDao.getAll()
    private val _allSentPing = sentPingDao.getAll()
    private val _allPinPoint = pinPointDao.getAll()
    private val _allRecordingReviews = recordingReviewDao.getAll()
    private val _suggestLeadsNationality = settingDao.getSuggestLeadsNationality()
    private val _shownNationalities = settingDao.getShownNationalities()
    private val _mostPopularLeadsNationalities = leadDao.getNationalityHistogram()
    private val _lastBackup = settingDao.getBackupNumber()
    private val _exportFolder = settingDao.getExportFolder()
    private val _backupFolder = settingDao.getBackupFolder()
    private val _backupActive = settingDao.getBackupActiveFlag()
    private val _recordingsEnabled = settingDao.getRecordingsEnabled()
    private val _recordingsFolder = settingDao.getRecordingsFolder()
    private val _noiseSuppressionEnabled = settingDao.getNoiseSuppressionEnabled()
    private val _noiseSuppressionPercent = settingDao.getNoiseSuppressionPercent()
    private val _audioCompressionEnabled = settingDao.getAudioCompressionEnabled()
    private val _audioCompressionPercent = settingDao.getAudioCompressionPercent()
    private val _recordings = combine(
        RecordingService.state,
        RecordingService.recordingsVersion,
        _recordingsFolder
    ) { _, _, folder -> RecordingService.listRecordings(folder) }
        .distinctUntilChanged()
        .flowOn(Dispatchers.IO)
    private val _syncLegacyRecordings = settingDao.getSyncLegacyRecordings()
    private val _legacyRecordingsFolder = settingDao.getLegacyRecordingsFolder()
    private val _legacyRecordings = combine(
        _syncLegacyRecordings,
        _legacyRecordingsFolder,
        RecordingService.recordingsVersion
    ) { sync, folder, _ ->
        if (sync.toBoolean()) {
            RecordingService.listLegacyRecordings(context, folder)
        } else {
            emptyList<LegacyRecordingLink>()
        }
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.IO)
    private val _recordingsSettings = CombineSix(
        _recordingsEnabled,
        _recordingsFolder,
        _noiseSuppressionEnabled,
        _noiseSuppressionPercent,
        _audioCompressionEnabled,
        _audioCompressionPercent
    ) { recordingsEnabled, recordingsFolder, noiseSuppressionEnabled, noiseSuppressionPercent, audioCompressionEnabled, audioCompressionPercent ->
        RadarRecordingsSettings(
            recordingsEnabled = recordingsEnabled.toBoolean(),
            recordingsFolder = recordingsFolder,
            noiseSuppressionEnabled = noiseSuppressionEnabled.toBoolean(),
            noiseSuppressionPercent = AudioPlaybackEffectPercent.fromStored(noiseSuppressionPercent),
            audioCompressionEnabled = audioCompressionEnabled.toBoolean(),
            audioCompressionPercent = AudioPlaybackEffectPercent.fromStored(audioCompressionPercent)
        )
    }

    val _backupSettings = CombineFour(
        _lastBackup, _exportFolder, _backupFolder, _backupActive
    ) { lastBackup, exportFolder, backupFolder, backupActive ->
        BackupSettingsState(
            lastBackup = lastBackup.toInt(),
            exportFolder = exportFolder,
            backupFolder = backupFolder,
            backupActive = backupActive.toBoolean()
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BackupSettingsState())


    val state = CombineSeventeen(
        _state,
        _allSessions,
        _allLeads,
        _allDates,
        _allSet,
        _allPing,
        _allSentPing,
        _allPinPoint,
        _suggestLeadsNationality,
        _shownNationalities,
        _mostPopularLeadsNationalities,
        _backupSettings,
        _allRecordingReviews,
        _recordingsSettings,
        RecordingService.state,
        _recordings,
        _legacyRecordings
    ) { state, allSessions, allLeads, allDates, allSets, allPings, allSentPings, allPinPoints, suggestLeadsNationality, shownNationalities, mostPopularLeadsNationalities, backupSettings, allRecordingReviews, recordingsSettings, recordingState, recordings, legacyRecordings ->
        state.copy(
            allSessions = allSessions,
            allLeads = allLeads,
            allDates = allDates,
            allSets = allSets,
            allSentPings = allSentPings,
            allPings = allPings,
            allPinPoints = allPinPoints,
            suggestLeadsNationality = suggestLeadsNationality.toBoolean(),
            shownNationalities = shownNationalities.toInt(),
            mostPopularLeadsNationalities = mostPopularLeadsNationalities,
            lastBackup = backupSettings.lastBackup,
            exportFolder = backupSettings.exportFolder,
            backupFolder = backupSettings.backupFolder,
            backupActive = backupSettings.backupActive,
            allRecordingReviews = allRecordingReviews,
            recordings = recordings,
            legacyRecordings = legacyRecordings,
            recordingsEnabled = recordingsSettings.recordingsEnabled,
            recordingsFolder = recordingsSettings.recordingsFolder,
            noiseSuppressionEnabled = recordingsSettings.noiseSuppressionEnabled,
            noiseSuppressionPercent = recordingsSettings.noiseSuppressionPercent,
            audioCompressionEnabled = recordingsSettings.audioCompressionEnabled,
            audioCompressionPercent = recordingsSettings.audioCompressionPercent,
            recordingState = recordingState
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RadarState())


    fun onEvent(event: RadarEvent) {
        when (event) {

            is RadarEvent.SwitchShowLeadLegend -> {
                _state.update {
                    it.copy(
                        showLeadsLegend = _state.value.showLeadsLegend.not()
                    )
                }
            }


            is RadarEvent.SwitchJustSavedPingsOrSentPings -> {
                _state.update {
                    it.copy(
                        justSavedPingsOrSentPings = _state.value.justSavedPingsOrSentPings.not()
                    )
                }
            }

            is RadarEvent.EditLead -> {
                _state.update {
                    it.copy(
                        isUpdatingLead = event.isUpdatingLead,
                        leadId = event.lead.id ?: 0L,
                        leadInsertTime = event.lead.insertTime,
                        leadSessionId = event.lead.sessionId,
                        leadName = event.lead.name,
                        leadContact = event.lead.contact,
                        leadNationality = event.lead.nationality,
                        leadAge = event.lead.age,
                        leadContactLookupKey = event.lead.contactLookupKey,
                        leadInstagramUrl = event.lead.instagramUrl
                    )
                }
            }

            is RadarEvent.HideLeadDialog -> {
                _state.update {
                    it.copy(
                        isUpdatingLead = false,
                        leadName = "",
                        leadContact = "",
                        leadNationality = "",
                        countrySearch = "",
                        leadAge = 0,
                        leadContactLookupKey = null,
                        leadInstagramUrl = null
                    )
                }
            }

            is RadarEvent.SetLeadName -> {
                _state.update {
                    it.copy(leadName = event.name)
                }
            }

            is RadarEvent.SetLeadCountrySearch -> {
                _state.update {
                    it.copy(countrySearch = event.countrySearch)
                }
            }

            is RadarEvent.SetLeadNationality -> {
                _state.update {
                    it.copy(leadNationality = event.nationality)
                }
            }

            is RadarEvent.SetLeadContact -> {
                _state.update {
                    it.copy(leadContact = event.contact)
                }
            }

            is RadarEvent.SetLeadContactLookupKey -> {
                _state.update {
                    it.copy(leadContactLookupKey = event.contactLookupKey)
                }
            }

            is RadarEvent.SetLeadInstagramUrl -> {
                _state.update {
                    it.copy(leadInstagramUrl = event.instagramUrl)
                }
            }

            is RadarEvent.SetLeadAge -> {
                _state.update {
                    it.copy(leadAge = event.age.toLong())
                }
            }

            is RadarEvent.SaveLead -> {
                viewModelScope.launch {
                    leadDao.insert(event.lead)
                }
                _state.update {
                    it.copy(
                        isUpdatingLead = false,
                        leadName = "",
                        leadContact = "",
                        leadNationality = "",
                        countrySearch = "",
                        leadAge = 0,
                        leadContactLookupKey = null,
                        leadInstagramUrl = null
                    )
                }
            }

            is RadarEvent.DeleteLead -> {
                viewModelScope.launch {
                    leadDao.deleteById(event.leadId)
                }
                _state.update {
                    it.copy(
                        isUpdatingLead = false,
                        leadName = "",
                        leadContact = "",
                        leadNationality = "",
                        countrySearch = "",
                        leadAge = 0,
                        leadContactLookupKey = null,
                        leadInstagramUrl = null
                    )
                }
            }

            is RadarEvent.ShowPingEditDialog -> {
                _state.update {
                    it.copy(
                        showAddPingDialog = true
                    )
                }
            }

            is RadarEvent.HidePingEditDialog -> {
                _state.update {
                    it.copy(
                        showAddPingDialog = false, showEditPingDialog = false
                    )
                }
            }

            is RadarEvent.SavePing -> {
                viewModelScope.launch {
                    pingDao.insert(event.ping)
                }
            }

            is RadarEvent.EditPing -> {
                _state.update {
                    it.copy(
                        editPing = event.ping, showEditPingDialog = true
                    )
                }
            }

            is RadarEvent.DeletePing -> {
                viewModelScope.launch {
                    pingDao.deleteById(event.pingId)
                }
                _state.update {
                    it.copy(
                        showAddPingDialog = false
                    )
                }
            }

            is RadarEvent.WriteSentPing -> {
                val dateTime = passInitialValue(true, null, "")
                if (event.sent == true) {
                    val sentPing = SentPing(
                        leadId = event.leadId,
                        pingId = event.pingId,
                        sentHour = dateTime,
                        reaction = null
                    )
                    viewModelScope.launch {
                        sentPingDao.insert(sentPing)
                    }
                } else {
                    viewModelScope.launch {
                        sentPingDao.deleteByPingAndLead(event.pingId, event.leadId)
                    }
                }
            }
        }
    }

    // Radar's own recording-review and playback event handling. The player overlay emits both
    // RecordingReviewEvent and playback GameEvent values through this single entry point.
    fun onGameEvent(event: GameEvent) {
        when (event) {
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

            is GameEvent.TapPlaybackPlay -> {
                if (!RecordingService.state.value.state.isRecording()) {
                    startPlayback(event.filePath)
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

            else -> Unit
        }
    }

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

    // TODO: playback commands should go through the shared recordings playback coordinator.
    private fun recorderCommand(action: String) {
        context.startService(
            Intent(context, RecordingService::class.java).apply {
                this.action = action
            })
    }

    private fun startPlayback(filePath: String) {
        context.startService(
            Intent(context, RecordingService::class.java).apply {
                action = RecordingActionEnum.START_PLAYBACK.action
                putExtra(RecordingService.EXTRA_FILE_PATH, filePath)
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
}

data class BackupSettingsState(
    var backupFolder: String = "",
    var exportFolder: String = "",
    var backupActive: Boolean = true,
    var lastBackup: Int = 3,
)
