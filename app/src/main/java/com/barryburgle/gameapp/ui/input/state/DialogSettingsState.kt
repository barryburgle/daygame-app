package com.barryburgle.gameapp.ui.input.state

import com.barryburgle.gameapp.model.enums.AudioRecordingQualityEnum


data class DialogSettingsState(
    val notificationTime: String = "",
    var generateiDate: Boolean = true,
    var pinPointInteractions: Boolean = true,
    var followCount: Boolean = true,
    var suggestLeadsNationality: Boolean = true,
    val incrementChallengeGoal: Int = 5,
    val defaultChallengeGoal: Int = 20,
    var liveSessionNotificationEnabled: Boolean = true,
    var liveSessionSittingReminderEnabled: Boolean = true,
    var liveSessionSittingReminderInterval: Int = 30,
    var liveSessionShareEnabled: Boolean = true,
    var liveSessionShakeDiceEnabled: Boolean = true,
    var writeHerAfterReminderEnabled: Boolean = true,
    var writeHerReminderInterval: Int = 60,
    var pullOClockReminderInterval: Int = 7,
    var audioRecordingQuality: String = AudioRecordingQualityEnum.getDefault().description,
    var triggerPullOClockWithRecordingsEnable: Boolean = false,
    var stopRecordingOnNewEntryEnable: Boolean = false
)
