package com.barryburgle.gameapp.model.recording

data class ActiveRecordingReviewSession(
    val eventType: String,
    val eventId: Long?,
    val recordingPath: String?,
    val recordingDate: String,
    val isCollapsed: Boolean = false,
    val isNoteDialogOpen: Boolean = false,
    val notePositionMs: Int = 0
)
