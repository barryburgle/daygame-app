package com.barryburgle.gameapp.ui.input.state

import com.barryburgle.gameapp.dao.setting.SettingDao
import com.barryburgle.gameapp.model.enums.AudioPlaybackEffectIntensityEnum

data class RecordingsSettingsState(
    val recordingsEnabled: Boolean = false,
    val recordingsFolder: String = SettingDao.DEFAULT_RECORDINGS_FOLDER,
    val syncLegacyRecordings: Boolean = false,
    val legacyRecordingsFolder: String = SettingDao.DEFAULT_LEGACY_RECORDINGS_FOLDER,
    val noiseSuppressionEnabled: Boolean = false,
    val noiseSuppressionIntensity: Int = AudioPlaybackEffectIntensityEnum.getDefault().value,
    val audioCompressionEnabled: Boolean = false,
    val audioCompressionIntensity: Int = AudioPlaybackEffectIntensityEnum.getDefault().value
)
