package com.barryburgle.gameapp.event

import com.barryburgle.gameapp.model.challenge.Challenge
import com.barryburgle.gameapp.model.date.Date
import com.barryburgle.gameapp.model.date.DateModel
import com.barryburgle.gameapp.model.date.DatePhase
import com.barryburgle.gameapp.model.enums.ChallengeSortType
import com.barryburgle.gameapp.model.enums.DateSortType
import com.barryburgle.gameapp.model.enums.EventTypeEnum
import com.barryburgle.gameapp.model.enums.GameEventSortType
import com.barryburgle.gameapp.model.enums.SessionSortType
import com.barryburgle.gameapp.model.enums.SetSortType
import com.barryburgle.gameapp.model.lead.Lead
import com.barryburgle.gameapp.model.session.AbstractSession
import com.barryburgle.gameapp.model.session.PinPoint
import com.barryburgle.gameapp.model.set.SingleSet
import java.time.LocalTime

sealed interface GameEvent : GenericEvent {
    object SaveAbstractSession : GameEvent
    object SetIsAddingLiveSession : GameEvent
    data class ShowDialog(
        val addEvent: Boolean,
        val updateEvent: Boolean,
        val eventType: EventTypeEnum
    ) :
        GameEvent

    class ShowLeadDialog(val addLead: Boolean, val saveLeadToLiveSession: Boolean) : GameEvent
    object HideDialog : GameEvent
    object HideLeadDialog : GameEvent
    data class ScheduleLiveSessionSittingReminder(val interval: Int) : GameEvent
    data class SchedulePullOClockReminder(val interval: Int) : GameEvent
    data class ScheduleWriteHerAfterReminder(
        val interval: Int,
        val leadDesc: String,
        val leadLink: String?
    ) : GameEvent

    data class SetDate(val date: String) : GameEvent
    data class SetStartHour(val startHour: String) : GameEvent
    data class SetEndHour(val endHour: String) : GameEvent
    data class SetSets(val sets: String) : GameEvent
    data class SetSetsLive(
        val abstractSession: AbstractSession,
        val sets: Int
    ) : GameEvent

    data class SetConvos(val convos: String) : GameEvent
    data class SetConvosLive(
        val abstractSession: AbstractSession,
        val convos: Int,
        val isIncreasing: Boolean
    ) : GameEvent

    data class SetContacts(val contacts: String) : GameEvent
    data class SetContactsLive(
        val abstractSession: AbstractSession,
        val contacts: Int,
        val isIncreasing: Boolean
    ) : GameEvent

    data class RollbackContactPinPointForLeadInsertDismissal(
        val sessionId: Long
    ) : GameEvent

    data class RollbackAllPinPoints(
        val abstractSession: AbstractSession
    ) : GameEvent

    data class DeletePinPoint(
        val pinPoint: PinPoint
    ) : GameEvent

    data class StopLiveSession(
        val abstractSession: AbstractSession
    ) : GameEvent

    data class TapRecordingStart(val sessionId: Long, val interval: Int) : GameEvent
    object TapRecordingStop : GameEvent
    data class TapRecordingDiscard(val fileName: String) : GameEvent
    data class TapPlaybackPlay(val filePath: String) : GameEvent
    object TapPlaybackPause : GameEvent
    data class SetPlaybackPosition(val positionMs: Int) : GameEvent
    data class TapRecordingDelete(val filePath: String) : GameEvent
    object SwitchNoiseSuppressionEnabled : GameEvent
    data class SetNoiseSuppressionPercent(val percent: Int) : GameEvent
    object SwitchAudioCompressionEnabled : GameEvent
    data class SetAudioCompressionPercent(val percent: Int) : GameEvent

    data class SetStickingPoints(val stickingPoints: String) : GameEvent
    data class SetLiveStickingPoints(
        val abstractSession: AbstractSession,
        val stickingPoints: String
    ) : GameEvent

    data class SortSessions(val sessionSortType: SessionSortType) : GameEvent
    data class DeleteSession(val abstractSession: AbstractSession) : GameEvent
    data class DeleteLead(val leadId: Long) : GameEvent
    data class EditSession(val abstractSession: AbstractSession) : GameEvent
    data class SetLeadSessionId(val leadSessionId: Long) : GameEvent
    data class EditLead(
        val lead: Lead,
        val isUpdatingLead: Boolean,
        val liveLeadIndex: Int? = null
    ) : GameEvent
    data class SaveLead(val lead: Lead) : GameEvent
    data class SetLead(val lead: Lead) : GameEvent
    object EmptyLeads : GameEvent
    data class SetLeadName(val name: String) : GameEvent
    data class SetLeadContact(val contact: String) : GameEvent
    data class SetLeadCountrySearch(val countrySearch: String) : GameEvent
    data class SetLeadCountryName(val countryName: String) : GameEvent
    data class SetLeadNationality(val nationality: String) : GameEvent
    data class SetLeadAge(val age: String) : GameEvent
    data class SetLeadContactLookupKey(val contactLookupKey: String) : GameEvent
    data class SetLeadInstagramUrl(val instagramUrl: String) : GameEvent
    object SwitchJustSaved : GameEvent
    data class SwitchShowFlag(val flagNumber: Int) : GameEvent

    object SaveDate : GameEvent
    data class SetLeadId(val leadId: Long) : GameEvent
    data class SetLocation(val location: String) : GameEvent
    data class SetCost(val cost: String) : GameEvent
    data class SetDateNumber(val dateNumber: String) : GameEvent
    data class SetDateType(val dateType: String) : GameEvent
    object SwitchPull : GameEvent
    object SwitchBounce : GameEvent
    object SwitchKiss : GameEvent
    object SwitchLay : GameEvent
    object SwitchRecorded : GameEvent
    data class SetPull(val pull: Boolean?) : GameEvent
    data class SetBounce(val bounce: Boolean?) : GameEvent
    data class SetKiss(val kiss: Boolean?) : GameEvent
    data class SetLay(val lay: Boolean?) : GameEvent
    data class SetRecorded(val recorded: Boolean?) : GameEvent
    data class SetTweetUrl(val tweetUrl: String) : GameEvent
    data class SortDates(val sortType: DateSortType) : GameEvent
    data class DeleteDate(val date: Date) : GameEvent
    data class EditDate(val date: Date) : GameEvent
    object EmptyLead : GameEvent

    object SaveSet : GameEvent
    data class SetSessionId(val sessionId: Long) : GameEvent
    data class SetDateId(val dateId: Long) : GameEvent
    object SwitchConversation : GameEvent
    object SwitchContact : GameEvent
    object SwitchInstantDate : GameEvent
    data class SortSets(val sortType: SetSortType) : GameEvent
    data class SortGameEvents(val gameEventSortType: GameEventSortType) : GameEvent
    data class DeleteSet(val set: SingleSet) : GameEvent
    data class EditSet(val set: SingleSet) : GameEvent
    data class SetConversation(val conversation: Boolean?) : GameEvent
    data class SetContact(val contact: Boolean?) : GameEvent
    data class SetInstantDate(val instantDate: Boolean?) : GameEvent
    object SaveChallenge : GameEvent
    data class SetChallengeName(val challengeName: String) : GameEvent
    data class SetChallengeDescription(val challengeDescription: String) : GameEvent
    data class SetChallengeStartDate(val challengeStartDate: String) : GameEvent
    data class SetChallengeDuration(val challengeDuration: String) : GameEvent
    data class SetChallengeType(val challengeType: String) : GameEvent
    data class SetChallengeGoal(val challengeGoal: String) : GameEvent
    data class SetChallengeTweetUrl(val challengeTweetUrl: String) : GameEvent
    data class SortChallenges(val sortType: ChallengeSortType) : GameEvent
    data class DeleteChallenge(val challenge: Challenge) : GameEvent
    data class EditChallenge(val challenge: Challenge) : GameEvent

    object SwitchSaveLeadToLiveSession : GameEvent
    object ShowDateMetronomeDialog : GameEvent
    object HideDateMetronomeDialog : GameEvent
    object ShowDateModelDialog : GameEvent
    object HideDateModelDialog : GameEvent
    object ShowDatePhaseDialog : GameEvent
    object HideDatePhaseDialog : GameEvent
    data class EditDateModel(val dateModel: DateModel?) : GameEvent
    data class DeleteDateModel(
        val dateModelId: Long
    ) : GameEvent

    data class SaveDateModel(val dateModel: DateModel) : GameEvent
    data class SaveNewDatePhasesOrderToDateModel(
        val dateModelId: Long,
        val datePhaseIds: List<Long>
    ) : GameEvent

    data class EditDatePhase(val datePhase: DatePhase?, val dateModelId: Long) : GameEvent
    data class SaveDatePhase(val datePhase: DatePhase, val dateModelId: Long?) : GameEvent
    data class DeleteDatePhase(val datePhaseId: Long) : GameEvent
    data class ScheduleDateMetronomeNotifications(val datePhases: List<DatePhase>) : GameEvent
}