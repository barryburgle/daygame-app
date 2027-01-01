package com.barryburgle.gameapp.model.radio

import com.barryburgle.gameapp.dao.setting.SettingDao

/**
 * State of the always-on simulated radio station.
 *
 * The station schedules one item at a time and advances at wall-clock time regardless of whether
 * the user is listening. Each item starts at a random internal point ([currentOffsetMs]), and
 * [currentStartedAtMillis] is the wall-clock start of [currentItem], so the live position at any
 * moment is `currentOffsetMs + now - currentStartedAtMillis`.
 */
data class RadioState(
    val folder: String = SettingDao.DEFAULT_RADIO_FOLDER,
    val items: List<RadioItem> = emptyList(),
    val currentItem: RadioItem? = null,
    val currentStartedAtMillis: Long = 0L,
    val currentOffsetMs: Long = 0L,
    val isScanning: Boolean = false,
    val scanProcessed: Int = 0,
    val scanTotal: Int = 0,
    val isEnabled: Boolean = false,
    val startFromBeginning: Boolean = false,
    val isListening: Boolean = false,
    val isTickerExpanded: Boolean = false,
    val isMutedForRecording: Boolean = false
)
