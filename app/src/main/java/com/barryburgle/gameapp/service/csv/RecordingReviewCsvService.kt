package com.barryburgle.gameapp.service.csv

import com.barryburgle.gameapp.model.recording.RecordingReview

class RecordingReviewCsvService : AbstractCsvService<RecordingReview>() {

    companion object {
        private const val RECORDING_REVIEWS_BACKUP_FILENAME: String = "recording_reviews_backup"
    }

    override fun getBackupFileName(): String {
        return RECORDING_REVIEWS_BACKUP_FILENAME
    }

    override fun exportSingleRow(singleObject: RecordingReview): Array<String> {
        val recordingReviewFieldList = mutableListOf<String>()
        recordingReviewFieldList.add(singleObject.id.toString())
        recordingReviewFieldList.add(singleObject.eventType)
        recordingReviewFieldList.add(cleaEmptyField(singleObject.eventId?.toString()))
        recordingReviewFieldList.add(cleaEmptyField(singleObject.recordingPath))
        recordingReviewFieldList.add(cleaEmptyField(singleObject.recordingDate))
        recordingReviewFieldList.add(cleaEmptyField(singleObject.body))
        return recordingReviewFieldList.toTypedArray()
    }

    override fun generateHeader(): Array<String> {
        val recordingReviewFieldList = mutableListOf<String>()
        recordingReviewFieldList.add("id")
        recordingReviewFieldList.add("event_type")
        recordingReviewFieldList.add("event_id")
        recordingReviewFieldList.add("recording_path")
        recordingReviewFieldList.add("recording_date")
        recordingReviewFieldList.add("body")
        return recordingReviewFieldList.toTypedArray()
    }

    override fun mapImportRow(fields: Array<String>): RecordingReview {
        return RecordingReview(
            id = fields[0].toLong(),
            eventType = fields[1],
            eventId = importLong(fields[2]),
            recordingPath = fields.getOrNull(3)?.takeIf { it.isNotBlank() },
            recordingDate = fields.getOrNull(4)?.takeIf { it.isNotBlank() },
            body = fields.getOrNull(5)?.takeIf { it.isNotBlank() }
        )
    }
}
