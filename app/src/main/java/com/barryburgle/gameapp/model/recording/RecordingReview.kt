package com.barryburgle.gameapp.model.recording

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recording_review")
data class RecordingReview(
    @PrimaryKey(autoGenerate = true) var id: Long = 0,
    @ColumnInfo(name = "event_type") val eventType: String = "set",
    @ColumnInfo(name = "event_id") val eventId: Long?,
    @ColumnInfo(name = "recording_path") val recordingPath: String? = null,
    @ColumnInfo(name = "recording_date") val recordingDate: String?,
    @ColumnInfo(name = "body") val body: String?
) {
    /*InsertTime-agnostic equals*/
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is RecordingReview) return false

        return id == other.id &&
                eventType == other.eventType &&
                eventId == other.eventId &&
                recordingPath == other.recordingPath &&
                recordingDate == other.recordingDate &&
                body == other.body
    }

    /*InsertTime-agnostic hashCode*/
    override fun hashCode(): Int {
        var result = id?.hashCode() ?: 0
        result = 31 * result + eventType.hashCode()
        result = 31 * result + eventId.hashCode()
        result = 31 * result + recordingPath.hashCode()
        result = 31 * result + recordingDate.hashCode()
        result = 31 * result + body.hashCode()
        return result
    }
}