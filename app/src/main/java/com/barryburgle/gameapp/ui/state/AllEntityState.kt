package com.barryburgle.gameapp.ui.state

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

open class AllEntityState(
    open var allSessions: List<AbstractSession> = emptyList(),
    open var allLeads: List<Lead> = emptyList(),
    open var allDates: List<Date> = emptyList(),
    open var allSets: List<SingleSet> = emptyList(),
    open var allChallenges: List<AchievedChallenge> = emptyList(),
    open var allPinPoints: List<PinPoint> = emptyList(),
    open var allPings: List<Ping> = emptyList(),
    open var allSentPings: List<SentPing> = emptyList(),
    open var allDateModels: List<DateModel> = emptyList(),
    open var allDatePhases: List<DatePhase> = emptyList(),
    open var allSettings: List<Setting> = emptyList(),
    open var allRecordingReviews: List<RecordingReview> = emptyList()
)