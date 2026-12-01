package com.barryburgle.gameapp.ui.radar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barryburgle.gameapp.dao.date.DateDao
import com.barryburgle.gameapp.dao.lead.LeadDao
import com.barryburgle.gameapp.dao.ping.PingDao
import com.barryburgle.gameapp.dao.ping.SentPingDao
import com.barryburgle.gameapp.dao.pinpoint.PinPointDao
import com.barryburgle.gameapp.dao.session.AbstractSessionDao
import com.barryburgle.gameapp.dao.set.SetDao
import com.barryburgle.gameapp.dao.setting.SettingDao
import com.barryburgle.gameapp.event.RadarEvent
import com.barryburgle.gameapp.model.ping.SentPing
import com.barryburgle.gameapp.ui.CombineFour
import com.barryburgle.gameapp.ui.CombineTwelve
import com.barryburgle.gameapp.ui.radar.state.RadarState
import com.barryburgle.gameapp.ui.utilities.dialog.passInitialValue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class RadarViewModel(
    private val abstractSessionDao: AbstractSessionDao,
    private val settingDao: SettingDao,
    private val leadDao: LeadDao,
    private val dateDao: DateDao,
    private val setDao: SetDao,
    private val pingDao: PingDao,
    private val sentPingDao: SentPingDao,
    private val pinPointDao: PinPointDao,
) : ViewModel() {
    private val _state = MutableStateFlow(RadarState())
    private val _allSessions = abstractSessionDao.getAll()
    private val _allLeads = leadDao.getAll()
    private val _allDates = dateDao.getAll()
    private val _allSet = setDao.getAll()
    private val _allPing = pingDao.getAll()
    private val _allSentPing = sentPingDao.getAll()
    private val _allPinPoint = pinPointDao.getAll()
    private val _suggestLeadsNationality = settingDao.getSuggestLeadsNationality()
    private val _shownNationalities = settingDao.getShownNationalities()
    private val _mostPopularLeadsNationalities = leadDao.getNationalityHistogram()
    private val _lastBackup = settingDao.getBackupNumber()
    private val _exportFolder = settingDao.getExportFolder()
    private val _backupFolder = settingDao.getBackupFolder()
    private val _backupActive = settingDao.getBackupActiveFlag()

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


    val state = CombineTwelve(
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
        _backupSettings
    ) { state, allSessions, allLeads, allDates, allSets, allPings, allSentPings, allPinPoints, suggestLeadsNationality, shownNationalities, mostPopularLeadsNationalities, backupSettings ->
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
            backupActive = backupSettings.backupActive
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
}

data class BackupSettingsState(
    var backupFolder: String = "",
    var exportFolder: String = "",
    var backupActive: Boolean = true,
    var lastBackup: Int = 3,
)