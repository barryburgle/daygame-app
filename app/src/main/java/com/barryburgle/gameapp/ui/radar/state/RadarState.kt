package com.barryburgle.gameapp.ui.radar.state

import com.barryburgle.gameapp.model.date.Date
import com.barryburgle.gameapp.model.enums.AudioPlaybackEffectPercent
import com.barryburgle.gameapp.model.lead.Lead
import com.barryburgle.gameapp.model.ping.Ping
import com.barryburgle.gameapp.model.ping.SentPing
import com.barryburgle.gameapp.model.recording.ActiveRecordingReviewSession
import com.barryburgle.gameapp.model.recording.LegacyRecordingLink
import com.barryburgle.gameapp.model.recording.RecordingReview
import com.barryburgle.gameapp.model.recording.RecordingState
import com.barryburgle.gameapp.model.session.AbstractSession
import com.barryburgle.gameapp.model.session.PinPoint
import com.barryburgle.gameapp.model.set.SingleSet
import com.barryburgle.gameapp.model.stat.CategoryHistogram
import com.barryburgle.gameapp.ui.state.AllEntityState

data class RadarState(
    override var allSessions: List<AbstractSession> = emptyList(),
    override var allLeads: List<Lead> = emptyList(),
    override var allDates: List<Date> = emptyList(),
    override var allSets: List<SingleSet> = emptyList(),
    override var allPings: List<Ping> = emptyList(),
    override var allSentPings: List<SentPing> = emptyList(),
    override var allPinPoints: List<PinPoint> = emptyList(),
    val showLeadsLegend: Boolean = false,
    val isUpdatingLead: Boolean = false,
    val leadId: Long = 0L,
    val leadInsertTime: String = "",
    val leadSessionId: Long? = 0L,
    val leadName: String = "",
    val leadContact: String = "",
    val leadNationality: String = "",
    val leadAge: Long = 0,
    val leadContactLookupKey: String? = null,
    val leadInstagramUrl: String? = null,
    val countrySearch: String = "",
    val mostPopularLeadsNationalities: List<CategoryHistogram> = emptyList(),
    val suggestLeadsNationality: Boolean = true,
    val shownNationalities: Int = 6,
    val showAddPingDialog: Boolean = false,
    val showEditPingDialog: Boolean = false,
    val editPing: Ping? = null,
    val lastBackup: Int = 0,
    val exportFolder: String = "",
    val backupFolder: String = "",
    var backupActive: Boolean = false,
    var justSavedPingsOrSentPings: Boolean = false,
    var recordingsEnabled: Boolean = false,
    var recordingsFolder: String = "",
    var noiseSuppressionEnabled: Boolean = false,
    var noiseSuppressionPercent: Int = AudioPlaybackEffectPercent.getDefault(),
    var audioCompressionEnabled: Boolean = false,
    var audioCompressionPercent: Int = AudioPlaybackEffectPercent.getDefault(),
    val recordingState: RecordingState = RecordingState(),
    override var allRecordingReviews: List<RecordingReview> = emptyList(),
    val recordings: List<String> = emptyList(),
    val legacyRecordings: List<LegacyRecordingLink> = emptyList(),
    // Radar keeps its own review/playback session instead of reading InputState/InputViewModel
    // TODO: understand if to centralize the state for recording reviews to allow continuos jumping in the app once the recording is playing
    val activeRecordingReviewSession: ActiveRecordingReviewSession? = null,
    val activeRecordingReview: RecordingReview? = null,
) : AllEntityState(
    allSessions,
    allLeads,
    allDates,
    allSets,
    allPinPoints = allPinPoints
)