package com.barryburgle.gameapp.event

sealed interface RecordingReviewEvent : GameEvent {
    data class OpenRecordingReviewPlayer(
        val eventType: String,
        val eventId: Long?,
        val recordingPath: String?,
        val recordingDate: String,
        val initialPositionMs: Int = 0
    ) : RecordingReviewEvent

    object CloseRecordingReviewPlayer : RecordingReviewEvent
    data class SetRecordingReviewCollapsed(val collapsed: Boolean) : RecordingReviewEvent
    data class OpenAddRecordingNoteDialog(val positionMs: Int) : RecordingReviewEvent
    object DismissAddRecordingNoteDialog : RecordingReviewEvent
    data class SaveRecordingNote(
        val isPositive: Boolean,
        val noteText: String,
        val positionMs: Int
    ) : RecordingReviewEvent

    data class UpdateRecordingReviewBody(
        val body: String
    ) : RecordingReviewEvent

    data class SeekRecordingReviewTo(val positionMs: Int) : RecordingReviewEvent
}