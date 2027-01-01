package com.barryburgle.gameapp.event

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

sealed interface ToolEvent : GenericEvent {
    data class SetExportSessionsFileName(val exportSessionsFileName: String) : ToolEvent
    data class SetImportSessionsFileName(val importSessionsFileName: String) : ToolEvent
    data class SetExportLeadsFileName(val exportLeadsFileName: String) : ToolEvent
    data class SetImportLeadsFileName(val importLeadsFileName: String) : ToolEvent
    data class SetExportDatesFileName(val exportDatesFileName: String) : ToolEvent
    data class SetImportDatesFileName(val importDatesFileName: String) : ToolEvent
    data class SetExportSetsFileName(val exportSetsFileName: String) : ToolEvent
    data class SetImportSetsFileName(val importSetsFileName: String) : ToolEvent
    data class SetExportChallengesFileName(val exportChallengesFileName: String) : ToolEvent
    data class SetImportChallengesFileName(val importChallengesFileName: String) : ToolEvent
    data class SetExportPinPointsFileName(val exportPinPointsFileName: String) : ToolEvent
    data class SetImportPinPointsFileName(val importPinPointsFileName: String) : ToolEvent
    data class SetExportPingsFileName(val exportPingsFileName: String) : ToolEvent
    data class SetImportPingsFileName(val importPingsFileName: String) : ToolEvent
    data class SetExportSentPingsFileName(val exportSentPingsFileName: String) : ToolEvent
    data class SetImportSentPingsFileName(val importSentPingsFileName: String) : ToolEvent
    data class SetExportDatePhasesFileName(val exportDatePhasesFileName: String) : ToolEvent
    data class SetImportDatePhasesFileName(val importDatePhasesFileName: String) : ToolEvent
    data class SetExportDateModelsFileName(val exportDateModelsFileName: String) : ToolEvent
    data class SetImportDateModelsFileName(val importDateModelsFileName: String) : ToolEvent
    data class SetExportRecordingReviewsFileName(val exportRecordingReviewsFileName: String) : ToolEvent
    data class SetImportRecordingReviewsFileName(val importRecordingReviewsFileName: String) : ToolEvent
    data class SetExportSettingsFileName(val exportSettingsFileName: String) : ToolEvent
    data class SetImportSettingsFileName(val importSettingsFileName: String) : ToolEvent
    data class SetExportFolder(val exportFolder: String) : ToolEvent
    data class SetImportFolder(val importFolder: String) : ToolEvent
    data class SetBackupFolder(val backupFolder: String) : ToolEvent
    data class SetRecordingsFolder(val recordingsFolder: String) : ToolEvent
    object SwitchRecordingsEnabled : ToolEvent
    object SwitchSyncLegacyRecordingsFolder : ToolEvent
    object SwitchNoiseSuppressionEnabled : ToolEvent
    data class SetNoiseSuppressionPercent(val percent: Int) : ToolEvent
    object SwitchAudioCompressionEnabled : ToolEvent
    data class SetAudioCompressionPercent(val percent: Int) : ToolEvent
    object SwitchShowLegacyRecordingsWarning : ToolEvent
    data class SetLegacyRecordingsFolder(val legacyRecordingsFolder: String) : ToolEvent
    object ResetLegacyRecordingsFolder : ToolEvent
    data class SetRadioFolder(val radioFolder: String) : ToolEvent
    object ResetRadioFolder : ToolEvent
    object SwitchRadioEnabled : ToolEvent
    object SwitchRadioStartFromBeginning : ToolEvent
    data class SetAllSessions(val allSessions: List<AbstractSession>) : ToolEvent
    data class SetAllLeads(val allLeads: List<Lead>) : ToolEvent
    data class SetAllDates(val allDates: List<Date>) : ToolEvent
    data class SetAllSets(val allSets: List<SingleSet>) : ToolEvent
    data class SetAllChallenges(val allChallenges: List<AchievedChallenge>) : ToolEvent
    data class SetAllPinPoints(val allPinPoints: List<PinPoint>) : ToolEvent
    data class SetAllPings(val allPings: List<Ping>) : ToolEvent
    data class SetAllSentPings(val allSentPings: List<SentPing>) : ToolEvent
    data class SetAllDatePhases(val allDatePhases: List<DatePhase>) : ToolEvent
    data class SetAllDateModels(val allDateModels: List<DateModel>) : ToolEvent
    data class SetAllRecordingReviews(val allRecordingReviews: List<RecordingReview>) : ToolEvent
    data class SetAllSettings(val allSettings: List<Setting>) : ToolEvent // TODO: complete
    data class SetLastSessionAverageQuantity(val lastSessionAverageQuantity: String) : ToolEvent
    data class SetLastSessionsShown(val lastSessionsShown: String) : ToolEvent
    data class SetLastWeeksShown(val lastWeeksShown: String) : ToolEvent
    data class SetLastMonthsShown(val lastMonthsShown: String) : ToolEvent
    data class  SetNotificationTime(val notificationTime: String) : ToolEvent
    object SwitchExportHeader : ToolEvent
    object SwitchImportHeader : ToolEvent
    object SwitchBackupActive : ToolEvent
    data class SetLastBackup(val lastBackup: String) : ToolEvent
    object SwitchShowChangelog : ToolEvent
    object SwitchBackupBeforeUpdate : ToolEvent
    object SwitchGenerateiDate : ToolEvent
    object SwitchPinPointInteractions : ToolEvent
    object SwitchFollowCount : ToolEvent
    object SwitchSuggestLeadsNationality : ToolEvent
    data class SetShownNationalities(val shownNationalities: String) : ToolEvent
    object SwitchArchiveBackupFolder : ToolEvent
    object SwitchDeleteSessions : ToolEvent
    object SwitchDeleteLeads : ToolEvent
    object SwitchDeleteDates : ToolEvent
    object SwitchDeleteSets : ToolEvent
    object SwitchDeleteChallenges : ToolEvent
    object SwitchDeletePinPoints : ToolEvent
    object SwitchDeletePings : ToolEvent
    object SwitchDeleteSentPings : ToolEvent
    object SwitchDeleteDatePhases : ToolEvent
    object SwitchDeleteDateModels : ToolEvent
    object SwitchDeleteRecordingReviews : ToolEvent
    object SwitchDeleteSettings : ToolEvent
    object SwitchIsCleaning : ToolEvent
    object SwitchThemeSysFollow : ToolEvent
    object SwitchSimplePlusOneReport : ToolEvent
    object SwitchNeverShareLeadInfo : ToolEvent
    object SwitchCopyReportOnClipboard : ToolEvent
    object SwitchShowCurrentWeekSummary : ToolEvent
    object SwitchShowCurrentMonthSummary : ToolEvent
    object SwitchShowCurrentChallengeSummary : ToolEvent
    data class SetIncrementChallengeGoal(val incrementChallengeGoal: String) : ToolEvent
    data class SetDefaultChallengeGoal(val defaultChallengeGoal: String) : ToolEvent
    data class SetTheme(val themeId: String) : ToolEvent
    data class SetDeleteConfirmationPrompt(val deleteConfirmationPrompt: String) : ToolEvent
    object DeleteAllSessions : ToolEvent
    object DeleteAllLeads : ToolEvent
    object DeleteAllDates : ToolEvent
    object DeleteAllSets : ToolEvent
    object DeleteAllChallenges : ToolEvent
    object DeleteAllPinPoints : ToolEvent
    object DeleteAllPings : ToolEvent
    object DeleteAllSentPings : ToolEvent
    object DeleteAllDatePhases : ToolEvent
    object DeleteAllDateModels : ToolEvent
    object DeleteAllRecordingReviews : ToolEvent
    object DeleteAllSettings : ToolEvent

    object SwitchLiveSessionNotification : ToolEvent
    object SwitchShowStickingPointsInLiveSessionNotification : ToolEvent
    object SwitchLiveSessionSittingReminder : ToolEvent
    class SetLiveSessionSittingReminderInterval(val interval: String) : ToolEvent
    object SwitchWriteHerReminder : ToolEvent
    class SetWriteHerReminderInterval(val interval: String) : ToolEvent
    object SwitchLiveSessionShare : ToolEvent
    object SwitchLiveSessionShakeDice : ToolEvent

    class SetPullOClockReminderInterval(val interval: String) : ToolEvent
    class SetAudioRecordingQuality(val audioRecordingQuality: Int) : ToolEvent
    object SwitchTriggerPullOClockWithRecordings: ToolEvent
    object SwitchStopRecordingOnNewEntryEnable: ToolEvent
}