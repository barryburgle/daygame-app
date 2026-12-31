package com.barryburgle.gameapp.ui.state

import com.barryburgle.gameapp.model.challenge.AchievedChallenge
import com.barryburgle.gameapp.model.date.Date
import com.barryburgle.gameapp.model.date.DateModel
import com.barryburgle.gameapp.model.date.DatePhase
import com.barryburgle.gameapp.model.enums.AudioRecordingQualityEnum
import com.barryburgle.gameapp.model.enums.FieldEnum
import com.barryburgle.gameapp.model.lead.Lead
import com.barryburgle.gameapp.model.recording.RecordingReview
import com.barryburgle.gameapp.model.session.AbstractSession
import com.barryburgle.gameapp.model.session.PinPoint
import com.barryburgle.gameapp.model.set.SingleSet
import com.barryburgle.gameapp.model.setting.Setting

open class ExportState(
    open val sortType: FieldEnum? = null,
    open var exportSessionsFileName: String = "",
    open var exportLeadsFileName: String = "",
    open var exportDatesFileName: String = "",
    open var exportSetsFileName: String = "",
    open var exportChallengesFileName: String = "",
    open var exportPinPointsFileName: String = "",
    open var exportDatePhasesFileName: String = "",
    open var exportDateModelsFileName: String = "",
    open var exportSettingsFileName: String = "",
    open var exportFolder: String = "",
    open var backupFolder: String = "",
    override var allSessions: List<AbstractSession> = emptyList(),
    override var allLeads: List<Lead> = emptyList(),
    override var allDates: List<Date> = emptyList(),
    override var allSets: List<SingleSet> = emptyList(),
    override var allChallenges: List<AchievedChallenge> = emptyList(),
    override var allPinPoints: List<PinPoint> = emptyList(),
    override var allSettings: List<Setting> = emptyList(),
    open var backupActive: Boolean = true,
    open var lastBackup: Int = 3,
    open var justSaved: Boolean = false,
    override var allDateModels: List<DateModel> = emptyList(),
    override var allDatePhases: List<DatePhase> = emptyList(),
    open var pinPointInteractions: Boolean = true,
    open var generateiDate: Boolean = true,
    open var liveSessionNotificationEnabled: Boolean = true,
    open var showStickingPointsInLiveSessionNotificationEnabled: Boolean = false,
    open var liveSessionSittingReminderEnabled: Boolean = true,
    open var liveSessionSittingReminderInterval: Int = 30,
    open var liveSessionShareEnabled: Boolean = true,
    open var liveSessionShakeDiceEnabled: Boolean = false,
    open var writeHerAfterReminderEnabled: Boolean = true,
    open var writeHerReminderInterval: Int = 60,
    open var pullOClockReminderInterval: Int = 7,
    open var audioRecordingQuality: String = AudioRecordingQualityEnum.getDefault().description,
    open var triggerPullOClockWithRecordingsEnable: Boolean = false,
    open var stopRecordingOnNewEntryEnable: Boolean = false,
    open var exportRecordingReviewsFileName: String = "",
    override var allRecordingReviews: List<RecordingReview> = emptyList(),
) : AllEntityState(
    allSessions,
    allLeads,
    allDates,
    allSets,
    allChallenges,
    allPinPoints,
    allPings = emptyList(), // TODO: is passing an empty list a problem here?
    allSentPings = emptyList(), // TODO: is passing an empty list a problem here?
    allDateModels = allDateModels,
    allDatePhases = allDatePhases,
    allRecordingReviews = allRecordingReviews

)